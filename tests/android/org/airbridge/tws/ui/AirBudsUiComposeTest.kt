package org.airbridge.tws.ui

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlin.math.abs
import org.airbridge.tws.BudsState
import org.airbridge.tws.R
import org.airbridge.tws.RealmeProtocol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AirBudsUiComposeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleState(
        ancMode: Int = 8,
        windNoise: Boolean = true,
        vocalEnhance: Boolean = false,
        eqPreset: Int = 2,
        dynamicBass: Boolean = false,
        helmetMode: Boolean = false,
        isRinging: Boolean = false,
    ): AirBudsUiState {
        val localDev = RealmeProtocol.DeviceInfo("Galaxy S24", byteArrayOf(1, 2, 3, 4, 5, 6), 0, 1, 1)
        val remoteDev = RealmeProtocol.DeviceInfo("Office Laptop", byteArrayOf(6, 5, 4, 3, 2, 1), 1, 0, 0)
        return AirBudsUiState(
            connState = BudsState.ConnState.CONNECTED,
            batteryLeft = 90,
            batteryCase = 80,
            batteryRight = 85,
            wearLeft = 3,
            wearRight = 3,
            wearCase = 0,
            codecName = "AAC",
            ancMode = ancMode,
            ancLevel = 0x10,
            windNoiseReduction = windNoise,
            vocalEnhancement = vocalEnhance,
            eqPreset = eqPreset,
            dynamicBass = dynamicBass,
            isHelmetMode = helmetMode,
            isRinging = isRinging,
            devices = listOf(
                DeviceUiItem(localDev, "This Phone", "06:05:04:03:02:01", R.drawable.ic_device_phone, true, true, false, true, false, false),
                DeviceUiItem(remoteDev, "Office Laptop", "01:02:03:04:05:06", R.drawable.ic_device_laptop, false, false, false, true, false, false),
            ),
        )
    }

    @Test
    fun homeScreen_ancButtons_haveEqualBoundsAndReactToSelection() {
        var clickedMode = -1
        composeRule.setContent {
            AirBudsTheme {
                HomeScreen(
                    state = sampleState(ancMode = 8),
                    onReconnectOrPair = {},
                    onResync = {},
                    onAncMode = { clickedMode = it },
                    onOpenAllDevices = {},
                    onPlayHere = {},
                    onConnectDevice = {},
                    onDisconnectDevice = {},
                    onDeviceClick = {},
                    onDeviceLongPress = {},
                    onToggleInEar = {},
                    onToggleCaseless = {},
                    onToggleHelmetMode = {},
                )
            }
        }

        val anc = composeRule.onNodeWithTag("anc_on")
        val off = composeRule.onNodeWithTag("anc_off")
        val trans = composeRule.onNodeWithTag("anc_trans")

        anc.assertIsSelected()
        off.assertIsNotSelected()
        trans.assertIsNotSelected()

        anc.assertHeightIsAtLeast(48.dp)
        off.assertHeightIsAtLeast(48.dp)
        trans.assertHeightIsAtLeast(48.dp)

        val bAnc = anc.getUnclippedBoundsInRoot()
        val bOff = off.getUnclippedBoundsInRoot()
        val bTrans = trans.getUnclippedBoundsInRoot()
        assertTrue(abs(bAnc.top.value - bOff.top.value) < 2f)
        assertTrue(abs(bAnc.top.value - bTrans.top.value) < 2f)
        assertTrue(abs((bAnc.bottom - bAnc.top).value - (bOff.bottom - bOff.top).value) < 2f)
        assertTrue(abs((bAnc.bottom - bAnc.top).value - (bTrans.bottom - bTrans.top).value) < 2f)

        off.performClick()
        assertEquals(1, clickedMode)
    }

    @Test
    fun soundScreen_tilesHaveEqualRowHeightsAndToggleStates() {
        var windToggled = false
        composeRule.setContent {
            AirBudsTheme {
                SoundScreen(
                    state = sampleState(windNoise = true, vocalEnhance = false, eqPreset = 4, dynamicBass = true),
                    onOpenAncLevel = {},
                    onToggleWindNoise = { windToggled = it },
                    onToggleVocalEnhance = {},
                    onSelectEqPreset = {},
                    onApplyCustomEq = {},
                    onResetCustomEq = {},
                    onToggleSpatialAudio = {},
                    onToggleHiRes = {},
                    onToggleDynamicBass = {},
                    onDynamicBassLevel = {},
                    onToggleVolBoost = {},
                    onOpenGoldenHearingTest = {},
                    onToggleGoldenSound = {},
                )
            }
        }

        val bLevel = composeRule.onNodeWithTag("ANC Level").getUnclippedBoundsInRoot()
        val bWind = composeRule.onNodeWithTag("Wind Noise").getUnclippedBoundsInRoot()
        val bVoices = composeRule.onNodeWithTag("Voices").getUnclippedBoundsInRoot()
        assertTrue(abs((bLevel.bottom - bLevel.top).value - (bWind.bottom - bWind.top).value) < 2f)
        assertTrue(abs((bWind.bottom - bWind.top).value - (bVoices.bottom - bVoices.top).value) < 2f)

        composeRule.onNodeWithTag("Wind Noise").assertIsSelected().performClick()
        assertEquals(false, windToggled)
        composeRule.onNodeWithTag("Voices").assertIsNotSelected()

        // Equalizer 2x2 uniform row heights
        val bSerenade = composeRule.onNodeWithTag("Serenade").getUnclippedBoundsInRoot()
        val bOriginal = composeRule.onNodeWithTag("Original").getUnclippedBoundsInRoot()
        assertTrue(abs((bSerenade.bottom - bSerenade.top).value - (bOriginal.bottom - bOriginal.top).value) < 2f)

        // Audio enhancements 2x2 uniform row heights
        val bSpatial = composeRule.onNodeWithTag("Spatial Audio").getUnclippedBoundsInRoot()
        val bHires = composeRule.onNodeWithTag("High-res LHDC").getUnclippedBoundsInRoot()
        assertTrue(abs((bSpatial.bottom - bSpatial.top).value - (bHires.bottom - bHires.top).value) < 2f)

        composeRule.onNodeWithText("Reset Flat").performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("Apply Curve").performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("Dynamic Bass level").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun gesturesScreen_preservesSelectedEarAcrossRotationAndMatchesCyclingHeight() {
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent {
            AirBudsTheme {
                GesturesScreen(
                    state = sampleState(helmetMode = true),
                    onPickGesture = { _, _, _ -> },
                    onToggleCycleBit = {},
                )
            }
        }

        composeRule.onNodeWithText("Touch controls locked by Ride / Helmet Mode.").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_left_earbud").assertIsSelected()
        composeRule.onNodeWithTag("tab_right_earbud").performClick()
        composeRule.onNodeWithTag("tab_right_earbud").assertIsSelected()

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithTag("tab_right_earbud").assertIsSelected()

        val c1 = composeRule.onNodeWithTag("cycle_anc").getUnclippedBoundsInRoot()
        val c2 = composeRule.onNodeWithTag("cycle_trans").getUnclippedBoundsInRoot()
        val c3 = composeRule.onNodeWithTag("cycle_off").getUnclippedBoundsInRoot()
        assertTrue(abs((c1.bottom - c1.top).value - (c2.bottom - c2.top).value) < 2f)
        assertTrue(abs((c2.bottom - c2.top).value - (c3.bottom - c3.top).value) < 2f)
    }

    @Test
    fun moreScreen_toolsAndAboutButtonsHaveIdenticalRowHeights() {
        composeRule.setContent {
            AirBudsTheme {
                MoreScreen(
                    state = sampleState(isRinging = true),
                    onToggleSmartWearTrans = {},
                    onToggleGameMode = {},
                    onToggleAutoAnswer = {},
                    onToggleRingBuds = {},
                    onOpenFitTest = {},
                    onOpenPersonalAnc = {},
                    onOpenPromptVolume = {},
                    onOpenAutoPowerOff = {},
                    onToggleShowNotification = {},
                    onToggleSuppressGoogle = {},
                    onCheckUpdates = {},
                    onFactoryReset = {},
                )
            }
        }

        val bRing = composeRule.onNodeWithTag("tile_ring_buds").getUnclippedBoundsInRoot()
        val bFit = composeRule.onNodeWithTag("tile_fit_test").getUnclippedBoundsInRoot()
        val bAnc = composeRule.onNodeWithTag("tile_personal_anc").getUnclippedBoundsInRoot()
        assertTrue(abs((bRing.bottom - bRing.top).value - (bFit.bottom - bFit.top).value) < 2f)
        assertTrue(abs((bFit.bottom - bFit.top).value - (bAnc.bottom - bAnc.top).value) < 2f)

        composeRule.onNodeWithTag("tile_ring_buds").assertIsSelected()

        val bUpdate = composeRule.onNodeWithTag("btn_check_update").getUnclippedBoundsInRoot()
        val bReset = composeRule.onNodeWithTag("btn_factory_reset").getUnclippedBoundsInRoot()
        assertTrue(abs((bUpdate.right - bUpdate.left).value - (bReset.right - bReset.left).value) < 2f)
        assertTrue(abs((bUpdate.bottom - bUpdate.top).value - (bReset.bottom - bReset.top).value) < 2f)

        val bBatteryCard = composeRule.onNodeWithTag("Battery card").getUnclippedBoundsInRoot()
        val bFastPair = composeRule.onNodeWithTag("Hide Fast Pair").getUnclippedBoundsInRoot()
        assertTrue(abs((bBatteryCard.bottom - bBatteryCard.top).value - (bFastPair.bottom - bFastPair.top).value) < 2f)
        composeRule.onNodeWithTag("Battery card").assertIsSelected()
        composeRule.onNodeWithTag("Hide Fast Pair").assertIsNotSelected()
    }

    @Test
    fun allDevicesScreen_groupsActiveAndHistoryCleanly() {
        composeRule.setContent {
            AirBudsTheme {
                AllDevicesScreen(
                    state = sampleState(),
                    onBack = {},
                    onRefresh = {},
                    onToggleMultiDevice = {},
                    onDeviceClick = {},
                    onDeviceLongPress = {},
                )
            }
        }
        composeRule.onNodeWithText("ACTIVE CONNECTIONS (1)").assertIsDisplayed()
        composeRule.onNodeWithText("PAIRED HISTORY (1)").assertIsDisplayed()
        composeRule.onNodeWithText("This Phone").assertIsDisplayed()
        composeRule.onNodeWithText("Office Laptop").assertIsDisplayed()
    }

    @Test
    fun goldenHearingDialog_survivesRotationMidTest() {
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent {
            AirBudsTheme {
                GoldenHearingTestDialog(
                    onPlayTone = { _, _, _ -> },
                    onPauseTone = {},
                    onCommitProfile = {},
                    onStopDetection = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Golden Sound (1/12)").assertIsDisplayed()
        composeRule.onNodeWithText("I Hear It").performClick()
        composeRule.onNodeWithText("Golden Sound (2/12)").assertIsDisplayed()

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithText("Golden Sound (2/12)").assertIsDisplayed()
    }

    @Test
    fun batteryHistoryDialog_rendersEntriesAndClearButton() {
        var cleared = false
        composeRule.setContent {
            AirBudsTheme {
                BatteryHistoryDialog(
                    entries = listOf(
                        "1797650000000|BAT|90|100|0|8",
                        "1797640000000|CONN|100|100|0|8",
                    ),
                    onClear = { cleared = true },
                    onDismiss = {},
                )
            }
        }
        composeRule.onNodeWithText("Battery drain history").assertIsDisplayed()
        composeRule.onNodeWithText("L: 90%   R: 100%   Case: --").assertIsDisplayed()
        composeRule.onNodeWithText("Clear").performClick()
        assertTrue(cleared)
    }

    @Test
    fun fitTestDialog_rerunStaysTestingUntilFreshResult() {
        val stateHolder = androidx.compose.runtime.mutableStateOf(
            sampleState().copy(fitTestLeft = 2, fitTestRight = 2),
        )
        composeRule.setContent {
            AirBudsTheme {
                FitTestDialog(
                    state = stateHolder.value,
                    onStartFitTest = {},
                    onStopFitTest = {},
                    onDismiss = {},
                )
            }
        }
        composeRule.onNodeWithText("Test Again").performClick()
        // Must stay in "Testing..." even though stale (2, 2) result is still in state
        composeRule.onNodeWithText("Testing...").assertIsDisplayed()

        // Simulate BudsService reset -> fresh hardware result (1 = Good Seal on RMA2503)
        composeRule.runOnIdle {
            stateHolder.value = stateHolder.value.copy(fitTestLeft = -1, fitTestRight = -1)
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            stateHolder.value = stateHolder.value.copy(fitTestLeft = 1, fitTestRight = 1)
        }
        composeRule.onNodeWithText("Left: Good Seal").assertIsDisplayed()
        composeRule.onNodeWithText("Right: Good Seal").assertIsDisplayed()
    }

    @Test
    fun fitTestDialog_notInEarStatus_showsPutInEarPrompt() {
        composeRule.setContent {
            AirBudsTheme {
                FitTestDialog(
                    state = sampleState().copy(fitTestLeft = 4, fitTestRight = 4),
                    onStartFitTest = {},
                    onStopFitTest = {},
                    onDismiss = {},
                )
            }
        }
        composeRule.onNodeWithText("Put both earbuds firmly in your ears to run the fit test.").assertIsDisplayed()
        composeRule.onNodeWithText("Left: Not in ear").assertIsDisplayed()
        composeRule.onNodeWithText("Right: Not in ear").assertIsDisplayed()
    }
}
