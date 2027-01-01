import Testing
@testable import OpenBuds

/// The Android app's ProtocolTest, case for case, plus stream-resync checks.
struct ProtocolTests {
    private func hex(_ s: String) -> [UInt8] { s.split(separator: " ").map { UInt8($0, radix: 16)! } }

    @Test func ancMaxFrameMatchesTheSpecExample() {
        let frame = Framing.frame(Packet(Cmd.setNoiseControl, tid: 5, data: Payloads.noiseMode(.ancMax)))
        #expect(frame.hex == "AA 0A 00 00 04 04 05 03 00 01 01 08")
    }

    @Test func parsesASuccessResponse() {
        var reader = FrameReader()
        let p = reader.feed(hex("AA 08 00 00 04 84 05 01 00 00"))
        #expect(p.count == 1)
        #expect(p[0].cmd == Cmd.setNoiseControl && p[0].isResponse && p[0].tid == 5 && p[0].status == 0)
    }

    @Test func reassemblesSplitAndBatchedFrames() {
        let stream = [0x13] // leading junk byte
            + Framing.frame(Packet(0x8106, tid: 1, data: hex("00 03 01 50 02 D5 03 64")))
            + Framing.frame(Packet(0x0204, tid: 2, data: hex("03 01 01 02")))
        for cut in 0...stream.count {
            var reader = FrameReader()
            let out = reader.feed(Array(stream[..<cut])) + reader.feed(Array(stream[cut...]))
            #expect(out.map(\.cmd) == [0x0106, 0x0204])
        }
    }

    @Test func reassemblesFragmentedMessages() {
        let data = (0..<40).map(UInt8.init)
        let body = Packet(0x8122, tid: 9, data: data).encoded()
        func frag(_ type: UInt8, _ fsn: UInt8, _ part: ArraySlice<UInt8>) -> [UInt8] {
            [Framing.sof] + Framing.varint(part.count + 3) + [type, 0, fsn] + part
        }
        var reader = FrameReader()
        let out = reader.feed(frag(1, 0, body[..<20]) + frag(2, 1, body[20..<30]) + frag(3, 2, body[30...]))
        #expect(out == [Packet(0x8122, tid: 9, data: data)])
    }

    @Test func largePayloadUsesATwoByteLength() {
        let frame = Framing.frame(Packet(0x0418, tid: 0, data: [UInt8](repeating: 0, count: 300)))
        #expect(frame[..<3].hex == "AA B3 02") // 5 + 300 + 2 = 307
        var reader = FrameReader()
        #expect(reader.feed(frame).first?.data.count == 300)
    }

    @Test(arguments: ["AA 00", "AA 01 00", "AA FF FF FF", "AA 02 01 00"])
    func recoversAfterJunk(junk: String) {
        var reader = FrameReader()
        let out = reader.feed(hex(junk) + Framing.frame(Packet(0x8106, tid: 1, data: [0])))
        #expect(out.map(\.cmd) == [0x0106])
    }

    @Test func parsesBattery() {
        let b = Payloads.parseBattery(hex("03 01 50 02 D5 03 64"))
        #expect(b == Battery(left: .init(percent: 80, charging: false), right: .init(percent: 85, charging: true), case: .init(percent: 100, charging: false)))
        // Real Buds Air 5 capture: a case at 0 % is "not reported".
        #expect(Payloads.parseBattery(hex("03 01 5A 02 5A 03 00"))?.case == nil)
        #expect(Payloads.parseBattery(hex("03 01")) == nil)
    }

    @Test func parsesNoiseModeFromReplyAndEventForms() {
        #expect(Payloads.parseNoiseMode(hex("01 01 02")) == .transparency)
        #expect(Payloads.parseNoiseMode(hex("01 20")) == .ancSmart)
        #expect(Payloads.parseNoiseMode(hex("02 01 0B")) == nil)
    }

    @Test func parsesSwitchesAndGestures() {
        #expect(Payloads.parseSwitches(hex("03 06 01 08 00 7F 01")) == [.gameMode: true, .autoAnswer: false])
        #expect(Payloads.parseSwitches([]) == [:])
        #expect(Payloads.parseGestures(hex("02 01 01 02 01 02 01 04 08")) == [
            Touch(side: .left, action: .double): .playPause,
            Touch(side: .right, action: .longPress): .noiseControl,
        ])
    }

    @Test func buildsPayloads() {
        #expect(Payloads.gesture(Touch(side: .right, action: .triple), .next).hex == "01 02 01 03 06")
        #expect(Payloads.timeReply(epochSeconds: 100_000_000).hex == "00 00 E1 F5 05")
        #expect(Payloads.querySwitches.hex == "07 06 09 1A 1D 04 08 11")
    }
}
