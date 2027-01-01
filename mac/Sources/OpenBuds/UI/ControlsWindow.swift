import SwiftUI

enum Page: String, CaseIterable, Identifiable {
    case home = "Home", sound = "Sound", touch = "Touch", more = "More"
    var id: Page { self }

    var icon: BudsIcon {
        switch self {
        case .home: .home
        case .sound: .sound
        case .touch: .touch
        case .more: .more
        }
    }

    var shortcut: KeyEquivalent {
        switch self {
        case .home: "1"
        case .sound: "2"
        case .touch: "3"
        case .more: "4"
        }
    }
}

/// Everything after the permission: picker, connecting, then the controls behind a sidebar.
struct BudsScreen: View {
    let model: BudsModel
    let devices: [PairedDevice]

    var body: some View {
        Group {
            switch model.state.status {
            case .disconnected:
                DevicePickerScreen(devices: devices, onConnect: model.connect) { SystemSettings.open("com.apple.BluetoothSettings") }
            case .connecting:
                ConnectingScreen(deviceName: model.state.deviceName, step: model.state.connectStep, onCancel: model.disconnect)
            case .connected:
                ControlsWindow(model: model)
            }
        }
        .overlay(alignment: .bottom) { Toast(model: model) }
    }
}

private struct ControlsWindow: View {
    @Bindable var model: BudsModel
    @Environment(\.palette) private var c

    var body: some View {
        NavigationSplitView {
            Sidebar(model: model).navigationSplitViewColumnWidth(min: 190, ideal: 210, max: 260)
        } detail: {
            PageView(model: model, page: model.page)
                .background { c.background.ignoresSafeArea() }
                .navigationTitle(model.page.rawValue)
                .toolbar(removing: .title)
                .toolbar {
                    // With the title removed, nothing else pushes the button to the right edge.
                    if #available(macOS 26.0, *) {
                        ToolbarSpacer(.flexible)
                    } else {
                        ToolbarItem { Spacer() }
                    }
                    ToolbarItem(placement: .primaryAction) {
                        Button("Disconnect", systemImage: "power", action: model.disconnect).help("Disconnect the earbuds (⇧⌘D)")
                    }
                }
        }
    }
}

struct Sidebar: View {
    @Bindable var model: BudsModel
    @Environment(\.palette) private var c

    var body: some View {
        List(selection: Binding<Page?> { model.page } set: { if let page = $0 { model.page = page } }) {
            ForEach(Page.allCases) { page in
                Label { Text(page.rawValue).type(.labelLarge.weight(600)) } icon: { Icon(page.icon, size: 18) }
                    .padding(.vertical, 3)
            }
        }
        .listStyle(.sidebar)
        .tint(c.primary)
        .safeAreaInset(edge: .bottom) {
            HStack(spacing: 10) {
                BudSticker(tilt: -10, tip: c.lime, outline: 6).frame(width: 18, height: 32)
                    .frame(width: 42, height: 42)
                    .surface(corners(14), c.primaryContainer, c.onPrimaryContainer, border: c.ink, borderWidth: 2)
                VStack(alignment: .leading, spacing: 2) {
                    Text(model.state.shortName).type(.labelMedium).foregroundStyle(c.onSurface).lineLimit(1)
                    HStack(spacing: 5) {
                        Circle().fill(Color(0x43A047)).frame(width: 7, height: 7)
                        Text("connected").type(.labelSmall).foregroundStyle(c.onSurfaceVariant)
                    }
                }
                Spacer(minLength: 0)
            }
            .padding(14)
            .accessibilityElement(children: .combine)
        }
    }
}

struct PageView: View {
    let model: BudsModel
    let page: Page

    var body: some View {
        FillingScroll {
            Group {
                switch page {
                case .home: HomePage(model: model)
                case .sound: SoundPage(model: model)
                case .touch: TouchPage(model: model)
                case .more: MorePage(model: model)
                }
            }
            .frame(maxWidth: 1040, maxHeight: .infinity, alignment: .topLeading)
            .padding(EdgeInsets(top: 4, leading: 28, bottom: 28, trailing: 28))
        }
    }
}

/// A message that floats over the bottom of the window for four seconds.
private struct Toast: View {
    let model: BudsModel
    @Environment(\.palette) private var c

    var body: some View {
        ZStack {
            if let message = model.state.message {
                Text(message).type(.bodyMedium).foregroundStyle(c.inverseOnSurface)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.horizontal, 18).padding(.vertical, 11)
                    .background(c.inverseSurface, in: corners(14))
                    .shadow(color: .black.opacity(0.25), radius: 8, y: 3)
                    .frame(maxWidth: 520)
                    .padding(20)
                    .transition(.opacity.combined(with: .move(edge: .bottom)))
                    .task(id: message) {
                        AccessibilityNotification.Announcement(message).post()
                        try? await Task.sleep(for: .seconds(4))
                        if !Task.isCancelled { model.state.message = nil }
                    }
            }
        }
        .animation(.defaultEffects, value: model.state.message)
    }
}

// MARK: - Menu bar

struct BudsCommands: Commands {
    @Bindable var model: BudsModel
    private var connected: Bool { model.state.status == .connected }

    var body: some Commands {
        SidebarCommands()
        CommandGroup(before: .sidebar) {
            ForEach(Page.allCases) { page in
                Button(page.rawValue) { model.page = page }.keyboardShortcut(page.shortcut).disabled(!connected)
            }
            Divider()
        }
        CommandMenu("Controls") {
            Group {
                Picker("Noise Control", selection: Binding { model.state.noiseMode } set: { if let mode = $0 { model.setNoiseMode(mode) } }) {
                    Text("Off").tag(NoiseMode?.some(.off))
                    Text("Transparency").tag(NoiseMode?.some(.transparency))
                    Divider()
                    ForEach(NoiseMode.ancLevels, id: \.self) { Text("ANC: \($0.label)").tag(NoiseMode?.some($0)) }
                }
                Picker("EQ Preset", selection: Binding { model.state.eq } set: { if let eq = $0 { model.setEQ(eq) } }) {
                    ForEach(EQPreset.allCases, id: \.self) { Text($0.label).tag(EQPreset?.some($0)) }
                }
                Toggle("Game Mode", isOn: Binding { model.state.isOn(.gameMode) } set: { model.setSwitch(.gameMode, $0) })
                    .keyboardShortcut("g", modifiers: [.command, .shift])
                Divider()
                Button("Disconnect") { model.disconnect() }.keyboardShortcut("d", modifiers: [.command, .shift])
            }
            .disabled(!connected)
        }
    }
}
