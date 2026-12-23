<div align="center">

<img src="docs/assets/redline_logo.png" alt="RedLine OS Logo" width="120"/>

<br/><br/>

<img src="docs/assets/hero_banner.svg" alt="RedLine OS — Animated MotoGP Cyber-Grid Hero Banner" width="100%"/>

<br/><br/>

[![Android](https://img.shields.io/badge/Android-minSdk_26_%7C_targetSdk_35-22C55E?style=for-the-badge&logo=android&logoColor=white)](app/build.gradle.kts)
[![Download Latest APK](https://img.shields.io/badge/Download-Latest_APK-FF2A2A?style=for-the-badge&logo=github&logoColor=white)](https://github.com/theRedDragonEmperor/Red-Line-OS/releases/tag/latest)
[![Routing](https://img.shields.io/badge/Routing-TomTom_%2B_Valhalla_%2B_OSRM-38BDF8?style=for-the-badge&logo=openstreetmap&logoColor=white)](app/src/main/java/com/redline/os/feature/navigation/OsrmRoutingRepository.kt)
[![Search](https://img.shields.io/badge/Search-9--Engine_%2B_Maps_Links-F59E0B?style=for-the-badge&logo=googlemaps&logoColor=white)](app/src/main/java/com/redline/os/feature/navigation/GeocodingRepository.kt)
[![Telemetry](https://img.shields.io/badge/IMU-50Hz_Orientation--Aware-A855F7?style=for-the-badge&logo=speedtest&logoColor=white)](app/src/main/java/com/redline/os/feature/telemetry/ImuTelemetryEngine.kt)
[![Auto Update](https://img.shields.io/badge/OTA-GitHub_Auto--Update-EF4444?style=for-the-badge&logo=rocket&logoColor=white)](.github/workflows/release-apk.yml)

<br/>

<h3>A distraction-free, glove-friendly motorcycling cockpit OS built for handlebar-mounted Android phones.</h3>

<p>
  <sub><b>MapLibre Native</b> • <b>TomTom Live-Traffic Motorcycle</b> • <b>Valhalla / OSRM / BRouter</b> • <b>Auto-Detected Media &amp; Live Lyrics</b> • <b>50Hz IMU</b> • <b>Radial 15s Crash SOS</b> • <b>OTA Auto-Update</b></sub>
</p>

</div>

<br/>

<img src="docs/assets/shift_divider.svg" alt="F1 Shift Light Divider" width="100%"/>

<div align="center">

## Live Animated 60/40 Cockpit Simulation

<img src="docs/assets/cockpit_preview.svg" alt="RedLine OS Live Animated Cockpit Preview" width="100%"/>

<p><sub>Landscape <code>60/40</code> split (with 1-tap <b>Flip</b>) • 2-Layer OS Taskbar • Live <b><code>HH:mm:ss • dd MMM</code></b> clock • Moving marker &amp; sonar turn ripple • Spinning vinyl &amp; synced lyrics deck</sub></p>

</div>

<br/>

<img src="docs/assets/shift_divider.svg" alt="F1 Shift Light Divider" width="100%"/>

<div align="center">

## 5-Engine Live-Traffic &amp; Open-Source Routing Cascade

<img src="docs/assets/routing_engine.svg" alt="Animated 5-Engine Routing Failover Pipeline" width="100%"/>

</div>

<br/>

<div align="center">

## Complete Feature Matrix

| Navigation &amp; Maps | Media, Lyrics &amp; Calls |
| :--- | :--- |
| **5-Engine Auto-Failover Routing** — **TomTom Live-Traffic Motorcycle** (`traffic=true`, NH/SH numbers, `thrilling` twisty mode) + keyless **Valhalla Motorcycle**, **FOSSGIS OSRM**, **Project OSRM**, &amp; **BRouter**. | **Auto-Detect Media Bridge** — Mirrors **Mochy**, Spotify, YT Music &amp; Podcasts via `MediaSessionManager` with `64–80dp` glove-friendly controls, seek bar, queue, shuffle/repeat &amp; `±15s` skip. |
| **9-Engine Search + WhatsApp/Maps Links** — Parallel merge across **ArcGIS**, **Open-Meteo**, **Overpass Nearby**, **Photon**, **Nominatim**, **TomTom**, **Geoapify** (+ optional **Google Places** &amp; **Mappls**). Paste **`lat,lng`** or **`maps.app.goo.gl`** links directly! | **Animated Synced Lyrics** — `LyricsRepository` with English/Hinglish translations, **Beat Glow**, **Typewriter**, **Tilt-Flip**, Wipe Fill, Blur Depth &amp; font size controls inside sidebar-tabbed **Settings**. |
| **HiDPI `@2x` Maps &amp; 4 Rider Markers** — `Stealth`, `Terrain`, `Satellite`, `Daylight` (MapTiler `@2x` retina, auto-`1x` on low-end, or keyless `Esri` / `OpenTopoMap`), `AUTO` Heading-Up ↔ `N` North-Up, **4 markers** (`Delta`, `Sportbike`, `Naked`, `Helmet`). | **Hands-Free Call Bridge &amp; Ticker** — Incoming SIM/VoIP call popup (`Answer` / `Decline`) + non-intrusive 3.4s phone notification ticker tucked inside the taskbar. |
| **Frequent Routes &amp; Auto-Record Lifecycle** — Room **v4 (`MIGRATION_3_4`)** saves visited destinations (`3×` badge, 1-tap relaunch). New route **auto-starts ride recording**; arrival **`≤45m`** or **`End Ride`** auto-saves, exports `.gpx` &amp; sets parking pin. | **Speed-Adaptive Audio &amp; Helmet TTS** — `AudioFocus` ducking, pit-radio turn chimes, traffic-stop `-30%` dip, BT reconnect auto-resume, clean sub-bass F1 lights-out chime &amp; 5s overspeed shift flash. |

</div>

<br/>

<img src="docs/assets/shift_divider.svg" alt="F1 Shift Light Divider" width="100%"/>

<div align="center">

## Safety, Telemetry &amp; Smart OS

<img src="docs/assets/safety_telemetry.svg" alt="Animated IMU Lean Gauge, Crash SOS, OTA Auto-Update and OLED HUD" width="100%"/>

</div>

<br/>

| System Capability | Why It Matters on a Real Ride |
| :--- | :--- |
| **50 Hz Orientation-Aware IMU** | Remaps axes across `ROTATION_0/90/180/270` so upright landscape phones always read **`0°`** (zero false red spikes!), with flat-on-desk damping & shortest-angle `Zero IMU 0°`. |
| **Live Seconds + Date Clock (`tnum`)** | Identical crisp **`HH:mm:ss • EEE, dd MMM`** pill in both **Taskbar Layer 1** and **OLED Minimal HUD**, aligned to second boundaries with cached formatters. |
| **Radial 15s Crash SOS &amp; ICE Card** | `>4.5G` impact + speed-drop check triggers countdown ring, `I'M OK`, `CALL 112`, `SEND NOW`, &amp; editable Medical ICE Card synced with active bike plate. |
| **Thermal OLED HUD &amp; Low-End Profile** | Auto-switches on `THERMAL_STATUS_SEVERE` (or manual toggle) to pure `#000000` HUD with Clock, Trip Timer, Next Turn bar &amp; Fuel/Rest estimates. `DevicePerfProfile` tunes blur/tiles/animations on ≤4 GB RAM devices. |
| **Smartwatch &amp; OTA Auto-Update** | WearOS `MessageClient` + Apple Watch Ultra BLE GATT server bridge. `AppUpdateManager` checks standard **`latest` GitHub Releases** (`prerelease: false`) with shared debug keystore signing &amp; in-Settings Checking / Up-to-Date popups. |

<br/>

<img src="docs/assets/shift_divider.svg" alt="F1 Shift Light Divider" width="100%"/>

<div align="center">

## System Architecture

</div>

```mermaid
flowchart LR
    UI["Compose Cockpit UI<br/>(60/40 Split • Taskbar • OLED HUD • Settings • SOS)"]
    SVC["Unified CockpitForegroundService<br/>(Calibrated GPS • Media • BT • Thermal)"]
    NAV["5-Engine Routing + 9-Engine Search<br/>(TomTom Live • Valhalla • OSRM • BRouter • Maps Links)"]
    MED["Media, Lyrics &amp; Call Bridge<br/>(MediaSession • Translations • TTS • Alerts)"]
    IMU["50Hz Orientation-Aware IMU + OBD-II<br/>(Lean° • &gt;4.5G Crash • ELM327)"]
    DB["Room DB v4 (MIGRATION_3_4) + DataStore<br/>(Rides • Route History • Garage • Pins • ICE)"]
    OTA["GitHub OTA Auto-Update + Watch BLE<br/>(Shared Keystore • Latest Release)"]

    UI <-->|"StateFlow / MVI"| SVC
    SVC --> NAV
    SVC --> MED
    SVC --> IMU
    SVC <--> DB
    SVC <--> OTA
```

<br/>

<img src="docs/assets/shift_divider.svg" alt="F1 Shift Light Divider" width="100%"/>

<div align="center">

## Quick Start &amp; Optional API Keys

</div>

| Method | Instructions |
| :--- | :--- |
| **1. Direct APK Install** | Grab **`RedLineOS-debug.apk`** from [**GitHub Releases (`latest`)**](https://github.com/theRedDragonEmperor/Red-Line-OS/releases/tag/latest) — rebuilt automatically on every push to `main` via [release-apk.yml](.github/workflows/release-apk.yml) (`prerelease: false`, shared keystore). |
| **2. Build in Android Studio** | Open this repo with **Gradle JDK → Eclipse Temurin 17** (`compileSdk 35`, `minSdk 26`, Gradle `8.13`, AGP `8.13.2`). |

<details>
<summary><b>Optional API Keys (<code>local.properties</code> / GitHub Secrets) — zero hardcoded keys!</b></summary>

<br/>

Leave any key blank and RedLine OS falls back cleanly to 100% keyless open-source maps, weather &amp; routing:

```properties
# Optional — git-ignored local.properties (or add as GitHub Actions secrets)
TOMTOM_API_KEY=         # Enables live-traffic motorcycle routing, thrilling mode & traffic raster layer
MAPTILER_API_KEY=       # Enables @2x HiDPI retina map tiles
GEOAPIFY_API_KEY=       # Enhances autocomplete & reverse geocoding
GOOGLE_PLACES_API_KEY=  # Optional Google Places API (New) search depth
MAPPLS_API_KEY=         # Optional Mappls (MapmyIndia) Indian POI autosuggest
```

</details>

<br/>

<div align="center">

<sub>Built with Kotlin • Jetpack Compose • Hilt • Room • DataStore • Media3 • MapLibre Native • TomTom • Valhalla • OSRM • BRouter • Open-Meteo</sub>

</div>
