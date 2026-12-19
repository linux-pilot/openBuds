package app.openbuds.protocol

/**
 * Wire format of the realme "TL" earbud protocol (see realme-buds-air5-protocol.md §4).
 *
 * Packet: [cmd u16le][tid u8][len u16le][data]. Responses set bit 15 of cmd.
 * Link frame: 0xAA, LEB128 length, ctrl (low 2 bits = fragment type), 0x00, [fsn], payload.
 */
class Packet(val rawCmd: Int, val tid: Int, val data: ByteArray) {
    val cmd: Int get() = rawCmd and 0x7FFF
    val isResponse: Boolean get() = rawCmd and RESPONSE_BIT != 0

    /** First data byte of a response; 0 means success. */
    val status: Int get() = if (data.isEmpty()) -1 else data[0].toInt() and 0xFF

    fun encode(): ByteArray {
        val out = ByteArray(HEADER_SIZE + data.size)
        out[0] = rawCmd.toByte()
        out[1] = (rawCmd shr 8).toByte()
        out[2] = tid.toByte()
        out[3] = data.size.toByte()
        out[4] = (data.size shr 8).toByte()
        data.copyInto(out, HEADER_SIZE)
        return out
    }

    override fun toString() =
        "Packet(cmd=0x%04X%s, tid=%d, data=%s)".format(cmd, if (isResponse) " rsp" else "", tid, data.toHex())

    companion object {
        const val RESPONSE_BIT = 0x8000
        const val HEADER_SIZE = 5

        fun decode(bytes: ByteArray): Packet? {
            if (bytes.size < HEADER_SIZE) return null
            val cmd = bytes.u8(0) or (bytes.u8(1) shl 8)
            val len = bytes.u8(3) or (bytes.u8(4) shl 8)
            val end = minOf(bytes.size, HEADER_SIZE + len)
            return Packet(cmd, bytes.u8(2), bytes.copyOfRange(HEADER_SIZE, end))
        }
    }
}

object Framing {
    const val SOF: Byte = 0xAA.toByte()

    /** Wraps one packet in a single, unfragmented link frame (all normal commands fit in one). */
    fun frame(packet: Packet): ByteArray {
        val body = packet.encode()
        return byteArrayOf(SOF) + varint(body.size + 2) + byteArrayOf(0, 0) + body
    }

    fun varint(value: Int): ByteArray {
        val out = ArrayList<Byte>(2)
        var v = value
        do {
            val b = v and 0x7F
            v = v ushr 7
            out.add((if (v != 0) b or 0x80 else b).toByte())
        } while (v != 0)
        return out.toByteArray()
    }
}

/** Reassembles packets from the RFCOMM byte stream: handles split frames, batched frames and fragments. */
class FrameReader {
    private var buf = ByteArray(0)
    private var fragments = ByteArray(0)

    fun feed(chunk: ByteArray): List<Packet> {
        buf += chunk
        val out = mutableListOf<Packet>()
        while (true) {
            val sof = buf.indexOf(Framing.SOF)
            if (sof < 0) { buf = ByteArray(0); break }
            if (sof > 0) buf = buf.copyOfRange(sof, buf.size)

            // Decode the LEB128 length that follows the SOF byte.
            var len = 0; var shift = 0; var p = 1
            while (true) {
                if (p >= buf.size) return out
                val b = buf.u8(p++)
                len = len or ((b and 0x7F) shl shift)
                if (b and 0x80 == 0) break
                shift += 7
            }
            if (len < 2) { buf = buf.copyOfRange(1, buf.size); continue } // junk, resync
            if (buf.size < p + len) break

            val fragmentType = buf.u8(p) and 0x03
            val payloadStart = if (fragmentType == 0) p + 2 else p + 3
            val payload = buf.copyOfRange(payloadStart, p + len)
            buf = buf.copyOfRange(p + len, buf.size)

            when (fragmentType) {
                0 -> Packet.decode(payload)?.let(out::add)
                1 -> fragments = payload
                2 -> fragments += payload
                3 -> { Packet.decode(fragments + payload)?.let(out::add); fragments = ByteArray(0) }
            }
        }
        return out
    }
}

internal fun ByteArray.u8(i: Int) = this[i].toInt() and 0xFF

fun ByteArray.toHex(): String = joinToString(" ") { "%02X".format(it) }
