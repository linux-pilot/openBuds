package app.openbuds.protocol

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtocolTest {
    private fun hex(s: String) = s.split(" ").filter { it.isNotEmpty() }.map { it.toInt(16).toByte() }.toByteArray()

    @Test fun `ANC max frame matches the spec example`() {
        val frame = Framing.frame(Packet(Cmd.SET_NOISE_CONTROL, 5, Payloads.noiseMode(NoiseMode.ANC_MAX)))
        assertEquals("AA 0A 00 00 04 04 05 03 00 01 01 08", frame.toHex())
    }

    @Test fun `parses a success response`() {
        val p = FrameReader().feed(hex("AA 08 00 00 04 84 05 01 00 00")).single()
        assertEquals(Cmd.SET_NOISE_CONTROL, p.cmd)
        assertTrue(p.isResponse)
        assertEquals(5, p.tid)
        assertEquals(0, p.status)
    }

    @Test fun `reassembles a frame split across reads and two frames in one read`() {
        val a = Framing.frame(Packet(0x8106, 1, hex("00 03 01 50 02 D5 03 64")))
        val b = Framing.frame(Packet(0x0204, 2, hex("03 01 01 02")))
        val stream = byteArrayOf(0x13) + a + b // leading junk byte
        val reader = FrameReader()
        val out = reader.feed(stream.copyOfRange(0, 6)) + reader.feed(stream.copyOfRange(6, stream.size))
        assertEquals(listOf(0x0106, 0x0204), out.map { it.cmd })
    }

    @Test fun `reassembles fragmented messages`() {
        val body = Packet(0x8122, 9, ByteArray(40) { it.toByte() }).encode()
        fun frag(type: Int, fsn: Int, part: ByteArray) =
            byteArrayOf(Framing.SOF) + Framing.varint(part.size + 3) + byteArrayOf(type.toByte(), 0, fsn.toByte()) + part
        val stream = frag(1, 0, body.copyOfRange(0, 20)) + frag(2, 1, body.copyOfRange(20, 30)) + frag(3, 2, body.copyOfRange(30, body.size))
        val p = FrameReader().feed(stream).single()
        assertEquals(0x0122, p.cmd)
        assertArrayEquals(ByteArray(40) { it.toByte() }, p.data)
    }

    @Test fun `large payload uses a two-byte length`() {
        val frame = Framing.frame(Packet(0x0418, 0, ByteArray(300)))
        assertEquals("AA B3 02", frame.copyOfRange(0, 3).toHex()) // 5 + 300 + 2 = 307
        assertEquals(300, FrameReader().feed(frame).single().data.size)
    }

    @Test fun `parses battery with charging flag`() {
        val b = Payloads.parseBattery(hex("03 01 50 02 D5 03 64"))!!
        assertEquals(Battery.Level(80, false), b.left)
        assertEquals(Battery.Level(85, true), b.right)
        assertEquals(Battery.Level(100, false), b.case)
    }

    @Test fun `case at 0 percent is treated as not reported (real Buds Air 5 capture)`() {
        val b = Payloads.parseBattery(hex("03 01 5A 02 5A 03 00"))!!
        assertEquals(Battery.Level(90, false), b.left)
        assertNull(b.case)
    }

    @Test fun `parses noise mode from reply and event forms`() {
        assertEquals(NoiseMode.TRANSPARENCY, Payloads.parseNoiseMode(hex("01 01 02")))
        assertEquals(NoiseMode.ANC_SMART, Payloads.parseNoiseMode(hex("01 20")))
        assertNull(Payloads.parseNoiseMode(hex("02 01 0B")))
    }

    @Test fun `parses switches and gestures`() {
        assertEquals(mapOf(Switch.GAME_MODE to true, Switch.AUTO_ANSWER to false), Payloads.parseSwitches(hex("03 06 01 08 00 7F 01")))
        val gestures = Payloads.parseGestures(hex("02 01 01 02 01 02 01 04 08"))
        assertEquals(
            listOf(
                Gesture(Side.LEFT, TapAction.DOUBLE, GestureFunction.PLAY_PAUSE),
                Gesture(Side.RIGHT, TapAction.LONG_PRESS, GestureFunction.NOISE_CONTROL),
            ),
            gestures,
        )
    }

    @Test fun `builds gesture and time payloads`() {
        assertEquals("01 02 01 03 06", Payloads.gesture(Gesture(Side.RIGHT, TapAction.TRIPLE, GestureFunction.NEXT)).toHex())
        assertEquals("00 00 E1 F5 05", Payloads.timeReply(100_000_000).toHex())
    }
}
