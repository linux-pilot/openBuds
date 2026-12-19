package app.openbuds.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.openbuds.protocol.AIR5_GESTURE_OPTIONS
import app.openbuds.protocol.Battery
import app.openbuds.protocol.EqPreset
import app.openbuds.protocol.Gesture
import app.openbuds.protocol.NoiseMode
import app.openbuds.protocol.Side
import app.openbuds.protocol.Switch
import app.openbuds.protocol.TapAction
import app.openbuds.ui.components.BudSticker
import app.openbuds.ui.components.BudsIcons
import app.openbuds.ui.components.IconBadge
import app.openbuds.ui.components.SectionHeader
import app.openbuds.ui.components.ToggleGroup
import app.openbuds.ui.components.ToggleItem
import app.openbuds.ui.components.animatedColor
import app.openbuds.ui.components.morphingShape
import app.openbuds.ui.theme.Buds

/** Shared frame for every tab: scrolls, with the screen's side padding. */
@Composable
private fun TabColumn(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 24.dp)) {
        content()
    }
}

@Composable
private fun TabTitle(title: String, subtitle: String? = null) {
    Text(title, style = MaterialTheme.typography.displayMedium, modifier = Modifier.padding(horizontal = 4.dp))
    if (subtitle != null) {
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp))
    }
}

// --- Home -------------------------------------------------------------------------------------

@Composable
fun HomeTab(
    state: BudsState,
    onNoiseMode: (NoiseMode) -> Unit,
    onSwitch: (Switch, Boolean) -> Unit,
    onOpenSound: () -> Unit,
    onDisconnect: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    TabColumn {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(
                    Modifier.clip(CircleShape).background(Buds.colors.success).padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFF2E7D32)))
                    Text("connected", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Buds.colors.onSuccess, modifier = Modifier.padding(start = 6.dp))
                }
                Text(shortName(state.deviceName), style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(top = 6.dp))
            }
            IconButton(
                onClick = onDisconnect,
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(16.dp),
                colors = IconButtonDefaults.iconButtonColors(containerColor = cs.surfaceContainer, contentColor = cs.onSurface),
            ) { Icon(BudsIcons.Power, contentDescription = "Disconnect", modifier = Modifier.size(22.dp)) }
        }

        BatteryCard(state.battery, Modifier.padding(top = 18.dp))

        SectionHeader("noise control", Modifier.padding(top = 22.dp), trailing = "buds in ears to change")
        NoiseControl(state.noiseMode, state.ancLevel, onNoiseMode, Modifier.padding(top = 10.dp))

        Row(Modifier.padding(top = 22.dp).height(104.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val game = state.switches[Switch.GAME_MODE] == true
            Surface(
                checked = game,
                onCheckedChange = { onSwitch(Switch.GAME_MODE, it) },
                shape = MaterialTheme.shapes.large,
                color = animatedColor(if (game) Buds.colors.lime else cs.surfaceContainerLowest),
                contentColor = if (game) Buds.colors.onLime else cs.onSurface,
                border = BorderStroke(2.5.dp, Buds.colors.ink),
                modifier = Modifier.weight(1f).fillMaxHeight(),
            ) {
                QuickTileContent(BudsIcons.Gamepad, null, "game mode", if (game) "on · low latency" else "off")
            }
            Surface(
                onClick = onOpenSound,
                shape = RoundedCornerShape(28.dp, 28.dp, 28.dp, 8.dp),
                color = Buds.colors.pink,
                contentColor = Buds.colors.onPink,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            ) {
                QuickTileContent(BudsIcons.Sound, BudsIcons.ArrowOut, state.eq?.label ?: "Sound", "EQ preset")
            }
        }
    }
}

/** "realme Buds Air 5" reads better as just "Buds Air 5" in a big headline. */
private fun shortName(name: String?): String = name?.removePrefix("realme ")?.ifBlank { null } ?: "Your buds"

@Composable
private fun QuickTileContent(icon: ImageVector, corner: ImageVector?, title: String, subtitle: String) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.SpaceBetween) {
        Row {
            Icon(icon, null, Modifier.size(26.dp))
            Spacer(Modifier.weight(1f))
            if (corner != null) Icon(corner, null, Modifier.size(20.dp))
        }
        Spacer(Modifier.weight(1f))
        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        Text(subtitle, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun BatteryCard(battery: Battery?, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.extraLarge, color = cs.primaryContainer, contentColor = cs.onPrimaryContainer, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("battery", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Text("live", style = MaterialTheme.typography.labelSmall)
            }
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BatteryTile("left", battery?.left, Modifier.weight(1f))
                BatteryTile("right", battery?.right, Modifier.weight(1f))
                BatteryTile("case", battery?.case, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun BatteryTile(name: String, level: Battery.Level?, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val charging = level?.charging == true
    val fill by animateFloatAsState((level?.percent ?: 0) / 100f, MaterialTheme.motionScheme.slowEffectsSpec(), label = "battery")
    Surface(shape = RoundedCornerShape(24.dp), color = cs.surfaceContainerLowest, contentColor = cs.onSurface, modifier = modifier) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f))
                if (charging) Icon(BudsIcons.Bolt, contentDescription = "charging", Modifier.size(16.dp))
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(level?.percent?.toString() ?: "—", style = MaterialTheme.typography.headlineMedium)
                if (level != null) Text("%", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 3.dp))
            }
            Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(cs.surfaceContainerHigh)) {
                Box(Modifier.fillMaxWidth(fill).fillMaxHeight().clip(CircleShape).background(if (charging) Color(0xFF9BC21A) else cs.primary))
            }
        }
    }
}

@Composable
private fun NoiseControl(mode: NoiseMode?, ancLevel: NoiseMode, onNoiseMode: (NoiseMode) -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    data class Opt(val label: String, val icon: ImageVector, val value: NoiseMode)
    val options = listOf(
        Opt("Off", BudsIcons.NoiseOff, NoiseMode.OFF),
        Opt("ANC", BudsIcons.NoiseAnc, ancLevel),
        Opt("Transparent", BudsIcons.NoiseTransparent, NoiseMode.TRANSPARENCY),
    )
    Column(modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { o ->
                val selected = if (o.value.isAnc) mode?.isAnc == true else mode == o.value
                Surface(
                    selected = selected,
                    onClick = { onNoiseMode(o.value) },
                    shape = morphingShape(selected),
                    color = animatedColor(if (selected) cs.primary else cs.surfaceContainer),
                    contentColor = if (selected) cs.onPrimary else cs.onSurface,
                    modifier = Modifier.weight(1f).height(92.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Icon(o.icon, null, Modifier.size(26.dp))
                        Text(o.label, style = MaterialTheme.typography.labelLarge, maxLines = 1, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
        }
        if (mode?.isAnc == true) {
            Row(Modifier.padding(top = 8.dp).height(44.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                NoiseMode.ANC_LEVELS.forEach { level ->
                    val selected = mode == level
                    Surface(
                        selected = selected,
                        onClick = { onNoiseMode(level) },
                        shape = morphingShape(selected, 14.dp, 22.dp),
                        color = animatedColor(if (selected) Buds.colors.lime else cs.surfaceContainer),
                        contentColor = if (selected) Buds.colors.onLime else cs.onSurface,
                        border = if (selected) BorderStroke(2.5.dp, Buds.colors.ink) else null,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    ) {
                        Box(contentAlignment = Alignment.Center) { Text(level.label, style = MaterialTheme.typography.labelLarge, maxLines = 1) }
                    }
                }
            }
        } else {
            val note = when (mode) {
                NoiseMode.OFF -> "Plain sound, longest battery."
                NoiseMode.TRANSPARENCY -> "Hear the room around you."
                else -> "Reading noise mode…"
            }
            Box(
                Modifier.padding(top = 8.dp).fillMaxWidth().height(44.dp).clip(CircleShape).background(cs.surfaceContainer).padding(horizontal = 18.dp),
                contentAlignment = Alignment.CenterStart,
            ) { Text(note, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant) }
        }
    }
}

// --- Sound ------------------------------------------------------------------------------------

/** Each preset's curve on a 120×40 grid: start point, then two cubic segments. */
private val EQ_CURVES = mapOf(
    EqPreset.BALANCED to floatArrayOf(4f, 22f, 30f, 18f, 60f, 24f, 90f, 20f, 120f, 16f, 116f, 20f, 116f, 20f),
    EqPreset.BASS_BOOST to floatArrayOf(4f, 8f, 20f, 8f, 32f, 30f, 60f, 30f, 88f, 30f, 100f, 28f, 116f, 28f),
    EqPreset.CLEAR_VOCALS to floatArrayOf(4f, 30f, 30f, 30f, 45f, 8f, 60f, 8f, 75f, 8f, 90f, 30f, 116f, 30f),
    EqPreset.CLEAR_BASS to floatArrayOf(4f, 12f, 20f, 12f, 35f, 26f, 60f, 26f, 85f, 26f, 95f, 14f, 116f, 10f),
)

@Composable
fun SoundTab(state: BudsState, onEq: (EqPreset) -> Unit, onSwitch: (Switch, Boolean) -> Unit) {
    TabColumn {
        TabTitle("sound", "Presets live on the buds, so they follow you to any phone.")
        Column(Modifier.padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            EqPreset.entries.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { p -> EqCard(p, state.eq == p, { onEq(p) }, Modifier.weight(1f)) }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        SectionHeader("extras", Modifier.padding(top = 24.dp))
        ToggleGroup(
            listOf(
                ToggleItem(BudsIcons.Music, Buds.colors.pink, Buds.colors.onPink, RoundedCornerShape(14.dp), "Dynamic bass", "Fuller low end at low volume",
                    state.switches[Switch.DYNAMIC_BASS] == true) { onSwitch(Switch.DYNAMIC_BASS, it) },
                ToggleItem(BudsIcons.Mic, Buds.colors.sky, Buds.colors.onSky, CircleShape, "Enhance voices", "Podcasts and calls pop more",
                    state.switches[Switch.ENHANCE_VOICES] == true) { onSwitch(Switch.ENHANCE_VOICES, it) },
                ToggleItem(BudsIcons.Wind, Buds.colors.lime, Buds.colors.onLime, RoundedCornerShape(14.dp, 14.dp, 14.dp, 4.dp), "Smart de-wind", "Cuts wind noise outside",
                    state.switches[Switch.WIND_NOISE] == true) { onSwitch(Switch.WIND_NOISE, it) },
            ),
            Modifier.padding(top = 10.dp),
        )
    }
}

@Composable
private fun EqCard(preset: EqPreset, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val line = if (selected) Buds.colors.lime else cs.primary
    Surface(
        selected = selected,
        onClick = onClick,
        shape = morphingShape(selected, 36.dp, 20.dp),
        color = animatedColor(if (selected) cs.primary else cs.surfaceContainer),
        contentColor = if (selected) cs.onPrimary else cs.onSurface,
        modifier = modifier.height(124.dp),
    ) {
        Box {
            Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Canvas(Modifier.fillMaxWidth().height(40.dp)) {
                    val c = EQ_CURVES.getValue(preset)
                    val sx = size.width / 120f
                    val sy = size.height / 40f
                    val path = Path().apply {
                        moveTo(c[0] * sx, c[1] * sy)
                        cubicTo(c[2] * sx, c[3] * sy, c[4] * sx, c[5] * sy, c[6] * sx, c[7] * sy)
                        cubicTo(c[8] * sx, c[9] * sy, c[10] * sx, c[11] * sy, c[12] * sx, c[13] * sy)
                    }
                    drawPath(path, line, style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round))
                }
                Text(preset.label, style = MaterialTheme.typography.titleMedium)
            }
            if (selected) {
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(12.dp).size(26.dp).clip(CircleShape).background(Buds.colors.lime).border(2.dp, Buds.colors.ink, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Icon(BudsIcons.Check, null, tint = Buds.colors.onLime, modifier = Modifier.size(14.dp)) }
            }
        }
    }
}

// --- Touch ------------------------------------------------------------------------------------

private val TapAction.shortLabel get() = when (this) {
    TapAction.DOUBLE -> "double tap"
    TapAction.TRIPLE -> "triple tap"
    TapAction.LONG_PRESS -> "press & hold"
}

private val TapAction.icon get() = when (this) {
    TapAction.DOUBLE -> BudsIcons.TapDouble
    TapAction.TRIPLE -> BudsIcons.TapTriple
    TapAction.LONG_PRESS -> BudsIcons.TapHold
}

@Composable
fun TouchTab(state: BudsState, onGesture: (Gesture) -> Unit) {
    val cs = MaterialTheme.colorScheme
    var side by rememberSaveable { mutableStateOf(Side.LEFT) }
    var open by rememberSaveable { mutableStateOf<TapAction?>(TapAction.LONG_PRESS) }
    TabColumn {
        TabTitle("touch controls", "Tap, tap, hold. Pick what each bud does.")
        Row(Modifier.padding(top = 18.dp).height(108.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Side.entries.forEach { s ->
                val selected = side == s
                Surface(
                    selected = selected,
                    onClick = { side = s },
                    shape = morphingShape(selected, 28.dp, 54.dp),
                    color = animatedColor(if (selected) cs.primaryContainer else cs.surfaceContainer),
                    contentColor = if (selected) cs.onPrimaryContainer else cs.onSurface,
                    border = BorderStroke(2.5.dp, if (selected) Buds.colors.ink else Color.Transparent),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                ) {
                    Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        BudSticker(
                            Modifier.size(40.dp, 76.dp),
                            mirrored = s == Side.RIGHT,
                            tilt = -10f,
                            tipColor = if (selected) Buds.colors.lime else Color(0xFFB9A8FF),
                            outline = 5f,
                        )
                        Text(s.label.lowercase(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 10.dp))
                    }
                }
            }
        }
        Column(Modifier.padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TapAction.entries.forEach { action ->
                GestureCard(
                    action = action,
                    current = state.gestures[side to action]?.label ?: "—",
                    options = AIR5_GESTURE_OPTIONS.getValue(action).map { it.label to { onGesture(Gesture(side, action, it)) } },
                    expanded = open == action,
                    onToggle = { open = if (open == action) null else action },
                )
            }
        }
    }
}

@Composable
private fun GestureCard(
    action: TapAction,
    current: String,
    options: List<Pair<String, () -> Unit>>,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val chevron by animateFloatAsState(if (expanded) 180f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "chevron")
    Surface(
        shape = MaterialTheme.shapes.large,
        color = animatedColor(if (expanded) cs.surfaceContainerLowest else cs.surfaceContainer),
        border = BorderStroke(2.5.dp, if (expanded) Buds.colors.ink else Color.Transparent),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Surface(onClick = onToggle, color = Color.Transparent, modifier = Modifier.fillMaxWidth().height(64.dp)) {
                Row(Modifier.padding(start = 14.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(action.icon, Buds.colors.lime, Buds.colors.onLime, RoundedCornerShape(14.dp), size = 40.dp, iconSize = 24.dp)
                    Text(action.shortLabel, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
                    Row(
                        Modifier.clip(CircleShape).background(if (expanded) cs.primary else cs.primaryContainer).padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val fg = if (expanded) cs.onPrimary else cs.onPrimaryContainer
                        Text(current, style = MaterialTheme.typography.labelMedium, color = fg)
                        Icon(BudsIcons.ChevronDown, null, tint = fg, modifier = Modifier.padding(start = 4.dp).size(16.dp).rotate(chevron))
                    }
                }
            }
            AnimatedVisibility(expanded, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                FlowRow(
                    Modifier.padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    options.forEach { (label, pick) ->
                        val selected = label == current
                        Surface(
                            selected = selected,
                            onClick = pick,
                            shape = morphingShape(selected, 12.dp, 20.dp),
                            color = animatedColor(if (selected) cs.primary else cs.surfaceContainer),
                            contentColor = if (selected) cs.onPrimary else cs.onSurface,
                            modifier = Modifier.height(40.dp),
                        ) {
                            Box(Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                                Text(label, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }
    }
}

// --- More -------------------------------------------------------------------------------------

@Composable
fun MoreTab(state: BudsState, onSwitch: (Switch, Boolean) -> Unit, onDisconnect: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    TabColumn {
        TabTitle("more")
        Surface(shape = MaterialTheme.shapes.extraLarge, color = cs.primary, contentColor = cs.onPrimary, modifier = Modifier.padding(top = 16.dp).fillMaxWidth()) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(64.dp).clip(RoundedCornerShape(22.dp)).background(cs.primaryContainer).border(2.5.dp, Buds.colors.ink, RoundedCornerShape(22.dp)),
                    contentAlignment = Alignment.Center,
                ) { BudSticker(Modifier.size(26.dp, 48.dp), tilt = -10f, tipColor = Buds.colors.lime, outline = 6f) }
                Column(Modifier.padding(start = 14.dp)) {
                    Text(state.deviceName ?: "Your buds", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    Text(
                        listOfNotNull(state.deviceAddress, "Bluetooth SPP").joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onPrimary.copy(alpha = 0.8f),
                    )
                }
            }
        }

        SectionHeader("connection", Modifier.padding(top = 22.dp))
        ToggleGroup(
            listOf(
                ToggleItem(BudsIcons.Play, Buds.colors.lime, Buds.colors.onLime, RoundedCornerShape(14.dp), "Auto play/pause", "Pauses when you take a bud out",
                    state.switches[Switch.AUTO_PLAY_PAUSE] == true) { onSwitch(Switch.AUTO_PLAY_PAUSE, it) },
                ToggleItem(BudsIcons.Phone, Buds.colors.pink, Buds.colors.onPink, RoundedCornerShape(14.dp), "Auto answer", "Picks up calls when buds are in",
                    state.switches[Switch.AUTO_ANSWER] == true) { onSwitch(Switch.AUTO_ANSWER, it) },
                ToggleItem(BudsIcons.Devices, Buds.colors.sky, Buds.colors.onSky, RoundedCornerShape(14.dp), "Dual-device connection", "Stay linked to two devices",
                    state.switches[Switch.DUAL_CONNECTION] == true) { onSwitch(Switch.DUAL_CONNECTION, it) },
            ),
            Modifier.padding(top = 10.dp),
        )

        SectionHeader("the deal", Modifier.padding(top = 22.dp))
        FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            DealChip("no account", Buds.colors.lime, Buds.colors.onLime, CircleShape)
            DealChip("no ads", Buds.colors.pink, Buds.colors.onPink, RoundedCornerShape(12.dp))
            DealChip("no tracking", Buds.colors.sky, Buds.colors.onSky, CircleShape)
            DealChip("no internet permission", cs.primaryContainer, cs.onPrimaryContainer, RoundedCornerShape(12.dp, 12.dp, 12.dp, 4.dp))
            DealChip("GPL-3.0 open source", cs.inverseSurface, cs.inverseOnSurface, CircleShape)
        }

        Button(
            onClick = onDisconnect,
            modifier = Modifier.padding(top = 22.dp).fillMaxWidth().height(56.dp),
            colors = ButtonDefaults.buttonColors(containerColor = cs.errorContainer, contentColor = cs.onErrorContainer),
            contentPadding = PaddingValues(horizontal = 24.dp),
        ) {
            Icon(BudsIcons.Power, null, Modifier.size(20.dp))
            Text("Disconnect", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 10.dp))
        }
    }
}

@Composable
private fun DealChip(text: String, bg: Color, fg: Color, shape: androidx.compose.ui.graphics.Shape, padH: Dp = 14.dp) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = fg,
        modifier = Modifier.clip(shape).background(bg).padding(horizontal = padH, vertical = 8.dp),
    )
}
