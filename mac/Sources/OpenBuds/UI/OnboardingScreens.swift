import SwiftUI

/// The window before the earbuds are connected: artwork on the left, the current step on the right.
private struct SplitStage<Art: View, Content: View>: View {
    @ViewBuilder let art: Art
    @ViewBuilder let content: Content
    @Environment(\.palette) private var c

    var body: some View {
        HStack(spacing: 0) {
            art
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background { c.surfaceContainer.ignoresSafeArea() }
            FillingScroll {
                VStack(alignment: .leading, spacing: 0) { content }
                    .frame(maxWidth: 420, alignment: .leading)
                    .padding(.horizontal, 40).padding(.vertical, 24)
            }
            .frame(maxWidth: .infinity)
        }
    }
}

/// Two earbuds on a turning cookie, with sparkles.
private struct BudsArtwork: View {
    @Environment(\.palette) private var c

    var body: some View {
        let tip = Color(0xB9A8FF)
        ZStack(alignment: .topLeading) {
            SpinningCookie(shape: .nine, color: c.primaryContainer, period: 40)
            BudSticker(tilt: -14, tip: tip).frame(width: 80, height: 150).offset(x: 62, y: 66)
            BudSticker(mirrored: true, tilt: -10, tip: tip).frame(width: 80, height: 150).offset(x: 156, y: 82)
            Sparkle(color: c.lime).frame(width: 40, height: 40).offset(x: 238, y: 30)
            Sparkle(color: Color(0xFFB4DC)).frame(width: 26, height: 26).offset(x: 24, y: 230)
        }
        .frame(width: 300, height: 300)
        .scaleEffect(1.15)
    }
}

// MARK: - Welcome / permission

struct WelcomeScreen: View {
    let onAllow: () -> Void
    @Environment(\.palette) private var c

    var body: some View {
        SplitStage { BudsArtwork() } content: {
            HStack(spacing: 8) {
                ZStack {
                    SpinningCookie(shape: .seven, color: c.primary, period: 20)
                    Circle().fill(c.lime).frame(width: 10, height: 10)
                }
                .frame(width: 28, height: 28)
                Text("openbuds").type(.titleLarge.weight(800)).foregroundStyle(c.onSurface)
                Pill(text: "open source", background: c.lime, content: c.onLime).padding(.leading, 4)
            }

            VStack(alignment: .leading, spacing: TypeStyle.displayLarge.lineSpacing) {
                Text("your buds,").foregroundStyle(c.onSurface)
                Text("your rules.").foregroundStyle(c.primary)
            }
            .type(.displayLarge)
            .padding(.top, 28)
            .accessibilityElement(children: .combine)

            Text("OpenBuds talks to your realme Buds Air 5 straight over Bluetooth. No account, no ads, no internet.")
                .type(.bodyLarge).foregroundStyle(c.onSurfaceVariant)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.top, 12)

            HStack(spacing: 14) {
                IconBadge(icon: .bluetooth, background: c.primary, tint: c.onPrimary, shape: corners(14))
                VStack(alignment: .leading, spacing: 0) {
                    Text("Bluetooth").type(.titleSmall).foregroundStyle(c.onSurface)
                    Text("Only to reach buds you already paired. No scanning, no location.")
                        .type(.bodySmall).foregroundStyle(c.onSurfaceVariant).fixedSize(horizontal: false, vertical: true)
                }
            }
            .padding(.top, 28)

            Button(action: onAllow) {
                HStack(spacing: 10) {
                    Text("Allow & let's go").type(.labelLarge)
                    IconBadge(icon: .arrowForward, background: c.lime, tint: c.onLime, shape: Circle(), size: 26, iconSize: 15)
                }
                .padding(.leading, 20).padding(.trailing, 9).frame(height: 44)
                .surface(Capsule(style: .circular), c.inverseSurface, c.inverseOnSurface)
            }
            .buttonStyle(SurfaceButtonStyle(shape: Capsule(style: .circular)))
            .keyboardShortcut(.defaultAction)
            .padding(.top, 28)
        }
    }
}

// MARK: - Device picker

struct DevicePickerScreen: View {
    let devices: [PairedDevice]
    let onConnect: (PairedDevice) -> Void
    let onOpenBluetoothSettings: () -> Void
    @Environment(\.palette) private var c

    var body: some View {
        SplitStage { BudsArtwork() } content: {
            Text("pick your pair").type(.displayMedium).foregroundStyle(c.onSurface).accessibilityAddTraits(.isHeader)
            Text("These are paired in macOS Bluetooth settings.").type(.bodyMedium).foregroundStyle(c.onSurfaceVariant).padding(.top, 8)
            HStack(alignment: .top, spacing: 12) {
                Icon(.info, size: 20)
                Text("\(Text("Close realme Link first.").font(TypeStyle.bodyMedium.weight(700).font)) Buds only take one controller at a time.")
                    .type(.bodyMedium).fixedSize(horizontal: false, vertical: true)
                Spacer(minLength: 0)
            }
            .foregroundStyle(c.onLime)
            .padding(.horizontal, 16).padding(.vertical, 12)
            .background(c.lime, in: corners(20))
            .padding(.top, 20)

            SectionHeader(text: "paired devices").padding(.top, 24).padding(.bottom, 10)
            VStack(spacing: 4) {
                if devices.isEmpty {
                    Text("Nothing paired yet. Pair your buds in Bluetooth settings, then come back.")
                        .type(.bodyMedium).foregroundStyle(c.onSurfaceVariant)
                        .fixedSize(horizontal: false, vertical: true)
                        .padding(18)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(c.surfaceContainer, in: corners(24))
                }
                ForEach(Array(devices.enumerated()), id: \.element.id) { i, device in
                    DeviceRow(device: device, shape: groupCorners(i, of: devices.count, outer: 24)) { onConnect(device) }
                }
            }
            Button(action: onOpenBluetoothSettings) {
                HStack(spacing: 8) {
                    Icon(.plus, size: 16)
                    Text("Pair new buds in Bluetooth settings").type(.labelMedium)
                }
                .padding(.horizontal, 16).frame(height: 36)
                .surface(Capsule(style: .circular), .clear, c.onSurface, border: c.ink, borderWidth: 2)
            }
            .buttonStyle(SurfaceButtonStyle(shape: Capsule(style: .circular)))
            .padding(.top, 16)
        }
    }
}

private struct DeviceRow: View {
    let device: PairedDevice
    let shape: UnevenRoundedRectangle
    let onClick: () -> Void
    @Environment(\.palette) private var c

    private static let tints = [(Color(0xFFD8EC), Color(0x3D0A2A)), (Color(0xCDEBFF), Color(0x0B2A40)), (Color(0xFFE2B8), Color(0x3A2200))]

    /// A stable tint per device (the same string hash Android uses, so the colours match too).
    private var tint: (Color, Color) {
        let hash = device.address.utf16.reduce(Int32(0)) { $0 &* 31 &+ Int32($1) }
        return Self.tints[Int(hash & 0x7FFF_FFFF) % Self.tints.count]
    }

    var body: some View {
        let isBuds = device.looksLikeBuds
        Button(action: onClick) {
            HStack(spacing: 14) {
                if isBuds {
                    Icon(.earbuds, size: 24).frame(width: 44, height: 44)
                        .surface(corners(16), c.budFill, Color(0x1B1A21), border: c.ink)
                } else {
                    IconBadge(icon: .device, background: tint.0, tint: tint.1, shape: Circle(), size: 40, iconSize: 20)
                }
                VStack(alignment: .leading, spacing: 1) {
                    Text(device.name).type(.titleSmall)
                    Text(device.address).type(.bodySmall).foregroundStyle(isBuds ? c.onPrimaryContainer.opacity(0.8) : c.onSurfaceVariant)
                }
                Spacer(minLength: 0)
                if isBuds {
                    Pill(text: "looks like buds", background: c.primary, content: c.onPrimary)
                    Icon(.arrowForward, size: 18)
                }
            }
            .padding(.leading, 12).padding(.trailing, 16).padding(.vertical, 10)
            .surface(shape, isBuds ? c.primaryContainer : c.surfaceContainer, isBuds ? c.onPrimaryContainer : c.onSurface)
        }
        .buttonStyle(SurfaceButtonStyle(shape: shape))
    }
}

// MARK: - Connecting

struct ConnectingScreen: View {
    let deviceName: String?
    let step: BudsState.ConnectStep
    let onCancel: () -> Void
    @Environment(\.palette) private var c

    var body: some View {
        SplitStage {
            BudsEmblem(cookie: c.primary, plate: c.primaryContainer).frame(width: 300, height: 300)
        } content: {
            Text("linking up…").type(.displayMedium).foregroundStyle(c.onSurface).accessibilityAddTraits(.isHeader)
            Text("Saying hi to \(Text(deviceName ?? "your buds").font(TypeStyle.bodyMedium.weight(700).font).foregroundStyle(c.onSurface))")
                .type(.bodyMedium).foregroundStyle(c.onSurfaceVariant).padding(.top, 8)
            WavyProgress(color: c.primary, track: c.primaryContainer).padding(.top, 24)

            VStack(spacing: 2) {
                StepRow(label: "Opening the channel", done: step == .handshake, active: step == .openingChannel)
                StepRow(label: "Handshake", done: false, active: step == .handshake)
                StepRow(label: "Reading battery & settings", done: false, active: false)
            }
            .padding(8)
            .background(c.surfaceContainer, in: corners(28))
            .padding(.top, 24)

            Button(action: onCancel) {
                Text("Cancel").type(.labelLarge)
                    .padding(.horizontal, 22).frame(height: 38)
                    .surface(Capsule(style: .circular), c.primaryContainer, c.onPrimaryContainer)
            }
            .buttonStyle(SurfaceButtonStyle(shape: Capsule(style: .circular)))
            .keyboardShortcut(.cancelAction)
            .padding(.top, 20)
        }
    }
}

/// The pair on a round plate, over a turning twelve-sided cookie. Drawn on a 260-point square.
struct BudsEmblem: View {
    let cookie: Color
    let plate: Color
    @Environment(\.palette) private var c

    var body: some View {
        GeometryReader { geometry in
            let k = min(geometry.size.width, geometry.size.height) / 260
            ZStack {
                SpinningCookie(shape: .twelve, color: cookie, period: 12)
                HStack(spacing: 0) {
                    BudSticker(tip: c.lime, outline: 4).frame(width: 48 * k, height: 90 * k)
                    BudSticker(mirrored: true, tip: c.lime, outline: 4).frame(width: 48 * k, height: 90 * k)
                }
                .frame(width: 160 * k, height: 160 * k)
                .background { Circle().fill(plate).strokeBorder(c.ink, lineWidth: 3) }
            }
            .frame(width: geometry.size.width, height: geometry.size.height)
        }
        .accessibilityHidden(true)
    }
}

private struct StepRow: View {
    let label: String
    let done: Bool
    let active: Bool
    @Environment(\.palette) private var c

    var body: some View {
        HStack(spacing: 12) {
            if done {
                IconBadge(icon: .check, background: c.primary, tint: c.onPrimary, shape: Circle(), size: 24, iconSize: 14)
            } else {
                Circle().fill(active ? c.lime : .clear).strokeBorder(active ? c.ink : c.outline, lineWidth: 2.5).frame(width: 24, height: 24)
            }
            Text(label).type(active ? .titleSmall : .bodyMedium).foregroundStyle(done || active ? c.onSurface : c.onSurfaceVariant)
            Spacer(minLength: 0)
            if active { Text("now").type(.labelMedium).foregroundStyle(c.primary) }
        }
        .padding(.horizontal, 12).padding(.vertical, 9)
        .background(active ? c.surfaceLowest : .clear, in: corners(20))
        .accessibilityElement(children: .combine)
        .accessibilityValue(done ? "done" : "")
    }
}
