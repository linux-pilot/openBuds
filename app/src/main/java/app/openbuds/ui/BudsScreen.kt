package app.openbuds.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch as M3Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.openbuds.protocol.AIR5_GESTURE_OPTIONS
import app.openbuds.protocol.Battery
import app.openbuds.protocol.EqPreset
import app.openbuds.protocol.Gesture
import app.openbuds.protocol.GestureFunction
import app.openbuds.protocol.NoiseMode
import app.openbuds.protocol.Side
import app.openbuds.protocol.Switch
import app.openbuds.protocol.TapAction

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudsScreen(
    state: BudsState,
    pairedDevices: () -> List<PairedDevice>,
    onConnect: (String) -> Unit,
    onDisconnect: () -> Unit,
    onNoiseMode: (NoiseMode) -> Unit,
    onEq: (EqPreset) -> Unit,
    onSwitch: (Switch, Boolean) -> Unit,
    onGesture: (Gesture) -> Unit,
    onDismissMessage: () -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.message) {
        state.message?.let { snackbar.showSnackbar(it); onDismissMessage() }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.deviceName ?: "OpenBuds") },
                actions = {
                    if (state.status == BudsState.Status.Connected) TextButton(onClick = onDisconnect) { Text("Disconnect") }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (state.status) {
                BudsState.Status.Disconnected -> DevicePicker(pairedDevices(), onConnect)
                BudsState.Status.Connecting -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                BudsState.Status.Connected -> Controls(state, onNoiseMode, onEq, onSwitch, onGesture)
            }
        }
    }
}

@Composable
private fun DevicePicker(devices: List<PairedDevice>, onConnect: (String) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
        item {
            Text(
                "Pick your earbuds. Pair them in Android Bluetooth settings first, and close the realme Link app.",
                Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (devices.isEmpty()) item { Text("No paired devices found.", Modifier.padding(16.dp)) }
        items(devices) { d ->
            ListItem(
                supportingContent = { Text(d.address) },
                modifier = Modifier.clickable { onConnect(d.address) },
            ) { Text(d.name) }
        }
    }
}

@Composable
private fun Controls(
    state: BudsState,
    onNoiseMode: (NoiseMode) -> Unit,
    onEq: (EqPreset) -> Unit,
    onSwitch: (Switch, Boolean) -> Unit,
    onGesture: (Gesture) -> Unit,
) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { BatteryCard(state.battery) }
        item { NoiseCard(state.noiseMode, state.ancLevel, onNoiseMode) }
        item {
            Section("Sound") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EqPreset.entries.forEach { p ->
                        FilterChip(selected = state.eq == p, onClick = { onEq(p) }, label = { Text(p.label) })
                    }
                }
            }
        }
        item {
            Section("Features") {
                Switch.entries.forEach { sw ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(sw.label, Modifier.weight(1f))
                        M3Switch(checked = state.switches[sw] == true, onCheckedChange = { onSwitch(sw, it) })
                    }
                }
            }
        }
        item {
            Section("Touch controls") {
                Side.entries.forEach { side ->
                    Text(side.label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                    TapAction.entries.forEach { action ->
                        GestureRow(side, action, state.gestures[side to action], onGesture)
                    }
                }
            }
        }
    }
}

@Composable
private fun BatteryCard(battery: Battery?) {
    Section("Battery") {
        Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
            listOf("Left" to battery?.left, "Right" to battery?.right, "Case" to battery?.case).forEach { (name, lvl) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(lvl?.let { "${it.percent}%" + if (it.charging) " ⚡" else "" } ?: "—", style = MaterialTheme.typography.titleLarge)
                    Text(name, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun NoiseCard(mode: NoiseMode?, ancLevel: NoiseMode, onNoiseMode: (NoiseMode) -> Unit) {
    val options = listOf("Off" to NoiseMode.OFF, "ANC" to ancLevel, "Transparency" to NoiseMode.TRANSPARENCY)
    Section("Noise control") {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            options.forEachIndexed { i, (label, value) ->
                val selected = if (value.isAnc) mode?.isAnc == true else mode == value
                SegmentedButton(
                    selected = selected,
                    onClick = { onNoiseMode(value) },
                    shape = SegmentedButtonDefaults.itemShape(i, options.size),
                    icon = {},
                    contentPadding = PaddingValues(horizontal = 4.dp),
                ) { Text(label, maxLines = 1, style = MaterialTheme.typography.labelMedium) }
            }
        }
        if (mode?.isAnc == true) {
            Spacer(Modifier.padding(4.dp))
            Text("Strength", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NoiseMode.ANC_LEVELS.forEach { level ->
                    FilterChip(selected = mode == level, onClick = { onNoiseMode(level) }, label = { Text(level.label) })
                }
            }
        }
    }
}

@Composable
private fun GestureRow(side: Side, action: TapAction, current: GestureFunction?, onGesture: (Gesture) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(action.label, Modifier.weight(1f))
        Box {
            TextButton(onClick = { open = true }) { Text(current?.label ?: "—") }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                AIR5_GESTURE_OPTIONS.getValue(action).forEach { fn ->
                    DropdownMenuItem(text = { Text(fn.label) }, onClick = {
                        open = false
                        onGesture(Gesture(side, action, fn))
                    })
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

