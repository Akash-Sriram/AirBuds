# AirBuds

A lightweight, open-source Android companion app for **realme Buds Air 8 (Model: `RMA2503`)**, built with a **Kotlin + Jetpack Compose** Samsung One UI-inspired interface over a **Java** Classic Bluetooth RFCOMM/SPP (`0x1101`) & BLE Fast Pair (`0xFE2C`) engine.

- No account login, no ads, and no analytics/tracking (`INTERNET` permission is used solely by `AppUpdater` to check GitHub Releases).
- R8-shrunk signed release APK size is **~1.3 MB** (`minSdk 26`, `targetSdk 35`).

> **Compatibility**: Tuned specifically for **realme Buds Air 8 (`RMA2503`, firmware `1.1.0.104`)**. Other Realme / OPPO / OnePlus earbuds on Bestechnic (BES) chipsets may work partially depending on firmware opcodes.

---

## Features

### Home
- **Battery & Wear Telemetry**: Live battery percentage, charging indicator, and hardware wear state (`In Ear`, `Off Ear`, `In Case`, `Offline`) for Left bud, Right bud, and Charging Case, plus active codec badge and one-tap **Re-sync**.
- **Noise Control**: Instant switching between **Noise cancellation**, **Off**, and **Transparency**.
- **Multipoint Quick Switcher & Device Manager**: View connected devices and paired history (`This Phone`, laptops, tablets), take over audio (`Play Here`), connect/disconnect secondary devices, lock preferred routing, toggle per-device **auto-connect shield**, or unpair devices (`Manage all`).
- **Quick Wear Modes**:
  - **In-Ear Detection**: Auto play/pause audio when earbuds are inserted or removed.
  - **Caseless / Pocket Off Mode**: Automatically switches ANC Off and locks touch sensors when both earbuds are left out of your ears without the case, then restores ANC/EQ when worn again.
  - **Ride / Helmet Mode**: Locks touch and in-ear sensors to prevent accidental helmet taps.

### Sound & EQ
- **Noise Control Tuning (`1×3`)**: **ANC Level** (`Smart`, `Max`, `Moderate`, `Mild`), **Wind Noise Reduction**, and **Enhance Voices** (Transparency vocal clarity).
- **Equalizer Presets & 6-Band Curve**: `2×2` presets (**Serenade**, **Original**, **Clear Bass**, **Deep Bass**) plus **Custom Equalizer** with an interactive 6-band draggable canvas (`62Hz`, `250Hz`, `1kHz`, `4kHz`, `8kHz`, `16kHz` across `-6` to `+6 dB`).
- **Audio Enhancements (`2×2` + Calibration)**: **Spatial Audio**, **High-res LHDC**, **Dynamic Bass** (with level `1–5` slider), **Volume Boost**, and **Golden Sound** (12-step left/right hearing compensation test written directly to earbud DSP).

### Gestures
- Independent **Left earbud** / **Right earbud** remapping for **Single tap**, **Double tap**, **Triple tap**, and **Touch & hold** (`Play / Pause`, `Next Track`, `Previous Track`, `Noise Control`, `Voice Assistant`, `Switch Device`, `Game Mode`, `None`).
- **Touch Lock Guard**: Automatically displays lock state and prevents edits while **Ride / Helmet Mode** or **Pocket Off Mode** is active.
- **Noise Control Cycling**: Configure which modes (**ANC**, **Transparency**, **Off**) cycle on Touch & Hold.

### More & Device
- **Smart Listening**: **1-Bud Auto-Transparency** (switches the remaining bud to Transparency when one is removed), **Game Mode** (`~45ms` low latency), and **Auto-Answer Calls**.
- **Tools & Calibration**: **Ring Buds** acoustic locator chime (with loud-volume safety confirmation), **Earbud Fit Test** acoustic seal check, **Personalized ANC Sweep**, **Voice Prompt Volume** (`Mute` / `Low` / `Medium` / `High`), and **Auto Power-Off Sleep Timer**.
- **Notifications & System Integration**:
  - Persistent status-bar battery & ANC control card (`RemoteViews`) and Android **Quick Settings** tiles (`AirBuds ANC`, `AirBuds Game`).
  - **Hide Google Fast Pair Card**: Suppresses duplicate Google Fast Pair popups via Android `NotificationListenerService`.
- **About Earbuds**: Hardware model, firmware, MAC address, **Check updates** (GitHub Releases APK installer), and **Factory reset**.

---

## Architecture

AirBuds uses a **hybrid architecture**:

- **UI Layer (`src/org/airbridge/tws/MainActivity.kt`, `src/org/airbridge/tws/ui/`)**: 100% **Kotlin + Jetpack Compose + Material 3**, edge-to-edge layout, `HorizontalPager` tab navigation, reactive `StateFlow` UI snapshot (`AirBudsUiState`), `rememberSaveable` configuration/rotation persistence, and XML `@color/*` tokens supporting **Android 12+ Material You / Samsung One UI dynamic colors** (`values-v31` / `values-night-v31`).
- **Bluetooth & Protocol Engine (`src/org/airbridge/tws/*.java`)**: Battle-tested **Java** service (`BudsService`), LEB128 stream reassembler (`BudsFramer`), wire protocol codecs (`RealmeProtocol`), QS tiles (`AncTileService`, `GameModeTileService`), and notification listener (`AirBudsNotificationListener`).
- **Notification Views (`res/layout/notification_buds_*.xml`)**: Standard Android XML `RemoteViews` for system status-bar notifications.

---

## Known Hardware & OS Limitations

- **Classic BT Only in Shipped Firmware (`1.1.0.104`)**: Although the BES silicon supports Bluetooth 5.4 Dual-Mode (`BR/EDR + BLE`), Realme's shipped firmware exposes Classic `A2DP` (`LHDC 5.0 / AAC / SBC`), `HFP`, `AVRCP`, and `SPP` without `LE Audio / LC3` profiles.
- **No Unsigned Firmware OTA**: The earbud bootloader enforces Realme's cryptographic signature keys; flashing custom or unsigned firmware is blocked to prevent bricking. Use the official realme Link / HeyMelody app for official OTA updates.
- **Active Audio Flag Masked**: The earbud MCU reports `0x00` for streaming state in `0x8112` multipoint packets, so active media routing is arbitrated by hardware playback state.
- **Remote Radio Wake & Call Routing**: Companion apps cannot wake earbuds over Bluetooth once their radio powers down out-of-case, nor override low-level firmware HFP call routing or case-gated sensor calibration.
- **Android OS Permission Gates**: Programmatic local phone unpair/disconnect requires `BLUETOOTH_PRIVILEGED` (AirBuds opens Android Bluetooth Settings instead), and suppressing Google Fast Pair cards requires manual user opt-in in Notification Access settings.

---

## Acknowledgements

Protocol specifications, framing logic, and reverse-engineering research draw from:

- [QuickBuds](https://github.com/spizganed/QuickBuds) by [spizganed](https://github.com/spizganed) — wire protocol (`PROTOCOL.md`), LEB128 packet framer, and model catalog.
- [BudsLink](https://github.com/maniacx/BudsLink) by [maniacx](https://github.com/maniacx) — Realme profiles, 6-band EQ mappings, and gesture tables.
- [OppoPodsManager](https://github.com/Zhaoyi-ya/OppoPodsManager) by [Zhaoyi-ya](https://github.com/Zhaoyi-ya) — incremental sliding-buffer decoder and multipoint handling.
- [OppoPods](https://github.com/Leaf-lsgtky/OppoPods) by [Leaf-lsgtky](https://github.com/Leaf-lsgtky) — packet encoders/parsers and Android RFCOMM controller.
- [Pods-Protocol-Reverse-Engineering](https://github.com/Star-ZER0/Pods-Protocol-Reverse-Engineering) by [Star-ZER0](https://github.com/Star-ZER0) — byte-level opcode documentation and ANC SET vs NOTIFY differences.
- [OPPO-Pods-Win](https://github.com/Zhaoyi-ya/OPPO-Pods-Win) by [Zhaoyi-ya](https://github.com/Zhaoyi-ya) — desktop RFCOMM controller reference.
- [DevPods](https://github.com/ORION2809/DevPods) by [ORION2809](https://github.com/ORION2809) — gesture event routing reference.

## License

[GNU General Public License v3.0](LICENSE)
