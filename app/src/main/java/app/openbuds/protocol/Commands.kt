package app.openbuds.protocol

/** Command IDs (realme-buds-air5-protocol.md §6). Responses are `id or 0x8000`. */
object Cmd {
    // Queries
    const val GET_CAPABILITIES = 0x0100
    const val EXCHANGE_MTU = 0x0101
    const val GET_VERSIONS = 0x0105
    const val GET_BATTERY = 0x0106
    const val GET_GESTURES = 0x0108
    const val GET_WEAR_STATUS = 0x0109
    const val GET_NOISE_CONTROL = 0x010C
    const val GET_SWITCHES = 0x010D
    const val GET_EQ = 0x010F
    const val GET_BASS_LEVEL = 0x0124

    // Notifications
    const val GET_NOTIFY_CAPS = 0x0200
    const val SUBSCRIBE = 0x0201
    const val EVENT = 0x0204
    const val SUBSCRIBE_MANY = 0x0205

    // Settings
    const val SET_FIND_MODE = 0x0400
    const val SET_GESTURES = 0x0401
    const val SET_SWITCH = 0x0403
    const val SET_NOISE_CONTROL = 0x0404
    const val SET_FIT_TEST = 0x0405
    const val SET_EQ = 0x0406
    const val SET_BASS_LEVEL = 0x041B

    // Requests initiated by the earbuds
    const val REQ_TIME = 0x0500
    const val REQ_SWITCH_CHANGED = 0x0503
    const val REQ_EQ_CHANGED = 0x0504
}

/** Reply status codes seen on real Buds Air 5 hardware. */
object Status {
    const val OK = 0x00
    /** Noise-control changes are refused unless the earbuds are being worn. */
    const val NOT_WORN = 0x0E
}

/** Event IDs carried in [Cmd.EVENT] (§8). */
object Event {
    const val BATTERY = 0x01
    const val WEAR = 0x02
    const val NOISE = 0x03
    const val FIT_TEST = 0x04
    const val BUTTON = 0xF1
}

/** Device byte for `0x0404 01 01 <mode>` (§7.1). Off/Transparency/ANC strengths share one byte. */
enum class NoiseMode(val code: Int, val label: String) {
    OFF(0x01, "Off"),
    TRANSPARENCY(0x02, "Transparency"),
    ANC_MILD(0x04, "Mild"),
    ANC_MAX(0x08, "Max"),
    ANC_MODERATE(0x10, "Moderate"),
    ANC_SMART(0x20, "Smart");

    val isAnc get() = this in ANC_LEVELS

    companion object {
        val ANC_LEVELS = listOf(ANC_SMART, ANC_MAX, ANC_MODERATE, ANC_MILD)
        fun of(code: Int) = entries.firstOrNull { it.code == code }
    }
}

enum class EqPreset(val id: Int, val label: String) {
    BALANCED(0, "Nature Balance"),
    BASS_BOOST(1, "Bass Boost"),
    CLEAR_VOCALS(2, "Clear Vocals"),
    CLEAR_BASS(3, "Clear Bass");

    companion object { fun of(id: Int) = entries.firstOrNull { it.id == id } }
}

/** On/off features toggled with `0x0403 [id][0/1]` (§6.5); only the ones the Air 5 UI exposes. */
enum class Switch(val id: Int, val label: String) {
    GAME_MODE(0x06, "Game mode"),
    ENHANCE_VOICES(0x09, "Enhance voices"),
    WIND_NOISE(0x1A, "Smart de-wind"),
    DYNAMIC_BASS(0x1D, "Dynamic bass"),
    AUTO_PLAY_PAUSE(0x04, "Auto play/pause"),
    AUTO_ANSWER(0x08, "Auto answer"),
    DUAL_CONNECTION(0x11, "Dual-device connection");

    companion object { fun of(id: Int) = entries.firstOrNull { it.id == id } }
}

enum class Side(val code: Int, val label: String) { LEFT(1, "Left"), RIGHT(2, "Right") }

enum class TapAction(val code: Int, val label: String) {
    DOUBLE(2, "Double tap"), TRIPLE(3, "Triple tap"), LONG_PRESS(4, "Press and hold");

    companion object { fun of(code: Int) = entries.firstOrNull { it.code == code } }
}

enum class GestureFunction(val code: Int, val label: String) {
    NONE(0x00, "None"),
    PLAY_PAUSE(0x01, "Play/pause"),
    VOICE_ASSISTANT(0x03, "Voice assistant"),
    PREVIOUS(0x05, "Previous track"),
    NEXT(0x06, "Next track"),
    NOISE_CONTROL(0x08, "Noise control"),
    VOLUME_UP(0x0B, "Volume up"),
    VOLUME_DOWN(0x0C, "Volume down"),
    SWITCH_DEVICE(0x0D, "Switch device"),
    GAME_MODE(0x11, "Game mode");

    companion object { fun of(code: Int) = entries.firstOrNull { it.code == code } }
}

/** Functions the official app offers per action for the Air 5 (from its bundled config). */
val AIR5_GESTURE_OPTIONS: Map<TapAction, List<GestureFunction>> = mapOf(
    TapAction.DOUBLE to listOf(
        GestureFunction.PLAY_PAUSE, GestureFunction.NEXT, GestureFunction.VOICE_ASSISTANT, GestureFunction.NONE,
    ),
    TapAction.TRIPLE to listOf(
        GestureFunction.PREVIOUS, GestureFunction.NEXT, GestureFunction.VOLUME_UP, GestureFunction.VOLUME_DOWN,
        GestureFunction.SWITCH_DEVICE, GestureFunction.VOICE_ASSISTANT, GestureFunction.GAME_MODE, GestureFunction.NONE,
    ),
    TapAction.LONG_PRESS to listOf(
        GestureFunction.NOISE_CONTROL, GestureFunction.VOICE_ASSISTANT, GestureFunction.GAME_MODE, GestureFunction.NONE,
    ),
)

data class Gesture(val side: Side, val action: TapAction, val function: GestureFunction)

data class Battery(val left: Level?, val right: Level?, val case: Level?) {
    data class Level(val percent: Int, val charging: Boolean)
}

/** Payload builders and response/event parsers. Parsers take data *after* the status byte. */
object Payloads {
    fun noiseMode(mode: NoiseMode) = byteArrayOf(1, 1, mode.code.toByte())
    val QUERY_NOISE_MODE = byteArrayOf(1, 1)

    fun switch(sw: Switch, on: Boolean) = byteArrayOf(sw.id.toByte(), if (on) 1 else 0)
    val QUERY_SWITCHES = byteArrayOf(Switch.entries.size.toByte()) + Switch.entries.map { it.id.toByte() }

    fun eq(preset: EqPreset) = byteArrayOf(preset.id.toByte())

    fun gesture(g: Gesture) = byteArrayOf(1, g.side.code.toByte(), 1, g.action.code.toByte(), g.function.code.toByte())

    /** The function IDs the official app sends with 0x0108 to say which functions it understands. */
    val QUERY_GESTURES = byteArrayOf(14, 1, 3, 4, 5, 6, 11, 12, 8, 13, 17, 31, 26, 27, 0)

    /** `[n] + n × [who][level|charging<<7]`, who: 1 left, 2 right, 3 case. */
    fun parseBattery(d: ByteArray): Battery? {
        if (d.isEmpty()) return null
        val n = d.u8(0)
        if (d.size < 1 + n * 2) return null
        // A level of 0 (not charging) means "not reported", e.g. the case while the buds are out of it.
        val levels = (0 until n).associate { i ->
            val lvl = d.u8(2 + i * 2)
            d.u8(1 + i * 2) to if (lvl == 0) null else Battery.Level(lvl and 0x7F, lvl and 0x80 != 0)
        }
        return Battery(levels[1], levels[2], levels[3])
    }

    /** `[action][type][mode]` for action 1 (noise mode); also accepts the 2-byte event form `[action][mode]`. */
    fun parseNoiseMode(d: ByteArray): NoiseMode? = when {
        d.size >= 3 && d.u8(0) == 1 -> NoiseMode.of(d.u8(2))
        d.size == 2 && d.u8(0) == 1 -> NoiseMode.of(d.u8(1))
        else -> null
    }

    /** `[n] + n × [feature][on]`. Unknown features are skipped. */
    fun parseSwitches(d: ByteArray): Map<Switch, Boolean> {
        if (d.isEmpty()) return emptyMap()
        val n = d.u8(0)
        return (0 until n).filter { 2 + it * 2 < d.size }
            .mapNotNull { i -> Switch.of(d.u8(1 + i * 2))?.let { it to (d.u8(2 + i * 2) == 1) } }
            .toMap()
    }

    /** `[n] + n × [side][button][action][function]`. */
    fun parseGestures(d: ByteArray): List<Gesture> {
        if (d.isEmpty()) return emptyList()
        val n = d.u8(0)
        return (0 until n).filter { 4 + it * 4 < d.size }.mapNotNull { i ->
            val o = 1 + i * 4
            val side = Side.entries.firstOrNull { it.code == d.u8(o) } ?: return@mapNotNull null
            val action = TapAction.of(d.u8(o + 2)) ?: return@mapNotNull null
            Gesture(side, action, GestureFunction.of(d.u8(o + 3)) ?: GestureFunction.NONE)
        }
    }

    /** Reply to the earbuds' time request: `00` + unix seconds (u32le). */
    fun timeReply(epochSeconds: Long): ByteArray {
        val t = epochSeconds.toInt()
        return byteArrayOf(0, t.toByte(), (t shr 8).toByte(), (t shr 16).toByte(), (t shr 24).toByte())
    }
}
