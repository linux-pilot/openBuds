package app.openbuds.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import app.openbuds.ui.theme.Buds

/**
 * A sticker-style earbud: white body, ink outline, coloured ear tip. Drawn on an 80×150 grid and
 * scaled to fit; [mirrored] gives the right bud.
 */
@Composable
fun BudSticker(
    modifier: Modifier = Modifier,
    mirrored: Boolean = false,
    tilt: Float = -12f,
    tipColor: Color = MaterialTheme.colorScheme.primaryContainer,
    outline: Float = 3f,
) {
    val ink = Buds.colors.ink
    val fill = Buds.colors.budFill
    val lime = Buds.colors.lime
    Canvas(modifier.graphicsLayer { rotationZ = if (mirrored) -tilt else tilt; scaleX = if (mirrored) -1f else 1f }) {
        val k = minOf(size.width / 80f, size.height / 150f)
        val dx = (size.width - 80f * k) / 2f
        val dy = (size.height - 150f * k) / 2f
        val stroke = Stroke(width = outline * k)
        fun rr(x: Float, y: Float, w: Float, h: Float, r: Float, color: Color) {
            val tl = Offset(dx + x * k, dy + y * k)
            val sz = Size(w * k, h * k)
            drawRoundRect(color, tl, sz, CornerRadius(r * k))
            drawRoundRect(ink, tl, sz, CornerRadius(r * k), style = stroke)
        }
        fun oval(cx: Float, cy: Float, rx: Float, ry: Float, color: Color) {
            val tl = Offset(dx + (cx - rx) * k, dy + (cy - ry) * k)
            val sz = Size(2 * rx * k, 2 * ry * k)
            drawOval(color, tl, sz)
            drawOval(ink, tl, sz, style = stroke)
        }
        rr(30f, 52f, 24f, 88f, 12f, fill)
        rr(36f, 112f, 12f, 18f, 6f, lime)
        oval(40f, 44f, 32f, 30f, fill)
        oval(20f, 38f, 13f, 15f, tipColor)
    }
}

/** A four-point sparkle with an ink outline. */
@Composable
fun Sparkle(color: Color, modifier: Modifier = Modifier) {
    val ink = Buds.colors.ink
    Canvas(modifier) {
        val c = size.minDimension / 2f
        val r = c * 0.9f
        val p = Path().apply {
            moveTo(c, c - r)
            quadraticTo(c, c, c + r, c)
            quadraticTo(c, c, c, c + r)
            quadraticTo(c, c, c - r, c)
            quadraticTo(c, c, c, c - r)
            close()
        }
        drawPath(p, color)
        drawPath(p, ink, style = Stroke(width = size.minDimension * 0.07f))
    }
}

/** One of Material's expressive shapes, filled and slowly turning. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SpinningShape(polygon: RoundedPolygon, color: Color, periodMs: Int, modifier: Modifier = Modifier) {
    val spin = rememberInfiniteTransition(label = "spin")
    val angle by spin.animateFloat(0f, 360f, infiniteRepeatable(tween(periodMs, easing = LinearEasing), RepeatMode.Restart), label = "angle")
    Box(modifier.graphicsLayer { rotationZ = angle }.clip(polygon.toShape()).background(color))
}

/** A scrolling column at least as tall as the screen, so a `weight` spacer can push the last items down. */
@Composable
fun ScrollFillColumn(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(modifier) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(contentPadding),
            horizontalAlignment = horizontalAlignment,
            content = content,
        )
    }
}

/** Corner radius that springs between two values: selected items morph to a squarer shape. */
@Composable
fun morphingShape(selected: Boolean, selectedRadius: Dp = 28.dp, idleRadius: Dp = 46.dp): Shape {
    val r by animateDpAsState(if (selected) selectedRadius else idleRadius, MaterialTheme.motionScheme.fastSpatialSpec(), label = "radius")
    return RoundedCornerShape(r)
}

@Composable
fun animatedColor(target: Color): Color {
    val c by animateColorAsState(target, MaterialTheme.motionScheme.fastEffectsSpec(), label = "color")
    return c
}

@Composable
fun IconBadge(icon: ImageVector, background: Color, tint: Color, shape: Shape, size: Dp = 44.dp, iconSize: Dp = 22.dp) {
    Box(Modifier.size(size).clip(shape).background(background), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
    }
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier, trailing: String? = null) {
    Row(modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.Bottom) {
        Text(text, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun BudsSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        thumbContent = if (checked) {
            { Icon(BudsIcons.Check, null, Modifier.size(SwitchDefaults.IconSize)) }
        } else null,
    )
}

/** Position in a grouped list: the outer corners are round, the inner ones tight. */
fun groupShape(index: Int, count: Int, outer: Dp = 28.dp, inner: Dp = 8.dp) = when {
    count == 1 -> RoundedCornerShape(outer)
    index == 0 -> RoundedCornerShape(outer, outer, inner, inner)
    index == count - 1 -> RoundedCornerShape(inner, inner, outer, outer)
    else -> RoundedCornerShape(inner)
}

data class ToggleItem(
    val icon: ImageVector,
    val tint: Color,
    val onTint: Color,
    val badgeShape: Shape,
    val title: String,
    val description: String,
    val checked: Boolean,
    val onChange: (Boolean) -> Unit,
)

/** A stack of switch rows that reads as one rounded group. */
@Composable
fun ToggleGroup(items: List<ToggleItem>, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items.forEachIndexed { i, item ->
            Surface(
                checked = item.checked,
                onCheckedChange = item.onChange,
                shape = groupShape(i, items.size),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(item.icon, item.tint, item.onTint, item.badgeShape)
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall)
                        Text(item.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    // The whole row toggles; the switch mirrors it without a second click target.
                    BudsSwitch(item.checked, onCheckedChange = null)
                }
            }
        }
    }
}
