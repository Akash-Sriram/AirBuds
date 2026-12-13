package org.airbridge.tws.ui

import android.bluetooth.BluetoothManager
import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Immutable
import org.airbridge.tws.AirBudsNotificationListener
import org.airbridge.tws.BudsService
import org.airbridge.tws.BudsState
import org.airbridge.tws.R
import org.airbridge.tws.RealmeProtocol

enum class AirBudsTab(val label: String, val iconRes: Int) {
    HOME("Home", R.drawable.ic_notif_earbuds),
    SOUND("Sound", R.drawable.ic_nav_sound),
    GESTURES("Gestures", R.drawable.ic_nav_gestures),
    MORE("More", R.drawable.ic_nav_settings),
}

enum class WearBadgeTone {
    SUCCESS,
    PRIMARY,
    DIM,
}

@Immutable
data class DeviceUiItem(
    val raw: RealmeProtocol.DeviceInfo,
    val displayName: String,
    val mac: String,
    val iconRes: Int,
    val isLocal: Boolean,
    val isConnected: Boolean,
    val isPending: Boolean,
    val isAutoConnectAllowed: Boolean,
    val isInCall: Boolean,
    val isLocalAudioPlaying: Boolean,
)

@Immutable
data class AirBudsUiState(
    val connState: BudsState.ConnState = BudsState.ConnState.DISCONNECTED,
    val hasBondedBuds: Boolean = true,
    val deviceName: String = "realme Buds Air 8",
    val deviceAddress: String = "60:55:56:F9:98:FD",
    val firmwareVersion: String = "1.1.0.104",
    val appVersion: String = "v1.7.0",
    val codecName: String = "--",
    val statusText: String = "○ Disconnected",
    val batteryLeft: Int = -1,
    val batteryRight: Int = -1,
    val batteryCase: Int = -1,
    val chargingLeft: Boolean = false,
    val chargingRight: Boolean = false,
    val chargingCase: Boolean = false,
    val wearLeft: Int = -1,
    val wearRight: Int = -1,
    val wearCase: Int = -1,
    val ancMode: Int = 8,
    val ancLevel: Int = 0x10,
    val ancHoldCycleMask: Int = 0x0A,
    val isHelmetMode: Boolean = false,
    val caselessOffMode: Boolean = false,
    val inCaselessStandby: Boolean = false,
    val smartWearAutoTrans: Boolean = false,
    val personalAncStored: Boolean = false,
    val personalAncStatus: Int = -1,
    val fitTestLeft: Int = -1,
    val fitTestRight: Int = -1,
    val promptVolume: Int = -1,
    val autoPowerOffMinutes: Int = 0,
    val highVolumeBoost: Boolean = false,
    val batteryHealthStatus: String? = null,
    val eqPreset: Int = 0,
    val eqBands: List<Int> = listOf(0, 0, 0, 0, 0, 0),
    val autoAnswer: Boolean = false,
    val inEarDetection: Boolean = true,
    val gameMode: Boolean = false,
    val dynamicBass: Boolean = false,
    val dynamicBassLevel: Int = 3,
    val spatialAudio: Boolean = true,
    val windNoiseReduction: Boolean = true,
    val vocalEnhancement: Boolean = true,
    val hiResAudio: Boolean = false,
    val goldenSound: Boolean = true,
    val dualDeviceEnabled: Boolean = true,
    val devices: List<DeviceUiItem> = emptyList(),
    val gestureLeftSingle: Int = 0x01,
    val gestureLeftDouble: Int = 0x01,
    val gestureLeftTriple: Int = 0x06,
    val gestureLeftHold: Int = 0x08,
    val gestureRightSingle: Int = 0x01,
    val gestureRightDouble: Int = 0x01,
    val gestureRightTriple: Int = 0x06,
    val gestureRightHold: Int = 0x08,
    val showNotification: Boolean = true,
    val notificationAccessGranted: Boolean = false,
    val suppressGooglePref: Boolean = false,
    val isRinging: Boolean = false,
) {
    val gesturesUnlocked: Boolean get() = !isHelmetMode && !inCaselessStandby
    val bothInEar: Boolean get() = (wearLeft == 3 || wearLeft == 7) && (wearRight == 3 || wearRight == 7)
}

data class GestureOptionItem(val id: Int, val name: String)

val GESTURE_OPTIONS = listOf(
    GestureOptionItem(1, "Play / Pause"),
    GestureOptionItem(6, "Next Track"),
    GestureOptionItem(5, "Previous Track"),
    GestureOptionItem(8, "Noise Control (ANC)"),
    GestureOptionItem(3, "Voice Assistant"),
    GestureOptionItem(13, "Switch Device"),
    GestureOptionItem(17, "Game Mode"),
    GestureOptionItem(0, "None (Disabled)"),
)

fun gestureOptionName(id: Int): String =
    GESTURE_OPTIONS.firstOrNull { it.id == id }?.name ?: "None (Disabled)"

fun formatAncLevelName(level: Int): String = when (level) {
    0x04 -> "Max"
    0x03 -> "Moderate"
    0x02 -> "Mild"
    else -> "Smart"
}

fun formatPromptVolume(vol: Int): String = when (vol) {
    0 -> "Mute"
    1 -> "Low"
    2 -> "Medium"
    3 -> "High"
    else -> "Default"
}

fun formatAutoPowerOff(mins: Int): String =
    if (mins <= 0) "Never" else "${mins}m"

fun formatWearLabel(status: Int): Pair<String, WearBadgeTone> = when {
    status == 3 || status == 7 -> "● In Ear" to WearBadgeTone.SUCCESS
    status >= 0 && (status and 0x04) == 0 && (status and 0x01) == 0 -> "In Case" to WearBadgeTone.DIM
    status == 1 || status == 5 -> "Off Ear" to WearBadgeTone.PRIMARY
    else -> "Offline" to WearBadgeTone.DIM
}

fun isLocalPhoneDevice(context: Context, dev: RealmeProtocol.DeviceInfo): Boolean {
    if (dev.isCurrent) return true
    try {
        val localMac = Settings.Secure.getString(context.contentResolver, "bluetooth_address")
        if (!localMac.isNullOrEmpty() && !localMac.equals("02:00:00:00:00:00", ignoreCase = true)) {
            if (localMac.equals(dev.getMacString(), ignoreCase = true)) return true
        }
    } catch (_: Exception) {}

    val devName = dev.name?.trim().orEmpty()
    if (devName.isEmpty()) return false
    val curDevName = Settings.Global.getString(context.contentResolver, "device_name")
    if (!curDevName.isNullOrBlank() && devName.equals(curDevName.trim(), ignoreCase = true)) return true

    val btName = try {
        val bm = context.getSystemService(BluetoothManager::class.java)
        bm?.adapter?.name
    } catch (_: SecurityException) {
        null
    }
    if (!btName.isNullOrBlank() && devName.equals(btName.trim(), ignoreCase = true)) return true
    if (!Build.MODEL.isNullOrBlank() && devName.equals(Build.MODEL.trim(), ignoreCase = true)) return true
    return false
}

fun resolveDeviceIconRes(dev: RealmeProtocol.DeviceInfo): Int {
    if (dev.deviceType == 1) return R.drawable.ic_device_laptop
    if (dev.deviceType == 2) return R.drawable.ic_device_tablet
    val n = dev.name?.lowercase().orEmpty()
    return when {
        n.contains("tab") || n.contains("ipad") -> R.drawable.ic_device_tablet
        n.contains("lap") || n.contains("cdc5") || n.contains("macbook") ||
            n.contains("thinkpad") || n.contains("dell") || n.contains("hp") ||
            n.contains("notebook") -> R.drawable.ic_device_laptop
        n.contains("pc") || n.contains("desktop") || n.contains("h310m") ||
            n.contains("motherboard") || n.contains("tower") -> R.drawable.ic_device_pc
        n.contains("phone") || n.contains("s24") || n.contains("poco") ||
            n.contains("iphone") || n.contains("pixel") || n.contains("galaxy") ||
            n.contains("oneplus") || n.contains("realme") || n.contains("xiaomi") -> R.drawable.ic_device_phone
        else -> R.drawable.ic_nav_devices
    }
}

fun buildAirBudsUiState(
    context: Context,
    service: BudsService?,
    state: BudsState?,
    isRinging: Boolean,
): AirBudsUiState {
    val prefs = context.getSharedPreferences("airbridge_prefs", Context.MODE_PRIVATE)
    val lastMac = prefs.getString("last_known_mac", "60:55:56:F9:98:FD") ?: "60:55:56:F9:98:FD"
    val lastFw = prefs.getString("last_known_firmware", "1.1.0.104") ?: "1.1.0.104"
    val appVer = try {
        "v" + context.packageManager.getPackageInfo(context.packageName, 0).versionName
    } catch (_: Exception) {
        "v1.7.0"
    }
    val suppressPref = prefs.getBoolean("pref_suppress_google", true)
    val notifGranted = AirBudsNotificationListener.isPermissionGranted(context)
    val showNotif = service?.isShowNotification ?: prefs.getBoolean("pref_show_notification", true)
    val hasBonded = service?.hasBondedBuds() ?: true

    if (state == null) {
        return AirBudsUiState(
            hasBondedBuds = hasBonded,
            deviceAddress = lastMac,
            firmwareVersion = lastFw,
            appVersion = appVer,
            showNotification = showNotif,
            notificationAccessGranted = notifGranted,
            suppressGooglePref = suppressPref,
            isRinging = isRinging,
        )
    }

    val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    val isInCall = am != null && (am.mode == AudioManager.MODE_IN_CALL || am.mode == AudioManager.MODE_IN_COMMUNICATION)
    val isLocalPlaying = state.isLocalA2dpPlaying || (am != null && (am.isMusicActive || isInCall))

    val mappedDevices = state.devices.orEmpty().map { dev ->
        val mac = dev.getMacString()
        val isLocal = isLocalPhoneDevice(context, dev)
        val rawName = dev.name?.trim().orEmpty()
        val fallbackName = if (mac.length >= 5) "Device (${mac.takeLast(5)})" else "Device (BT)"
        val displayName = when {
            isLocal -> "This Phone"
            rawName.isNotEmpty() -> rawName
            else -> fallbackName
        }
        val isPending = !state.pendingConnectingMac.isNullOrEmpty() &&
            state.pendingConnectingMac.equals(mac, ignoreCase = true) && !dev.isConnected
        val autoAllowed = service?.isDeviceAutoConnectAllowed(mac) ?: true
        DeviceUiItem(
            raw = dev,
            displayName = displayName,
            mac = mac,
            iconRes = resolveDeviceIconRes(dev),
            isLocal = isLocal,
            isConnected = dev.isConnected,
            isPending = isPending,
            isAutoConnectAllowed = autoAllowed,
            isInCall = isLocal && isInCall,
            isLocalAudioPlaying = isLocal && isLocalPlaying,
        )
    }

    val connectedFirst = mappedDevices.filter { it.isConnected || it.isPending }
        .sortedByDescending { it.isLocal }
    val historyRest = mappedDevices.filter { !it.isConnected && !it.isPending }
    val orderedDevices = connectedFirst + historyRest

    val resolvedMac = state.deviceAddress?.takeIf { it.isNotBlank() } ?: lastMac
    val resolvedFw = state.firmwareVersion?.takeIf { it.isNotBlank() && it != "--" } ?: lastFw

    return AirBudsUiState(
        connState = state.connState,
        hasBondedBuds = hasBonded,
        deviceName = state.deviceName ?: "realme Buds Air 8",
        deviceAddress = resolvedMac,
        firmwareVersion = resolvedFw,
        appVersion = appVer,
        codecName = state.codecName ?: "--",
        statusText = state.statusText ?: "○ Disconnected",
        batteryLeft = state.batteryLeft,
        batteryRight = state.batteryRight,
        batteryCase = state.batteryCase,
        chargingLeft = state.chargingLeft,
        chargingRight = state.chargingRight,
        chargingCase = state.chargingCase,
        wearLeft = state.wearLeft,
        wearRight = state.wearRight,
        wearCase = state.wearCase,
        ancMode = state.ancMode,
        ancLevel = state.ancLevel,
        ancHoldCycleMask = state.ancHoldCycleMask,
        isHelmetMode = state.isHelmetMode,
        caselessOffMode = state.caselessOffMode,
        inCaselessStandby = state.inCaselessStandby,
        smartWearAutoTrans = state.smartWearAutoTrans,
        personalAncStored = state.personalAncStored,
        personalAncStatus = state.personalAncStatus,
        fitTestLeft = state.fitTestLeft,
        fitTestRight = state.fitTestRight,
        promptVolume = state.promptVolume,
        autoPowerOffMinutes = state.autoPowerOffMinutes,
        highVolumeBoost = state.highVolumeBoost,
        batteryHealthStatus = state.batteryHealthStatus,
        eqPreset = state.eqPreset,
        eqBands = state.eqBands.toList(),
        autoAnswer = state.autoAnswer,
        inEarDetection = state.inEarDetection,
        gameMode = state.gameMode,
        dynamicBass = state.dynamicBass,
        dynamicBassLevel = state.dynamicBassLevel,
        spatialAudio = state.spatialAudio,
        windNoiseReduction = state.windNoiseReduction,
        vocalEnhancement = state.vocalEnhancement,
        hiResAudio = state.hiResAudio,
        goldenSound = state.goldenSound,
        dualDeviceEnabled = state.dualDeviceEnabled,
        devices = orderedDevices,
        gestureLeftSingle = state.gestureLeftSingle,
        gestureLeftDouble = state.gestureLeftDouble,
        gestureLeftTriple = state.gestureLeftTriple,
        gestureLeftHold = state.gestureLeftHold,
        gestureRightSingle = state.gestureRightSingle,
        gestureRightDouble = state.gestureRightDouble,
        gestureRightTriple = state.gestureRightTriple,
        gestureRightHold = state.gestureRightHold,
        showNotification = showNotif,
        notificationAccessGranted = notifGranted,
        suppressGooglePref = suppressPref,
        isRinging = isRinging,
    )
}
