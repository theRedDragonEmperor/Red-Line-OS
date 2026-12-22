<div align="center">

<img src="docs/assets/redline_logo.png" alt="RedLine OS Logo" width="120"/>

<br/>

<img src="docs/assets/hero_banner.svg" alt="RedLine OS Hero Banner" width="100%"/>

<br/>

[![Status](https://img.shields.io/badge/Status-Active_Android_Build_(All_5_Phases)-22C55E?style=for-the-badge&logo=android&logoColor=white)](PLAN.md)
[![Latest APK](https://img.shields.io/badge/Download-Latest_APK-FF2A2A?style=for-the-badge&logo=github&logoColor=white)](https://github.com/theRedDragonEmperor/Red-Line-OS/releases/tag/latest)
[![Platform](https://img.shields.io/badge/Android-Kotlin_%2B_Compose-22C55E?style=for-the-badge&logo=android&logoColor=white)](docs/01_architecture_services.md)
[![Maps](https://img.shields.io/badge/Maps-MapLibre_%2B_BRouter-38BDF8?style=for-the-badge&logo=openstreetmap&logoColor=white)](docs/03_screens_and_navigation.md)
[![Media](https://img.shields.io/badge/Media-Mochy_%2B_Media3-F59E0B?style=for-the-badge&logo=musicbrainz&logoColor=white)](docs/01_architecture_services.md)
[![Telemetry](https://img.shields.io/badge/Telemetry-Phone_IMU_%2B_Room-A855F7?style=for-the-badge&logo=speedtest&logoColor=white)](docs/02_database_schema.md)
[![Wearables](https://img.shields.io/badge/Watch-WearOS_%2B_Apple_BLE-EF4444?style=for-the-badge&logo=smartwatch&logoColor=white)](docs/04_permissions_and_edge_cases.md)

<br/>

**A distraction-free, glove-friendly motorcycling cockpit OS for handlebar-mounted Android phones.**  
*Uniting offline MapLibre navigation, auto-detected media control (**Mochy**, Spotify, Local FLAC/MP3), helmet Bluetooth audio routing, 100% phone-sensor telemetry, dual **WearOS + Apple Watch BLE GATT** wrist sync, and **Radial 15s Crash SOS**.*

</div>

<img src="docs/assets/shift_divider.svg" alt="Shift Light Divider" width="100%"/>

## Live Cockpit Layout Preview

<div align="center">
  <img src="docs/assets/cockpit_preview.svg" alt="RedLine OS 60/40 Cockpit & 2-Layer Taskbar Preview" width="100%"/>
</div>

---

## Why RedLine OS?

Standard phone maps and music players aren't built for riding with thick gloves at highway speeds or across zero-signal mountain passes. **RedLine OS** turns any handlebar-mounted Android phone into a dedicated **Tactical Motorsport** instrument cluster:

| Pillar | What It Solves |
| :--- | :--- |
| **60 / 40 Landscape Split** | Auto-scaling landscape-locked (`sensorLandscape`) 60% interactive MapLibre navigation + 40% oversized (`64dp–80dp`) Album-Art Hero media controls, **Animated Route Glow + Flat Traveled Path**, **Smooth GPU Camera Follow**, **`AUTO` Heading-Up ↔ `N` North-Up Compass**, instant **Map ↔ Media flip**, and silent **Recenter**. |
| **2-Layer OS Taskbar** | **Layer 1:** Live `Speed` (overspeed flash), dynamic **`LEAN°` ↔ `ETA + LEFT km`**, `COV km`, `ALT`, `● GPS`, **Signal Watchdog**, Clock/Battery.<br/>**Layer 2:** Equal-width `Nav / Library / Rides` dock, live **`⛽ Next Fuel`** & **`🍽 Next Hotel/Dhaba`** route pills, and Quick Shortcuts (`Camera`, `Dialer`, `Flashlight`, **`⚙ Settings`**). |
| **Zero-Signal Offline Touring** | On-device **BRouter** (`Twisty`, `Fastest`, `Gravel`), regional `.pmtiles`/`.mbtiles` packs, offline POIs, **Daylight Sunset Countdown**, **Toll/Border alerts**, and **Voice/Hazard GPS pins**. |
| **Auto-Detect Media & Mochy** | Automatically detects whichever app is playing (**Mochy**, Spotify, YT Music, Podcasts) with 3-tier **live Album Art**, `Palette` cover glow, `Seek / Shuffle / Repeat / Queue`, and `±15s` podcast skips. |
| **WearOS + Apple Watch Sync** | Live wrist Turn + Speed mirror, **overspeed haptic vibration** (`> overspeedLimitKmh`), and **bi-directional Watch SOS Takeover** via WearOS `MessageClient` or Android **`BluetoothGattServer` ↔ `watchOS CoreBluetooth`**. |
| **100% Phone-Sensor & Radial SOS** | Lean angle (`0°` calibrate), `0–60` / `0–100 km/h`, G-force, and **`>4.5G` Radial `15s` Crash SOS** (sonar waves, `15s` blackbox audio, siren + Beacon strobe & **ICE Card**) via built-in sensors alone. |

---

## System Architecture

```mermaid
flowchart LR
    UI["Compose Cockpit UI<br/>(60/40 HUD • 2-Layer Taskbar • Settings • SOS)"]
    SVC["Unified CockpitForegroundService<br/>(location | mediaPlayback | connectedDevice)"]
    NAV["MapLibre Native + BRouter<br/>(Offline Maps • Twisty • GPX • Solar)"]
    MED["Auto-Detect Media Bridge<br/>(Mochy/Spotify + Media3 + AudioFocus)"]
    IMU["Phone Sensor Engine<br/>(GPS 1Hz + Accel/Gyro 50Hz + Thermal)"]
    WATCH["Smartwatch Companion<br/>(WearOS MessageClient + Apple BLE GATT)"]
    DB["Room DB + DataStore<br/>(Rides • Fuel • Docs • Memos • Hazards)"]

    UI <-->|"StateFlow / MVI"| SVC
    SVC --> NAV
    SVC --> MED
    SVC --> IMU
    SVC <--> WATCH
    SVC <--> DB
```

<img src="docs/assets/shift_divider.svg" alt="Shift Light Divider" width="100%"/>

## Tech Stack & Engineering Choices

| Layer | Technology | Why It Was Chosen |
| :--- | :--- | :--- |
| **Language & UI** | **Kotlin + Jetpack Compose** | Declarative 60fps cockpit layouts, smooth `Crossfade`/`Scale` transitions, Material 3 theming |
| **Architecture & DI** | **Clean Architecture + MVI + Hilt** | Unidirectional `StateFlow` state across UI and background services with zero race conditions |
| **Background Lifecycle** | **Unified `CockpitForegroundService`** | Runs `location`, `mediaPlayback`, and `connectedDevice` by composition in one lifecycle |
| **Maps & Rendering** | **MapLibre Native + OpenStreetMap** | Free hardware-accelerated vector maps, 1-tap 4-style switcher (`Stealth`, `Terrain`, `Satellite`, `Daylight`), regional offline packs |
| **Routing & GPX** | **BRouter (Offline) + GPX Parser** | Lightweight on-device **Twisty / Fastest / Gravel** profiles, multi-stop trips, `.gpx` import/export |
| **Media — External** | **`MediaSessionManager` + `NotificationListenerService` + `Palette`** | Auto-detects **Mochy**, Spotify, YT Music & Podcasts; resolves 3-tier album art + ambient cover glow + Queue/Seek sync |
| **Media — Local** | **AndroidX Media3 (`ExoPlayer`)** | Gapless offline FLAC/MP3 playback with `MediaStore` folder scanning and embedded cover art |
| **Helmet Audio & Voice** | **`TextToSpeech` + `AudioFocus` (`MAY_DUCK`) + `SpeechRecognizer`** | Smooth music ducking during turn prompts, **Motorsport Alert Chimes** (`pit` Double Beep, `motogp` Triple Chirp, `shift` Overspeed Triple Ping w/ `4.5s` cooldown, customizable **Thermal Chime** in Settings), **Independent Music vs Nav TTS Volume Balance**, speed-adaptive boost (`>80 km/h`), **traffic-stop `-30%` dip (`<5 km/h`)** |
| **Smartwatch & BLE Sync** | **WearOS `MessageClient` + Android `BluetoothGattServer` ↔ `watchOS CoreBluetooth`** | Mirrors turns, speed, overspeed haptic buzz, and full Watch SOS takeover screen to both WearOS watches and Apple Watch Ultra without cellular/iPhone relay |
| **Telemetry, SOS & Storage** | **`FusedLocationProviderClient` + `SensorManager` + Room DB + `DataStore`** | 50 Hz IMU complementary filter, `10s` batched crash-safe DB writes, `15s` blackbox audio SOS, fuel mileage, service & document vault |

---

## Visual Design System ("Tactical Motorsport")

<details>
<summary><b>Click to expand Themes, Typography, Boot Intro & Smooth Thermal Transitions</b></summary>

- **Color Modes & In-OS Settings:** **RedLine Dark** (`#070709` OLED), **Sun Daylight** high-contrast light mode, **OLED Minimal HUD** (`#000000` turn arrow + speed only), **Brand Accents** (`RedLine Red`, `KTM Orange`, `Kawasaki Green`, `Yamaha Blue`), and a full **`⚙ Settings`** overlay (Daylight, Flip Cockpit, Moving Typing Lockout, Speed Limit `60–120 km/h`, Watch Target & Haptic toggles, BT Auto-Resume, Hydration timer, Reset).
- **Monochrome Vector Iconography & Glassmorphic Spring Alerts:** Crisp vector SVG icons throughout the cockpit (dark & daylight aware) plus translucent obsidian alert pills (`440ms` spring overshoot + neon top streak & laser sweep) anchored cleanly beside/above `Recenter` (and `z-[60]` above modals/SOS).
- **Two-Way Thermal Transition:** Overheating (`THERMAL_STATUS_SEVERE`) smoothly crossfades (`450ms–500ms` `Crossfade + Scale`) into **OLED Minimal HUD**, and cooling down (`10s` hysteresis) smoothly restores the full 60/40 Cockpit.
- **Typography & Ergonomics:** Bundled `Space Grotesk` / `Inter` with **tabular numerals (`tnum`)** so speed/lean digits never jitter; `64dp–80dp` glove-friendly primary buttons; `>10 km/h` moving keyboard lockout; radial `15s` SOS crimson strobe + dual sonar waves.
- **Landscape MotoGP Boot Intro (`~2.5s`):** Diagonal checkered & apex telemetry grid + live dual IMU/GPS calibration waveforms → 8-LED shift bar with double redline strobe + 5 red starting-grid gantry pods → pit-board laser/glitch lock → simultaneous **"LIGHTS OUT"** blackout + fuel-pump prime / 5 gantry beeps / exhaust launch blip → buttery `450ms` `Crossfade/Scale` into pre-warmed Cockpit.

</details>

---

## 5-Phase Roadmap

<details open>
<summary><b>Click to collapse/expand Phased Build Plan & Phase Gates</b></summary>

1. **Phase 1 — Cockpit Shell & Media Deck (MVP):** 60/40 Landscape HUD (+ instant Flip), 2-Layer OS Taskbar (`Speed`, `COV`, `ALT`, **Signal Watchdog**, `Nav/Library/Rides` dock, **`⚙ Settings`** + Camera/Dialer/Torch shortcuts), **In-OS Settings Overlay** (Daylight, Flip, Moving Lockout toggle, Speed Limit `60–120`, Watch Haptics, BT Auto-Resume, Hydration timer, Reset), **OEM Battery-Kill Autostart Deep Links**, **Overspeed Visual Alert**, **Music vs Nav TTS Volume Balance**, **Monochrome SVG Iconography + Glassmorphic Spring Alerts**, live MapLibre GPS canvas + 4-Style Switcher + **Tactical Brightness Pill** (drag/tap) + **Silent Pan/`1.0x` Zoom `Recenter`**, **Auto-detect Media** (**Mochy** / Spotify / YT Music / Podcasts) + 3-tier **live Album Art** + Album-Art Hero Deck (**Shuffle/Repeat**, **Podcast `±15s` Skip**, **Seek Bar + Timestamps**, **Up Next Queue**, dynamic `Open <App>`), Built-in Media3 Local FLAC/MP3 player.
2. **Phase 2 — Navigation & Offline Touring:** BRouter offline twisty/fastest/gravel routing, **Corner Difficulty & Hairpin Preview Badge** (`R3 HAIRPIN • 30 km/h`), Taskbar **`ETA`** + live **`LEFT km`** + along-route **`⛽ Next Fuel`** & **`🍽 Next Hotel/Dhaba`** pills, multi-stop planner (`A → B → C → D`), `.gpx` import & waypoints, offline POI search, **Daylight/Sunset Countdown**, **Offline Toll & State Border Alerts (`2 km`)**, **Voice Memo & 1-Tap Hazard/Pothole GPS Pins**, TTS audio ducking, Regional Offline Map Manager.
3. **Phase 3 — Telemetry & Garage:** Phone-native IMU lean angle (`0°` calibration → Taskbar **`LEAN°`**), auto ride recorder (`10s` batched writes + GPX export), **Multi-Bike Garage Profiles**, **Rider Badges & Touring Milestones**, personal Weekly/Monthly Riding Stats, **Shareable Ride Summary Card**, **"Where Did I Park?" Auto-Pin**, **Fuel Mileage (`km/L`) & Expense Tracker**, **Pre-Ride Checklist**, **Hydration/Break Reminder**, Bike Service km tracker, Document Vault (RC, Insurance, PUC).
4. **Phase 4 — OS Polish:** Landscape **MotoGP Check Boot Intro (`~2.5s`)** (`450ms` buttery `Crossfade/Scale` into Cockpit), Auto Day/Night switch + **Tunnel Auto-Night Mode**, OLED Minimal HUD, **Overheating Protection** (two-way smooth `Crossfade + Scale` with `10s` hysteresis), Speed-adaptive volume (`>80 km/h` boost + **`<5 km/h` Traffic-Stop `-30%` Dip**), **Smart Playlist Mood Switch (`City` vs `Highway >70 km/h`)**, **Handlebar BT Remote Button Mapping**, **Riding Auto-Reply SMS** (on missed call while moving), Auto-launch & auto-play on Helmet BT connect, Brand Accent Themes, Auto-backup `.zip`.
5. **Phase 5 — Safety, Convoy & Pro Telemetry (v2):** **Crash/Fall Detection + Radial `15s` SOS Screen + Medical ICE Card** (sonar radar waves, `15s` blackbox audio clip, accelerated siren + Beacon strobe, 3-step live dispatch checklist, `I'M OK — CANCEL` / `CALL 112 / ICE` / `SEND SOS NOW`, `O+` Blood/Allergy/Bike card), Fuel Range & Pump Alerts, **Lightweight Convoy Mode + Regroup Alert (`>2 km` behind)**, **Optional BLE TPMS (`F/R PSI` + Low-PSI Alert)**, **Bi-Directional Smartwatch Companion (`WearOS` + `Apple Watch Ultra BLE GATT`)** with **Turn & Overspeed (`> overspeedLimitKmh`) Haptic Vibration** plus **Dedicated Watch SOS Takeover Face** (sweeping ring countdown, wrist `I'M OK`/`SEND`, Apple Action Button cancel & direct Watch-side SOS trigger), `0–60` / `0–100 km/h` & G-Force stats, optional OBD-II Bluetooth dongle support.

</details>

---

## Native Android Project Status (`app/`)

RedLine OS is now an **active native Kotlin + Jetpack Compose Android project** (**39 Kotlin files**) running on hardware via Android Studio (**JDK 17 • Gradle 8.9 • AGP 8.7.3 • compileSdk 35 • minSdk 26**):

- **Core & Service Layer:** `MainActivity`, `RedLineApp`, `CockpitForegroundService` (`location|mediaPlayback|connectedDevice`, `RECEIVER_NOT_EXPORTED`), `RedLineTheme`, `AudioFocusManager`, `TtsEngine` (synthesized `<240ms` motorsport chimes).
- **Persistence & Telemetry:** `RedLineDatabase` (`Room` entities/DAOs + `DatabaseModule`), `RedLineRepository`, `UserPreferencesRepository` (`DataStore`), `ImuTelemetryEngine` (50 Hz lean + `>4.5G` impact hook), `ObdElm327Manager`.
- **Navigation & Live APIs:** `MapLibrePanel` (`MapTiler` optional → watermark-free `Esri` / `OpenTopoMap`), `OsrmRoutingRepository` (`steps=true`), `GeocodingRepository` (`Geoapify` optional → keyless `Nominatim`), `OpenMeteoWeatherRepository` (keyless), `RoadAlertRepository`, `RouteAlertHelpers` (live weather & speed camera/toll alerts), `GpxParser`, `GpxExporter`, `RouteLauncherOverlay`.
- **UI, Media, Calls, Safety, Watch & Updates:** `CockpitScreen`, `CockpitViewModel`, `PermissionWizardScreen`, `MotoGpBootOverlay`, `OledMinimalHud`, `CrashSosOverlay`, `GarageScreen`, `RideSummaryCardExporter` (PNG share card), `LibraryScreen`, `MediaBridgeController`, `LyricsRepository`, `CallBridgeController`, `NotificationTickerController`, `RedLineNotificationListener`, `WatchCompanionBridge`, `AppUpdateManager` (GitHub rolling release auto-updater via `FileProvider`), custom adaptive launcher icons (`res/mipmap-*`, `ic_launcher_background.xml`), and Android 12+ splash theme (`res/values-v31/`).

> [!IMPORTANT]
> **Security:** Optional API keys (`GEOAPIFY_API_KEY`, `TOMTOM_API_KEY`, `MAPTILER_API_KEY`) stay strictly inside git-ignored **`local.properties`** (Android `BuildConfig`) and **`docs/prototypes/local_keys.js`** (web prototype). Zero keys are committed to GitHub.

---

## Project Blueprint & Interactive Prototypes

| File | Description |
| :--- | :--- |
| **[PLAN.md](PLAN.md)** | Master roadmap, locked decisions, and Phase Gates |
| **[01 — Architecture & Services](docs/01_architecture_services.md)** | Unified `CockpitForegroundService`, Mochy/Media3 bridge, AudioFocus & Traffic Dip |
| **[02 — Database & Storage](docs/02_database_schema.md)** | Room entities (`rides`, `track_points`, `fuel_logs`, `voice_memos`, `hazard_pins`, etc.) & `DataStore` |
| **[03 — Screens & Navigation](docs/03_screens_and_navigation.md)** | Compose Navigation Graph, 2-Layer Taskbar, Map touches & Safety Lockout |
| **[04 — Permissions & Edge Cases](docs/04_permissions_and_edge_cases.md)** | Android 11–15 permissions (incl. `BLUETOOTH_ADVERTISE`), `<queries>`, and 12 real-world failure mitigations |
| **[05 — UI Design System](docs/05_ui_design_system.md)** | Tactical Motorsport tokens (Dark/Daylight/Accents), Typography, Motion & Toast rules |
| **[Interactive OS Simulator](docs/prototypes/redline_os_prototype.html)** | Full HTML prototype — test MotoGP Boot, Map Pan/Zoom/Recenter, Auto-Detect Media, `⚙ Settings`, WearOS/Apple Watch Overspeed & Crash SOS |
| **[Interactive Boot Intro](docs/prototypes/splash_screen.html)** | Standalone MotoGP Check Boot Intro + Web Audio synthesizer preview |
| **[GitHub Pages Launcher](docs/index.html)** | Live browser landing page (`Settings -> Pages -> main /docs`) |

<details>
<summary><b>Prototype Test Bench Guide — Flows Ready to Try Live</b></summary>

- **MotoGP Check Boot:** Click `▶ Boot MotoGP` (or reload) to preview the `~2.55s` starting-grid gantry, IMU/GPS waveforms, and exhaust launch audio dissolving into the cockpit.
- **Map, OSRM Routing & HUD Controls:** Map starts clean in **Free Ride** (red route shows only after choosing a destination); search any city with **live autocomplete / `Enter` / `SpeechRecognition` voice mic** to draw a **real OSRM road route (`steps=true`)** with auto-advancing turn steps & ETA, zoom freely across **`zoom 3–17`** (`5×3` wide watermark-free tiles), tap `Recenter` (silently snaps to current GPS `z=14`), toggle **`AUTO` / `N`** compass, switch **Rider Marker** (`Delta Arrow` / `Sportbike`), open the **simplified vertical Map Style Picker** (`Stealth`, `Terrain`, `Satellite`, `Daylight`), view **Open-Meteo live weather**, drag the **Brightness Pill**, flip 60/40 ↔ 40/60, or open **`⚙ Settings`** (incl. **Thermal Chime** preview & optional **OBD-II Bike Sync**). *(Optional `Geoapify` / `TomTom` / `MapTiler` keys live only in git-ignored `docs/prototypes/local_keys.js` — zero keys committed.)*
- **Auto-Detect Media, Alert Chimes & Helmet Safety:** Cycle `AUTO • MOCHY` → Spotify → Local FLAC → Podcast (`±15s` skips), open the Queue drawer, test **Helmet TTS Chimes** (`pit` / `motogp`), push speed above `overspeedLimitKmh` for **Shift-Light Triple Ping (`4.5s` cooldown)** + wrist haptic buzz, test **Moving Typing Lockout** (`>10 km/h`), toggle `Helmet BT` drop/auto-resume, and test `Overheat` → thermal chime + smooth OLED transition.
- **Dual Smartwatch & Crash SOS:** Toggle `⌚ Watch HUD` or switch between **WearOS** & **Apple Watch Ultra** to trigger distinct `~1.35s` watch splash screens (**WearOS:** radial tach sweep + 5 gantry LEDs; **Apple Watch:** squircle neon trace + Orange Action flare, with instant Crown/Action skip), and hit `Crash >4.5G` (or the Watch `SOS` pill) to test synchronized Radial `15s` countdown + Watch SOS Takeover with bidirectional `I'M OK` / `SEND`.

</details>
