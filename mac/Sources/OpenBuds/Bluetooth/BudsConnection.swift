import Foundation
import IOBluetooth
import os

/// One RFCOMM (SPP) link to the earbuds. Writes are paced 50 ms apart like the official app;
/// replies are matched to requests by (command, transfer id).
///
/// IOBluetooth delivers its callbacks on the run loop that opened the channel, so everything here
/// lives on the main actor.
@MainActor
final class BudsConnection: NSObject {
    struct Failure: LocalizedError {
        let errorDescription: String?
        init(_ text: String) { errorDescription = text }
    }

    private static let log = Logger(subsystem: "app.openbuds.mac", category: "BudsConnection")
    private static let writeInterval = Duration.milliseconds(50)

    /// Everything the earbuds send that is not a reply to one of our requests (events, requests).
    var onPacket: ((Packet) -> Void)?
    var onClose: (() -> Void)?

    private var channel: IOBluetoothRFCOMMChannel?
    private var reader = FrameReader()
    private var nextTid = 0
    private var pending: [Int: CheckedContinuation<Packet?, Never>] = [:]
    private var lastWrite: Task<Bool, Never>?
    private var closed = false

    /// Resumed by the channel-open callback (or by its timeout).
    private var opening: CheckedContinuation<IOReturn, Never>?

    /// True from asking macOS for the channel until it reports the outcome.
    private var awaitingOpen = false
    /// A connection given up on while its channel was still opening; see `closeOnceOpen()`.
    private static var abandoned: BudsConnection?

    // MARK: Opening

    /// Opens the control channel. `close()` at any point makes this throw.
    func open(_ device: IOBluetoothDevice) async throws {
        // macOS remembers a paired device's services, which skips a slow lookup. If that channel no
        // longer works, look the service up again and retry once.
        while Self.abandoned != nil, !closed { try await Task.sleep(for: .milliseconds(50)) }
        var result = kIOReturnNotFound
        if let id = Self.controlChannel(of: device) { result = await openChannel(id, on: device) }
        if result != kIOReturnSuccess, result != kIOReturnTimeout, !closed {
            guard let id = try await lookUpControlChannel(of: device) else { throw Failure("the control service wasn't found") }
            result = await openChannel(id, on: device)
        }
        guard result == kIOReturnSuccess, !closed else {
            close()
            throw Failure(Self.describe(result))
        }
        Self.log.info("channel open")
    }

    private static func controlChannel(of device: IOBluetoothDevice) -> BluetoothRFCOMMChannelID? {
        var id: BluetoothRFCOMMChannelID = 0
        let record = device.getServiceRecord(for: IOBluetoothSDPUUID(uuid16: 0x1101))
        return record?.getRFCOMMChannelID(&id) == kIOReturnSuccess ? id : nil
    }

    /// Polls for the result: on macOS 27 the lookup's completion callback never arrives.
    private func lookUpControlChannel(of device: IOBluetoothDevice) async throws -> BluetoothRFCOMMChannelID? {
        let before = device.getLastServicesUpdate()
        let started = device.performSDPQuery(nil)
        guard started == kIOReturnSuccess else { throw Failure(Self.describe(started)) }
        for _ in 0..<50 where !closed {
            try await Task.sleep(for: .milliseconds(200))
            if device.getLastServicesUpdate() != before { break }
        }
        return Self.controlChannel(of: device)
    }

    private func openChannel(_ id: BluetoothRFCOMMChannelID, on device: IOBluetoothDevice) async -> IOReturn {
        guard !closed else { return kIOReturnAborted }
        let timeout = Task {
            try await Task.sleep(for: .seconds(12))
            finishOpening(kIOReturnTimeout)
        }
        defer { timeout.cancel() }
        return await withCheckedContinuation { continuation in
            opening = continuation
            awaitingOpen = true
            let started = device.openRFCOMMChannelAsync(&channel, withChannelID: id, delegate: self)
            if started != kIOReturnSuccess {
                awaitingOpen = false
                finishOpening(started)
            }
        }
    }

    private func finishOpening(_ result: IOReturn) {
        opening?.resume(returning: result)
        opening = nil
    }

    private static func describe(_ code: IOReturn) -> String {
        code == kIOReturnTimeout ? "the earbuds didn't answer" : "Bluetooth error 0x" + String(UInt32(bitPattern: code), radix: 16)
    }

    // MARK: Talking

    /// Sends a command and waits for its reply; nil on timeout or disconnect.
    func request(_ cmd: Int, _ data: [UInt8] = [], timeout: Duration = .seconds(3)) async -> Packet? {
        guard !closed else { return nil }
        let tid = nextTid
        nextTid = (nextTid + 1) & 0xFF
        let key = Self.key(cmd, tid)
        return await withCheckedContinuation { continuation in
            pending[key] = continuation
            Task {
                if await send(Packet(cmd, tid: tid, data: data)) { try? await Task.sleep(for: timeout) }
                resolve(key, nil)
            }
        }
    }

    func close() {
        guard !closed else { return }
        closed = true
        if awaitingOpen { closeOnceOpen() } else { closeChannel() }
        finishOpening(kIOReturnAborted)
        for key in Array(pending.keys) { resolve(key, nil) }
    }

    private func closeChannel() {
        channel?.setDelegate(nil)
        channel?.close()
        channel = nil
    }

    /// macOS ignores a close while the channel is still opening, then opens it anyway, and that
    /// leftover link blocks the next attempt. So wait for the outcome first; `open` waits for this.
    private func closeOnceOpen() {
        Self.abandoned = self
        Task {
            for _ in 0..<240 where awaitingOpen { try? await Task.sleep(for: .milliseconds(50)) }
            closeChannel()
            try? await Task.sleep(for: .milliseconds(300)) // the earbuds need a moment to let go
            if Self.abandoned === self { Self.abandoned = nil }
            Self.log.info("abandoned channel closed")
        }
    }

    @discardableResult
    private func resolve(_ key: Int, _ packet: Packet?) -> Bool {
        guard let waiter = pending.removeValue(forKey: key) else { return false }
        waiter.resume(returning: packet)
        return true
    }

    /// Queues behind earlier writes and holds the line for the pacing interval afterwards.
    private func send(_ packet: Packet) async -> Bool {
        let previous = lastWrite
        let write = Task {
            _ = await previous?.value
            guard self.write(packet) else { return false }
            try? await Task.sleep(for: Self.writeInterval)
            return true
        }
        lastWrite = write
        return await write.value
    }

    private func write(_ packet: Packet) -> Bool {
        guard !closed, let channel else { return false }
        let frame = Framing.frame(packet)
        // IOBluetooth reads the buffer later, so it lives until the write-complete callback frees it.
        let buffer = UnsafeMutableRawPointer.allocate(byteCount: frame.count, alignment: 1)
        buffer.copyMemory(from: frame, byteCount: frame.count)
        let result = channel.writeAsync(buffer, length: UInt16(frame.count), refcon: buffer)
        guard result == kIOReturnSuccess else {
            buffer.deallocate()
            Self.log.warning("write failed: \(Self.describe(result), privacy: .public)")
            return false
        }
        Self.log.debug("-> \(packet.description, privacy: .public)")
        return true
    }

    private func handle(_ packet: Packet) {
        Self.log.debug("<- \(packet.description, privacy: .public)")
        if packet.isResponse, resolve(Self.key(packet.cmd, packet.tid), packet) { return }
        // The earbuds ask for the time; the official app always answers.
        if packet.cmd == Cmd.reqTime, !packet.isResponse {
            let reply = Packet(Cmd.reqTime | Packet.responseBit, tid: packet.tid, data: Payloads.timeReply(epochSeconds: Int(Date().timeIntervalSince1970)))
            Task { await send(reply) }
        }
        onPacket?(packet)
    }

    private static func key(_ cmd: Int, _ tid: Int) -> Int { cmd << 8 | tid }
}

// MARK: - IOBluetooth callbacks

// The main run loop calls these, which `@preconcurrency` checks at run time.
extension BudsConnection: @preconcurrency IOBluetoothRFCOMMChannelDelegate {
    func rfcommChannelOpenComplete(_ channel: IOBluetoothRFCOMMChannel!, status error: IOReturn) {
        awaitingOpen = false
        finishOpening(error)
    }

    func rfcommChannelData(_ channel: IOBluetoothRFCOMMChannel!, data: UnsafeMutableRawPointer!, length: Int) {
        let bytes = [UInt8](UnsafeRawBufferPointer(start: data, count: length))
        for packet in reader.feed(bytes) { handle(packet) }
    }

    func rfcommChannelWriteComplete(_ channel: IOBluetoothRFCOMMChannel!, refcon: UnsafeMutableRawPointer!, status error: IOReturn) {
        refcon?.deallocate()
    }

    func rfcommChannelClosed(_ channel: IOBluetoothRFCOMMChannel!) {
        guard !closed else { return }
        Self.log.info("link closed")
        close()
        onClose?()
    }
}
