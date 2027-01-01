import SwiftUI

private struct PageTitle: View {
    let title: String
    var subtitle: String?
    @Environment(\.palette) private var c

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(title).type(.displaySmall).foregroundStyle(c.onSurface).accessibilityAddTraits(.isHeader)
            if let subtitle { Text(subtitle).type(.bodyMedium).foregroundStyle(c.onSurfaceVariant) }
        }
        .padding(.bottom, 20)
    }
}

// MARK: - Home

struct HomePage: View {
    let model: BudsModel
    @Environment(\.palette) private var c

    var body: some View {
        let state = model.state
        VStack(alignment: .leading, spacing: 0) {
            PageTitle(title: state.shortName)
            HStack(spacing: 14) {
                BatteryCard(battery: state.battery)
                VStack(spacing: 14) {
                    NoiseCard(mode: state.noiseMode, ancLevel: state.ancLevel, onSelect: model.setNoiseMode)
                    HStack(spacing: 14) {
                        let game = state.isOn(.gameMode)
                        Button { model.setSwitch(.gameMode, !game) } label: {
                            QuickTile(icon: .gamepad, corner: nil, title: "game mode", subtitle: game ? "on · low latency" : "off")
                                .surface(corners(28), game ? c.lime : c.surfaceLowest, game ? c.onLime : c.onSurface, border: c.ink)
                                .animation(.fastSpatial, value: game)
                        }
                        .buttonStyle(SurfaceButtonStyle(shape: corners(28)))
                        .accessibilityRepresentation { Toggle("Game mode", isOn: Binding { game } set: { model.setSwitch(.gameMode, $0) }) }

                        let shape = corners(28, 28, 28, 8)
                        Button { model.page = .sound } label: {
                            QuickTile(icon: .sound, corner: .arrowOut, title: state.eq?.label ?? "Sound", subtitle: "EQ preset")
                                .surface(shape, c.pink, c.onPink)
                        }
                        .buttonStyle(SurfaceButtonStyle(shape: shape))
                    }
                    .frame(height: 112)
                }
            }
            .frame(minHeight: 400, maxHeight: 560)
        }
    }
}

private struct QuickTile: View {
    let icon: BudsIcon
    let corner: BudsIcon?
    let title: String
    let subtitle: String

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack(alignment: .top, spacing: 0) {
                Icon(icon, size: 26)
                Spacer(minLength: 0)
                if let corner { Icon(corner, size: 20) }
            }
            Spacer(minLength: 0)
            Text(title).type(.titleMedium).lineLimit(1)
            Text(subtitle).type(.labelMedium.weight(600))
        }
        .padding(.horizontal, 16).padding(.vertical, 14)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
    }
}

private struct BatteryCard: View {
    let battery: Battery?
    @Environment(\.palette) private var c

    var body: some View {
        VStack(spacing: 14) {
            HStack(alignment: .firstTextBaseline, spacing: 0) {
                Text("battery").type(.headlineSmall)
                Spacer(minLength: 0)
                Text("live").type(.labelSmall)
            }
            .padding(.horizontal, 4)
            BudsEmblem(cookie: c.primary, plate: c.primaryContainer).frame(maxWidth: .infinity, minHeight: 150, maxHeight: .infinity)
            HStack(alignment: .top, spacing: 8) {
                BatteryTile(name: "left", level: battery?.left)
                BatteryTile(name: "right", level: battery?.right)
                BatteryTile(name: "case", level: battery?.case)
            }
        }
        .padding(18)
        .surface(corners(32), c.primaryContainer, c.onPrimaryContainer)
    }
}

private struct BatteryTile: View {
    let name: String
    let level: Battery.Level?
    @Environment(\.palette) private var c

    var body: some View {
        let charging = level?.charging == true
        let fraction = CGFloat(min(level?.percent ?? 0, 100)) / 100
        VStack(alignment: .leading, spacing: 6) {
            HStack(spacing: 0) {
                Text(name).type(.labelMedium).foregroundStyle(c.onSurfaceVariant)
                Spacer(minLength: 0)
                if charging { Icon(.bolt, size: 16) }
            }
            HStack(alignment: .bottom, spacing: 0) {
                Text(level.map { String($0.percent) } ?? "—").type(.headlineMedium)
                if level != nil { Text("%").type(.titleMedium).padding(.bottom, 3) }
            }
            Capsule(style: .circular).fill(c.surfaceHigh)
                .overlay(alignment: .leading) {
                    GeometryReader { bar in
                        Capsule(style: .circular).fill(charging ? Color(0x9BC21A) : c.primary).frame(width: bar.size.width * fraction)
                    }
                }
                .clipShape(Capsule(style: .circular))
                .frame(height: 10)
                .animation(.slowEffects, value: fraction)
        }
        .padding(12)
        .surface(corners(24), c.surfaceLowest, c.onSurface)
        .accessibilityElement()
        .accessibilityLabel("\(name) battery")
        .accessibilityValue(level.map { "\($0.percent) percent\($0.charging ? ", charging" : "")" } ?? "not reported")
    }
}

private struct NoiseCard: View {
    let mode: NoiseMode?
    let ancLevel: NoiseMode
    let onSelect: (NoiseMode) -> Void
    @Environment(\.palette) private var c

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(alignment: .firstTextBaseline, spacing: 0) {
                Text("noise control").type(.headlineSmall).foregroundStyle(c.onSurface).accessibilityAddTraits(.isHeader)
                Spacer(minLength: 4)
                Text(mode == nil ? "reading…" : "buds in ears to change").type(.labelSmall).foregroundStyle(c.onSurfaceVariant)
            }
            .padding(.horizontal, 4).padding(.bottom, 4)
            VStack(spacing: 6) {
                option("Off", "Plain sound, longest battery.", .noiseOff, .off, selected: mode == .off)
                option("ANC", "Shut the outside out.", .noiseANC, ancLevel, selected: mode?.isANC == true)
                option("Transparent", "Hear the room around you.", .noiseTransparent, .transparency, selected: mode == .transparency)
            }
            if mode?.isANC == true {
                HStack(spacing: 4) {
                    ForEach(NoiseMode.ancLevels, id: \.self) { level in
                        let selected = mode == level
                        MorphingButton(
                            selected: selected, radius: (12, 18), fill: selected ? c.lime : c.surfaceLowest,
                            content: selected ? c.onLime : c.onSurface, border: selected ? c.ink : .clear
                        ) { onSelect(level) } label: {
                            Text(level.label).type(.labelMedium).lineLimit(1).frame(maxWidth: .infinity).frame(height: 36)
                        }
                    }
                }
            }
        }
        .padding(18)
        .surface(corners(32), c.surfaceContainer, c.onSurface)
    }

    private func option(_ label: String, _ note: String, _ icon: BudsIcon, _ value: NoiseMode, selected: Bool) -> some View {
        MorphingButton(selected: selected, radius: (18, 28), fill: selected ? c.primary : c.surfaceLowest, content: selected ? c.onPrimary : c.onSurface) {
            onSelect(value)
        } label: {
            HStack(spacing: 14) {
                Icon(icon, size: 24)
                VStack(alignment: .leading, spacing: 1) {
                    Text(label).type(.titleSmall)
                    Text(note).type(.bodySmall).opacity(0.8)
                }
                Spacer(minLength: 0)
                if selected { Icon(.check, size: 16) }
            }
            .padding(.horizontal, 18)
            .frame(maxWidth: .infinity, minHeight: 56, maxHeight: .infinity)
        }
    }
}

// MARK: - Sound

private extension EQPreset {
    /// The preset's curve on a 120×40 grid.
    var curve: Path {
        switch self {
        case .balanced: Path(svg: "M4 22C30 18 60 24 90 20C120 16 116 20 116 20")
        case .bassBoost: Path(svg: "M4 8C20 8 32 30 60 30C88 30 100 28 116 28")
        case .clearVocals: Path(svg: "M4 30C30 30 45 8 60 8C75 8 90 30 116 30")
        case .clearBass: Path(svg: "M4 12C20 12 35 26 60 26C85 26 95 14 116 10")
        }
    }
}

struct SoundPage: View {
    let model: BudsModel
    @Environment(\.palette) private var c

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            PageTitle(title: "sound", subtitle: "Presets live on the buds, so they follow you to any device.")
            HStack(spacing: 10) { ForEach(EQPreset.allCases, id: \.self, content: card) }

            SectionHeader(text: "extras").padding(.top, 28).padding(.bottom, 10)
            ToggleGroup(model: model, items: [
                ToggleItem(feature: .dynamicBass, icon: .music, tint: c.pink, onTint: c.onPink, badge: AnyShape(corners(13)),
                           title: "Dynamic bass", description: "Fuller low end at low volume"),
                ToggleItem(feature: .enhanceVoices, icon: .mic, tint: c.sky, onTint: c.onSky, badge: AnyShape(Circle()),
                           title: "Enhance voices", description: "Podcasts and calls pop more"),
                ToggleItem(feature: .windNoise, icon: .wind, tint: c.lime, onTint: c.onLime, badge: AnyShape(corners(13, 13, 13, 4)),
                           title: "Smart de-wind", description: "Cuts wind noise outside"),
            ])
        }
    }

    private func card(_ preset: EQPreset) -> some View {
        let selected = model.state.eq == preset
        return MorphingButton(
            selected: selected, radius: (36, 20), fill: selected ? c.primary : c.surfaceContainer, content: selected ? c.onPrimary : c.onSurface
        ) { model.setEQ(preset) } label: {
            VStack(alignment: .leading, spacing: 0) {
                HStack {
                    Spacer()
                    Icon(.check, size: 13).frame(width: 24, height: 24)
                        .surface(Circle(), c.lime, c.onLime, border: c.ink, borderWidth: 2)
                        .opacity(selected ? 1 : 0)
                }
                Canvas { context, size in
                    let curve = preset.curve.applying(CGAffineTransform(scaleX: size.width / 120, y: size.height / 40))
                    context.stroke(curve, with: .color(selected ? c.lime : c.primary), style: StrokeStyle(lineWidth: 4, lineCap: .round))
                }
                .frame(height: 48)
                .accessibilityHidden(true)
                Spacer(minLength: 0)
                Text(preset.label).type(.titleSmall).lineLimit(1).minimumScaleFactor(0.85)
            }
            .padding(16)
            .frame(maxWidth: .infinity, alignment: .leading).frame(height: 148)
        }
    }
}

// MARK: - Touch

private extension TapAction {
    var label: String {
        switch self {
        case .double: "double tap"
        case .triple: "triple tap"
        case .longPress: "press & hold"
        }
    }

    var icon: BudsIcon {
        switch self {
        case .double: .tapDouble
        case .triple: .tapTriple
        case .longPress: .tapHold
        }
    }
}

struct TouchPage: View {
    let model: BudsModel

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            PageTitle(title: "touch controls", subtitle: "Tap, tap, hold. Pick what each bud does.")
            HStack(spacing: 14) { ForEach(Side.allCases, id: \.self) { BudPanel(model: model, side: $0) } }
        }
    }
}

/// One earbud and what each tap on it does.
private struct BudPanel: View {
    let model: BudsModel
    let side: Side
    @Environment(\.palette) private var c

    var body: some View {
        VStack(spacing: 14) {
            HStack(spacing: 12) {
                BudSticker(mirrored: side == .right, tilt: -10, tip: c.lime, outline: 4).frame(width: 56, height: 104)
                Text(side.label).type(.headlineSmall.weight(800))
            }
            .frame(maxWidth: .infinity).padding(.vertical, 14)
            .foregroundStyle(c.onPrimaryContainer)
            .background(c.primaryContainer, in: corners(24))

            VStack(spacing: 4) {
                ForEach(Array(TapAction.allCases.enumerated()), id: \.element) { i, action in
                    HStack(spacing: 12) {
                        IconBadge(icon: action.icon, background: c.lime, tint: c.onLime, shape: corners(12), size: 36, iconSize: 22)
                        Text(action.label).type(.titleSmall).foregroundStyle(c.onSurface).fixedSize()
                        Spacer(minLength: 4)
                        picker(Touch(side: side, action: action))
                    }
                    .padding(.horizontal, 12).padding(.vertical, 10)
                    .background(c.surfaceLowest, in: groupCorners(i, of: TapAction.allCases.count, outer: 24))
                }
            }
        }
        .padding(14)
        .background(c.surfaceContainer, in: corners(32))
    }

    private func picker(_ touch: Touch) -> some View {
        let current = model.state.gestures[touch]
        var options = GestureFunction.options(for: touch.action)
        if let current, !options.contains(current) { options.append(current) }
        return Picker(touch.action.label, selection: Binding { current } set: { if let function = $0 { model.setGesture(touch, function) } }) {
            if current == nil { Text("—").tag(GestureFunction?.none) }
            ForEach(options, id: \.self) { Text($0.label).tag(GestureFunction?.some($0)) }
        }
        .labelsHidden()
        .frame(maxWidth: 150, alignment: .trailing)
        .accessibilityLabel("\(side.label) \(touch.action.label)")
    }
}

// MARK: - More

struct MorePage: View {
    let model: BudsModel
    @Environment(\.palette) private var c

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            PageTitle(title: "more")
            HStack(spacing: 14) {
                BudSticker(tilt: -10, tip: c.lime, outline: 6).frame(width: 26, height: 48)
                    .frame(width: 64, height: 64)
                    .surface(corners(22), c.primaryContainer, c.onPrimaryContainer, border: c.ink)
                VStack(alignment: .leading, spacing: 1) {
                    Text(model.state.deviceName ?? "Your buds").type(.titleMedium.weight(800))
                    Text([model.state.deviceAddress, "Bluetooth SPP"].compactMap { $0 }.joined(separator: " · "))
                        .type(.bodySmall).opacity(0.8).textSelection(.enabled)
                }
                Spacer(minLength: 0)
                Button { model.disconnect() } label: {
                    HStack(spacing: 8) {
                        Icon(.power, size: 16)
                        Text("Disconnect").type(.labelLarge)
                    }
                    .padding(.horizontal, 18).frame(height: 38)
                    .surface(Capsule(style: .circular), c.errorContainer, c.onErrorContainer)
                }
                .buttonStyle(SurfaceButtonStyle(shape: Capsule(style: .circular)))
            }
            .padding(.horizontal, 18).padding(.vertical, 14)
            .surface(corners(32), c.primary, c.onPrimary)

            SectionHeader(text: "connection").padding(.top, 24).padding(.bottom, 10)
            ToggleGroup(model: model, items: [
                ToggleItem(feature: .autoPlayPause, icon: .play, tint: c.lime, onTint: c.onLime, badge: AnyShape(corners(13)),
                           title: "Auto play/pause", description: "Pauses when you take a bud out"),
                ToggleItem(feature: .autoAnswer, icon: .phone, tint: c.pink, onTint: c.onPink, badge: AnyShape(corners(13)),
                           title: "Auto answer", description: "Picks up calls when buds are in"),
                ToggleItem(feature: .dualConnection, icon: .devices, tint: c.sky, onTint: c.onSky, badge: AnyShape(corners(13)),
                           title: "Dual-device connection", description: "Stay linked to two devices"),
            ])

            SectionHeader(text: "the deal").padding(.top, 24).padding(.bottom, 10)
            FlowLayout {
                chip("no account", c.lime, c.onLime, Capsule(style: .circular))
                chip("no ads", c.pink, c.onPink, corners(12))
                chip("no tracking", c.sky, c.onSky, Capsule(style: .circular))
                chip("no internet permission", c.primaryContainer, c.onPrimaryContainer, corners(12, 12, 12, 4))
                chip("GPL-3.0 open source", c.inverseSurface, c.inverseOnSurface, Capsule(style: .circular))
            }
        }
    }

    private func chip(_ text: String, _ background: Color, _ content: Color, _ shape: some Shape) -> some View {
        Text(text).type(.labelMedium).foregroundStyle(content)
            .padding(.horizontal, 14).padding(.vertical, 7)
            .background(background, in: shape)
    }
}
