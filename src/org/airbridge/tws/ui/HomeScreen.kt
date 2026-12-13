package org.airbridge.tws.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.airbridge.tws.BudsState
import org.airbridge.tws.R
import org.airbridge.tws.RealmeProtocol

@Composable
fun HomeScreen(
    state: AirBudsUiState,
    onReconnectOrPair: () -> Unit,
    onResync: () -> Unit,
    onAncMode: (Int) -> Unit,
    onOpenAllDevices: () -> Unit,
    onPlayHere: () -> Unit,
    onConnectDevice: (RealmeProtocol.DeviceInfo) -> Unit,
    onDisconnectDevice: (RealmeProtocol.DeviceInfo) -> Unit,
    onDeviceClick: (DeviceUiItem) -> Unit,
    onDeviceLongPress: (DeviceUiItem) -> Unit,
    onToggleInEar: (Boolean) -> Unit,
    onToggleCaseless: (Boolean) -> Unit,
    onToggleHelmetMode: (Boolean) -> Unit,
) {
    val palette = LocalAirBudsPalette.current
    val connected = state.connState == BudsState.ConnState.CONNECTED

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        // Hero Device Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 6.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.deviceName,
                    color = palette.textMain,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                val (statusLabel, statusColor) = when {
                    connected && state.inCaselessStandby -> "● Pocket Off Mode" to palette.warning
                    connected -> state.statusText to palette.success
                    state.connState == BudsState.ConnState.CONNECTING -> state.statusText to palette.primary
                    !state.hasBondedBuds -> "○ Not Paired" to palette.offline
                    else -> state.statusText to palette.offline
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = statusLabel,
                        color = statusColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    if (connected && state.codecName.isNotBlank() && state.codecName != "--") {
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(OneUiShapes.Chip)
                                .background(palette.primaryLight)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = state.codecName,
                                color = palette.primary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            if (connected) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(palette.cardBg)
                        .border(1.dp, palette.cardBorder, CircleShape)
                        .testTag("btn_resync")
                        .clickable(role = Role.Button, onClick = onResync),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_refresh),
                        contentDescription = "Re-sync earbuds",
                        tint = palette.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            } else {
                Button(
                    onClick = onReconnectOrPair,
                    shape = OneUiShapes.Chip,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = palette.onPrimary,
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("btn_reconnect"),
                ) {
                    Text(
                        text = if (state.hasBondedBuds) "Reconnect" else "Pair Buds",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // Battery & Wear Hero Card
        OneUiCard(contentPadding = PaddingValues(vertical = 14.dp, horizontal = 10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                val (leftLabel, leftTone) = formatWearLabel(state.wearLeft)
                BatteryColumn(
                    iconRes = R.drawable.ic_earbud_left,
                    percentText = if (state.batteryLeft >= 0) "${state.batteryLeft}%" else "--",
                    charging = state.chargingLeft,
                    statusText = leftLabel,
                    statusColor = wearToneColor(leftTone, palette),
                    modifier = Modifier.weight(1f),
                )

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(44.dp)
                        .background(palette.divider),
                )

                val caseOfflineZero = state.batteryCase == 0 && (state.wearCase == 4 || state.wearCase < 0)
                val caseConnected = state.wearCase >= 0 && (state.wearCase and 0x04) == 0
                BatteryColumn(
                    iconRes = R.drawable.ic_case,
                    percentText = if (state.batteryCase >= 0 && !caseOfflineZero) "${state.batteryCase}%" else "--",
                    charging = state.chargingCase,
                    statusText = if (caseConnected) "Active" else "Offline",
                    statusColor = if (caseConnected) palette.primary else palette.textDim,
                    modifier = Modifier.weight(1f),
                )

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(44.dp)
                        .background(palette.divider),
                )

                val (rightLabel, rightTone) = formatWearLabel(state.wearRight)
                BatteryColumn(
                    iconRes = R.drawable.ic_earbud_right,
                    percentText = if (state.batteryRight >= 0) "${state.batteryRight}%" else "--",
                    charging = state.chargingRight,
                    statusText = rightLabel,
                    statusColor = wearToneColor(rightTone, palette),
                    modifier = Modifier.weight(1f),
                )
            }

            AnimatedVisibility(visible = !state.batteryHealthStatus.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 8.dp, top = 12.dp)
                        .clip(OneUiShapes.Tile)
                        .background(palette.primaryLight)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_warning),
                        contentDescription = null,
                        tint = palette.warning,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = state.batteryHealthStatus.orEmpty(),
                        color = palette.textMain,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

        // Noise Control Card
        OneUiSectionHeader("Noise control")
        OneUiCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                AncCircleButton(
                    label = "Noise\ncancellation",
                    iconRes = R.drawable.ic_anc_circle_noise,
                    active = state.ancMode == 8,
                    onClick = { onAncMode(8) },
                    tag = "anc_on",
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                AncCircleButton(
                    label = "Off",
                    iconRes = R.drawable.ic_anc_circle_off,
                    active = state.ancMode == 1,
                    onClick = { onAncMode(1) },
                    tag = "anc_off",
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                AncCircleButton(
                    label = "Transparency",
                    iconRes = R.drawable.ic_anc_circle_trans,
                    active = state.ancMode == 2,
                    onClick = { onAncMode(2) },
                    tag = "anc_trans",
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
        }

        // Connected Devices Quick Card
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 6.dp),
        ) {
            Text(
                text = "Connected devices",
                color = palette.textDim,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(OneUiShapes.Tile)
                    .clickable(role = Role.Button, onClick = onOpenAllDevices)
                    .padding(horizontal = 10.dp),
            ) {
                Text(
                    text = "Manage all",
                    color = palette.primary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        OneUiCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            val activeCount = state.devices.count { it.isConnected || it.isPending }
            val maxShown = when {
                state.devices.isEmpty() -> 0
                state.devices.size > 2 && activeCount < 2 -> minOf(state.devices.size, 2)
                else -> minOf(state.devices.size, maxOf(2, minOf(3, activeCount)))
            }
            if (maxShown == 0) {
                Text(
                    text = "No paired devices found",
                    color = palette.textDim,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                val quickList = state.devices.take(maxShown)
                quickList.forEachIndexed { idx, dev ->
                    if (idx > 0) OneUiInsetDivider()
                    QuickDeviceRow(
                        dev = dev,
                        onRowClick = { onDeviceClick(dev) },
                        onRowLongPress = { onDeviceLongPress(dev) },
                        onActionClick = {
                            when {
                                dev.isLocal -> onPlayHere()
                                dev.isConnected -> onDisconnectDevice(dev.raw)
                                !dev.isPending -> onConnectDevice(dev.raw)
                            }
                        },
                    )
                }
            }
        }

        // Quick Wear Card
        OneUiSectionHeader("Quick wear")
        OneUiCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            OneUiSwitchRow(
                title = "In-ear detection",
                subtitle = "Auto play/pause on ear removal",
                iconRes = R.drawable.ic_wear_inear,
                checked = state.inEarDetection,
                onCheckedChange = onToggleInEar,
            )
            OneUiInsetDivider()
            val caselessAccent = when {
                state.inCaselessStandby -> palette.warning
                state.caselessOffMode -> palette.primary
                else -> null
            }
            val caselessSub = when {
                state.inCaselessStandby -> "Pocket Off Active • ANC Off & touch locked"
                state.caselessOffMode -> "Armed • Auto ANC Off & lock when both buds removed"
                else -> "Auto ANC Off & touch lock when removed; restores on wear"
            }
            OneUiSwitchRow(
                title = "Caseless / pocket off mode",
                subtitle = caselessSub,
                iconRes = R.drawable.ic_wear_caseless,
                checked = state.caselessOffMode,
                onCheckedChange = onToggleCaseless,
                accentOverride = caselessAccent,
                titleColorOverride = caselessAccent,
                subtitleColorOverride = caselessAccent,
            )
            OneUiInsetDivider()
            val rideAccent = if (state.isHelmetMode) palette.warning else null
            OneUiSwitchRow(
                title = "Ride / helmet mode",
                subtitle = if (state.isHelmetMode) {
                    "Ride Mode Active • Touch & in-ear sensors locked"
                } else {
                    "Locks touch & in-ear sensors to prevent accidental taps"
                },
                iconRes = R.drawable.ic_helmet,
                checked = state.isHelmetMode,
                onCheckedChange = onToggleHelmetMode,
                accentOverride = rideAccent,
                titleColorOverride = rideAccent,
                subtitleColorOverride = rideAccent,
            )
        }
    }
}

@Composable
private fun wearToneColor(tone: WearBadgeTone, palette: AirBudsPalette): Color = when (tone) {
    WearBadgeTone.SUCCESS -> palette.success
    WearBadgeTone.PRIMARY -> palette.primary
    WearBadgeTone.DIM -> palette.textDim
}

@Composable
private fun BatteryColumn(
    iconRes: Int,
    percentText: String,
    charging: Boolean,
    statusText: String,
    statusColor: Color,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAirBudsPalette.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.padding(vertical = 4.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.height(24.dp)) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = palette.textMain,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Box(contentAlignment = Alignment.Center, modifier = Modifier.height(26.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = percentText,
                    color = palette.textMain,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (charging) {
                    Spacer(Modifier.width(3.dp))
                    Icon(
                        painter = painterResource(R.drawable.ic_charging_bolt),
                        contentDescription = "Charging",
                        tint = palette.success,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Box(contentAlignment = Alignment.Center, modifier = Modifier.height(18.dp)) {
            Text(
                text = statusText,
                color = statusColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun AncCircleButton(
    label: String,
    iconRes: Int,
    active: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAirBudsPalette.current
    val circleBg by animateColorAsState(
        targetValue = if (active) palette.primary else palette.btnUnselected,
        animationSpec = tween(180),
        label = "ancCircle",
    )
    val iconTint by animateColorAsState(
        targetValue = if (active) palette.onPrimary else palette.textMain,
        animationSpec = tween(180),
        label = "ancIcon",
    )
    val labelTint by animateColorAsState(
        targetValue = if (active) palette.primary else palette.textDim,
        animationSpec = tween(180),
        label = "ancLabel",
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(OneUiShapes.Tile)
            .semantics {
                this.selected = active
                this.stateDescription = if (active) "On" else "Off"
            }
            .testTag(tag)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(50.dp)
                .clip(CircleShape)
                .background(circleBg),
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = label.replace('\n', ' '),
                tint = iconTint,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            color = labelTint,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            textAlign = TextAlign.Center,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickDeviceRow(
    dev: DeviceUiItem,
    onRowClick: () -> Unit,
    onRowLongPress: () -> Unit,
    onActionClick: () -> Unit,
) {
    val palette = LocalAirBudsPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 54.dp)
            .combinedClickable(onClick = onRowClick, onLongClick = onRowLongPress)
            .padding(horizontal = 16.dp, vertical = 9.dp),
    ) {
        Icon(
            painter = painterResource(dev.iconRes),
            contentDescription = null,
            tint = if (dev.isConnected || dev.isLocal) palette.primary else palette.textDim,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = dev.displayName,
                color = palette.textMain,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val (subText, subColor) = when {
                dev.isInCall -> "Call active • Current device" to palette.success
                dev.isLocalAudioPlaying -> "Playing audio • Current device" to palette.success
                dev.isLocal -> "Connected • Current device" to palette.info
                !dev.isAutoConnectAllowed -> "Manual-only • Auto-block" to palette.warning
                dev.isPending -> "Connecting..." to palette.primary
                dev.isConnected -> "Connected • Dual-connect active" to palette.info
                else -> "Offline • Paired history" to palette.textDim
            }
            Text(
                text = subText,
                color = subColor,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Spacer(Modifier.width(10.dp))

        val (btnLabel, btnBg, btnText) = when {
            dev.isLocal && dev.isLocalAudioPlaying -> Triple("Active", palette.btnUnselected, palette.success)
            dev.isLocal -> Triple("Play Here", palette.btnUnselected, palette.primary)
            dev.isConnected -> Triple("Disconnect", palette.btnUnselected, palette.textDim)
            dev.isPending -> Triple("Connecting", palette.btnUnselected, palette.textDim)
            else -> Triple("Connect", palette.primary, palette.onPrimary)
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .defaultMinSize(minWidth = 88.dp, minHeight = 48.dp)
                .clip(OneUiShapes.Chip)
                .clickable(enabled = !dev.isPending, role = Role.Button, onClick = onActionClick)
                .padding(vertical = 5.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .defaultMinSize(minWidth = 88.dp, minHeight = 36.dp)
                    .clip(OneUiShapes.Chip)
                    .background(btnBg)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Text(
                    text = btnLabel,
                    color = btnText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}
