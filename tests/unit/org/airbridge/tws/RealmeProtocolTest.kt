package org.airbridge.tws

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RealmeProtocolTest {

    private open class StubListener : RealmeProtocol.Listener {
        override fun onBatteryUpdate(left: Int, right: Int, box: Int) {}
        override fun onChargingUpdate(leftState: Int, rightState: Int, boxState: Int) {}
        override fun onWearStatusUpdate(leftStatus: Int, rightStatus: Int, boxStatus: Int) {}
        override fun onCodecUpdate(codecId: Int, codecName: String) {}
        override fun onPromptVolumeUpdate(volumeLevel: Int) {}
        override fun onFitTestResult(leftStatus: Int, rightStatus: Int) {}
        override fun onPersonalAncResult(result: Int) {}
        override fun onPersonalAncAck(status: Int) {}
        override fun onPersonalAncStoredResult(exists: Boolean) {}
        override fun onAncModeUpdate(mode: Int) {}
        override fun onAncLevelUpdate(level: Int) {}
        override fun onEqPresetUpdate(preset: Int) {}
        override fun onFeatureUpdate(featureId: Int, value: Int) {}
        override fun onConnectedDevicesUpdate(devices: MutableList<RealmeProtocol.DeviceInfo>) {}
        override fun onAudioRoutingUpdate(routingDevices: MutableList<RealmeProtocol.DeviceInfo>) {}
        override fun onPreferredDeviceUpdate(mac: String?, isAuto: Boolean) {}
        override fun onDeviceRoutingChanged() {}
        override fun onFirmwareUpdate(version: String) {}
        override fun onSpatialTypeUpdate(type: Int) {}
        override fun onAncHoldCycleUpdate(mask: Int) {}
        override fun onKeyFunctionUpdate(dev: Int, act: Int, fn: Int) {}
        override fun onHighVolumeUpdate(enabled: Boolean) {}
        override fun onAutoPowerOffUpdate(minutes: Int) {}
        override fun onRawPacket(direction: String, hex: String) {}
    }

    @Test
    fun parseStream_batteryAndChargingTlv_decodesPercentAndChargingFlag() {
        var left = -1
        var right = -1
        var box = -1
        var chgL = -1
        var chgR = -1
        var chgB = -1
        val pkt = RealmeProtocol.makePacket(
            0x04,
            0x02,
            byteArrayOf(
                0x01, 0x03, // battery subtype, count = 3
                0x01, 90.toByte(), // Left 90%, not charging
                0x02, (0x80 or 80).toByte(), // Right 80%, charging bit set
                0x03, 100.toByte(), // Case 100%, not charging
            ),
        )
        RealmeProtocol.parseStream(pkt, pkt.size, object : StubListener() {
            override fun onBatteryUpdate(l: Int, r: Int, b: Int) {
                left = l; right = r; box = b
            }

            override fun onChargingUpdate(ls: Int, rs: Int, bs: Int) {
                chgL = ls; chgR = rs; chgB = bs
            }
        })
        assertEquals(90, left)
        assertEquals(80, right)
        assertEquals(100, box)
        assertEquals(0, chgL)
        assertEquals(1, chgR)
        assertEquals(0, chgB)
    }

    @Test
    fun parseStream_wearTlv_decodesLeftRightCaseStatus() {
        var wl = -1
        var wr = -1
        var wc = -1
        val pkt = RealmeProtocol.makePacket(
            0x04,
            0x02,
            byteArrayOf(0x02, 0x03, 0x01, 0x03, 0x02, 0x01, 0x03, 0x04),
        )
        RealmeProtocol.parseStream(pkt, pkt.size, object : StubListener() {
            override fun onWearStatusUpdate(leftStatus: Int, rightStatus: Int, boxStatus: Int) {
                wl = leftStatus; wr = rightStatus; wc = boxStatus
            }
        })
        assertEquals(3, wl) // in ear
        assertEquals(1, wr) // off ear
        assertEquals(4, wc) // case offline
    }

    @Test
    fun parseStream_fitAndPersonalAncResults_dispatchProperly() {
        var fitL = -1
        var fitR = -1
        var pAnc = -1
        val fitPkt = RealmeProtocol.makePacket(0x04, 0x02, byteArrayOf(0x04, 0x01, 0x00, 0x02, 0x01))
        RealmeProtocol.parseStream(fitPkt, fitPkt.size, object : StubListener() {
            override fun onFitTestResult(l: Int, r: Int) {
                fitL = l; fitR = r
            }
        })
        assertEquals(0, fitL)
        assertEquals(1, fitR)

        val ancPkt = RealmeProtocol.makePacket(0x04, 0x02, byteArrayOf(0x0B, 0x01))
        RealmeProtocol.parseStream(ancPkt, ancPkt.size, object : StubListener() {
            override fun onPersonalAncResult(result: Int) {
                pAnc = result
            }
        })
        assertEquals(1, pAnc)
    }

    @Test
    fun parseStream_multipointDevices_parsesMacReversedAndName() {
        val devicesOut = mutableListOf<RealmeProtocol.DeviceInfo>()
        // Reversed MAC bytes for 60:55:56:F9:98:FD -> FD 98 F9 56 55 60
        val nameBytes = "S24".toByteArray(Charsets.UTF_8)
        val payload = byteArrayOf(
            0x00, 0x01, // response: count = 1
            0xFD.toByte(), 0x98.toByte(), 0xF9.toByte(), 0x56, 0x55, 0x60,
            (3 + nameBytes.size).toByte(),
            0x01, // connected
            0x01, // isCurrent flag
            nameBytes.size.toByte(),
        ) + nameBytes

        val pkt = RealmeProtocol.makePacket(RealmeProtocol.OP_MULTI_CONNECT_INFO, 0x81, payload)
        RealmeProtocol.parseStream(pkt, pkt.size, object : StubListener() {
            override fun onConnectedDevicesUpdate(devices: MutableList<RealmeProtocol.DeviceInfo>) {
                devicesOut.addAll(devices)
            }
        })
        assertEquals(1, devicesOut.size)
        assertEquals("S24", devicesOut[0].name)
        assertEquals("60:55:56:F9:98:FD", devicesOut[0].getMacString())
        assertTrue(devicesOut[0].isConnected)
        assertTrue(devicesOut[0].isCurrent)
    }

    @Test
    fun parseStream_preferredHighVolumeAndAutoPowerOff_decodedAccurately() {
        var prefMac: String? = "init"
        var isAuto = false
        val prefPkt = RealmeProtocol.makePacket(RealmeProtocol.OP_PREFERRED_DEVICE, 0x81, byteArrayOf(0x00, 0x02, 0x00))
        RealmeProtocol.parseStream(prefPkt, prefPkt.size, object : StubListener() {
            override fun onPreferredDeviceUpdate(mac: String?, auto: Boolean) {
                prefMac = mac; isAuto = auto
            }
        })
        assertNull(prefMac)
        assertTrue(isAuto)

        var boost = false
        val volPkt = RealmeProtocol.makePacket(RealmeProtocol.OP_HIGH_VOLUME_QUERY, 0x81, byteArrayOf(0x00, 0x01))
        RealmeProtocol.parseStream(volPkt, volPkt.size, object : StubListener() {
            override fun onHighVolumeUpdate(enabled: Boolean) {
                boost = enabled
            }
        })
        assertTrue(boost)

        var mins = -1
        val sleepPkt = RealmeProtocol.makePacket(RealmeProtocol.OP_AUTO_POWER_OFF_QUERY, 0x81, byteArrayOf(0x00, 15))
        RealmeProtocol.parseStream(sleepPkt, sleepPkt.size, object : StubListener() {
            override fun onAutoPowerOffUpdate(minutes: Int) {
                mins = minutes
            }
        })
        assertEquals(15, mins)
    }

    @Test
    fun buildCommitHearingProfile_encodesBigEndianIdAndAllNodes() {
        val nodes = listOf(
            RealmeProtocol.HearingEnhanceNode(1, 1, -25),
            RealmeProtocol.HearingEnhanceNode(2, 6, 3),
        )
        val pkt = RealmeProtocol.buildCommitHearingProfile(0x01020304, nodes)
        assertEquals(9 + 2 + 2 * 3 + 4, pkt.size)
        assertEquals(RealmeProtocol.OP_HEARING_DETECTION, pkt[4].toInt() and 0xFF)
        assertEquals(0x01, pkt[9].toInt() and 0xFF)
        assertEquals(2, pkt[10].toInt() and 0xFF)
        assertEquals(0x01, pkt[pkt.size - 4].toInt() and 0xFF)
        assertEquals(0x04, pkt[pkt.size - 1].toInt() and 0xFF)
        assertFalse(RealmeProtocol.toHex(pkt, pkt.size).isEmpty())
    }
}
