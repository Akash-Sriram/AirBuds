package org.airbridge.tws.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.airbridge.tws.R

@Composable
fun MoreScreen(
    state: AirBudsUiState,
    onToggleSmartWearTrans: (Boolean) -> Unit,
    onToggleGameMode: (Boolean) -> Unit,
    onToggleAutoAnswer: (Boolean) -> Unit,
    onToggleRingBuds: () -> Unit,
    onOpenFitTest: () -> Unit,
    onOpenPersonalAnc: () -> Unit,
    onOpenPromptVolume: () -> Unit,
    onOpenAutoPowerOff: () -> Unit,
    onToggleShowNotification: (Boolean) -> Unit,
    onToggleSuppressGoogle: () -> Unit,
    onCheckUpdates: () -> Unit,
    onFactoryReset: () -> Unit,
    onOpenBatteryHistory: () -> Unit = {},
) {
    val palette = LocalAirBudsPalette.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        OneUiPageHeader("More & device")

        // Smart listening (1x3 equal-height tiles)
        OneUiSectionHeader("Smart listening")
        OneUiCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
            OneUiTileRow {
                OneUiGridTile(
                    title = "1-Bud Trans.",
                    subtitle = "Auto-switch",
                    iconRes = R.drawable.ic_wear_auto_trans,
                    selected = state.smartWearAutoTrans,
                    onClick = { onToggleSmartWearTrans(!state.smartWearAutoTrans) },
                    minHeight = 82.dp,
                    modifier = Modifier.weight(1f),
                )
                OneUiGridTile(
                    title = "Game Mode",
                    subtitle = "~45ms latency",
                    iconRes = R.drawable.ic_game_mode,
                    selected = state.gameMode,
                    onClick = { onToggleGameMode(!state.gameMode) },
                    minHeight = 82.dp,
                    modifier = Modifier.weight(1f),
                )
                OneUiGridTile(
                    title = "Auto-Answer",
                    subtitle = "Wear pickup",
                    iconRes = R.drawable.ic_call_auto_answer,
                    selected = state.autoAnswer,
                    onClick = { onToggleAutoAnswer(!state.autoAnswer) },
                    minHeight = 82.dp,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Tools & calibration (3-col equal-height quick tools + 2 picker rows)
        OneUiSectionHeader("Tools & calibration")
        OneUiCard(contentPadding = PaddingValues(vertical = 8.dp)) {
            OneUiTileRow(modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
                OneUiGridTile(
                    title = if (state.isRinging) "Stop Ring" else "Ring Buds",
                    subtitle = if (state.isRinging) "Playing" else "Locate",
                    iconRes = R.drawable.ic_ring,
                    selected = state.isRinging,
                    onClick = onToggleRingBuds,
                    minHeight = 82.dp,
                    tag = "tile_ring_buds",
                    modifier = Modifier.weight(1f),
                )
                OneUiGridTile(
                    title = "Fit Test",
                    subtitle = "Seal check",
                    iconRes = R.drawable.ic_fit_test,
                    selected = false,
                    variant = TileVariant.ACTION,
                    onClick = onOpenFitTest,
                    minHeight = 82.dp,
                    tag = "tile_fit_test",
                    modifier = Modifier.weight(1f),
                )
                OneUiGridTile(
                    title = "Personal ANC",
                    subtitle = if (state.personalAncStored) "Calibrated" else "Setup",
                    subtitleAccent = if (state.personalAncStored) palette.success else palette.textDim,
                    iconRes = R.drawable.ic_personal_anc,
                    selected = state.personalAncStored,
                    onClick = onOpenPersonalAnc,
                    minHeight = 82.dp,
                    tag = "tile_personal_anc",
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(6.dp))
            OneUiInsetDivider(startPadding = 16.dp)
            OneUiPickerRow(
                title = "Voice prompt volume",
                valueText = formatPromptVolume(state.promptVolume),
                iconRes = R.drawable.ic_prompt_volume,
                onClick = onOpenPromptVolume,
            )
            OneUiInsetDivider()
            OneUiPickerRow(
                title = "Auto power-off sleep timer",
                valueText = formatAutoPowerOff(state.autoPowerOffMinutes),
                iconRes = R.drawable.ic_sleep_timer,
                onClick = onOpenAutoPowerOff,
            )
        }

        // Notifications (1x2 equal-height tiles)
        OneUiSectionHeader("Notifications")
        OneUiCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
            val fastPairActive = state.notificationAccessGranted && state.suppressGooglePref
            val fastPairSub = when {
                !state.notificationAccessGranted -> "Grant access"
                fastPairActive -> "Blocking popups"
                else -> "Off"
            }
            OneUiTileRow(spacing = 10.dp) {
                OneUiGridTile(
                    title = "Battery card",
                    subtitle = if (state.showNotification) "Showing status" else "Hidden",
                    iconRes = R.drawable.ic_notif_card,
                    selected = state.showNotification,
                    onClick = { onToggleShowNotification(!state.showNotification) },
                    minHeight = 76.dp,
                    horizontalLayout = true,
                    modifier = Modifier.weight(1f),
                )
                OneUiGridTile(
                    title = "Hide Fast Pair",
                    subtitle = fastPairSub,
                    subtitleAccent = if (!state.notificationAccessGranted) palette.primary else null,
                    iconRes = R.drawable.ic_suppress_popup,
                    selected = fastPairActive,
                    onClick = onToggleSuppressGoogle,
                    minHeight = 76.dp,
                    horizontalLayout = true,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // About earbuds (2x2 spec grid + 1x2 symmetrical 48dp action buttons)
        OneUiSectionHeader("About earbuds")
        OneUiCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
            Row(modifier = Modifier.fillMaxWidth()) {
                SpecCell("Model", state.deviceName, Modifier.weight(1f))
                SpecCell("Firmware", state.firmwareVersion, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                SpecCell("MAC address", state.deviceAddress, Modifier.weight(1f))
                SpecCell("AirBuds app", state.appVersion, Modifier.weight(1f))
            }

            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(palette.divider),
            )
            OneUiPickerRow(
                title = "Battery drain history",
                valueText = "View last 50 connect, drop & sleep events",
                iconRes = R.drawable.ic_nav_diagnostics,
                onClick = onOpenBatteryHistory,
                modifier = Modifier.testTag("row_battery_history"),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(palette.divider),
            )
            Spacer(Modifier.height(12.dp))

            OneUiTileRow(spacing = 10.dp) {
                val shape = OneUiShapes.Tile
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(shape)
                        .background(palette.cardInner, shape)
                        .border(1.dp, palette.cardBorder, shape)
                        .testTag("btn_check_update")
                        .clickable(role = Role.Button, onClick = onCheckUpdates)
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_update),
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Check updates",
                        color = palette.primary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(shape)
                        .background(palette.cardInner, shape)
                        .border(1.dp, palette.cardBorder, shape)
                        .testTag("btn_factory_reset")
                        .clickable(role = Role.Button, onClick = onFactoryReset)
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_factory_reset),
                        contentDescription = null,
                        tint = palette.destructive,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Factory reset",
                        color = palette.destructive,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun SpecCell(label: String, value: String, modifier: Modifier = Modifier) {
    val palette = LocalAirBudsPalette.current
    Column(modifier = modifier.padding(horizontal = 4.dp)) {
        Text(
            text = label,
            color = palette.textDim,
            fontSize = 11.sp,
        )
        Text(
            text = value,
            color = palette.textMain,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}
