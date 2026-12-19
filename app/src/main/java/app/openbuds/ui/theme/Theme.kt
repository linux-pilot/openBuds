package app.openbuds.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.openbuds.R

/**
 * Bricolage Grotesque for headings, Figtree for everything else. Both are variable fonts
 * (OFL-licensed, see licenses/), so each weight is one instance of the same file.
 */
@OptIn(ExperimentalTextApi::class)
private fun bricolage(weight: FontWeight, opticalSize: Float) = Font(
    R.font.bricolage_grotesque,
    weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight), FontVariation.Setting("opsz", opticalSize)),
)

@OptIn(ExperimentalTextApi::class)
private fun figtree(weight: FontWeight) = Font(
    R.font.figtree,
    weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

private val displayWeights = listOf(FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold)

/** Large headlines: the tight, high-contrast optical size. */
val DisplayFont: FontFamily = FontFamily(displayWeights.map { bricolage(it, 48f) })
/** Small headings (18–20 sp): the sturdier text optical size. */
val HeadingFont: FontFamily = FontFamily(displayWeights.map { bricolage(it, 20f) })
val BodyFont: FontFamily = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold).map(::figtree),
)

/** Accent colours the Material scheme has no slot for: the lime pop and the soft tints. */
@Immutable
data class BudsColors(
    val lime: Color,
    val onLime: Color,
    val pink: Color,
    val onPink: Color,
    val sky: Color,
    val onSky: Color,
    val peach: Color,
    val onPeach: Color,
    val success: Color,
    val onSuccess: Color,
    /** Outline of the sticker-style drawings and chunky borders. */
    val ink: Color,
    /** Fill of the drawn earbuds. */
    val budFill: Color,
)

private val LightBuds = BudsColors(
    lime = Color(0xFFD4F55C), onLime = Color(0xFF1D2600),
    pink = Color(0xFFFFD8EC), onPink = Color(0xFF3D0A2A),
    sky = Color(0xFFCDEBFF), onSky = Color(0xFF0B2A40),
    peach = Color(0xFFFFE2B8), onPeach = Color(0xFF3A2200),
    success = Color(0xFFD3F2D0), onSuccess = Color(0xFF1E4620),
    ink = Color(0xFF1B1A21), budFill = Color.White,
)

private val DarkBuds = BudsColors(
    lime = Color(0xFFD4F55C), onLime = Color(0xFF1D2600),
    pink = Color(0xFF5C2546), onPink = Color(0xFFFFD8EC),
    sky = Color(0xFF1D4560), onSky = Color(0xFFCDEBFF),
    peach = Color(0xFF5A3A10), onPeach = Color(0xFFFFE2B8),
    success = Color(0xFF23502A), onSuccess = Color(0xFFD3F2D0),
    ink = Color(0xFFE6E0EC), budFill = Color(0xFFF4F0FA),
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF5B3FD6), onPrimary = Color.White,
    primaryContainer = Color(0xFFE4DCFF), onPrimaryContainer = Color(0xFF1E0B5E),
    secondary = Color(0xFF5E5A6B), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4DCFF), onSecondaryContainer = Color(0xFF1E0B5E),
    tertiary = Color(0xFF4A6300), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD4F55C), onTertiaryContainer = Color(0xFF1D2600),
    background = Color(0xFFFBF8FF), onBackground = Color(0xFF1B1A21),
    surface = Color(0xFFFBF8FF), onSurface = Color(0xFF1B1A21),
    surfaceVariant = Color(0xFFE7E0EC), onSurfaceVariant = Color(0xFF4F4B5C),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF6F2FC),
    surfaceContainer = Color(0xFFF1ECF8),
    surfaceContainerHigh = Color(0xFFEDE7F6),
    surfaceContainerHighest = Color(0xFFE7E0EC),
    outline = Color(0xFF79747E), outlineVariant = Color(0xFFCAC4D0),
    error = Color(0xFFBA1A1A), errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF690005),
    inverseSurface = Color(0xFF1B1A21), inverseOnSurface = Color(0xFFF4EFF4),
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFFC9BEFF), onPrimary = Color(0xFF2E1A8A),
    primaryContainer = Color(0xFF4A2FC4), onPrimaryContainer = Color(0xFFE4DCFF),
    secondary = Color(0xFFCAC4D6), onSecondary = Color(0xFF332F3F),
    secondaryContainer = Color(0xFF3A3354), onSecondaryContainer = Color(0xFFE4DCFF),
    tertiary = Color(0xFFD4F55C), onTertiary = Color(0xFF1D2600),
    tertiaryContainer = Color(0xFFD4F55C), onTertiaryContainer = Color(0xFF1D2600),
    background = Color(0xFF131218), onBackground = Color(0xFFE6E0EC),
    surface = Color(0xFF131218), onSurface = Color(0xFFE6E0EC),
    surfaceVariant = Color(0xFF49454F), onSurfaceVariant = Color(0xFFCAC4D6),
    surfaceContainerLowest = Color(0xFF2B2833),
    surfaceContainerLow = Color(0xFF1B1A21),
    surfaceContainer = Color(0xFF211F27),
    surfaceContainerHigh = Color(0xFF2B2833),
    surfaceContainerHighest = Color(0xFF36333E),
    outline = Color(0xFF938F99), outlineVariant = Color(0xFF49454F),
    error = Color(0xFFFFB4AB), errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
    inverseSurface = Color(0xFFE6E0EC), inverseOnSurface = Color(0xFF1B1A21),
)

private fun display(size: Int, weight: FontWeight = FontWeight.ExtraBold, tracking: Double = -0.03) = TextStyle(
    fontFamily = if (size >= 28) DisplayFont else HeadingFont, fontWeight = weight, fontSize = size.sp,
    lineHeight = (size * 1.05).sp, letterSpacing = (size * tracking).sp,
)

private fun body(size: Int, weight: FontWeight = FontWeight.Normal, line: Double = 1.42) = TextStyle(
    fontFamily = BodyFont, fontWeight = weight, fontSize = size.sp, lineHeight = (size * line).sp,
)

private val BudsTypography = Typography(
    displayLarge = display(46, tracking = -0.04),
    displayMedium = display(40, tracking = -0.037),
    displaySmall = display(34, tracking = -0.035),
    headlineMedium = display(32),
    headlineSmall = display(20, FontWeight.Bold, -0.01),
    titleLarge = display(18, FontWeight.Bold, -0.01),
    titleMedium = body(16, FontWeight.Bold, 1.3),
    titleSmall = body(15, FontWeight.Bold, 1.3),
    bodyLarge = body(16),
    bodyMedium = body(15),
    bodySmall = body(13, line = 1.35),
    labelLarge = body(15, FontWeight.Bold, 1.2),
    labelMedium = body(13, FontWeight.Bold, 1.2),
    labelSmall = body(12, FontWeight.SemiBold, 1.2),
)

private val BudsShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

private val LocalBudsColors = staticCompositionLocalOf { LightBuds }

/** The extra palette: `Buds.colors.lime` etc. */
object Buds {
    val colors: BudsColors
        @Composable get() = LocalBudsColors.current
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OpenBudsTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    CompositionLocalProvider(LocalBudsColors provides if (dark) DarkBuds else LightBuds) {
        MaterialExpressiveTheme(
            colorScheme = if (dark) DarkScheme else LightScheme,
            motionScheme = MotionScheme.expressive(),
            shapes = BudsShapes,
            typography = BudsTypography,
        ) {
            Surface(color = MaterialTheme.colorScheme.background, content = content)
        }
    }
}
