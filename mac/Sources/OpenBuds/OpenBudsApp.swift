import SwiftUI

@main
struct OpenBudsApp: App {
    @State private var model = BudsModel()
    @State private var access = BluetoothAccess()

    var body: some Scene {
        // A single window; closing it quits the app and frees the earbuds' only control link.
        Window("OpenBuds", id: "controls") {
            RootView(model: model, access: access).frame(minWidth: 960, minHeight: 600)
        }
        .windowToolbarStyle(.unified)
        .windowResizability(.contentMinSize)
        .defaultSize(width: 1020, height: 680)
        .commands { BudsCommands(model: model) }
    }
}

struct RootView: View {
    let model: BudsModel
    let access: BluetoothAccess
    @State private var devices: [PairedDevice] = []
    @Environment(\.palette) private var c

    var body: some View {
        ZStack {
            if access.granted {
                BudsScreen(model: model, devices: devices)
                    .onAppear { devices = PairedDevice.all() }
                    .onChange(of: model.state.status) { devices = PairedDevice.all() }
            } else {
                WelcomeScreen(onAllow: access.request)
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background { c.background.ignoresSafeArea() }
        .toolbar(removing: .title)
        .toolbarBackgroundVisibility(.hidden, for: .windowToolbar)
        // Coming back from System Settings: the permission or the paired devices may have changed.
        .onReceive(NotificationCenter.default.publisher(for: NSApplication.didBecomeActiveNotification)) { _ in
            access.refresh()
            if access.granted { devices = PairedDevice.all() }
        }
        #if DEBUG
        .onReceive(DistributedNotificationCenter.default().publisher(for: Notification.Name("app.openbuds.DEBUG_SEND"))) {
            model.debugSend($0.object as? String ?? "")
        }
        #endif
    }
}
