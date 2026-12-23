<div align="center">

<img src="docs/assets/redline_logo.png" alt="RedLine OS Logo" width="128"/>

<br/><br/>

<img src="docs/assets/hero_banner.svg" alt="RedLine OS — Tactical Motorsport Cockpit" width="100%"/>

<br/><br/>

[![Status](https://img.shields.io/badge/Status-Active_Android_Build_(39_Kotlin_Files)-22C55E?style=for-the-badge&logo=android&logoColor=white)](PLAN.md)
[![Latest APK](https://img.shields.io/badge/Download-Latest_APK-FF2A2A?style=for-the-badge&logo=github&logoColor=white)](https://github.com/theRedDragonEmperor/Red-Line-OS/releases/tag/latest)
[![Maps](https://img.shields.io/badge/Maps-MapLibre_%2B_OSRM_%2B_BRouter-38BDF8?style=for-the-badge&logo=openstreetmap&logoColor=white)](docs/03_screens_and_navigation.md)
[![Media](https://img.shields.io/badge/Media-Mochy_%2B_Lyrics_%2B_Calls-F59E0B?style=for-the-badge&logo=musicbrainz&logoColor=white)](docs/01_architecture_services.md)
[![Telemetry](https://img.shields.io/badge/Telemetry-50Hz_IMU_%2B_Room-A855F7?style=for-the-badge&logo=speedtest&logoColor=white)](docs/02_database_schema.md)
[![Wearables](https://img.shields.io/badge/Watch-WearOS_%2B_Apple_BLE-EF4444?style=for-the-badge&logo=smartwatch&logoColor=white)](docs/04_permissions_and_edge_cases.md)

<br/>

<h3>A distraction-free, glove-friendly motorcycling cockpit OS for handlebar-mounted Android phones.</h3>

*Uniting **MapLibre Native + OSRM** turn-by-turn navigation, **auto-detected media & live lyrics** (**Mochy**, Spotify, YT Music, Podcasts), **call & notification ticker**, **50 Hz phone-IMU telemetry**, **WearOS + Apple Watch BLE** sync, **Radial 15s Crash SOS**, and **in-app GitHub Auto-Update**.*

</div>

<br/>

<img src="docs/assets/shift_divider.svg" alt="Shift Light Divider" width="100%"/>

<div align="center">

## Live Cockpit Layout Preview

<img src="docs/assets/cockpit_preview.svg" alt="RedLine OS 60/40 Cockpit & 2-Layer Taskbar Preview" width="100%"/>

</div>

<br/>

<img src="docs/assets/shift_divider.svg" alt="Shift Light Divider" width="100%"/>

<div align="center">

## Why RedLine OS?

</div>

Standard phone maps and music players aren't built for riding with thick gloves at highway speeds or across zero-signal mountain passes. **RedLine OS** turns any handlebar-mounted Android phone into a dedicated **Tactical Motorsport** instrument cluster:

| Pillar | What It Solves |
| :--- | :--- |
| **60 / 40 Landscape Split** | Auto-scaling landscape-locked (`sensorLandscape`) 60% **MapLibre Native** navigation + 40% oversized (`64dp–80dp`) Album-Art Hero media controls, instant **Map ↔ Media flip**, **`AUTO` Heading-Up ↔ `N` North-Up** compass, and GPS-anchored **Recenter**. |
| **2-Layer OS Taskbar** | **Layer 1:** Live `Speed` (overspeed flash + Shift-Light chime), dynamic **`LEAN°` ↔ `ETA + LEFT km`**, `COV km`, `ALT`, **Open-Meteo Weather**, optional **OBD-II** (`Gear • RPM • °C`), `● GPS`, **Signal Watchdog**, Clock/Battery.<br/>**Layer 2:** `Nav / Library / Rides` dock, live **`⛽ Fuel`** & **`🍽 Food`** route pills, and Quick Shortcuts (`Camera`, `Dialer`, `Torch`, **`⚙ Settings`**). |
| **Open-Source Routing & Alerts** | Live **OSRM (`steps=true`)** road routing (`Twisty` alternates / `Fastest` / `Gravel`), **Geoapify / Nominatim** autocomplete & reverse-geocoding, **Open-Meteo** live rain/fog/wind warnings, **Speed Camera & Toll Plaza (`<1.5 km`)** proximity alerts, and `.gpx` import/export. |
| **Media, Lyrics & Call Bridge** | Auto-detects **Mochy**, Spotify, YT Music & Podcasts via `MediaSessionManager` with **live Lyrics (`LyricsRepository`)**, `±15s` podcast skips, **Call Bridge & Notification Ticker**, and `AudioFocus` (`MAY_DUCK`) + `<240ms` motorsport chimes. |
| **Garage, Share Card & Auto-Update** | **Multi-Bike Profiles** (`Duke 390` / `Himalayan 450`), `Room` ride/service/fuel logs, **Shareable Ride Summary PNG (`RideSummaryCardExporter`)** for WhatsApp/IG, and **In-App GitHub Auto-Update (`AppUpdateManager`)** via `FileProvider`. |
| **50 Hz IMU, Watch & Radial SOS** | Phone-native **50 Hz** lean angle (`0°` calibrate), **`>4.5G` Radial `15s` Crash SOS** + **Medical ICE Card**, and **WearOS + Apple Watch BLE GATT** turn/overspeed haptics & SOS sync. |

<br/>

<img src="docs/assets/shift_divider.svg" alt="Shift Light Divider" width="100%"/>

<div align="center">

## System Architecture

</div>

```mermaid
flowchart LR
    UI["Compose Cockpit UI<br/>(60/40 HUD • Taskbar • Garage • Library • SOS)"]
    SVC["Unified CockpitForegroundService<br/>(location | mediaPlayback | connectedDevice)"]
    NAV["MapLibre + OSRM + RoadAlerts<br/>(Offline/Online • GPX • Open-Meteo)"]
    MED["Media, Lyrics & Call Bridge<br/>(MediaSession • Media3 • AudioFocus • TTS)"]
    IMU["50Hz IMU + OBD-II Engine<br/>(Lean° • >4.5G Crash • ELM327)"]
    WATCH["Watch & Auto-Update<br/>(WearOS / Apple BLE • GitHub APK)"]
    DB["Room DB + DataStore<br/>(Rides • Bikes • Fuel • Badges)"]

    UI <-->|"StateFlow / MVI"| SVC
    SVC --> NAV
    SVC --> MED
    SVC --> IMU
    SVC <--> WATCH
    SVC <--> DB
```

<br/>

<img src="docs/assets/shift_divider.svg" alt="Shift Light Divider" width="100%"/>

<div align="center">

## Tech Stack & Android Modules (`39` Kotlin Files)

</div>

| Layer | Technology / Modules | Purpose |
| :--- | :--- | :--- |
| **Language & Build** | **Kotlin 2.0 • Jetpack Compose • Hilt • Gradle 8.9** | Declarative 60fps cockpit (`compileSdk 35`, `minSdk 26`, `JDK 17`), MVI `StateFlow` |
| **Core & Service** | `MainActivity`, `RedLineApp`, `CockpitForegroundService`, `RedLineTheme`, `UserPreferencesRepository` | `sensorLandscape` fullscreen, Android 14+ foreground service (`RECEIVER_NOT_EXPORTED`), `DataStore` |
| **Navigation & Live APIs** | `MapLibrePanel`, `OsrmRoutingRepository`, `GeocodingRepository`, `OpenMeteoWeatherRepository`, `RoadAlertRepository`, `RouteAlertHelpers`, `GpxParser`, `GpxExporter`, `RouteLauncherOverlay` | Hardware-accelerated maps (`MapTiler` / watermark-free `Esri` & `OpenTopoMap`), keyless OSRM & Open-Meteo, GPX, weather/camera/toll alerts |
| **Media, Lyrics & Calls** | `MediaBridgeController`, `LyricsRepository`, `LibraryScreen`, `CallBridgeController`, `NotificationTickerController`, `RedLineNotificationListener`, `AudioFocusManager`, `TtsEngine` | Auto-detect external players, synced lyrics, call/notification ticker, `MAY_DUCK` TTS & `<240ms` chimes |
| **Telemetry, Garage & Safety** | `RedLineDatabase`, `DatabaseModule`, `RedLineRepository`, `ImuTelemetryEngine`, `ObdElm327Manager`, `GarageScreen`, `RideSummaryCardExporter`, `CrashSosOverlay`, `WatchCompanionBridge`, `AppUpdateManager` | `Room` persistence, 50 Hz IMU lean & crash detection, OBD-II, PNG ride card export, Watch BLE & GitHub auto-updater |

<br/>

<img src="docs/assets/shift_divider.svg" alt="Shift Light Divider" width="100%"/>

<div align="center">

## Quick Start & Auto-Release APK

</div>

1. **Install Latest APK Directly:** Download **`RedLineOS-debug.apk`** from [GitHub Releases (`latest`)](https://github.com/theRedDragonEmperor/Red-Line-OS/releases/tag/latest) — automatically rebuilt on every push to `main` via [release-apk.yml](.github/workflows/release-apk.yml).
2. **Build in Android Studio:**
   - Open this folder with **Gradle JDK → Eclipse Temurin 17**
   - *(Optional)* Add `GEOAPIFY_API_KEY`, `TOMTOM_API_KEY`, `MAPTILER_API_KEY` to git-ignored `local.properties` *(leave blank to use 100% keyless open-source `Esri` / `OpenTopoMap` / `OSRM` / `Nominatim` / `Open-Meteo`)*
   - Run **Build → Build APK(s)**

<br/>

<img src="docs/assets/shift_divider.svg" alt="Shift Light Divider" width="100%"/>

<div align="center">

## Blueprint Docs & Interactive Prototypes

</div>

| File | Description |
| :--- | :--- |
| **[PLAN.md](PLAN.md)** | Master roadmap, locked decisions, and Phase Gates |
| **[01 — Architecture & Services](docs/01_architecture_services.md)** | Unified `CockpitForegroundService`, Media/Lyrics/Calls bridge, AudioFocus & OBD-II |
| **[02 — Database & Storage](docs/02_database_schema.md)** | `Room` entities (`rides`, `track_points`, `fuel_logs`, `bike_profiles`, etc.) & `DataStore` |
| **[03 — Screens & Navigation](docs/03_screens_and_navigation.md)** | Compose Navigation Graph, 2-Layer Taskbar, Map touches & Safety Lockout |
| **[04 — Permissions & Edge Cases](docs/04_permissions_and_edge_cases.md)** | Android 11–15 permissions, `<queries>`, and 12 real-world riding mitigations |
| **[05 — UI Design System](docs/05_ui_design_system.md)** | Tactical Motorsport tokens (Dark/Daylight/Accents), Typography, Motion & Toast rules |
| **[Interactive OS Simulator](docs/prototypes/redline_os_prototype.html)** | Full HTML prototype — test MotoGP Boot, OSRM routing, Styles, Settings, Watch & Crash SOS |
| **[Interactive Boot Intro](docs/prototypes/splash_screen.html)** | Standalone MotoGP Check Boot Intro + Web Audio synthesizer preview |

<details>
<summary><b>Prototype Test Bench Guide — Flows Ready to Try Live in Browser</b></summary>

- **MotoGP Check Boot:** Click `▶ Boot MotoGP` (or reload) to preview the `~2.55s` starting-grid gantry, IMU/GPS waveforms, and exhaust launch audio dissolving into the cockpit.
- **Map, OSRM Routing & HUD Controls:** Map starts clean in **Free Ride** (red route shows only after choosing a destination); search any city with **live autocomplete / `Enter` / `SpeechRecognition` voice mic** to draw a **real OSRM road route (`steps=true`)**, zoom freely across **`zoom 3–17`** (`5×3` wide watermark-free tiles), tap `Recenter` (silently snaps to current GPS `z=14`), toggle **`AUTO` / `N`** compass, switch **Rider Marker**, open the **simplified vertical Map Style Picker**, view **Open-Meteo live weather**, drag the **Brightness Pill**, flip 60/40 ↔ 40/60, or open **`⚙ Settings`**.
- **Auto-Detect Media & Helmet Safety:** Cycle `AUTO • MOCHY` → Spotify → Local FLAC → Podcast (`±15s` skips), open the Queue drawer, test **Moving Typing Lockout** (`>10 km/h`), toggle `Helmet BT` drop/auto-resume, and test `Overheat` → thermal chime + smooth OLED transition.
- **Dual Smartwatch & Crash SOS:** Toggle `⌚ Watch HUD` or switch between **WearOS** & **Apple Watch Ultra** to trigger distinct `~1.35s` watch splash screens, push speed above `overspeedLimitKmh` for wrist haptic buzz + Shift-Light chime, and hit `Crash >4.5G` for synchronized Radial `15s` countdown + Watch SOS Takeover.

</details>
