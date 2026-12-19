package app.openbuds.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.openbuds.protocol.EqPreset
import app.openbuds.protocol.Gesture
import app.openbuds.protocol.NoiseMode
import app.openbuds.protocol.Switch
import app.openbuds.ui.components.BudsIcons

private enum class Tab(val label: String, val icon: ImageVector) {
    Home("Home", BudsIcons.Home),
    Sound("Sound", BudsIcons.Sound),
    Touch("Touch", BudsIcons.Touch),
    More("More", BudsIcons.More),
}

@Composable
fun BudsScreen(
    state: BudsState,
    pairedDevices: () -> List<PairedDevice>,
    onConnect: (String) -> Unit,
    onDisconnect: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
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
    var tab by rememberSaveable { mutableStateOf(Tab.Home) }
    val connected = state.status == BudsState.Status.Connected
    val enterSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val exitSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = { if (connected) BudsNavigationBar(tab) { tab = it } },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (state.status) {
                BudsState.Status.Disconnected -> DevicePickerScreen(pairedDevices(), onConnect, onOpenBluetoothSettings)
                BudsState.Status.Connecting -> ConnectingScreen(state.deviceName, state.connectStep, onCancel = onDisconnect)
                BudsState.Status.Connected -> AnimatedContent(
                    targetState = tab,
                    transitionSpec = { fadeIn(enterSpec) togetherWith fadeOut(exitSpec) },
                    label = "tab",
                ) { t ->
                    when (t) {
                        Tab.Home -> HomeTab(state, onNoiseMode, onSwitch, onOpenSound = { tab = Tab.Sound }, onDisconnect = onDisconnect)
                        Tab.Sound -> SoundTab(state, onEq, onSwitch)
                        Tab.Touch -> TouchTab(state, onGesture)
                        Tab.More -> MoreTab(state, onSwitch, onDisconnect)
                    }
                }
            }
        }
    }
}

@Composable
private fun BudsNavigationBar(current: Tab, onSelect: (Tab) -> Unit) {
    val cs = MaterialTheme.colorScheme
    NavigationBar(containerColor = cs.surfaceContainer) {
        Tab.entries.forEach { t ->
            val selected = t == current
            NavigationBarItem(
                selected = selected,
                onClick = { onSelect(t) },
                icon = { Icon(t.icon, contentDescription = null, modifier = Modifier.size(22.dp)) },
                label = { Text(t.label, style = MaterialTheme.typography.labelSmall, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = cs.onPrimary,
                    indicatorColor = cs.primary,
                    selectedTextColor = cs.onSurface,
                    unselectedIconColor = cs.onSurface,
                    unselectedTextColor = cs.onSurface,
                ),
            )
        }
    }
}
