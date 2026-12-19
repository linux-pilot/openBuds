package app.openbuds.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Line icons drawn on a 24-unit grid; `Icon` tints them, so the colour here is only a placeholder. */
object BudsIcons {
    private fun stroke(name: String, d: String, width: Float = 2.2f) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(
            pathData = addPathNodes(d),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()

    private fun filled(name: String, d: String) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(pathData = addPathNodes(d), fill = SolidColor(Color.Black)).build()

    val Bluetooth = stroke("bluetooth", "M7 7l10 10-5 5V2l5 5L7 17")
    val ArrowForward = stroke("arrow", "M5 12h14M13 6l6 6-6 6", 2.6f)
    val ArrowOut = stroke("arrow_out", "M7 17L17 7M9 7h8v8", 2.4f)
    val Info = stroke("info", "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM12 8v5M12 16.5v.5")
    val Plus = stroke("plus", "M12 5v14M5 12h14")
    val Check = stroke("check", "M5 12l5 5 9-10", 3.2f)
    val ChevronDown = stroke("chevron", "M6 9l6 6 6-6", 2.6f)
    val Power = stroke("power", "M12 3v8M7 6.5a7.5 7.5 0 1 0 10 0")
    val Earbuds = stroke("earbuds", "M8 4a4 4 0 0 0-4 4c0 1.5.8 2.8 2 3.5V19a1.5 1.5 0 0 0 3 0v-7M16 4a4 4 0 0 1 4 4c0 1.5-.8 2.8-2 3.5V19a1.5 1.5 0 0 1-3 0v-7", 2f)
    val Device = stroke("device", "M7 3h10a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2zM11 18h2", 2f)
    val Bolt = filled("bolt", "M13 2L4 14h7l-1 8 9-12h-7z")

    val NoiseOff = stroke("noise_off", "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM5.6 5.6l12.8 12.8")
    val NoiseAnc = stroke("noise_anc", "M12 3l7 3v6c0 4.5-3 7.5-7 9-4-1.5-7-4.5-7-9V6z")
    val NoiseTransparent = stroke("noise_transparent", "M3 12c2-4 5-6 9-6s7 2 9 6c-2 4-5 6-9 6s-7-2-9-6zM12 9.5a2.5 2.5 0 1 0 0 5 2.5 2.5 0 0 0 0-5z")
    val Gamepad = stroke("gamepad", "M6 9h4M8 7v4M15 9.5h.01M18 8h.01M7 4h10a5 5 0 0 1 5 5v4.5a3.5 3.5 0 0 1-6.2 2.2L14 14h-4l-1.8 1.7A3.5 3.5 0 0 1 2 13.5V9a5 5 0 0 1 5-5z")
    val Music = stroke("music", "M9 18V6l10-2v12M9 18a3 3 0 1 1-6 0 3 3 0 0 1 6 0zM19 16a3 3 0 1 1-6 0 3 3 0 0 1 6 0z")
    val Mic = stroke("mic", "M12 3a3 3 0 0 0-3 3v6a3 3 0 0 0 6 0V6a3 3 0 0 0-3-3zM5 11a7 7 0 0 0 14 0M12 18v3")
    val Wind = stroke("wind", "M3 8h11a3 3 0 1 0-3-3M3 12h16a3 3 0 1 1-3 3M3 16h8")
    val Play = stroke("play", "M7 5v14l11-7z")
    val Phone = stroke("phone", "M5 4h4l2 5-2.5 1.5a11 11 0 0 0 5 5L15 13l5 2v4a2 2 0 0 1-2 2A16 16 0 0 1 3 6a2 2 0 0 1 2-2z")
    val Devices = stroke("devices", "M3 5h11v8H3zM7 17h3M17 8h4v12h-4zM19 17h.01")

    val TapDouble = stroke("tap_double", "M8 12h.01M16 12h.01", 5f)
    val TapTriple = stroke("tap_triple", "M5 12h.01M12 12h.01M19 12h.01", 5f)
    val TapHold = stroke("tap_hold", "M6 12h12", 5f)

    val Home = stroke("home", "M3 11l9-7 9 7v9a1 1 0 0 1-1 1h-5v-6h-6v6H4a1 1 0 0 1-1-1z")
    val Sound = stroke("sound", "M4 10v4M8 6v12M12 3v18M16 7v10M20 10v4")
    val Touch = stroke("touch", "M9 11V5a2 2 0 0 1 4 0v6M13 10a2 2 0 0 1 4 0v2M17 11.5a2 2 0 0 1 4 0V15a7 7 0 0 1-7 7h-1.5a6 6 0 0 1-5-2.7L4.6 16a2 2 0 0 1 3.2-2.4L9 15")
    val More = stroke("more", "M4 7h9M17 7h3M15 5v4M4 17h3M11 17h9M9 15v4")
}
