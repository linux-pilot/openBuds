import Foundation
import Observation
import os

struct BudsState: Equatable {
    enum Status { case disconnected, connecting, connected }
    enum ConnectStep: Int { case openingChannel, handshake }

    var status = Status.disconnected
    var deviceName: String?
    var deviceAddress: String?
    /// While `status` is connecting: how far the connection has got.
    var connectStep = ConnectStep.openingChannel
    var battery: Battery?
    var noiseMode: NoiseMode?
    /// Last ANC strength used, so "ANC" restores it.
    var ancLevel = NoiseMode.ancMax
    var eq: EQPreset?
    var switches: [Feature: Bool] = [:]
    var gestures: [Touch: GestureFunction] = [:]
    var message: String?

    /// "realme Buds Air 5" reads better as just "Buds Air 5" in a big headline.
    var shortName: String {
        guard let name = deviceName else { return "Your buds" }
        let short = name.hasPrefix("realme ") ? String(name.dropFirst(7)) : name
        return short.trimmingCharacters(in: .whitespaces).isEmpty ? "Your buds" : short
    }

    func isOn(_ feature: Feature) -> Bool { switches[feature] == true }

    mutating func apply(_ mode: NoiseMode) {
        noiseMode = mode
        if mode.isANC { ancLevel = mode }
    }
}

/// Handshake, state and event handling.
@MainActor @Observable
final class BudsModel {
    var state = BudsState()
    /// The page picked in the sidebar or the View menu.
    var page = Page.home

    @ObservationIgnored private var connection: BudsConnection?

    func connect(_ device: PairedDevice) {
        guard let target = device.bluetoothDevice else { return }
        state = BudsState(status: .connecting, deviceName: device.name, deviceAddress: device.address)
        let conn = BudsConnection()
        conn.onPacket = { [weak self] in self?.handle($0) }
        conn.onClose = { [weak self] in self?.connectionLost() }
        connection = conn
        Task {
            // Disconnecting meanwhile closes `conn` and clears `connection`, which ends this attempt.
            do {
                try await conn.open(target)
            } catch {
                guard conn === connection else { return }
                connection = nil
                state.status = .disconnected
                state.message = "Couldn't connect: \(error.localizedDescription). Is the official app still connected?"
                return
            }
            guard conn === connection else { return }
            state.connectStep = .handshake
            await handshake(conn)
            guard conn === connection else { return }
            state.status = .connected
            await refresh()
        }
    }

    func disconnect() {
        connection?.close()
        connection = nil
        state = BudsState()
    }

    private func connectionLost() {
        connection = nil
        state = BudsState(message: "Earbuds disconnected")
    }

    // MARK: Settings

    func setNoiseMode(_ mode: NoiseMode) { set(Cmd.setNoiseControl, Payloads.noiseMode(mode)) { $0.apply(mode) } }
    func setEQ(_ preset: EQPreset) { set(Cmd.setEQ, Payloads.eq(preset)) { $0.eq = preset } }
    func setSwitch(_ feature: Feature, _ on: Bool) { set(Cmd.setSwitch, Payloads.toggle(feature, on)) { $0.switches[feature] = on } }
    func setGesture(_ touch: Touch, _ function: GestureFunction) {
        set(Cmd.setGestures, Payloads.gesture(touch, function)) { $0.gestures[touch] = function }
    }

    /// Applies `optimistic` immediately; on failure re-reads the real state from the earbuds.
    private func set(_ cmd: Int, _ data: [UInt8], _ optimistic: (inout BudsState) -> Void) {
        optimistic(&state)
        guard let conn = connection else { return }
        Task {
            let reply = await conn.request(cmd, data)
            guard conn === connection, reply?.status != 0 else { return }
            state.message = switch reply?.status {
            case nil: "The earbuds didn't answer"
            case statusNotWorn: "Put the earbuds in your ears to change this"
            case let code?: "The earbuds rejected the change (code \(code))"
            }
            await refresh()
        }
    }

    // MARK: Protocol flow

    /// Capabilities first (the official app does this before anything else), then event subscriptions.
    private func handshake(_ conn: BudsConnection) async {
        _ = await conn.request(Cmd.getCapabilities)
        _ = await conn.request(Cmd.exchangeMTU, [0x00, 0x02])
        // Buds Air 5 never answers this, but sends events anyway; don't let it stall startup.
        guard let caps = await conn.request(Cmd.getNotifyCaps, timeout: .milliseconds(800))?.body, let count = caps.first else { return }
        for event in caps.dropFirst().prefix(Int(count)) { _ = await conn.request(Cmd.subscribe, [event]) }
    }

    private func refresh() async {
        guard let conn = connection else { return }
        func read(_ cmd: Int, _ data: [UInt8] = []) async -> [UInt8]? {
            let body = await conn.request(cmd, data)?.body
            return conn === connection ? body : nil
        }
        if let battery = await read(Cmd.getBattery).flatMap(Payloads.parseBattery) { state.battery = battery }
        if let mode = await read(Cmd.getNoiseControl, Payloads.queryNoiseMode).flatMap(Payloads.parseNoiseMode) { state.apply(mode) }
        if let id = await read(Cmd.getEQ)?.first { state.eq = EQPreset(rawValue: id) }
        if let body = await read(Cmd.getSwitches, Payloads.querySwitches) { merge(Payloads.parseSwitches(body)) }
        if let body = await read(Cmd.getGestures, Payloads.queryGestures) {
            state.gestures.merge(Payloads.parseGestures(body)) { $1 }
        }
    }

    private func handle(_ p: Packet) {
        switch p.cmd {
        case Cmd.event:
            let body = Array(p.data.dropFirst())
            switch p.data.first {
            case EventID.battery: if let battery = Payloads.parseBattery(body) { state.battery = battery }
            case EventID.noise: if let mode = Payloads.parseNoiseMode(body) { state.apply(mode) }
            default: break
            }
        case Cmd.reqSwitchChanged: merge(Payloads.parseSwitches(p.data))
        case Cmd.reqEQChanged: if let id = p.data.first { state.eq = EQPreset(rawValue: id) }
        default: break
        }
    }

    private func merge(_ switches: [Feature: Bool]) { state.switches.merge(switches) { $1 } }

    #if DEBUG
    /// Debug builds only: send any command from a terminal and read the reply in the log (see README).
    func debugSend(_ text: String) {
        let bytes = text.split(separator: " ").compactMap { UInt8($0, radix: 16) }
        guard let conn = connection, bytes.count >= 2 else { return }
        Task {
            let reply = await conn.request(Int(bytes[0]) << 8 | Int(bytes[1]), Array(bytes.dropFirst(2)))
            Logger(subsystem: "app.openbuds.mac", category: "BudsModel").info("debug reply: \(reply?.description ?? "none", privacy: .public)")
        }
    }
    #endif
}
