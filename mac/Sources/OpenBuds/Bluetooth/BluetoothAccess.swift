import AppKit
import CoreBluetooth
import IOBluetooth

/// The macOS Bluetooth permission. Creating a `CBCentralManager` is what makes macOS ask.
@MainActor @Observable
final class BluetoothAccess: NSObject, CBCentralManagerDelegate {
    private(set) var granted = CBCentralManager.authorization == .allowedAlways
    private var manager: CBCentralManager?

    func request() {
        if CBCentralManager.authorization == .denied {
            // macOS asks only once; after a "no" the switch lives in System Settings.
            SystemSettings.open("com.apple.settings.PrivacySecurity.extension?Privacy_Bluetooth")
        } else {
            manager = CBCentralManager(delegate: self, queue: .main)
        }
    }

    func refresh() { granted = CBCentralManager.authorization == .allowedAlways }

    nonisolated func centralManagerDidUpdateState(_ central: CBCentralManager) {
        MainActor.assumeIsolated { refresh() }
    }
}

enum SystemSettings {
    @MainActor static func open(_ pane: String) {
        if let url = URL(string: "x-apple.systempreferences:" + pane) { NSWorkspace.shared.open(url) }
    }
}

struct PairedDevice: Identifiable, Equatable {
    let name: String
    let address: String
    var id: String { address }
    var looksLikeBuds: Bool { name.localizedCaseInsensitiveContains("buds") }

    /// Paired devices, earbuds-looking names first.
    @MainActor static func all() -> [PairedDevice] {
        let devices = (IOBluetoothDevice.pairedDevices() as? [IOBluetoothDevice] ?? []).map { device in
            let address = (device.addressString ?? "").uppercased().replacingOccurrences(of: "-", with: ":")
            return PairedDevice(name: device.name ?? address, address: address)
        }
        return devices.filter(\.looksLikeBuds) + devices.filter { !$0.looksLikeBuds }
    }

    @MainActor var bluetoothDevice: IOBluetoothDevice? {
        IOBluetoothDevice(addressString: address.replacingOccurrences(of: ":", with: "-"))
    }
}
