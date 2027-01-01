import Foundation

/// Wire format of the realme "TL" earbud protocol (openbuds/docs/protocol.md §4).
///
/// Packet: [cmd u16le][tid u8][len u16le][data]. Responses set bit 15 of cmd.
/// Link frame: 0xAA, LEB128 length, ctrl (low 2 bits = fragment type), 0x00, [fsn], payload.
struct Packet: Equatable, CustomStringConvertible {
    static let responseBit = 0x8000
    static let headerSize = 5

    let rawCmd: Int
    let tid: Int
    let data: [UInt8]

    init(_ rawCmd: Int, tid: Int, data: [UInt8] = []) {
        self.rawCmd = rawCmd
        self.tid = tid
        self.data = data
    }

    init?(decoding bytes: [UInt8]) {
        guard bytes.count >= Self.headerSize else { return nil }
        let length = Int(bytes[3]) | Int(bytes[4]) << 8
        let end = min(bytes.count, Self.headerSize + length)
        self.init(Int(bytes[0]) | Int(bytes[1]) << 8, tid: Int(bytes[2]), data: Array(bytes[Self.headerSize..<end]))
    }

    var cmd: Int { rawCmd & 0x7FFF }
    var isResponse: Bool { rawCmd & Self.responseBit != 0 }

    /// First data byte of a response; 0 means success.
    var status: Int { data.first.map(Int.init) ?? -1 }

    /// Reply data after the status byte, or nil if the request failed.
    var body: [UInt8]? { status == 0 ? Array(data.dropFirst()) : nil }

    func encoded() -> [UInt8] {
        [UInt8(rawCmd & 0xFF), UInt8(rawCmd >> 8 & 0xFF), UInt8(tid & 0xFF), UInt8(data.count & 0xFF), UInt8(data.count >> 8 & 0xFF)] + data
    }

    var description: String {
        "Packet(cmd=0x\(String(format: "%04X", cmd))\(isResponse ? " rsp" : ""), tid=\(tid), data=\(data.hex))"
    }
}

enum Framing {
    static let sof: UInt8 = 0xAA

    /// Wraps one packet in a single, unfragmented link frame (all normal commands fit in one).
    static func frame(_ packet: Packet) -> [UInt8] {
        let body = packet.encoded()
        return [sof] + varint(body.count + 2) + [0, 0] + body
    }

    static func varint(_ value: Int) -> [UInt8] {
        var out: [UInt8] = []
        var v = value
        repeat {
            let b = UInt8(v & 0x7F)
            v >>= 7
            out.append(v != 0 ? b | 0x80 : b)
        } while v != 0
        return out
    }
}

/// Reassembles packets from the RFCOMM byte stream: handles split frames, batched frames and fragments.
struct FrameReader {
    private var buf: [UInt8] = []
    private var fragments: [UInt8] = []

    mutating func feed(_ chunk: [UInt8]) -> [Packet] {
        buf += chunk
        var out: [Packet] = []
        while true {
            guard let sof = buf.firstIndex(of: Framing.sof) else { buf = []; return out }
            buf.removeFirst(sof)

            // The LEB128 length that follows the SOF byte takes one or two bytes on this link.
            guard buf.count >= 2 else { return out }
            var length = Int(buf[1] & 0x7F)
            var start = 2
            if buf[1] & 0x80 != 0 {
                guard buf.count >= 3 else { return out }
                length |= Int(buf[2] & 0x7F) << 7
                start = 3
                if buf[2] & 0x80 != 0 { buf.removeFirst(); continue } // junk, resync
            }
            if length < 2 { buf.removeFirst(); continue } // junk, resync
            guard buf.count >= start + length else { return out }

            let fragmentType = buf[start] & 0x03
            let headerSize = fragmentType == 0 ? 2 : 3
            if length < headerSize { buf.removeFirst(); continue }
            let payload = Array(buf[(start + headerSize)..<(start + length)])
            buf.removeFirst(start + length)

            switch fragmentType {
            case 0: if let p = Packet(decoding: payload) { out.append(p) }
            case 1: fragments = payload
            case 2: fragments += payload
            default:
                if let p = Packet(decoding: fragments + payload) { out.append(p) }
                fragments = []
            }
        }
    }
}

extension Sequence where Element == UInt8 {
    var hex: String { map { String(format: "%02X", $0) }.joined(separator: " ") }
}
