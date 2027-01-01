import AppKit
import SwiftUI
import Testing
@testable import OpenBuds

/// Renders every screen with sample data, for checking the design by eye:
/// `SNAPSHOT_DIR=/some/folder swift test --filter ScreenSnapshots`
@MainActor
struct ScreenSnapshots {
    nonisolated static let folder = ProcessInfo.processInfo.environment["SNAPSHOT_DIR"]

    private let devices = [
        PairedDevice(name: "realme Buds Air 5", address: "00:11:22:33:44:55"),
        PairedDevice(name: "Desk speaker", address: "00:11:22:33:44:66"),
        PairedDevice(name: "Keyboard", address: "00:11:22:33:44:78"),
    ]

    private func sample(_ status: BudsState.Status, message: String? = nil) -> BudsModel {
        let model = BudsModel()
        model.state = BudsState(
            status: status, deviceName: "realme Buds Air 5", deviceAddress: "00:11:22:33:44:55", connectStep: .handshake,
            battery: Battery(left: .init(percent: 90, charging: false), right: .init(percent: 85, charging: true), case: nil),
            noiseMode: .ancMax, eq: .bassBoost, switches: [.gameMode: true, .dynamicBass: true, .autoPlayPause: true], message: message
        )
        for side in Side.allCases {
            model.state.gestures[Touch(side: side, action: .double)] = .playPause
            model.state.gestures[Touch(side: side, action: .triple)] = .next
            model.state.gestures[Touch(side: side, action: .longPress)] = .noiseControl
        }
        return model
    }

    private func save(_ name: String, dark: Bool = false, width: CGFloat = 1020, height: CGFloat = 648, _ view: some View) async throws {
        let size = CGSize(width: width, height: height)
        let palette = dark ? Palette.dark : .light
        let host = NSHostingView(rootView: view.frame(width: size.width, height: size.height).background(palette.background))
        let window = NSWindow(contentRect: CGRect(origin: .zero, size: size), styleMask: .borderless, backing: .buffered, defer: false)
        window.isReleasedWhenClosed = false
        window.appearance = NSAppearance(named: dark ? .darkAqua : .aqua)
        window.contentView = host
        host.layoutSubtreeIfNeeded()
        try await Task.sleep(for: .milliseconds(300))
        let bitmap = try #require(NSBitmapImageRep(
            bitmapDataPlanes: nil, pixelsWide: Int(size.width) * 2, pixelsHigh: Int(size.height) * 2, bitsPerSample: 8, samplesPerPixel: 4,
            hasAlpha: true, isPlanar: false, colorSpaceName: .deviceRGB, bytesPerRow: 0, bitsPerPixel: 0
        ))
        bitmap.size = size
        host.cacheDisplay(in: host.bounds, to: bitmap)
        let png = try #require(bitmap.representation(using: .png, properties: [:]))
        try png.write(to: URL(filePath: Self.folder!).appending(path: "\(name).png"))
        window.close()
    }

    @Test(.enabled(if: folder != nil)) func render() async throws {
        try await save("welcome", WelcomeScreen {})
        for dark in [false, true] {
            let suffix = dark ? "_dark" : ""
            try await save("picker" + suffix, dark: dark, BudsScreen(model: sample(.disconnected), devices: devices))
            try await save("connecting" + suffix, dark: dark, BudsScreen(model: sample(.connecting), devices: []))
            // The split view needs a live window, so pages are drawn at the detail pane's size.
            for page in Page.allCases {
                let name = page.rawValue.lowercased()
                try await save(name + suffix, dark: dark, width: 810, height: 628, PageView(model: sample(.connected), page: page))
                try await save(name + "_small" + suffix, dark: dark, width: 750, height: 548, PageView(model: sample(.connected), page: page))
            }
        }
        try await save("message", BudsScreen(model: sample(.disconnected, message: "Earbuds disconnected"), devices: devices))
    }
}
