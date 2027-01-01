/// Command IDs (openbuds/docs/protocol.md §6). Responses are `id | 0x8000`.
enum Cmd {
    // Queries
    static let getCapabilities = 0x0100
    static let exchangeMTU = 0x0101
    static let getBattery = 0x0106
    static let getGestures = 0x0108
    static let getNoiseControl = 0x010C
    static let getSwitches = 0x010D
    static let getEQ = 0x010F

    // Notifications
    static let getNotifyCaps = 0x0200
    static let subscribe = 0x0201
    static let event = 0x0204

    // Settings
    static let setGestures = 0x0401
    static let setSwitch = 0x0403
    static let setNoiseControl = 0x0404
    static let setEQ = 0x0406

    // Requests initiated by the earbuds
    static let reqTime = 0x0500
    static let reqSwitchChanged = 0x0503
    static let reqEQChanged = 0x0504
}

/// Noise-control changes are refused with this status unless the earbuds are being worn.
let statusNotWorn = 0x0E

/// Event IDs carried in `Cmd.event` (§8).
enum EventID {
    static let battery: UInt8 = 0x01
    static let noise: UInt8 = 0x03
}

/// Device byte for `0x0404 01 01 <mode>` (§7.1). Off/Transparency/ANC strengths share one byte.
enum NoiseMode: UInt8, CaseIterable {
    case off = 0x01, transparency = 0x02, ancMild = 0x04, ancMax = 0x08, ancModerate = 0x10, ancSmart = 0x20

    static let ancLevels: [NoiseMode] = [.ancSmart, .ancMax, .ancModerate, .ancMild]
    var isANC: Bool { Self.ancLevels.contains(self) }

    var label: String {
        switch self {
        case .off: "Off"
        case .transparency: "Transparency"
        case .ancMild: "Mild"
        case .ancMax: "Max"
        case .ancModerate: "Moderate"
        case .ancSmart: "Smart"
        }
    }
}

enum EQPreset: UInt8, CaseIterable {
    case balanced, bassBoost, clearVocals, clearBass

    var label: String {
        switch self {
        case .balanced: "Nature Balance"
        case .bassBoost: "Bass Boost"
        case .clearVocals: "Clear Vocals"
        case .clearBass: "Clear Bass"
        }
    }
}

/// On/off features toggled with `0x0403 [id][0/1]` (§6.5); only the ones the Air 5 UI exposes.
enum Feature: UInt8, CaseIterable {
    case gameMode = 0x06, enhanceVoices = 0x09, windNoise = 0x1A, dynamicBass = 0x1D
    case autoPlayPause = 0x04, autoAnswer = 0x08, dualConnection = 0x11
}

enum Side: UInt8, CaseIterable {
    case left = 1, right = 2
    var label: String { self == .left ? "left" : "right" }
}

enum TapAction: UInt8, CaseIterable {
    case double = 2, triple = 3, longPress = 4
}

enum GestureFunction: UInt8, CaseIterable {
    case none = 0x00, playPause = 0x01, voiceAssistant = 0x03, previous = 0x05, next = 0x06
    case noiseControl = 0x08, volumeUp = 0x0B, volumeDown = 0x0C, switchDevice = 0x0D, gameMode = 0x11

    var label: String {
        switch self {
        case .none: "None"
        case .playPause: "Play/pause"
        case .voiceAssistant: "Voice assistant"
        case .previous: "Previous track"
        case .next: "Next track"
        case .noiseControl: "Noise control"
        case .volumeUp: "Volume up"
        case .volumeDown: "Volume down"
        case .switchDevice: "Switch device"
        case .gameMode: "Game mode"
        }
    }

    /// Functions the official app offers per action for the Air 5 (from its bundled config).
    static func options(for action: TapAction) -> [GestureFunction] {
        switch action {
        case .double: [.playPause, .next, .voiceAssistant, .none]
        case .triple: [.previous, .next, .volumeUp, .volumeDown, .switchDevice, .voiceAssistant, .gameMode, .none]
        case .longPress: [.noiseControl, .voiceAssistant, .gameMode, .none]
        }
    }
}

/// One touch control: which bud, and which tap on it.
struct Touch: Hashable {
    let side: Side
    let action: TapAction
}

struct Battery: Equatable {
    struct Level: Equatable {
        let percent: Int
        let charging: Bool
    }

    var left: Level?
    var right: Level?
    var `case`: Level?
}

/// Payload builders and response/event parsers. Parsers take data *after* the status byte.
enum Payloads {
    static let queryNoiseMode: [UInt8] = [1, 1]
    static let querySwitches: [UInt8] = [UInt8(Feature.allCases.count)] + Feature.allCases.map(\.rawValue)
    /// The function IDs the official app sends with 0x0108 to say which functions it understands.
    static let queryGestures: [UInt8] = [14, 1, 3, 4, 5, 6, 11, 12, 8, 13, 17, 31, 26, 27, 0]

    static func noiseMode(_ mode: NoiseMode) -> [UInt8] { [1, 1, mode.rawValue] }
    static func toggle(_ feature: Feature, _ on: Bool) -> [UInt8] { [feature.rawValue, on ? 1 : 0] }
    static func eq(_ preset: EQPreset) -> [UInt8] { [preset.rawValue] }
    static func gesture(_ touch: Touch, _ function: GestureFunction) -> [UInt8] {
        [1, touch.side.rawValue, 1, touch.action.rawValue, function.rawValue]
    }

    /// Reply to the earbuds' time request: `00` + unix seconds (u32le).
    static func timeReply(epochSeconds: Int) -> [UInt8] {
        [0] + (0..<4).map { UInt8(truncatingIfNeeded: epochSeconds >> ($0 * 8)) }
    }

    /// `[n] + n × [who][level|charging<<7]`, who: 1 left, 2 right, 3 case.
    static func parseBattery(_ d: [UInt8]) -> Battery? {
        guard let n = d.first.map(Int.init), d.count >= 1 + n * 2 else { return nil }
        var levels: [UInt8: Battery.Level] = [:]
        for i in 0..<n {
            let raw = d[2 + i * 2]
            // A level of 0 (not charging) means "not reported", e.g. the case while the buds are out of it.
            levels[d[1 + i * 2]] = raw == 0 ? nil : Battery.Level(percent: Int(raw & 0x7F), charging: raw & 0x80 != 0)
        }
        return Battery(left: levels[1], right: levels[2], case: levels[3])
    }

    /// `[action][type][mode]` for action 1 (noise mode); also accepts the 2-byte event form `[action][mode]`.
    static func parseNoiseMode(_ d: [UInt8]) -> NoiseMode? {
        guard d.count >= 2, d[0] == 1 else { return nil }
        return NoiseMode(rawValue: d.count == 2 ? d[1] : d[2])
    }

    /// `[n] + n × [feature][on]`. Unknown features are skipped.
    static func parseSwitches(_ d: [UInt8]) -> [Feature: Bool] {
        var out: [Feature: Bool] = [:]
        for i in 0..<Int(d.first ?? 0) where 2 + i * 2 < d.count {
            if let feature = Feature(rawValue: d[1 + i * 2]) { out[feature] = d[2 + i * 2] == 1 }
        }
        return out
    }

    /// `[n] + n × [side][button][action][function]`.
    static func parseGestures(_ d: [UInt8]) -> [Touch: GestureFunction] {
        var out: [Touch: GestureFunction] = [:]
        for i in 0..<Int(d.first ?? 0) where 4 + i * 4 < d.count {
            let o = 1 + i * 4
            guard let side = Side(rawValue: d[o]), let action = TapAction(rawValue: d[o + 2]) else { continue }
            out[Touch(side: side, action: action)] = GestureFunction(rawValue: d[o + 3]) ?? GestureFunction.none
        }
        return out
    }
}
