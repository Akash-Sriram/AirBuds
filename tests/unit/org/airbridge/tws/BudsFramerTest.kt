package org.airbridge.tws

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class BudsFramerTest {

    @Test
    fun append_singleCompleteFrame_returnsExactPacket() {
        val framer = BudsFramer()
        val pkt = RealmeProtocol.makePacket(RealmeProtocol.OP_ANC_SET, 0x04, byteArrayOf(0x01, 0x01, 0x02))
        val out = framer.append(pkt, pkt.size)
        assertEquals(1, out.size)
        assertArrayEquals(pkt, out[0])
    }

    @Test
    fun append_fragmentedAndCoalesced_reassemblesAllFrames() {
        val framer = BudsFramer()
        val p1 = RealmeProtocol.makePacket(RealmeProtocol.OP_BATTERY, 0x01, byteArrayOf(0x01, 0x50))
        val p2 = RealmeProtocol.makePacket(RealmeProtocol.OP_EQ_SET, 0x06, byteArrayOf(0x02))
        val garbage = byteArrayOf(0x00, 0x12, 0x7F)
        val combined = garbage + p1 + p2

        // Split right in the middle of p1 header/payload
        assertEquals(0, framer.append(combined, 6).size)
        val rest = combined.copyOfRange(6, combined.size)
        val out = framer.append(rest, rest.size)

        assertEquals(2, out.size)
        assertArrayEquals(p1, out[0])
        assertArrayEquals(p2, out[1])
    }

    @Test
    fun append_corruptLength_dropsBadDelimiterAndRecoversNextValidFrame() {
        val framer = BudsFramer()
        val corrupt = byteArrayOf(0xAA.toByte(), 0x02, 0x00, 0x00) // totalLen = 2 (< 7) invalid
        val valid = RealmeProtocol.makePacket(RealmeProtocol.OP_WEAR, 0x01, null)
        val stream = corrupt + valid

        val out = framer.append(stream, stream.size)
        assertEquals(1, out.size)
        assertArrayEquals(valid, out[0])
    }

    @Test
    fun append_twoByteLeb128Length_normalizesHeader() {
        val framer = BudsFramer()
        val payLen = 130
        val totalLen = 7 + payLen // 137 -> LEB128: [0x89, 0x01]
        val frame = ByteArray(1 + 2 + totalLen)
        frame[0] = 0xAA.toByte()
        frame[1] = 0x89.toByte()
        frame[2] = 0x01
        frame[3] = 0x00
        frame[4] = 0x00
        frame[5] = 0x12 // opcode
        frame[6] = 0x81.toByte() // action
        frame[7] = 0x05 // seq
        frame[8] = (payLen and 0xFF).toByte()
        frame[9] = 0x00

        val out = framer.append(frame, frame.size)
        assertEquals(1, out.size)
        assertEquals(0xAA, out[0][0].toInt() and 0xFF)
        assertEquals(totalLen and 0xFF, out[0][1].toInt() and 0xFF)
        assertEquals(0x12, out[0][4].toInt() and 0xFF)
        assertEquals(0x81, out[0][5].toInt() and 0xFF)
    }

    @Test
    fun reset_discardsIncompletePendingBytes() {
        val framer = BudsFramer()
        val p1 = RealmeProtocol.makePacket(RealmeProtocol.OP_ANC_STATE, 0x01, byteArrayOf(0x01, 0x08))
        framer.append(p1.copyOfRange(0, 5), 5)
        framer.reset()

        val p2 = RealmeProtocol.makePacket(RealmeProtocol.OP_FIRMWARE, 0x01, byteArrayOf(0x31))
        val out = framer.append(p2, p2.size)
        assertEquals(1, out.size)
        assertArrayEquals(p2, out[0])
    }
}
