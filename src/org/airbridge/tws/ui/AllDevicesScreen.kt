package org.airbridge.tws.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.airbridge.tws.R

@Composable
fun AllDevicesScreen(
    state: AirBudsUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onToggleMultiDevice: (Boolean) -> Unit,
    onDeviceClick: (DeviceUiItem) -> Unit,
    onDeviceLongPress: (DeviceUiItem) -> Unit,
) {
    val palette = LocalAirBudsPalette.current

    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        // Header with Back + Refresh
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onBack),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_back),
                    contentDescription = "Back",
                    tint = palette.textMain,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = "Connected devices",
                color = palette.textMain,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 4.dp),
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(palette.cardBg)
                    .border(1.dp, palette.cardBorder, CircleShape)
                    .clickable(role = Role.Button, onClick = onRefresh),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_refresh),
                    contentDescription = "Refresh device list",
                    tint = palette.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        HorizontalDivider(thickness = 1.dp, color = palette.divider)
        Spacer(Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            OneUiCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                OneUiSwitchRow(
                    title = "Dual / triple-device connection",
                    subtitle = "Stay connected to up to 3 paired devices at once",
                    iconRes = R.drawable.ic_nav_devices,
                    checked = state.dualDeviceEnabled,
                    onCheckedChange = onToggleMultiDevice,
                )
            }

            val connected = state.devices.filter { it.isConnected || it.isPending }
            val history = state.devices.filter { !it.isConnected && !it.isPending }

            if (state.devices.isEmpty()) {
                OneUiCard(contentPadding = PaddingValues(20.dp)) {
                    Text(
                        text = "No paired devices found. Connect earbuds first and tap Refresh.",
                        color = palette.textDim,
                        fontSize = 13.sp,
                    )
                }
            } else {
                if (connected.isNotEmpty()) {
                    OneUiSectionHeader("ACTIVE CONNECTIONS (${connected.size})")
                    OneUiCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                        connected.forEachIndexed { idx, dev ->
                            if (idx > 0) OneUiInsetDivider()
                            AllDeviceRow(
                                dev = dev,
                                onClick = { onDeviceClick(dev) },
                                onLongClick = { onDeviceLongPress(dev) },
                            )
                        }
                    }
                }

                if (history.isNotEmpty()) {
                    OneUiSectionHeader("PAIRED HISTORY (${history.size})")
                    OneUiCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                        history.forEachIndexed { idx, dev ->
                            if (idx > 0) OneUiInsetDivider()
                            AllDeviceRow(
                                dev = dev,
                                onClick = { onDeviceClick(dev) },
                                onLongClick = { onDeviceLongPress(dev) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AllDeviceRow(
    dev: DeviceUiItem,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val palette = LocalAirBudsPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 58.dp)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Icon(
            painter = painterResource(dev.iconRes),
            contentDescription = null,
            tint = if (dev.isConnected || dev.isLocal) palette.primary else palette.textDim,
            modifier = Modifier.size(26.dp),
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = dev.displayName,
                color = palette.textMain,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val shield = !dev.isLocal && !dev.isAutoConnectAllowed
            val (subText, subColor) = when {
                dev.isInCall -> "This phone • Phone Call" to palette.success
                dev.isLocalAudioPlaying -> "This phone • Playing Audio" to palette.success
                dev.isLocal -> "This phone • Idle" to palette.textDim
                dev.isPending -> "Connecting • ${dev.mac}" to palette.primary
                shield -> "Shield active • ${dev.mac}" to palette.warning
                dev.isConnected -> "Connected • ${dev.mac}" to palette.info
                else -> "Paired device • ${dev.mac}" to palette.textDim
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
        Spacer(Modifier.width(8.dp))

        val (badgeText, badgeColor) = when {
            dev.isInCall -> "● In Call" to palette.success
            dev.isLocalAudioPlaying -> "● Active Audio" to palette.success
            dev.isLocal -> "Connected" to palette.info
            dev.isPending -> "Connecting..." to palette.primary
            dev.isConnected -> "Connected" to palette.info
            else -> "Not connected" to palette.offline
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(palette.cardInner)
                .border(1.dp, palette.cardBorder, RoundedCornerShape(999.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(
                text = badgeText,
                color = badgeColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}
