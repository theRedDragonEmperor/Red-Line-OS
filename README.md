<div align="center">

<img src="docs/assets/redline_logo.png" alt="RedLine OS Logo" width="128"/>

<br/><br/>

<img src="docs/assets/hero_banner.svg" alt="RedLine OS — Tactical Motorsport Cockpit" width="100%"/>

<br/><br/>

[![Status](https://img.shields.io/badge/Status-Active_Android_Build-22C55E?style=for-the-badge&logo=android&logoColor=white)](PLAN.md)
[![Latest APK](https://img.shields.io/badge/Download-Latest_APK-FF2A2A?style=for-the-badge&logo=github&logoColor=white)](https://github.com/theRedDragonEmperor/Red-Line-OS/releases/tag/latest)
[![Maps](https://img.shields.io/badge/Maps-MapLibre_%2B_OSRM-38BDF8?style=for-the-badge&logo=openstreetmap&logoColor=white)](docs/03_screens_and_navigation.md)
[![Media](https://img.shields.io/badge/Media-Mochy_%2B_Lyrics_%2B_Calls-F59E0B?style=for-the-badge&logo=musicbrainz&logoColor=white)](docs/01_architecture_services.md)
[![Telemetry](https://img.shields.io/badge/Telemetry-50Hz_IMU_%2B_Room-A855F7?style=for-the-badge&logo=speedtest&logoColor=white)](docs/02_database_schema.md)
[![Auto Update](https://img.shields.io/badge/OTA-GitHub_Auto_Update-EF4444?style=for-the-badge&logo=rocket&logoColor=white)](.github/workflows/release-apk.yml)

<br/>

<h3>A distraction-free, glove-friendly motorcycling cockpit OS for handlebar-mounted Android phones.</h3>

*Uniting **MapLibre Native + OSRM** turn-by-turn navigation, **auto-detected media & live lyrics** (**Mochy**, Spotify, YT Music, Podcasts), **call & notification ticker**, **50 Hz phone-IMU telemetry**, **sidebar-tabbed Settings**, **Radial 15s Crash SOS**, and **in-app GitHub Auto-Update**.*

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

## Core Feature Grid

| Navigation & Live Map | Media, Lyrics & Calls |
| :--- | :--- |
| **5-Engine Live-Traffic & Open-Source Routing** — **TomTom Live-Traffic Motorcycle** (real Indian `traffic=true` jam-aware ETA + NH/SH road numbers + `thrilling` twisty mode) + keyless auto-failover (**`Valhalla` motorcycle**, **`FOSSGIS OSRM`**, **`Project OSRM`**, **`BRouter`**); **9-engine search** (+ **Google Maps / WhatsApp link resolver** & optional `Google Places` / `Mappls`), **Room Frequent Routes (`MIGRATION_3_4`)**, & **Fuel Finder**. | **Auto-Detect Media Bridge** — Mirrors **Mochy**, Spotify, YT Music & Podcasts via `MediaSessionManager` with `64dp–80dp` glove-friendly controls & `±15s` podcast skip. |
| **HiDPI `@2x` Maps & 4 Rider Markers** — `Stealth`, `Terrain`, `Satellite`, `Daylight` (MapTiler `@2x` retina, auto-`1x` on low-end, or keyless `Esri` / `OpenTopoMap`), `AUTO` Heading-Up ↔ `N` North-Up compass, plus `Delta`, `Sportbike`, `Naked` & `Helmet` markers. | **Live Lyrics (`LyricsRepository`)** — Synced lyrics overlay with Beat Glow, Typewriter & Tilt-Flip animations plus DataStore font/style controls inside sidebar-tabbed **Settings**. |
| **Open-Meteo Weather & Road Alerts** — Live temp/rain/wind pill + storm/fog warnings, offline **Speed Camera / Toll Plaza (`<1.5 km`)** alerts, and **5s full-screen Overspeed Flash** with chime. | **Call Bridge & Notification Ticker** — Hands-free incoming call HUD (`CallBridgeController`) + non-intrusive riding notification ticker (`NotificationTickerController`). |

| Telemetry, Garage & Safety | Smart OS & Auto-Update |
| :--- | :--- |
| **50 Hz Orientation-Aware IMU & Calibrated GPS** — Remapped Accel+Gyro lean angle (`0°` upright in every orientation), stale-seed/jump-guarded high-accuracy GPS, **auto-record on route start + auto-end/save/GPX on arrival (`<=45m`) + 1-tap `End Ride`**, `Room` ride/service/fuel logs, & **Ride Summary PNG (`RideSummaryCardExporter`)**. | **Cyber Grid Splash, Live Clock & OLED HUD** — **Cyber Grid Glitch + 5-Pod F1/MotoGP Lights** launch (clean sub-bass lights-out chime); **live `HH:mm:ss • EEE, dd MMM` (`tnum`) clock** in both **Taskbar** & **OLED HUD**, Trip Timer, Next Turn Progress Bar, Fuel/Rest estimates, & **low-end auto-optimization**. |
| **Radial 15s Crash SOS & ICE Card** — `>4.5G` impact detection, radial countdown arc, `I'M OK` / `CALL 112` / `SEND NOW`, plus **WearOS + Apple Watch BLE** companion. | **In-App GitHub Auto-Update** — `AppUpdateManager` checks standard **`latest` GitHub Releases** (`prerelease: false`) with in-Settings **Checking / Up-to-Date** status popups & shared debug keystore signing. |

</div>

<br/>

<img src="docs/assets/shift_divider.svg" alt="Shift Light Divider" width="100%"/>

<div align="center">

## System Architecture

</div>

```mermaid
flowchart LR
    UI["Compose Cockpit UI<br/>(60/40 HUD • Taskbar • Sidebar Settings • SOS)"]
    SVC["Unified CockpitForegroundService<br/>(location | mediaPlayback | connectedDevice)"]
    NAV["MapLibre + OSRM + RoadAlerts<br/>(GPX • Open-Meteo • SpeedCam/Toll)"]
    MED["Media, Lyrics & Call Bridge<br/>(MediaSession • Lyrics • Call/Ticker • TTS)"]
    IMU["50Hz IMU + OBD-II Engine<br/>(Lean° • >4.5G Crash • ELM327)"]
    OTA["Watch BLE & Auto-Update<br/>(WearOS / Apple BLE • GitHub APK)"]
    DB["Room DB + DataStore<br/>(Rides • Bikes • Fuel • Lyrics Prefs)"]

    UI <-->|"StateFlow / MVI"| SVC
    SVC --> NAV
    SVC --> MED
    SVC --> IMU
    SVC <--> OTA
    SVC <--> DB
```

<br/>

<img src="docs/assets/shift_divider.svg" alt="Shift Light Divider" width="100%"/>

<div align="center">

## Quick Start & Auto-Release APK

</div>

<div align="center">

| Method | Steps |
| :--- | :--- |
| **1. Direct APK Install** | Download **`RedLineOS-debug.apk`** from [**GitHub Releases (`latest`)**](https://github.com/theRedDragonEmperor/Red-Line-OS/releases/tag/latest) — rebuilt automatically on every push to `main` via [release-apk.yml](.github/workflows/release-apk.yml) with shared keystore signing. |
| **2. Build in Android Studio** | Open this folder with **Gradle JDK → Eclipse Temurin 17** (`compileSdk 35`, `minSdk 26`). *(Optional)* Add `GEOAPIFY_API_KEY`, `TOMTOM_API_KEY`, `MAPTILER_API_KEY` to git-ignored `local.properties` — or leave blank for 100% keyless open-source maps & weather. |

</div>

<br/>

<div align="center">

<sub>Built with Kotlin • Jetpack Compose • Hilt • MapLibre Native • OSRM • Open-Meteo • Room • DataStore</sub>

</div>
