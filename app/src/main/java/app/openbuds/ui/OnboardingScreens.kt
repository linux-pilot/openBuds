@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.openbuds.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.openbuds.ui.components.BudSticker
import app.openbuds.ui.components.BudsIcons
import app.openbuds.ui.components.IconBadge
import app.openbuds.ui.components.ScrollFillColumn
import app.openbuds.ui.components.SpinningShape
import app.openbuds.ui.components.Sparkle
import app.openbuds.ui.theme.Buds

// --- Welcome / permission -------------------------------------------------------------------

@Composable
fun WelcomeScreen(onAllow: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    ScrollFillColumn(Modifier.fillMaxSize().safeDrawingPadding(), PaddingValues(horizontal = 24.dp, vertical = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Logo()
            Text("openbuds", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 8.dp).weight(1f))
            Pill("open source", Buds.colors.lime, Buds.colors.onLime)
        }

        Box(Modifier.padding(top = 20.dp).size(300.dp).align(Alignment.CenterHorizontally)) {
            SpinningShape(MaterialShapes.Cookie9Sided, cs.primaryContainer, periodMs = 40_000, modifier = Modifier.fillMaxSize())
            BudSticker(Modifier.offset(62.dp, 66.dp).size(80.dp, 150.dp), tilt = -14f, tipColor = Color(0xFFB9A8FF))
            BudSticker(Modifier.offset(156.dp, 82.dp).size(80.dp, 150.dp), mirrored = true, tilt = -10f, tipColor = Color(0xFFB9A8FF))
            Sparkle(Buds.colors.lime, Modifier.align(Alignment.TopEnd).offset((-22).dp, 30.dp).size(40.dp))
            Sparkle(Color(0xFFFFB4DC), Modifier.align(Alignment.BottomStart).offset(24.dp, (-44).dp).size(26.dp))
        }

        Text(
            buildAnnotatedString {
                append("your buds,\n")
                withStyle(SpanStyle(color = cs.primary)) { append("your rules.") }
            },
            style = MaterialTheme.typography.displayLarge,
            modifier = Modifier.padding(top = 18.dp),
        )
        Text(
            "OpenBuds talks to your realme Buds Air 5 straight over Bluetooth. No account, no ads, no internet.",
            style = MaterialTheme.typography.bodyLarge,
            color = cs.onSurfaceVariant,
            modifier = Modifier.padding(top = 12.dp),
        )

        Spacer(Modifier.height(24.dp))
        Spacer(Modifier.weight(1f))

        Surface(shape = MaterialTheme.shapes.large, color = cs.surfaceContainer) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                IconBadge(BudsIcons.Bluetooth, cs.primary, cs.onPrimary, RoundedCornerShape(16.dp), size = 48.dp, iconSize = 24.dp)
                Column(Modifier.padding(start = 14.dp)) {
                    Text("Nearby devices", style = MaterialTheme.typography.titleSmall)
                    Text("Only to reach buds you already paired. No scanning, no location.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
            }
        }
        Button(
            onClick = onAllow,
            modifier = Modifier.padding(top = 14.dp).fillMaxWidth().height(60.dp),
            colors = ButtonDefaults.buttonColors(containerColor = cs.inverseSurface, contentColor = cs.inverseOnSurface),
        ) {
            Text("Allow & let's go", style = MaterialTheme.typography.titleMedium)
            Box(Modifier.padding(start = 10.dp).size(32.dp).clip(CircleShape).background(Buds.colors.lime), contentAlignment = Alignment.Center) {
                Icon(BudsIcons.ArrowForward, null, tint = Buds.colors.onLime, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun Logo() {
    Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
        SpinningShape(MaterialShapes.Cookie7Sided, MaterialTheme.colorScheme.primary, periodMs = 20_000, modifier = Modifier.fillMaxSize())
        Box(Modifier.size(10.dp).clip(CircleShape).background(Buds.colors.lime))
    }
}

@Composable
fun Pill(text: String, background: Color, content: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = content,
        modifier = modifier.clip(CircleShape).background(background).padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

// --- Device picker ----------------------------------------------------------------------------

@Composable
fun DevicePickerScreen(devices: List<PairedDevice>, onConnect: (String) -> Unit, onOpenBluetoothSettings: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item {
            Column(Modifier.padding(bottom = 12.dp)) {
                Text("pick your pair", style = MaterialTheme.typography.displayMedium, modifier = Modifier.padding(horizontal = 4.dp))
                Text(
                    "These are paired in Android Bluetooth settings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 10.dp),
                )
                Row(
                    Modifier.padding(top = 18.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Buds.colors.lime).padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Icon(BudsIcons.Info, null, tint = Buds.colors.onLime, modifier = Modifier.size(22.dp))
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Close realme Link first. ") }
                            append("Buds only take one controller at a time.")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Buds.colors.onLime,
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }
                Text(
                    "PAIRED DEVICES",
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, top = 24.dp),
                )
            }
        }
        if (devices.isEmpty()) {
            item {
                Surface(shape = MaterialTheme.shapes.large, color = cs.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Nothing paired yet. Pair your buds in Bluetooth settings, then come back.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            }
        }
        itemsIndexed(devices, key = { _, d -> d.address }) { i, d ->
            val isBuds = d.name.contains("buds", ignoreCase = true)
            val outer = 28.dp
            val inner = 10.dp
            val shape = RoundedCornerShape(
                topStart = if (i == 0) outer else inner, topEnd = if (i == 0) outer else inner,
                bottomStart = if (i == devices.lastIndex) outer else inner, bottomEnd = if (i == devices.lastIndex) outer else inner,
            )
            DeviceRow(d, isBuds, shape, onClick = { onConnect(d.address) })
        }
        item {
            OutlinedButton(
                onClick = onOpenBluetoothSettings,
                modifier = Modifier.padding(top = 18.dp).fillMaxWidth().height(56.dp),
                border = BorderStroke(2.dp, Buds.colors.ink),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = cs.onSurface),
            ) {
                Icon(BudsIcons.Plus, null, Modifier.size(20.dp))
                Text("Pair new buds in Bluetooth settings", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}

private val tintCycle: List<Pair<Color, Color>> = listOf(
    Color(0xFFFFD8EC) to Color(0xFF3D0A2A),
    Color(0xFFCDEBFF) to Color(0xFF0B2A40),
    Color(0xFFFFE2B8) to Color(0xFF3A2200),
)

@Composable
private fun DeviceRow(d: PairedDevice, isBuds: Boolean, shape: RoundedCornerShape, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = shape,
        color = if (isBuds) cs.primaryContainer else cs.surfaceContainer,
        contentColor = if (isBuds) cs.onPrimaryContainer else cs.onSurface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            if (isBuds) {
                Box(
                    Modifier.size(56.dp).clip(RoundedCornerShape(20.dp)).background(Buds.colors.budFill).border(2.5.dp, Buds.colors.ink, RoundedCornerShape(20.dp)),
                    contentAlignment = Alignment.Center,
                ) { Icon(BudsIcons.Earbuds, null, tint = Color(0xFF1B1A21), modifier = Modifier.size(30.dp)) }
            } else {
                val (bg, fg) = tintCycle[(d.address.hashCode() and 0x7FFFFFFF) % tintCycle.size]
                IconBadge(BudsIcons.Device, bg, fg, CircleShape, size = 48.dp, iconSize = 24.dp)
            }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(d.name, style = MaterialTheme.typography.titleMedium)
                Text(d.address, style = MaterialTheme.typography.bodySmall, color = if (isBuds) cs.onPrimaryContainer.copy(alpha = 0.8f) else cs.onSurfaceVariant)
                if (isBuds) Pill("looks like buds", cs.primary, cs.onPrimary, Modifier.padding(top = 6.dp))
            }
            if (isBuds) IconBadge(BudsIcons.ArrowForward, cs.primary, cs.onPrimary, CircleShape, size = 44.dp, iconSize = 20.dp)
        }
    }
}

// --- Connecting -------------------------------------------------------------------------------

@Composable
fun ConnectingScreen(deviceName: String?, step: BudsState.ConnectStep, onCancel: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    ScrollFillColumn(Modifier.fillMaxSize(), PaddingValues(horizontal = 24.dp, vertical = 28.dp), Alignment.CenterHorizontally) {
        Box(Modifier.padding(top = 56.dp).size(260.dp), contentAlignment = Alignment.Center) {
            SpinningShape(MaterialShapes.Cookie12Sided, cs.primary, periodMs = 12_000, modifier = Modifier.fillMaxSize())
            Row(
                Modifier.size(160.dp).clip(CircleShape).background(cs.primaryContainer).border(3.dp, Buds.colors.ink, CircleShape),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BudSticker(Modifier.size(48.dp, 90.dp), tipColor = Buds.colors.lime, outline = 4f)
                BudSticker(Modifier.size(48.dp, 90.dp), mirrored = true, tipColor = Buds.colors.lime, outline = 4f)
            }
        }
        Text("linking up…", style = MaterialTheme.typography.displayMedium, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 44.dp))
        Text(
            buildAnnotatedString {
                append("Saying hi to ")
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = cs.onSurface)) { append(deviceName ?: "your buds") }
            },
            style = MaterialTheme.typography.bodyMedium,
            color = cs.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 10.dp),
        )
        LinearWavyProgressIndicator(Modifier.padding(top = 28.dp).width(300.dp), color = cs.primary, trackColor = cs.primaryContainer)

        val steps = listOf(BudsState.ConnectStep.OpeningChannel to "Opening the channel", BudsState.ConnectStep.Handshake to "Handshake")
        Column(
            Modifier.padding(top = 26.dp).fillMaxWidth().clip(MaterialTheme.shapes.large).background(cs.surfaceContainer).padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            steps.forEach { (s, label) ->
                StepRow(label, done = s.ordinal < step.ordinal, active = s == step)
            }
            StepRow("Reading battery & settings", done = false, active = false)
        }

        Spacer(Modifier.height(28.dp))
        Spacer(Modifier.weight(1f))
        FilledTonalButton(onClick = onCancel, modifier = Modifier.height(52.dp), contentPadding = PaddingValues(horizontal = 28.dp)) {
            Text("Cancel", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun StepRow(label: String, done: Boolean, active: Boolean) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(if (active) cs.surfaceContainerLowest else Color.Transparent).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            done -> IconBadge(BudsIcons.Check, cs.primary, cs.onPrimary, CircleShape, size = 28.dp, iconSize = 16.dp)
            active -> Box(Modifier.size(28.dp).clip(CircleShape).background(Buds.colors.lime).border(2.5.dp, Buds.colors.ink, CircleShape))
            else -> Box(Modifier.size(28.dp).border(2.5.dp, cs.outline, CircleShape))
        }
        Text(
            label,
            style = if (active) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            color = if (done || active) cs.onSurface else cs.onSurfaceVariant,
            modifier = Modifier.padding(start = 12.dp).weight(1f),
        )
        if (active) Text("now", style = MaterialTheme.typography.labelMedium, color = cs.primary)
    }
}
