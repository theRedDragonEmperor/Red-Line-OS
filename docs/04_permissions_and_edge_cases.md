# 04 — Android Permissions, Manifest Queries & Edge Case Matrix

> **Goal:** Zero silent Android 11–15 permission rejections and graceful recovery from every real-world riding failure.  
> **Implementation Status:** Wired in `app/src/main/AndroidManifest.xml`, `PermissionWizardScreen.kt` (OEM Autostart/Battery deep links), and `CockpitForegroundService.kt` (`RECEIVER_NOT_EXPORTED` + BT disconnect safety pause).

---

## 1. Required Android Permissions & Manifest Setup

| Permission / Manifest Entry | Why Needed | Runtime / Special Flow |
| :--- | :--- | :--- |
| `ACCESS_FINE_LOCATION` + `ACCESS_BACKGROUND_LOCATION` | GPS speed, map tracking, ride recording when screen dims | Two-step prompt ("While using" -> "Allow all the time") |
| `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_LOCATION` + `FOREGROUND_SERVICE_MEDIA_PLAYBACK` + `FOREGROUND_SERVICE_CONNECTED_DEVICE` | Required by Android 14+ for unified `CockpitForegroundService` | Declared in `AndroidManifest.xml` |
| `POST_NOTIFICATIONS` (Android 13+) | Required to show persistent Cockpit notification & service expiry alerts | Runtime prompt |
| `BIND_NOTIFICATION_LISTENER_SERVICE` | Auto-detect **Mochy**, Spotify, YT Music via `MediaSessionManager` + extract live Album Art | Deep-link to System *Notification Access* settings |
| `<queries>` (`<intent>` `ACTION_MAIN` / `MediaBrowserService`) | Android 11+ package visibility required for `PackageManager.getLaunchIntentForPackage()` (`Open Mochy` / `Spotify`) | Declared in `AndroidManifest.xml` |
| `BLUETOOTH_CONNECT` + `BLUETOOTH_SCAN` + `BLUETOOTH_ADVERTISE` (Android 12+) | Detect Helmet BT auto-launch/play, scan/connect optional **OBD-II ELM327/BLE** & TPMS sensors, and run BLE GATT Peripheral service for Apple Watch / companion haptics | Runtime prompt |
| `READ_MEDIA_AUDIO` (Android 13+) / `READ_EXTERNAL_STORAGE` | Scan local `/Music` FLAC/MP3 files | Runtime prompt |
| `RECORD_AUDIO` | Voice destination search via helmet mic | Runtime prompt |
| `SEND_SMS` + `READ_PHONE_STATE` (Optional) | Crash Detection SOS live GPS pin & opt-in **Riding Auto-Reply SMS** on missed calls while moving | Runtime prompt + explicit opt-in |
| `WRITE_SETTINGS` (Optional) | Edge-swipe brightness (fallback: window `LayoutParams.screenBrightness`, which needs zero permission) | System *Modify System Settings* toggle |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Prevent OEM (Xiaomi/OnePlus/Samsung) background kills | Onboarding prompt |

> **Zero-Permission Quick Shortcuts:** Taskbar Camera and Dialer launch via `MediaStore.ACTION_IMAGE_CAPTURE` / `Intent.ACTION_DIAL`, and Flashlight uses `CameraManager.setTorchMode()` — **none of these require `CAMERA` or `CALL_PHONE` runtime permissions.**

---

## 2. Failure Modes & Edge Case Matrix

| Scenario | What Could Go Wrong | RedLine OS Mitigation |
| :--- | :--- | :--- |
| **GPS Lost in Tunnel / Canyon** | Speed drops to `0`, map jumps, ride splits | Hold last valid heading, show `GPS Searching` amber dot on Taskbar, dead-reckon smoothly up to 15s, resume `TrackPoint` logging on lock without splitting the ride |
| **Mochy / Spotify Killed by OS** | Media Deck goes blank & Play does nothing | Show `"<App> sleeping"` badge with **1-tap `Launch <App>`** button, or auto-fallback to Built-in Local FLAC player |
| **Helmet BT Disconnects Mid-Ride** | Music blasts out of handlebar phone speaker | Listen for `ACTION_ACL_DISCONNECTED` & `AudioManager.ACTION_AUDIO_BECOMING_NOISY` -> **immediately pause all media** + switch TTS to visual banner only |
| **Phone Overheating in Sunlight** | Thermal throttling lags MapLibre FPS or shuts phone down | Listen to `PowerManager.THERMAL_STATUS_SEVERE` -> drop MapLibre FPS to `20fps`, dim screen slightly, and smoothly crossfade (`450ms` `Crossfade + Scale`) to **OLED Minimal HUD** (`#000000`); when cooled to `MODERATE/NONE` for `10s` (hysteresis), smoothly transition back to full 60/40 Cockpit |
| **Crash Detection False Positive** | Dropping phone / hitting pothole triggers fake SOS | Multi-stage gate: `Impact > 4.5G` **AND** lean drop + `Speed ~0` **AND** `Stationary 15s` -> obsidian **Radial 15s SOS Screen** (accelerating siren + Beacon strobe + **Dedicated Watch SOS Takeover Face (`WearOS` / `Apple Watch`)** + **15s Blackbox audio**) with giant **"I'M OK — CANCEL"**, **`CALL 112/ICE`**, **`SEND NOW`**, bidirectional Watch `I'M OK`/`SEND`/Trigger sync, live dispatch checklist & high-contrast **Medical ICE Card** |
| **App Crash / Battery Dies Mid-Ride** | Entire ride log lost | Active `RideEntity` has `endedAt = null` in Room DB and `TrackPointEntity` flushes every `10s`; next launch detects unfinished ride and offers **Resume or Save** |
| **Incoming Phone Call** | Nav TTS talks over caller or call goes unanswered at 90 km/h | `AudioFocusManager` catches `AUDIOFOCUS_LOSS_TRANSIENT` -> pauses local media & switches Nav prompts to **visual-only**; if missed while `speedKmh > 15f` & opt-in enabled, sends **Riding Auto-Reply SMS** |
| **Unpaved / Missing Road in BRouter** | Off-route recalculation loops endlessly | Cap auto-recalculation to max 1 retry per `15s`; if no routable road within `100m`, switch to **Breadcrumb Bearing Line** back to route |
| **No Offline Map Pack & Zero Signal** | Map renders blank or crashes while starting route | **Signal Watchdog** (`ConnectivityManager`) flags `OFFLINE` pill on Taskbar; shows non-blocking `"Offline map pack missing"` banner, keeps GPS speed/trip logging, **offline solar sunset countdown**, & Media Deck 100% functional |
| **Phone in Tankbag / Pocket (WearOS + Apple Watch v2)** | Apple Watch can't use `MessageClient` or Android `WatchConnectivity` directly without an iPhone | **WearOS** uses `MessageClient`; **Apple Watch** connects directly via a tiny **`watchOS CoreBluetooth` companion app** talking to RedLine OS's Android **`BluetoothGattServer` BLE service** (advertising turn, speed & `overspeedLimitKmh` triggers to `WKInterfaceDevice` Taptic Engine — zero cellular/iPhone needed mid-ride) |
| **Aggressive OEM Background Kills (Xiaomi / OnePlus / Samsung)** | OS kills `CockpitForegroundService` after 20 min of screen lock | **Onboarding Wizard** detects `Build.MANUFACTURER` and opens exact OEM Autostart / Unrestricted Battery settings (`dontkillmyapp` deep-link intent) |
| **Entering Unlit Tunnel in Sun Daylight Mode** | Bright white Daylight UI blinds rider inside dark tunnel | **Tunnel Auto-Night Mode** detects OSM `tunnel=yes` lookahead or sudden `Sensor.TYPE_LIGHT` drop -> smoothly dims/switches to Dark Cockpit, then restores Daylight on exit |
| **Accidental Portrait Rotation Mid-Ride** | Phone vibrates/tilts on handlebar and collapses 60/40 HUD | Lock `MainActivity` to **`android:screenOrientation="sensorLandscape"`** (allows both left & right landscape mounts while blocking portrait rotation); web prototype enforces `@media (orientation: portrait)` lock overlay |
