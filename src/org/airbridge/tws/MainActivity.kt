package org.airbridge.tws

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.airbridge.tws.ui.ActiveDialog
import org.airbridge.tws.ui.AirBudsBottomNav
import org.airbridge.tws.ui.AirBudsTab
import org.airbridge.tws.ui.AirBudsTheme
import org.airbridge.tws.ui.AirBudsUiState
import org.airbridge.tws.ui.AllDevicesScreen
import org.airbridge.tws.ui.AncLevelDialog
import org.airbridge.tws.ui.BatteryHistoryDialog
import org.airbridge.tws.ui.DeviceActionDialog
import org.airbridge.tws.ui.DeviceUiItem
import org.airbridge.tws.ui.FitTestDialog
import org.airbridge.tws.ui.GesturePickerDialog
import org.airbridge.tws.ui.GesturesScreen
import org.airbridge.tws.ui.GoldenHearingTestDialog
import org.airbridge.tws.ui.HomeScreen
import org.airbridge.tws.ui.LocalAirBudsPalette
import org.airbridge.tws.ui.MoreScreen
import org.airbridge.tws.ui.PersonalAncDialog
import org.airbridge.tws.ui.SingleChoiceOptionDialog
import org.airbridge.tws.ui.SoundScreen
import org.airbridge.tws.ui.buildAirBudsUiState

class MainActivity : ComponentActivity(), BudsState.Listener {

    private var service: BudsService? = null
    private var bound = false
    private var isRinging = false
    private var showAllDevicesPage by mutableStateOf(false)
    private val uiStateFlow = MutableStateFlow(AirBudsUiState())

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        startAndBindService()
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val localBinder = binder as? BudsService.LocalBinder ?: return
            val s = localBinder.service
            service = s
            bound = true
            s.addListener(this@MainActivity)
            if (showAllDevicesPage) {
                s.startDeviceQueryLoop()
            }
            refreshUiState(s.state)
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            service = null
            bound = false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        refreshUiState(null)
        checkPermissionsAndStartService()

        Handler(Looper.getMainLooper()).postDelayed({
            if (!isFinishing) {
                AppUpdater.checkForUpdate(this, false)
            }
        }, 3500)

        setContent {
            AirBudsTheme {
                val uiState by uiStateFlow.collectAsStateWithLifecycle()
                AirBudsRoot(
                    state = uiState,
                    showAllDevices = showAllDevicesPage,
                    onShowAllDevices = { open ->
                        showAllDevicesPage = open
                        if (open) service?.startDeviceQueryLoop() else service?.stopDeviceQueryLoop()
                    },
                    onExit = { finish() },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val s = service
        if (bound && s != null) {
            if (s.state.connState != BudsState.ConnState.CONNECTED && s.hasBondedBuds()) {
                s.reconnect()
            }
            if (showAllDevicesPage) {
                s.startDeviceQueryLoop()
            }
            refreshUiState(s.state)
        } else {
            refreshUiState(null)
        }
    }

    override fun onPause() {
        super.onPause()
        service?.stopDeviceQueryLoop()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (bound) {
            service?.removeListener(this)
            unbindService(connection)
            bound = false
            service = null
        }
    }

    override fun onStateChanged(state: BudsState?) {
        runOnUiThread {
            if (!isFinishing) refreshUiState(state)
        }
    }

    override fun onRawPacket(direction: String?, hex: String?) = Unit

    private fun refreshUiState(state: BudsState?) {
        uiStateFlow.value = buildAirBudsUiState(this, service, state, isRinging)
    }

    private fun checkPermissionsAndStartService() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val missing = mutableListOf<String>()
            if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                missing += Manifest.permission.BLUETOOTH_CONNECT
            }
            if (checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) {
                missing += Manifest.permission.BLUETOOTH_SCAN
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                missing += Manifest.permission.POST_NOTIFICATIONS
            }
            if (missing.isNotEmpty()) {
                permissionLauncher.launch(missing.toTypedArray())
                return
            }
        }
        startAndBindService()
    }

    private fun startAndBindService() {
        val intent = Intent(this, BudsService::class.java)
        startService(intent)
        bindService(intent, connection, Context.BIND_AUTO_CREATE)
    }

    private fun requireConnected(): Boolean {
        val ok = service?.state?.connState == BudsState.ConnState.CONNECTED
        if (!ok) {
            Toast.makeText(this, "Connect to earbuds first", Toast.LENGTH_SHORT).show()
        }
        return ok
    }

    private fun routeAudioToThisPhone() {
        try {
            val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            if (am != null) {
                val attr = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(attr)
                    .build()
                am.requestAudioFocus(req)
                val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 1)
                tg.startTone(ToneGenerator.TONE_PROP_BEEP, 50)
                tg.release()
            }
            service?.setPreferredDevice(null, true)
            Toast.makeText(this, "Audio routed to this phone", Toast.LENGTH_SHORT).show()
            service?.queryConnectedDevices()
        } catch (e: Exception) {
            Log.e("AirBudsUI", "routeAudioToThisPhone error", e)
            Toast.makeText(this, "Requested audio routing to this phone", Toast.LENGTH_SHORT).show()
        }
    }

    private fun toggleAncCycleBit(bit: Int, mask: Int) {
        val s = service ?: return
        var nextMask = mask xor bit
        if ((nextMask and 0x0B) == 0) {
            Toast.makeText(this, "At least one noise mode must remain selected", Toast.LENGTH_SHORT).show()
            return
        }
        if ((nextMask and 0x08) != 0 && (nextMask and 0x02) != 0) {
            nextMask = nextMask or 0x08
        }
        s.setAncHoldCycle(nextMask)
    }

    private fun handleSuppressGoogleToggle() {
        val granted = AirBudsNotificationListener.isPermissionGranted(this)
        if (!granted) {
            try {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                Toast.makeText(this, "Enable 'AirBuds Notification Controller'", Toast.LENGTH_LONG).show()
            } catch (_: Exception) {
                Toast.makeText(this, "Open Settings -> Apps -> Special app access -> Notification access", Toast.LENGTH_LONG).show()
            }
        } else {
            val prefs = getSharedPreferences("airbridge_prefs", Context.MODE_PRIVATE)
            val current = prefs.getBoolean("pref_suppress_google", true)
            prefs.edit().putBoolean("pref_suppress_google", !current).apply()
            refreshUiState(service?.state)
        }
    }

    @Composable
    private fun AirBudsRoot(
        state: AirBudsUiState,
        showAllDevices: Boolean,
        onShowAllDevices: (Boolean) -> Unit,
        onExit: () -> Unit,
    ) {
        val palette = LocalAirBudsPalette.current
        val pagerState = rememberPagerState(initialPage = 0, pageCount = { AirBudsTab.entries.size })
        val scope = rememberCoroutineScope()
        var activeDialog by remember { mutableStateOf<ActiveDialog?>(null) }

        val currentTab = AirBudsTab.entries[pagerState.currentPage]

        BackHandler(enabled = !showAllDevices) {
            if (pagerState.currentPage != 0) {
                scope.launch { pagerState.animateScrollToPage(0) }
            } else {
                onExit()
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.bg)
                .statusBarsPadding()
                .imePadding(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.weight(1f)) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                    ) { page ->
                        when (AirBudsTab.entries[page]) {
                            AirBudsTab.HOME -> HomeScreen(
                                state = state,
                                onReconnectOrPair = {
                                    val s = service ?: return@HomeScreen
                                    if (!s.hasBondedBuds()) {
                                        activeDialog = ActiveDialog.PairingHelper
                                    } else {
                                        s.reconnect()
                                    }
                                },
                                onResync = {
                                    service?.resyncBuds()
                                    Toast.makeText(this@MainActivity, "Syncing earbuds state...", Toast.LENGTH_SHORT).show()
                                },
                                onAncMode = { service?.setAncMode(it) },
                                onOpenAllDevices = { onShowAllDevices(true) },
                                onPlayHere = { routeAudioToThisPhone() },
                                onConnectDevice = { dev ->
                                    service?.connectDevice(dev)
                                    Toast.makeText(this@MainActivity, "Connecting ${dev.name}...", Toast.LENGTH_SHORT).show()
                                },
                                onDisconnectDevice = { dev ->
                                    service?.disconnectDevice(dev)
                                    Toast.makeText(this@MainActivity, "Disconnecting ${dev.name}...", Toast.LENGTH_SHORT).show()
                                },
                                onDeviceClick = { activeDialog = ActiveDialog.DeviceAction(it) },
                                onDeviceLongPress = { activeDialog = ActiveDialog.RemoveDevice(it) },
                                onToggleInEar = { service?.setFeature(RealmeProtocol.FEAT_IN_EAR, if (it) 1 else 0) },
                                onToggleCaseless = { service?.setCaselessOffMode(it) },
                                onToggleHelmetMode = { service?.setHelmetMode(it) },
                            )

                            AirBudsTab.SOUND -> SoundScreen(
                                state = state,
                                onOpenAncLevel = { activeDialog = ActiveDialog.AncLevel },
                                onToggleWindNoise = { service?.setFeature(RealmeProtocol.FEAT_WIND_NOISE, if (it) 1 else 0) },
                                onToggleVocalEnhance = { service?.setFeature(RealmeProtocol.FEAT_VOCAL_ENHANCE, if (it) 1 else 0) },
                                onSelectEqPreset = { service?.setEqPreset(it) },
                                onApplyCustomEq = { bands -> service?.applyCustomEq(bands.toIntArray()) },
                                onResetCustomEq = {
                                    service?.applyCustomEq(intArrayOf(0, 0, 0, 0, 0, 0))
                                    Toast.makeText(this@MainActivity, "Reset to Flat (0dB)", Toast.LENGTH_SHORT).show()
                                },
                                onToggleSpatialAudio = { service?.setFeature(RealmeProtocol.FEAT_SPATIAL_AUDIO, if (it) 1 else 0) },
                                onToggleHiRes = { service?.setFeature(RealmeProtocol.FEAT_HI_RES, if (it) 1 else 0) },
                                onToggleDynamicBass = { enable ->
                                    service?.setFeature(RealmeProtocol.FEAT_DYNAMIC_BASS, if (enable) 1 else 0)
                                    if (enable) service?.setDynamicBass(true, state.dynamicBassLevel)
                                },
                                onDynamicBassLevel = { lvl -> service?.setDynamicBass(true, lvl) },
                                onToggleVolBoost = { service?.setHighVolumeBoost(it) },
                                onOpenGoldenHearingTest = {
                                    if (requireConnected()) activeDialog = ActiveDialog.GoldenHearingTest
                                },
                                onToggleGoldenSound = { service?.setFeature(RealmeProtocol.FEAT_GOLDEN_SOUND, if (it) 1 else 0) },
                            )

                            AirBudsTab.GESTURES -> GesturesScreen(
                                state = state,
                                onPickGesture = { ear, action, title ->
                                    if (!state.gesturesUnlocked) {
                                        Toast.makeText(this@MainActivity, "Unlock Ride / Pocket Off Mode first", Toast.LENGTH_SHORT).show()
                                    } else if (service != null) {
                                        activeDialog = ActiveDialog.GesturePicker(ear, action, title)
                                    } else {
                                        Toast.makeText(this@MainActivity, "Connect to earbuds first", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onToggleCycleBit = { bit -> toggleAncCycleBit(bit, state.ancHoldCycleMask) },
                            )

                            AirBudsTab.MORE -> MoreScreen(
                                state = state,
                                onToggleSmartWearTrans = { service?.setSmartWearAutoTrans(it) },
                                onToggleGameMode = { service?.setFeature(RealmeProtocol.FEAT_GAME_MODE, if (it) 1 else 0) },
                                onToggleAutoAnswer = { service?.setFeature(RealmeProtocol.FEAT_AUTO_ANSWER, if (it) 1 else 0) },
                                onToggleRingBuds = {
                                    if (requireConnected()) {
                                        if (isRinging) {
                                            service?.ringBuds(false)
                                            isRinging = false
                                            refreshUiState(service?.state)
                                            Toast.makeText(this@MainActivity, "Ringing stopped", Toast.LENGTH_SHORT).show()
                                        } else {
                                            activeDialog = ActiveDialog.RingConfirm
                                        }
                                    }
                                },
                                onOpenFitTest = {
                                    if (requireConnected()) {
                                        if (!state.bothInEar) {
                                            activeDialog = ActiveDialog.WearBothEarbuds
                                        } else {
                                            activeDialog = ActiveDialog.FitTest
                                        }
                                    }
                                },
                                onOpenPersonalAnc = {
                                    if (requireConnected()) {
                                        if (!state.bothInEar) {
                                            activeDialog = ActiveDialog.WearBothEarbuds
                                        } else {
                                            activeDialog = ActiveDialog.PersonalAnc
                                        }
                                    }
                                },
                                onOpenPromptVolume = { activeDialog = ActiveDialog.PromptVolume },
                                onOpenAutoPowerOff = { activeDialog = ActiveDialog.AutoPowerOff },
                                onToggleShowNotification = { show ->
                                    service?.setShowNotification(show)
                                    refreshUiState(service?.state)
                                },
                                onToggleSuppressGoogle = { handleSuppressGoogleToggle() },
                                onCheckUpdates = { AppUpdater.checkForUpdate(this@MainActivity, true) },
                                onFactoryReset = {
                                    if (requireConnected()) activeDialog = ActiveDialog.FactoryReset
                                },
                                onOpenBatteryHistory = {
                                    activeDialog = ActiveDialog.BatteryHistory
                                },
                            )
                        }
                    }
                }

                AirBudsBottomNav(
                    selectedTab = currentTab,
                    onSelectTab = { tab ->
                        scope.launch { pagerState.animateScrollToPage(tab.ordinal) }
                    },
                )
            }

            // Full-screen All Devices view overlay
            AnimatedVisibility(
                visible = showAllDevices,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                AllDevicesScreen(
                    state = state,
                    onBack = { onShowAllDevices(false) },
                    onRefresh = { service?.queryConnectedDevices() },
                    onToggleMultiDevice = { service?.setFeature(RealmeProtocol.FEAT_MULTI_DEVICE, if (it) 1 else 0) },
                    onDeviceClick = { activeDialog = ActiveDialog.DeviceAction(it) },
                    onDeviceLongPress = { activeDialog = ActiveDialog.RemoveDevice(it) },
                )
            }
        }

        // Active Dialogs
        when (val dlg = activeDialog) {
            null -> Unit
            ActiveDialog.AncLevel -> AncLevelDialog(
                currentLevel = state.ancLevel,
                onSelect = { service?.setAncLevel(it) },
                onDismiss = { activeDialog = null },
            )
            is ActiveDialog.GesturePicker -> GesturePickerDialog(
                ear = dlg.ear,
                action = dlg.action,
                actionTitle = dlg.title,
                state = state,
                onSelect = { fnId ->
                    service?.setGesture(dlg.ear, dlg.action, fnId)
                    val picked = org.airbridge.tws.ui.gestureOptionName(fnId)
                    Toast.makeText(this@MainActivity, "${dlg.title}: $picked", Toast.LENGTH_SHORT).show()
                },
                onDismiss = { activeDialog = null },
            )
            ActiveDialog.PromptVolume -> SingleChoiceOptionDialog(
                title = "Voice Prompt Volume",
                options = listOf(0 to "Mute (Silent)", 1 to "Low", 2 to "Medium", 3 to "High"),
                selectedValue = if (state.promptVolume in 0..3) state.promptVolume else 2,
                onSelect = { service?.setPromptVolume(it) },
                onDismiss = { activeDialog = null },
            )
            ActiveDialog.AutoPowerOff -> SingleChoiceOptionDialog(
                title = "Auto Power-Off Sleep Timer",
                options = listOf(
                    0 to "Never (Disabled)",
                    5 to "5 minutes",
                    10 to "10 minutes",
                    15 to "15 minutes",
                    20 to "20 minutes",
                    25 to "25 minutes",
                    30 to "30 minutes",
                ),
                selectedValue = state.autoPowerOffMinutes,
                onSelect = { service?.setAutoPowerOffMinutes(it) },
                onDismiss = { activeDialog = null },
            )
            ActiveDialog.FactoryReset -> AlertDialog(
                onDismissRequest = { activeDialog = null },
                containerColor = palette.cardBg,
                title = { Text("Factory Reset Earbuds", color = palette.textMain) },
                text = {
                    Text(
                        "Are you sure you want to restore factory defaults?\n\nThis will clear all paired Bluetooth device records from earbud memory and reset DSP equalization.",
                        color = palette.textDim,
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            activeDialog = null
                            service?.factoryResetBuds()
                            Toast.makeText(this@MainActivity, "Factory reset command sent to earbuds", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = palette.destructive),
                    ) { Text("Reset Earbuds") }
                },
                dismissButton = {
                    TextButton(onClick = { activeDialog = null }) { Text("Cancel", color = palette.textDim) }
                },
            )
            ActiveDialog.RingConfirm -> AlertDialog(
                onDismissRequest = { activeDialog = null },
                containerColor = palette.cardBg,
                title = { Text("Loud Sound Warning", color = palette.textMain) },
                text = {
                    Text(
                        "Your earbuds will play a loud ringing chime to help locate them.\n\nPlease take the earbuds OUT of your ears before proceeding!",
                        color = palette.textDim,
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        activeDialog = null
                        service?.ringBuds(true)
                        isRinging = true
                        refreshUiState(service?.state)
                        Toast.makeText(this@MainActivity, "Earbuds ringing...", Toast.LENGTH_SHORT).show()
                    }) { Text("Start Ringing", color = palette.primary) }
                },
                dismissButton = {
                    TextButton(onClick = { activeDialog = null }) { Text("Cancel", color = palette.textDim) }
                },
            )
            ActiveDialog.PairingHelper -> AlertDialog(
                onDismissRequest = { activeDialog = null },
                containerColor = palette.cardBg,
                title = { Text("Pair realme Buds First", color = palette.textMain) },
                text = {
                    Text(
                        "1. Place both earbuds inside the charging case.\n2. Leave the lid open.\n3. Hold the case button for 3 seconds until it flashes.\n4. Pair in Bluetooth Settings.",
                        color = palette.textDim,
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        activeDialog = null
                        try {
                            startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                        } catch (_: Exception) {
                            Toast.makeText(this@MainActivity, "Could not open Bluetooth Settings", Toast.LENGTH_SHORT).show()
                        }
                    }) { Text("Open Bluetooth Settings", color = palette.primary) }
                },
                dismissButton = {
                    TextButton(onClick = { activeDialog = null }) { Text("Cancel", color = palette.textDim) }
                },
            )
            ActiveDialog.FitTest -> FitTestDialog(
                state = state,
                onStartFitTest = { service?.startFitTest() },
                onStopFitTest = { service?.stopFitTest() },
                onDismiss = { activeDialog = null },
            )
            ActiveDialog.PersonalAnc -> PersonalAncDialog(
                state = state,
                onStartSweep = { service?.startPersonalAnc() },
                onCancelSweep = { service?.cancelPersonalAnc() },
                onDismiss = { activeDialog = null },
            )
            ActiveDialog.WearBothEarbuds -> AlertDialog(
                onDismissRequest = { activeDialog = null },
                containerColor = palette.cardBg,
                title = { Text("Wear Both Earbuds", color = palette.textMain) },
                text = {
                    Text(
                        "Please insert both earbuds into your ears first to perform this acoustic test.",
                        color = palette.textDim,
                    )
                },
                confirmButton = {
                    TextButton(onClick = { activeDialog = null }) {
                        Text("OK", color = palette.primary)
                    }
                },
            )
            ActiveDialog.BatteryHistory -> BatteryHistoryDialog(
                entries = service?.getBatteryHistory().orEmpty(),
                onClear = {
                    service?.clearBatteryHistory()
                    activeDialog = null
                    Toast.makeText(this@MainActivity, "Battery history cleared", Toast.LENGTH_SHORT).show()
                },
                onDismiss = { activeDialog = null },
            )
            ActiveDialog.GoldenHearingTest -> GoldenHearingTestDialog(
                onPlayTone = { ear, band, db -> service?.playHearingTone(ear, band, db) },
                onPauseTone = { service?.pauseHearingTone() },
                onCommitProfile = { nodes ->
                    val id = (System.currentTimeMillis() and 0x7FFFFFFFL).toInt()
                    service?.commitHearingProfile(id, nodes)
                    Toast.makeText(this@MainActivity, "Golden Sound profile applied!", Toast.LENGTH_LONG).show()
                },
                onStopDetection = { service?.stopHearingDetection() },
                onDismiss = { activeDialog = null },
            )
            is ActiveDialog.DeviceAction -> DeviceActionDialog(
                dev = dlg.device,
                onPlayHere = { routeAudioToThisPhone() },
                onLockPriority = {
                    service?.setPreferredDevice(dlg.device.mac, false)
                    Toast.makeText(this@MainActivity, "Audio priority locked to ${dlg.device.displayName}", Toast.LENGTH_SHORT).show()
                },
                onAutoRouting = {
                    service?.setPreferredDevice(null, true)
                    Toast.makeText(this@MainActivity, "Auto audio routing enabled", Toast.LENGTH_SHORT).show()
                },
                onConnectRemote = {
                    if (dlg.device.isInCall) {
                        Toast.makeText(this@MainActivity, "Phone call in progress.", Toast.LENGTH_LONG).show()
                    } else {
                        service?.connectDevice(dlg.device.raw)
                        Toast.makeText(this@MainActivity, "Connecting ${dlg.device.displayName}...", Toast.LENGTH_SHORT).show()
                    }
                },
                onDisconnect = {
                    if (dlg.device.isLocal) {
                        service?.disconnectThisPhone(dlg.device.raw)
                    } else {
                        service?.disconnectDevice(dlg.device.raw)
                    }
                    Toast.makeText(this@MainActivity, "Disconnecting ${dlg.device.displayName}...", Toast.LENGTH_SHORT).show()
                },
                onToggleAutoConnect = { allowed ->
                    service?.setDeviceAutoConnectAllowed(dlg.device.mac, allowed)
                    Toast.makeText(
                        this@MainActivity,
                        if (allowed) "Auto-connect allowed for ${dlg.device.displayName}"
                        else "Auto-connect blocked for ${dlg.device.displayName} (Shield active)",
                        Toast.LENGTH_SHORT,
                    ).show()
                },
                onRemoveOrUnpair = { activeDialog = ActiveDialog.RemoveDevice(dlg.device) },
                onDismiss = { activeDialog = null },
            )
            is ActiveDialog.RemoveDevice -> AlertDialog(
                onDismissRequest = { activeDialog = null },
                containerColor = palette.cardBg,
                title = {
                    Text(
                        if (dlg.device.isLocal) "Unpair Earbuds?" else "Remove ${dlg.device.displayName}?",
                        color = palette.textMain,
                    )
                },
                text = {
                    Text(
                        if (dlg.device.isLocal) {
                            "Android restricts unpairing to system Bluetooth Settings.\n\nOpen Settings, tap the gear icon next to ${dlg.device.displayName}, and select 'Unpair' or 'Forget'."
                        } else {
                            "Remove ${dlg.device.displayName} from the earbuds' paired memory?"
                        },
                        color = palette.textDim,
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            activeDialog = null
                            if (dlg.device.isLocal) {
                                service?.unpairThisPhone()
                                try {
                                    startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                                } catch (_: Exception) {
                                    Toast.makeText(this@MainActivity, "Could not open Bluetooth Settings", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                service?.removeDevice(dlg.device.raw)
                                Toast.makeText(this@MainActivity, "Removing ${dlg.device.displayName}...", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = palette.destructive),
                    ) { Text(if (dlg.device.isLocal) "Open Settings" else "Remove") }
                },
                dismissButton = {
                    TextButton(onClick = { activeDialog = null }) { Text("Cancel", color = palette.textDim) }
                },
            )
        }
    }
}
