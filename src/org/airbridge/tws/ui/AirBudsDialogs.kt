package org.airbridge.tws.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.airbridge.tws.R
import org.airbridge.tws.RealmeProtocol

sealed interface ActiveDialog {
    data object AncLevel : ActiveDialog
    data class GesturePicker(val ear: Int, val action: Int, val title: String) : ActiveDialog
    data object PromptVolume : ActiveDialog
    data object AutoPowerOff : ActiveDialog
    data object FactoryReset : ActiveDialog
    data object RingConfirm : ActiveDialog
    data object PairingHelper : ActiveDialog
    data object FitTest : ActiveDialog
    data object PersonalAnc : ActiveDialog
    data object WearBothEarbuds : ActiveDialog
    data object GoldenHearingTest : ActiveDialog
    data object BatteryHistory : ActiveDialog
    data class DeviceAction(val device: DeviceUiItem) : ActiveDialog
    data class RemoveDevice(val device: DeviceUiItem) : ActiveDialog
}

@Composable
fun AncLevelDialog(
    currentLevel: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalAirBudsPalette.current
    val options = listOf(
        Triple(0x10, "Smart", "Adapts strength automatically to surroundings"),
        Triple(0x04, "Max", "Strongest isolation for commuting & transit"),
        Triple(0x03, "Moderate", "Balanced noise cancellation for offices"),
        Triple(0x02, "Mild", "Gentle reduction for quiet rooms"),
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.cardBg,
        title = {
            Text(
                text = "Noise cancellation level",
                color = palette.textMain,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                options.forEach { (lvl, label, desc) ->
                    val active = lvl == currentLevel
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) palette.primaryLight else palette.cardInner)
                            .clickable(role = Role.RadioButton) {
                                onSelect(lvl)
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = label,
                                color = if (active) palette.primary else palette.textMain,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = desc,
                                color = palette.textDim,
                                fontSize = 11.sp,
                            )
                        }
                        Icon(
                            painter = painterResource(
                                if (active) R.drawable.ic_radio_checked else R.drawable.ic_radio_unchecked,
                            ),
                            contentDescription = null,
                            tint = if (active) palette.primary else palette.textDim,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = palette.primary)
            }
        },
    )
}

@Composable
fun GesturePickerDialog(
    ear: Int,
    action: Int,
    actionTitle: String,
    state: AirBudsUiState,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalAirBudsPalette.current
    val currentFn = when {
        ear == 1 && action == 1 -> state.gestureLeftSingle
        ear == 1 && action == 2 -> state.gestureLeftDouble
        ear == 1 && action == 3 -> state.gestureLeftTriple
        ear == 1 && action == 4 -> state.gestureLeftHold
        ear == 2 && action == 1 -> state.gestureRightSingle
        ear == 2 && action == 2 -> state.gestureRightDouble
        ear == 2 && action == 3 -> state.gestureRightTriple
        else -> state.gestureRightHold
    }
    val earLabel = if (ear == 1) "Left Earbud" else "Right Earbud"

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.cardBg,
        title = {
            Text(
                text = "$earLabel • $actionTitle",
                color = palette.textMain,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                GESTURE_OPTIONS.forEach { opt ->
                    val active = opt.id == currentFn
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) palette.primaryLight else Color.Transparent)
                            .clickable(role = Role.RadioButton) {
                                onSelect(opt.id)
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = opt.name,
                            color = if (active) palette.primary else palette.textMain,
                            fontSize = 14.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            painter = painterResource(
                                if (active) R.drawable.ic_radio_checked else R.drawable.ic_radio_unchecked,
                            ),
                            contentDescription = null,
                            tint = if (active) palette.primary else palette.textDim,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.textDim)
            }
        },
    )
}

@Composable
fun SingleChoiceOptionDialog(
    title: String,
    options: List<Pair<Int, String>>,
    selectedValue: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalAirBudsPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.cardBg,
        title = {
            Text(text = title, color = palette.textMain, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                options.forEach { (value, label) ->
                    val active = value == selectedValue
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) palette.primaryLight else Color.Transparent)
                            .clickable(role = Role.RadioButton) {
                                onSelect(value)
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = label,
                            color = if (active) palette.primary else palette.textMain,
                            fontSize = 14.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            painter = painterResource(
                                if (active) R.drawable.ic_radio_checked else R.drawable.ic_radio_unchecked,
                            ),
                            contentDescription = null,
                            tint = if (active) palette.primary else palette.textDim,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.textDim)
            }
        },
    )
}

@Composable
fun DeviceActionDialog(
    dev: DeviceUiItem,
    onPlayHere: () -> Unit,
    onLockPriority: () -> Unit,
    onAutoRouting: () -> Unit,
    onConnectRemote: () -> Unit,
    onDisconnect: () -> Unit,
    onToggleAutoConnect: (Boolean) -> Unit,
    onRemoveOrUnpair: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalAirBudsPalette.current
    var autoAllowed by rememberSaveable(dev.mac) { mutableStateOf(dev.isAutoConnectAllowed) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.cardBg,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(dev.iconRes),
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(26.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = dev.displayName,
                        color = palette.textMain,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = dev.mac,
                        color = palette.textDim,
                        fontSize = 11.sp,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                val (badgeLabel, badgeCol) = when {
                    dev.isInCall -> "● In Call" to palette.success
                    dev.isLocalAudioPlaying -> "● Active Audio" to palette.success
                    dev.isLocal -> "Connected" to palette.info
                    dev.isPending -> "Connecting..." to palette.primary
                    dev.isConnected -> "Connected" to palette.info
                    else -> "Not connected" to palette.offline
                }
                Text(
                    text = badgeLabel,
                    color = badgeCol,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 10.dp),
                )

                if (dev.isLocal) {
                    DialogActionRow("Play audio on this phone", R.drawable.ic_audio_switch) {
                        onDismiss()
                        onPlayHere()
                    }
                    DialogActionRow("Lock audio priority to this phone", R.drawable.ic_nav_devices) {
                        onDismiss()
                        onLockPriority()
                    }
                    DialogActionRow("Enable automatic audio routing", R.drawable.ic_refresh) {
                        onDismiss()
                        onAutoRouting()
                    }
                    DialogActionRow("Disconnect earbuds from this phone", R.drawable.ic_disconnect) {
                        onDismiss()
                        onDisconnect()
                    }
                    DialogActionRow(
                        label = "Unpair / forget earbuds",
                        iconRes = R.drawable.ic_delete,
                        destructive = true,
                    ) {
                        onDismiss()
                        onRemoveOrUnpair()
                    }
                } else {
                    if (dev.isConnected) {
                        DialogActionRow("Lock audio priority to ${dev.displayName}", R.drawable.ic_audio_switch) {
                            onDismiss()
                            onLockPriority()
                        }
                        DialogActionRow("Disconnect ${dev.displayName}", R.drawable.ic_disconnect) {
                            onDismiss()
                            onDisconnect()
                        }
                    } else {
                        DialogActionRow(
                            label = if (dev.isPending) "Connecting..." else "Connect ${dev.displayName}",
                            iconRes = R.drawable.ic_nav_devices,
                            enabled = !dev.isPending,
                        ) {
                            onDismiss()
                            onConnectRemote()
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .clickable {
                                val next = !autoAllowed
                                autoAllowed = next
                                onToggleAutoConnect(next)
                            }
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Allow auto-connect",
                                color = palette.textMain,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (autoAllowed) "Earbuds may auto-switch here" else "Shield active (manual only)",
                                color = if (autoAllowed) palette.textDim else palette.warning,
                                fontSize = 11.sp,
                            )
                        }
                        Switch(
                            checked = autoAllowed,
                            onCheckedChange = {
                                autoAllowed = it
                                onToggleAutoConnect(it)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = palette.onPrimary,
                                checkedTrackColor = palette.primary,
                            ),
                        )
                    }

                    DialogActionRow(
                        label = "Remove from paired history",
                        iconRes = R.drawable.ic_delete,
                        destructive = true,
                    ) {
                        onDismiss()
                        onRemoveOrUnpair()
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = palette.primary)
            }
        },
    )
}

@Composable
private fun DialogActionRow(
    label: String,
    iconRes: Int,
    destructive: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val palette = LocalAirBudsPalette.current
    val tint = if (destructive) palette.destructive else palette.textMain
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = if (destructive) palette.destructive else palette.primary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
fun FitTestDialog(
    state: AirBudsUiState,
    onStartFitTest: () -> Unit,
    onStopFitTest: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalAirBudsPalette.current
    var running by rememberSaveable { mutableStateOf(false) }
    var sawReset by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(running, sawReset, state.fitTestLeft, state.fitTestRight) {
        if (!running) return@LaunchedEffect
        if (state.fitTestLeft == -1 && state.fitTestRight == -1) {
            sawReset = true
        } else if (sawReset && (state.fitTestLeft != -1 || state.fitTestRight != -1)) {
            running = false
            sawReset = false
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            if (running) onStopFitTest()
        }
    }

    AlertDialog(
        onDismissRequest = {
            if (running) onStopFitTest()
            onDismiss()
        },
        containerColor = palette.cardBg,
        title = {
            Text("Earbud Fit Test", color = palette.textMain, fontWeight = FontWeight.Bold)
        },
        text = {
            Column {
                val statusMsg: String
                val statusCol: Color
                when {
                    running -> {
                        statusMsg = "Playing reference test tone in both ears..."
                        statusCol = palette.textMain
                    }
                    state.fitTestLeft != -1 || state.fitTestRight != -1 -> {
                        val allGood = state.fitTestLeft == 1 && state.fitTestRight == 1
                        val anyNotWorn = state.fitTestLeft == 4 || state.fitTestRight == 4
                        statusMsg = when {
                            allGood -> "Good acoustic seal detected in both ears!"
                            anyNotWorn -> "Put both earbuds firmly in your ears to run the fit test."
                            else -> "Acoustic leak detected. Please adjust earbud position."
                        }
                        statusCol = if (allGood) palette.success else palette.offline
                    }
                    else -> {
                        statusMsg = "Both earbuds will play a brief chime to measure acoustic seal and noise isolation."
                        statusCol = palette.textDim
                    }
                }
                Text(text = statusMsg, color = statusCol, fontSize = 13.sp)
                Spacer(Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    val leftTxt = when (state.fitTestLeft) {
                        1 -> "Left: Good Seal"
                        4 -> "Left: Not in ear"
                        0, 2, 3 -> "Left: Adjust"
                        else -> "Left: Ready"
                    }
                    val rightTxt = when (state.fitTestRight) {
                        1 -> "Right: Good Seal"
                        4 -> "Right: Not in ear"
                        0, 2, 3 -> "Right: Adjust"
                        else -> "Right: Ready"
                    }
                    val leftCol = when (state.fitTestLeft) {
                        1 -> palette.success
                        0, 2, 3, 4 -> palette.offline
                        else -> palette.textMain
                    }
                    val rightCol = when (state.fitTestRight) {
                        1 -> palette.success
                        0, 2, 3, 4 -> palette.offline
                        else -> palette.textMain
                    }
                    Text(leftTxt, color = leftCol, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Text(rightTxt, color = rightCol, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !running,
                onClick = {
                    sawReset = false
                    running = true
                    onStartFitTest()
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.onPrimary),
            ) {
                Text(
                    when {
                        running -> "Testing..."
                        state.fitTestLeft != -1 || state.fitTestRight != -1 -> "Test Again"
                        else -> "Start Fit Test"
                    },
                )
            }
        },
        dismissButton = {
            TextButton(onClick = {
                if (running) onStopFitTest()
                onDismiss()
            }) {
                Text("Close", color = palette.textDim)
            }
        },
    )
}

@Composable
fun PersonalAncDialog(
    state: AirBudsUiState,
    onStartSweep: () -> Unit,
    onCancelSweep: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalAirBudsPalette.current
    var running by rememberSaveable { mutableStateOf(false) }
    var sawTesting by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(running, sawTesting, state.personalAncStatus) {
        if (!running) return@LaunchedEffect
        if (state.personalAncStatus == 0) {
            sawTesting = true
        } else if (sawTesting && (state.personalAncStatus == 1 || state.personalAncStatus == 2)) {
            running = false
            sawTesting = false
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            if (running) onCancelSweep()
        }
    }

    AlertDialog(
        onDismissRequest = {
            if (running) onCancelSweep()
            onDismiss()
        },
        containerColor = palette.cardBg,
        title = {
            Text("Personalized ANC Sweep", color = palette.textMain, fontWeight = FontWeight.Bold)
        },
        text = {
            val (msg, col) = when {
                running -> "Playing frequency sweep chirps in earbuds...\nPlease stay still in a quiet room." to palette.textMain
                state.personalAncStatus == 1 -> "Calibration complete! Custom anti-noise filter calculated and applied directly to DSP." to palette.success
                state.personalAncStatus == 2 -> "Calibration inconclusive. Please ensure a quiet environment and try again." to palette.offline
                state.personalAncStored -> "Personalized ANC profile is currently active in earbud hardware memory.\n\nRe-run calibration anytime after changing ear tips." to palette.success
                else -> "The earbuds will play an acoustic frequency sweep to measure your ear canal geometry and generate an optimized anti-noise curve." to palette.textDim
            }
            Text(text = msg, color = col, fontSize = 13.sp)
        },
        confirmButton = {
            Button(
                enabled = !running,
                onClick = {
                    sawTesting = false
                    running = true
                    onStartSweep()
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.onPrimary),
            ) {
                Text(
                    when {
                        running -> "Calibrating..."
                        state.personalAncStatus == 1 -> "Calibrate Again"
                        state.personalAncStatus == 2 -> "Retry Calibration"
                        state.personalAncStored -> "Re-Calibrate Sweep"
                        else -> "Start Calibration"
                    },
                )
            }
        },
        dismissButton = {
            TextButton(onClick = {
                if (running) onCancelSweep()
                onDismiss()
            }) {
                Text("Close", color = palette.textDim)
            }
        },
    )
}

private val GOLDEN_FREQ_NAMES = listOf("250 Hz", "500 Hz", "1000 Hz", "2000 Hz", "4000 Hz", "8000 Hz")
private val GOLDEN_DB_STEPS = listOf(-55, -49, -41, -35, -25, -19, -11, -5, 3, 7, 13, 17)

private val IntListSaver = listSaver<List<Int>, Int>(
    save = { it },
    restore = { it.toList() },
)

@Composable
fun GoldenHearingTestDialog(
    onPlayTone: (ear: Int, band: Int, db: Int) -> Unit,
    onPauseTone: () -> Unit,
    onCommitProfile: (List<RealmeProtocol.HearingEnhanceNode>) -> Unit,
    onStopDetection: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalAirBudsPalette.current
    var step by rememberSaveable { mutableIntStateOf(0) } // 0..11
    var dbIdx by rememberSaveable { mutableIntStateOf(4) } // -25 dB
    var recordedDbs by rememberSaveable(stateSaver = IntListSaver) { mutableStateOf(emptyList()) }
    var showDiscardGuard by rememberSaveable { mutableStateOf(false) }

    val completed = recordedDbs.size >= 12
    val ear = if (step < 6) 1 else 2
    val band = (step % 6) + 1
    val currentDb = GOLDEN_DB_STEPS[dbIdx]

    LaunchedEffect(step, completed) {
        if (!completed) {
            onPlayTone(ear, band, currentDb)
        }
    }
    DisposableEffect(Unit) {
        onDispose { onStopDetection() }
    }

    val attemptClose = {
        if (recordedDbs.isNotEmpty() && !completed) {
            showDiscardGuard = true
        } else {
            onStopDetection()
            onDismiss()
        }
    }

    BackHandler(enabled = true) {
        attemptClose()
    }

    if (showDiscardGuard) {
        AlertDialog(
            onDismissRequest = { showDiscardGuard = false },
            containerColor = palette.cardBg,
            title = { Text("Discard hearing test?", color = palette.textMain, fontWeight = FontWeight.Bold) },
            text = { Text("You completed ${recordedDbs.size} of 12 steps. Exit without applying?", color = palette.textDim) },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardGuard = false
                    onStopDetection()
                    onDismiss()
                }) {
                    Text("Discard", color = palette.destructive)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardGuard = false }) {
                    Text("Keep Testing", color = palette.primary)
                }
            },
        )
    }

    AlertDialog(
        onDismissRequest = attemptClose,
        containerColor = palette.cardBg,
        modifier = Modifier.imePadding(),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(if (ear == 1) R.drawable.ic_earbud_left else R.drawable.ic_earbud_right),
                    contentDescription = null,
                    tint = if (ear == 1) palette.primary else palette.info,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (completed) "Hearing Test Complete" else "Golden Sound (${step + 1}/12)",
                    color = palette.textMain,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                )
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                LinearProgressIndicator(
                    progress = { (recordedDbs.size.coerceAtMost(12)) / 12f },
                    color = palette.primary,
                    trackColor = palette.btnUnselected,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(14.dp))

                if (!completed) {
                    val earName = if (ear == 1) "Left Ear" else "Right Ear"
                    Text(
                        text = "$earName • ${GOLDEN_FREQ_NAMES[band - 1]}",
                        color = if (ear == 1) palette.primary else palette.info,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Adjust volume until you can barely hear the soft tone in your ${earName.lowercase()}.",
                        color = palette.textDim,
                        fontSize = 12.sp,
                    )
                    Spacer(Modifier.height(14.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (dbIdx > 0) {
                                    dbIdx--
                                    onPlayTone(ear, band, GOLDEN_DB_STEPS[dbIdx])
                                }
                            },
                            enabled = dbIdx > 0,
                            modifier = Modifier.defaultMinSize(minWidth = 56.dp, minHeight = 48.dp),
                        ) {
                            Text("- dB", fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(14.dp))
                        Text(
                            text = "$currentDb dB",
                            color = palette.textMain,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.width(14.dp))
                        OutlinedButton(
                            onClick = {
                                if (dbIdx < GOLDEN_DB_STEPS.lastIndex) {
                                    dbIdx++
                                    onPlayTone(ear, band, GOLDEN_DB_STEPS[dbIdx])
                                }
                            },
                            enabled = dbIdx < GOLDEN_DB_STEPS.lastIndex,
                            modifier = Modifier.defaultMinSize(minWidth = 56.dp, minHeight = 48.dp),
                        ) {
                            Text("+ dB", fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    TextButton(
                        onClick = { onPlayTone(ear, band, currentDb) },
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Replay Tone", color = palette.primary, fontWeight = FontWeight.Bold)
                    }
                } else {
                    val leftAvg = recordedDbs.take(6).average().toInt()
                    val rightAvg = recordedDbs.drop(6).take(6).average().toInt()
                    Text(
                        text = "Left Ear: 6 bands (Avg: %+d dB)".format(leftAvg),
                        color = palette.textMain,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Right Ear: 6 bands (Avg: %+d dB)".format(rightAvg),
                        color = palette.textMain,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        },
        confirmButton = {
            if (!completed) {
                Button(
                    onClick = {
                        onPauseTone()
                        recordedDbs = recordedDbs + currentDb
                        if (step < 11) {
                            step++
                            dbIdx = 4
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.onPrimary),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(if (step < 11) "I Hear It" else "Finish Test")
                }
            } else {
                Button(
                    onClick = {
                        val nodes = recordedDbs.mapIndexed { idx, db ->
                            RealmeProtocol.HearingEnhanceNode(
                                if (idx < 6) 1 else 2,
                                (idx % 6) + 1,
                                db,
                            )
                        }
                        onCommitProfile(nodes)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.onPrimary),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("Apply Golden Sound")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = attemptClose, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                Text("Cancel", color = palette.textDim)
            }
        },
    )
}

@Composable
fun BatteryHistoryDialog(
    entries: List<String>,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalAirBudsPalette.current
    val fmt = java.text.SimpleDateFormat("MMM d, HH:mm", java.util.Locale.getDefault())

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.cardBg,
        title = {
            Text(
                text = "Battery drain history",
                color = palette.textMain,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            if (entries.isEmpty()) {
                Text(
                    text = "No battery events recorded yet. Events log automatically on connect, disconnect, and every battery % change.",
                    color = palette.textDim,
                    fontSize = 13.sp,
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    entries.forEach { raw ->
                        val parts = raw.split("|")
                        if (parts.size >= 6) {
                            val ts = parts[0].toLongOrNull() ?: 0L
                            val ev = parts[1]
                            val l = parts[2].toIntOrNull() ?: -1
                            val r = parts[3].toIntOrNull() ?: -1
                            val c = parts[4].toIntOrNull() ?: -1
                            val anc = parts[5].toIntOrNull() ?: 0
                            val timeStr = if (ts > 0L) fmt.format(java.util.Date(ts)) else "--"
                            val ancStr = when (anc) {
                                8 -> "ANC"
                                2 -> "Trans"
                                1 -> "Off"
                                else -> "--"
                            }
                            val evLabel = when (ev) {
                                "CONN" -> "Connected"
                                "DISC" -> "Disconnected"
                                else -> "Update"
                            }
                            val lTxt = if (l >= 0) "$l%" else "--"
                            val rTxt = if (r >= 0) "$r%" else "--"
                            val cTxt = if (c > 0) "$c%" else "--"
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(OneUiShapes.Tile)
                                    .background(palette.cardInner)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = "$timeStr • $evLabel",
                                        color = palette.textMain,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = ancStr,
                                        color = palette.primary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Text(
                                    text = "L: $lTxt   R: $rTxt   Case: $cTxt",
                                    color = palette.textDim,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = palette.primary)
            }
        },
        dismissButton = {
            if (entries.isNotEmpty()) {
                TextButton(onClick = onClear) {
                    Text("Clear", color = palette.destructive)
                }
            }
        },
    )
}
