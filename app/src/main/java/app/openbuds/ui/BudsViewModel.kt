package app.openbuds.ui

import android.annotation.SuppressLint
import android.app.Application
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.openbuds.bt.BudsConnection
import app.openbuds.protocol.Battery
import app.openbuds.protocol.Cmd
import app.openbuds.protocol.EqPreset
import app.openbuds.protocol.Event
import app.openbuds.protocol.Gesture
import app.openbuds.protocol.GestureFunction
import app.openbuds.protocol.NoiseMode
import app.openbuds.protocol.Packet
import app.openbuds.protocol.Payloads
import app.openbuds.protocol.Side
import app.openbuds.protocol.Status
import app.openbuds.protocol.Switch
import app.openbuds.protocol.TapAction
import app.openbuds.protocol.u8
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PairedDevice(val name: String, val address: String)

data class BudsState(
    val status: Status = Status.Disconnected,
    val deviceName: String? = null,
    val deviceAddress: String? = null,
    /** While [status] is Connecting: how far the connection has got. */
    val connectStep: ConnectStep = ConnectStep.OpeningChannel,
    val battery: Battery? = null,
    val noiseMode: NoiseMode? = null,
    /** Last ANC strength used, so "Noise cancellation" restores it. */
    val ancLevel: NoiseMode = NoiseMode.ANC_MAX,
    val eq: EqPreset? = null,
    val switches: Map<Switch, Boolean> = emptyMap(),
    val gestures: Map<Pair<Side, TapAction>, GestureFunction> = emptyMap(),
    val message: String? = null,
) {
    enum class Status { Disconnected, Connecting, Connected }
    enum class ConnectStep { OpeningChannel, Handshake }
}

// Every Bluetooth call below runs only after MainActivity has been granted BLUETOOTH_CONNECT.
@SuppressLint("MissingPermission")
class BudsViewModel(app: Application) : AndroidViewModel(app) {
    private val adapter = app.getSystemService(BluetoothManager::class.java)?.adapter
    private var connection: BudsConnection? = null
    /** Bumped by every connect and disconnect, so a cancelled attempt that finishes late is dropped. */
    private var attempt = 0

    private val _state = MutableStateFlow(BudsState())
    val state: StateFlow<BudsState> = _state

    /** Paired devices, earbuds-looking names first. */
    fun pairedDevices(): List<PairedDevice> =
        adapter?.bondedDevices.orEmpty()
            .map { PairedDevice(it.name ?: it.address, it.address) }
            .sortedByDescending { it.name.contains("Buds", ignoreCase = true) }

    fun connect(address: String) {
        val device: BluetoothDevice = adapter?.getRemoteDevice(address) ?: return
        _state.value = BudsState(status = BudsState.Status.Connecting, deviceName = device.name, deviceAddress = address)
        val mine = ++attempt
        viewModelScope.launch {
            val conn = runCatching { BudsConnection.open(device, viewModelScope) }.getOrElse {
                if (mine == attempt) _state.update { s -> s.copy(status = BudsState.Status.Disconnected, message = "Couldn't connect: ${it.message}. Is the official app still connected?") }
                return@launch
            }
            if (mine != attempt) { conn.close(); return@launch }
            connection = conn
            launch { conn.incoming.collect(::onIncoming) }
            _state.update { it.copy(connectStep = BudsState.ConnectStep.Handshake) }
            handshake(conn)
            if (mine != attempt) return@launch
            _state.update { it.copy(status = BudsState.Status.Connected) }
            refresh()
        }
    }

    fun disconnect() {
        attempt++
        connection?.close()
        connection = null
        _state.value = BudsState()
    }

    fun dismissMessage() = _state.update { it.copy(message = null) }

    /**
     * Debug builds only: send any command from a computer and see the reply in logcat, e.g.
     * `adb shell am broadcast -a app.openbuds.DEBUG_SEND --es cmd 0109 --es data ""`
     */
    private val debugReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val conn = connection ?: run { Log.w(TAG, "debug send: not connected"); return }
            val cmd = intent.getStringExtra("cmd")?.toIntOrNull(16) ?: return
            val data = intent.getStringExtra("data").orEmpty().replace(" ", "").chunked(2).map { it.toInt(16).toByte() }.toByteArray()
            viewModelScope.launch { Log.i(TAG, "debug reply: ${conn.request(cmd, data)}") }
        }
    }

    init {
        if (app.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            ContextCompat.registerReceiver(app, debugReceiver, IntentFilter(DEBUG_SEND), ContextCompat.RECEIVER_EXPORTED)
        }
    }

    // --- Settings -------------------------------------------------------------------------

    fun setNoiseMode(mode: NoiseMode) = set(Cmd.SET_NOISE_CONTROL, Payloads.noiseMode(mode)) {
        it.copy(noiseMode = mode, ancLevel = if (mode.isAnc) mode else it.ancLevel)
    }

    fun setEq(preset: EqPreset) = set(Cmd.SET_EQ, Payloads.eq(preset)) { it.copy(eq = preset) }

    fun setSwitch(sw: Switch, on: Boolean) = set(Cmd.SET_SWITCH, Payloads.switch(sw, on)) {
        it.copy(switches = it.switches + (sw to on))
    }

    fun setGesture(g: Gesture) = set(Cmd.SET_GESTURES, Payloads.gesture(g)) {
        it.copy(gestures = it.gestures + ((g.side to g.action) to g.function))
    }

    /** Applies [optimistic] immediately; on failure re-reads the real state from the earbuds. */
    private fun set(cmd: Int, data: ByteArray, optimistic: (BudsState) -> BudsState) {
        val conn = connection ?: return
        _state.update(optimistic)
        viewModelScope.launch {
            val reply = conn.request(cmd, data)
            if (reply == null || reply.status != 0) {
                val why = when {
                    reply == null -> "The earbuds didn't answer"
                    reply.status == Status.NOT_WORN -> "Put the earbuds in your ears to change this"
                    else -> "The earbuds rejected the change (code ${reply.status})"
                }
                _state.update { it.copy(message = why) }
                refresh()
            }
        }
    }

    // --- Protocol flow --------------------------------------------------------------------

    /** Capabilities first (the official app does this before anything else), then event subscriptions. */
    private suspend fun handshake(conn: BudsConnection) {
        conn.request(Cmd.GET_CAPABILITIES)
        conn.request(Cmd.EXCHANGE_MTU, byteArrayOf(0x00, 0x02))
        // Buds Air 5 never answers this, but sends events anyway; don't let it stall startup.
        val caps = conn.request(Cmd.GET_NOTIFY_CAPS, timeoutMs = 800) ?: return
        val d = caps.data
        if (caps.status != 0 || d.size < 2) return
        val events = d.copyOfRange(2, minOf(d.size, 2 + d.u8(1)))
        for (event in events) conn.request(Cmd.SUBSCRIBE, byteArrayOf(event))
    }

    fun refresh() {
        val conn = connection ?: return
        viewModelScope.launch {
            conn.request(Cmd.GET_BATTERY)?.body()?.let(Payloads::parseBattery)?.let { b -> _state.update { it.copy(battery = b) } }
            conn.request(Cmd.GET_NOISE_CONTROL, Payloads.QUERY_NOISE_MODE)?.body()?.let(Payloads::parseNoiseMode)?.let(::applyNoise)
            conn.request(Cmd.GET_EQ)?.body()?.firstOrNull()?.let { id -> _state.update { it.copy(eq = EqPreset.of(id.toInt() and 0xFF)) } }
            conn.request(Cmd.GET_SWITCHES, Payloads.QUERY_SWITCHES)?.body()?.let(Payloads::parseSwitches)
                ?.let { sw -> _state.update { it.copy(switches = it.switches + sw) } }
            conn.request(Cmd.GET_GESTURES, Payloads.QUERY_GESTURES)?.body()?.let(Payloads::parseGestures)?.let { list ->
                _state.update { s -> s.copy(gestures = s.gestures + list.associate { (it.side to it.action) to it.function }) }
            }
        }
    }

    private fun onIncoming(p: Packet) {
        if (p === BudsConnection.DISCONNECTED) {
            if (connection != null) _state.value = BudsState(message = "Earbuds disconnected")
            connection = null
            return
        }
        when (p.cmd) {
            Cmd.EVENT -> {
                if (p.data.isEmpty()) return
                val body = p.data.copyOfRange(1, p.data.size)
                when (p.data.u8(0)) {
                    Event.BATTERY -> Payloads.parseBattery(body)?.let { b -> _state.update { it.copy(battery = b) } }
                    Event.NOISE -> Payloads.parseNoiseMode(body)?.let(::applyNoise)
                }
            }
            Cmd.REQ_SWITCH_CHANGED -> _state.update { it.copy(switches = it.switches + Payloads.parseSwitches(p.data)) }
            Cmd.REQ_EQ_CHANGED -> p.data.firstOrNull()?.let { id -> _state.update { it.copy(eq = EqPreset.of(id.toInt() and 0xFF)) } }
        }
    }

    private fun applyNoise(mode: NoiseMode) =
        _state.update { it.copy(noiseMode = mode, ancLevel = if (mode.isAnc) mode else it.ancLevel) }

    /** Reply data after the status byte, or null if the request failed. */
    private fun Packet.body(): ByteArray? = if (status == 0) data.copyOfRange(1, data.size) else null

    override fun onCleared() {
        runCatching { getApplication<Application>().unregisterReceiver(debugReceiver) }
        disconnect()
    }

    private companion object {
        const val TAG = "BudsViewModel"
        const val DEBUG_SEND = "app.openbuds.DEBUG_SEND"
    }
}
