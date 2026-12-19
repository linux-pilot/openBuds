package app.openbuds.bt

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.util.Log
import androidx.annotation.RequiresPermission
import app.openbuds.protocol.Cmd
import app.openbuds.protocol.FrameReader
import app.openbuds.protocol.Framing
import app.openbuds.protocol.Packet
import app.openbuds.protocol.Payloads
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * One RFCOMM (SPP) link to the earbuds. Writes are paced 50 ms apart like the official app;
 * replies are matched to requests by (command, transfer id).
 */
class BudsConnection private constructor(
    private val socket: BluetoothSocket,
    scope: CoroutineScope,
) {
    private val writeLock = Mutex()
    private var nextTid = 0
    private val pending = ConcurrentHashMap<Int, CompletableDeferred<Packet>>()

    private val _incoming = MutableSharedFlow<Packet>(extraBufferCapacity = 64, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** Everything the earbuds send that is not a reply to one of our requests (events, requests). */
    val incoming: SharedFlow<Packet> = _incoming

    private val readJob: Job = scope.launch(Dispatchers.IO) { readLoop() }

    /** Sends a command and waits for its reply; null on timeout or disconnect. */
    suspend fun request(cmd: Int, data: ByteArray = ByteArray(0), timeoutMs: Long = 3_000): Packet? {
        val waiter = CompletableDeferred<Packet>()
        val tid = writeLock.withLock {
            val tid = nextTid
            nextTid = (nextTid + 1) and 0xFF
            pending[key(cmd, tid)] = waiter
            if (!write(Packet(cmd, tid, data))) {
                pending.remove(key(cmd, tid))
                return null
            }
            tid
        }
        return withTimeoutOrNull(timeoutMs) { waiter.await() }.also { pending.remove(key(cmd, tid)) }
    }

    fun close() {
        readJob.cancel()
        runCatching { socket.close() }
        pending.values.forEach { it.cancel() }
    }

    private suspend fun write(packet: Packet): Boolean = withContext(Dispatchers.IO) {
        try {
            socket.outputStream.write(Framing.frame(packet))
            socket.outputStream.flush()
            Log.d(TAG, "-> $packet")
            delay(WRITE_INTERVAL_MS)
            true
        } catch (e: IOException) {
            Log.w(TAG, "write failed", e)
            false
        }
    }

    private suspend fun CoroutineScope.readLoop() {
        val reader = FrameReader()
        val buf = ByteArray(1024)
        try {
            val input = socket.inputStream
            while (isActive) {
                val n = input.read(buf)
                if (n < 0) break
                for (packet in reader.feed(buf.copyOf(n))) handle(packet)
            }
        } catch (e: IOException) {
            Log.i(TAG, "link closed: ${e.message}")
        }
        pending.values.forEach { it.cancel() }
        _incoming.emit(DISCONNECTED)
    }

    private suspend fun handle(packet: Packet) {
        Log.d(TAG, "<- $packet")
        if (packet.isResponse) {
            pending.remove(key(packet.cmd, packet.tid))?.complete(packet)?.let { if (it) return }
        }
        // The earbuds ask the phone for the time; the official app always answers.
        if (packet.cmd == Cmd.REQ_TIME && !packet.isResponse) {
            writeLock.withLock {
                write(Packet(Cmd.REQ_TIME or Packet.RESPONSE_BIT, packet.tid, Payloads.timeReply(System.currentTimeMillis() / 1000)))
            }
        }
        _incoming.emit(packet)
    }

    private fun key(cmd: Int, tid: Int) = (cmd shl 8) or tid

    companion object {
        private const val TAG = "BudsConnection"
        private const val WRITE_INTERVAL_MS = 50L
        val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

        /** Sentinel emitted on [incoming] when the socket closes. */
        val DISCONNECTED = Packet(0x7FFF, 0, ByteArray(0))

        @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
        suspend fun open(device: BluetoothDevice, scope: CoroutineScope): BudsConnection = withContext(Dispatchers.IO) {
            val socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            try {
                socket.connect()
            } catch (e: IOException) {
                runCatching { socket.close() }
                throw e
            }
            BudsConnection(socket, scope)
        }
    }
}
