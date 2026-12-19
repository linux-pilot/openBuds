package app.openbuds

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.openbuds.ui.BudsScreen
import app.openbuds.ui.BudsViewModel
import app.openbuds.ui.WelcomeScreen
import app.openbuds.ui.theme.OpenBudsTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { OpenBudsTheme { App() } }
    }
}

private val BT_PERMISSION =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Manifest.permission.BLUETOOTH_CONNECT else Manifest.permission.BLUETOOTH

@Composable
private fun App() {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, BT_PERMISSION) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }

    if (!granted) {
        WelcomeScreen(onAllow = { launcher.launch(BT_PERMISSION) })
        return
    }

    val vm: BudsViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    BudsScreen(
        state = state,
        pairedDevices = vm::pairedDevices,
        onConnect = vm::connect,
        onDisconnect = vm::disconnect,
        onOpenBluetoothSettings = {
            runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
        },
        onNoiseMode = vm::setNoiseMode,
        onEq = vm::setEq,
        onSwitch = vm::setSwitch,
        onGesture = vm::setGesture,
        onDismissMessage = vm::dismissMessage,
    )
}
