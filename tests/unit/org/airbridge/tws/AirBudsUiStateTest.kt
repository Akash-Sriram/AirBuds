package org.airbridge.tws

import org.airbridge.tws.ui.WearBadgeTone
import org.airbridge.tws.ui.formatAncLevelName
import org.airbridge.tws.ui.formatAutoPowerOff
import org.airbridge.tws.ui.formatPromptVolume
import org.airbridge.tws.ui.formatWearLabel
import org.airbridge.tws.ui.gestureOptionName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AirBudsUiStateTest {

    @Test
    fun formatters_returnExpectedOneUiLabels() {
        assertEquals("Smart", formatAncLevelName(0x10))
        assertEquals("Max", formatAncLevelName(0x04))
        assertEquals("Moderate", formatAncLevelName(0x03))
        assertEquals("Mild", formatAncLevelName(0x02))

        assertEquals("Mute", formatPromptVolume(0))
        assertEquals("High", formatPromptVolume(3))
        assertEquals("Default", formatPromptVolume(-1))

        assertEquals("Never", formatAutoPowerOff(0))
        assertEquals("20m", formatAutoPowerOff(20))

        assertEquals("Play / Pause", gestureOptionName(1))
        assertEquals("Noise Control (ANC)", gestureOptionName(8))
        assertEquals("None (Disabled)", gestureOptionName(999))
    }

    @Test
    fun wearLabel_mapsHardwareStatusCodes() {
        assertEquals("● In Ear" to WearBadgeTone.SUCCESS, formatWearLabel(3))
        assertEquals("● In Ear" to WearBadgeTone.SUCCESS, formatWearLabel(7))
        assertEquals("Off Ear" to WearBadgeTone.PRIMARY, formatWearLabel(1))
        assertEquals("In Case" to WearBadgeTone.DIM, formatWearLabel(0))
        assertEquals("Offline" to WearBadgeTone.DIM, formatWearLabel(4))
        assertEquals("Offline" to WearBadgeTone.DIM, formatWearLabel(-1))
    }

    @Test
    fun gesturesUnlocked_lockedUnderHelmetOrPocketOff() {
        val clean = org.airbridge.tws.ui.AirBudsUiState(isHelmetMode = false, inCaselessStandby = false)
        assertTrue(clean.gesturesUnlocked)

        val helmet = org.airbridge.tws.ui.AirBudsUiState(isHelmetMode = true, inCaselessStandby = false)
        assertFalse(helmet.gesturesUnlocked)

        val pocketOff = org.airbridge.tws.ui.AirBudsUiState(isHelmetMode = false, inCaselessStandby = true)
        assertFalse(pocketOff.gesturesUnlocked)
    }

    @Test
    fun bothInEar_requiresBothLeftAndRightSeated() {
        assertTrue(org.airbridge.tws.ui.AirBudsUiState(wearLeft = 3, wearRight = 7).bothInEar)
        assertFalse(org.airbridge.tws.ui.AirBudsUiState(wearLeft = 3, wearRight = 1).bothInEar)
        assertFalse(org.airbridge.tws.ui.AirBudsUiState(wearLeft = 0, wearRight = 0).bothInEar)
    }

    @Test
    fun budsState_copyFrom_copiesAllFieldsAndEqBandsSafely() {
        val src = BudsState().apply {
            connState = BudsState.ConnState.CONNECTED
            batteryLeft = 85
            ancMode = 2
            eqPreset = 4
            eqBands[0] = 3
            eqBands[5] = -2
            caselessOffMode = true
            highVolumeBoost = true
            autoPowerOffMinutes = 15
        }
        val dst = BudsState()
        dst.copyFrom(src)
        src.eqBands[0] = 0

        assertEquals(BudsState.ConnState.CONNECTED, dst.connState)
        assertEquals(85, dst.batteryLeft)
        assertEquals(2, dst.ancMode)
        assertEquals(4, dst.eqPreset)
        assertEquals(3, dst.eqBands[0])
        assertEquals(-2, dst.eqBands[5])
        assertTrue(dst.caselessOffMode)
        assertTrue(dst.highVolumeBoost)
        assertEquals(15, dst.autoPowerOffMinutes)
    }

    @Test
    fun appendBatteryLogEntry_formatsAndCapsToMaxEntries() {
        var log = ""
        log = BudsService.appendBatteryLogEntry(log, 1000L, "CONN", 100, 100, 0, 8, 3)
        log = BudsService.appendBatteryLogEntry(log, 2000L, "BAT", 100, 90, 0, 8, 3)
        log = BudsService.appendBatteryLogEntry(log, 3000L, "BAT", 90, 90, 0, 8, 3)
        log = BudsService.appendBatteryLogEntry(log, 4000L, "DISC", 90, 90, 0, 8, 3)

        val lines = log.split("\n")
        assertEquals(3, lines.size)
        assertEquals("2000|BAT|100|90|0|8", lines[0])
        assertEquals("3000|BAT|90|90|0|8", lines[1])
        assertEquals("4000|DISC|90|90|0|8", lines[2])
    }
}
