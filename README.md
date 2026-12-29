<div align="center">

<img src="docs/assets/redline_logo.png" alt="RedLine OS Logo" width="120"/>

<br/><br/>

<img src="docs/assets/hero_banner.svg" alt="RedLine OS — Animated MotoGP Cyber-Grid Hero Banner" width="100%"/>

<br/><br/>

[![Android](https://img.shields.io/badge/Android-minSdk_26_%7C_targetSdk_35-22C55E?style=for-the-badge&logo=android&logoColor=white)](app/build.gradle.kts)
[![Download Latest APK](https://img.shields.io/badge/Download-Latest_APK-FF2A2A?style=for-the-badge&logo=github&logoColor=white)](https://github.com/theRedDragonEmperor/Red-Line-OS/releases/tag/latest)
[![Dual UI](https://img.shields.io/badge/Dual_UI-Liquid_Glass_%E2%87%84_Horizon_OS-2563EB?style=for-the-badge&logo=materialdesign&logoColor=white)](app/src/main/java/com/redline/os/core/ui/theme/RedLineTheme.kt)
[![Routing](https://img.shields.io/badge/Routing-TomTom_%2B_Valhalla_%2B_OSRM-38BDF8?style=for-the-badge&logo=openstreetmap&logoColor=white)](app/src/main/java/com/redline/os/feature/navigation/OsrmRoutingRepository.kt)
[![Search](https://img.shields.io/badge/Search-9--Engine_%2B_Maps_Links-F59E0B?style=for-the-badge&logo=googlemaps&logoColor=white)](app/src/main/java/com/redline/os/feature/navigation/GeocodingRepository.kt)
[![Telemetry](https://img.shields.io/badge/IMU-50Hz_Orientation--Aware-A855F7?style=for-the-badge&logo=speedtest&logoColor=white)](app/src/main/java/com/redline/os/feature/telemetry/ImuTelemetryEngine.kt)
[![Auto Update](https://img.shields.io/badge/OTA-GitHub_Auto--Update-EF4444?style=for-the-badge&logo=rocket&logoColor=white)](.github/workflows/release-apk.yml)

<br/>

<h3>A distraction-free, glove-friendly motorcycling cockpit OS built for handlebar-mounted Android phones.</h3>

<p>
  <sub><b>Dual UI (Liquid Glass ↔ Horizon Blueprint OS)</b> • <b>TextureView MapLibre</b> • <b>TomTom Live-Traffic &amp; Valhalla / OSRM</b> • <b>Media3 + Expanded Lyrics Theater</b> • <b>50Hz IMU</b> • <b>18s Crash SOS</b> • <b>OTA Auto-Update</b></sub>
</p>

</div>

<br/>

<img src="docs/assets/shift_divider.svg" alt="F1 Shift Light Divider" width="100%"/>

<div align="center">

## Dual Switchable UI System

**Switch seamlessly from Settings → Display (persisted across restarts)**

| Liquid Glass (Default) | Horizon Blueprint OS (Secondary) |
| :--- | :--- |
| Translucent frosted crystal surfaces, dynamic specular rims, capsule chips &amp; crisp Dark ↔ Daylight sunlight mode (adaptive lyrics, cards &amp; dropdowns). | Matte architectural slate (or daylight drafting paper), sharp `8–14dp` CAD wireframe rims, responsive `Gauge / Digital` speed cluster, dual bottom lean arcs &amp; peak dots, vivid **grid-free** map, compact `SAFETY &amp; LINK` card, live **phone temp** pill &amp; **Pins Manager** (delete individual/all pins). |
| **Animated Synced Cockpit** — `60/40` flippable landscape split, responsive 2-layer OS taskbar with **1-tap UI toggle (`GridView`)**, live **`HH:mm:ss • dd MMM`** pill &amp; dynamic ambient glow. | **Dedicated Boot Screen &amp; 5-Tab Blueprint Settings** — CAD wireframe **Horizon OS startup sequence**, Blueprint Garage &amp; Library overlays, Weather &amp; Altitude pill, offline route cache manager, **always-visible `GLASS ⇄` toggle**, &amp; **pure-black Horizon OLED Schematic**. |

<p><sub><b>Cinematic Transition Engine:</b> Switching UIs plays a draw-phase depth parallax morph, <code>scaleIn/fadeIn</code> choreography &amp; glowing blueprint calibration scanline over a flicker-free <b><code>TextureView</code> MapLibre</b> canvas — every window, tab, dialog, chip, SOS card &amp; alert pill adapts automatically across phones and tablets.</sub></p>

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
| **5-Engine Auto-Failover Routing** — **TomTom Live-Traffic Motorcycle** (`traffic=true`, NH/SH numbers, `thrilling` twisty mode) + keyless **Valhalla Motorcycle**, **FOSSGIS OSRM**, **Project OSRM**, &amp; **BRouter**, with off-route auto-recalculation. | **Auto-Detect Media Bridge + Local Media3** — Mirrors **Mochy**, Spotify, YT Music &amp; Podcasts via `MediaSessionManager` AND plays device audio folders via **Media3** with gapless/crossfade &amp; sleep timer. |
| **9-Engine Search + WhatsApp/Maps Links** — Parallel merge across **ArcGIS**, **Open-Meteo**, **Overpass Nearby**, **Photon**, **Nominatim**, **TomTom**, **Geoapify** (+ optional **Google Places** &amp; **Mappls**). Supports **`lat,lng`**, **`maps.app.goo.gl`** &amp; Mappls links! | **Expanded Now Playing Theater &amp; Visualizer** — Full-screen audio theater with reactive radial visualizer, album-art color sync, gesture guide &amp; clean uncluttered lyrics view (`OFF / EN / HINGLISH`). |
| **TextureView Maps, 3D Tilt &amp; Mini-Card** — `Stealth`, `Terrain`, `Satellite`, `Daylight`, 3D perspective auto-tilt &amp; speed zoom, `AUTO` Heading-Up ↔ `N` North-Up, 4 rider markers (`Delta`, `Sportbike`, `Naked`, `Helmet`), &amp; live route mini-card with ETA, progress ribbon &amp; tappable elevation spark. | **6 Lyrics Animation Presets** — Dropdown picker inside **Settings** with crisp white mini canvas previews alongside **Beat Glow**, **Typewriter**, **Tilt-Flip**, Wipe Fill, Blur Depth &amp; font size controls. |
| **Hazard, Speed &amp; Weather Intelligence** — Auto-updating **OSM road speed limits** with voice announcements, **Sharp Curve &amp; Hairpin warnings**, **Speed-Breaker / Toll / Camera alerts**, 5-checkpoint **Open-Meteo Weather Corridor** alerts, &amp; **Offline Route Tile Cache Manager**. | **Hands-Free Calls &amp; Helmet TTS** — Incoming SIM/VoIP call popup, non-intrusive taskbar ticker, **female `en_IN` TTS voice**, `VoicePriority` arbiter, speed-adaptive volume &amp; BT auto-resume. |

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
| **50 Hz Orientation-Aware IMU** | Remaps axes across `ROTATION_0/90/180/270` so upright landscape phones always read **`0°`**, with flat-on-desk damping, peak lean dots &amp; shortest-angle `Zero IMU 0°`. |
| **Radial 18s Crash SOS &amp; ICE Card** | `>4.5G` impact + speed-drop check triggers an 18s countdown with automatic pinpoint GPS SMS dispatch to emergency contacts, `I'M OK`, `CALL ICE`, `SEND NOW`, &amp; first-time ICE onboarding. |
| **Dual OLED Minimal HUDs** | Auto-switches on `THERMAL_STATUS_SEVERE` (or manual toggle) to pure `#000000` with 45s burn-in pixel shift — renders **Liquid Glass OLED** or **Horizon Wireframe OLED Schematic** (60-tick gauge, lean arc, turn CAD card &amp; OBD/session readout). |
| **Rain-Lock &amp; Adaptive Alerts** | 1-tap taskbar **Rain-Lock** absorbs accidental raindrop taps (long-press to unlock, SOS breaks through). Alert pills adapt cleanly between Liquid Glass capsules and sharp Horizon CAD bars (zero diagonal hatching!). |
| **Garage, GPX &amp; Monthly Stats** | Room DB tracks rides, delete/confirm history, detailed shareable **`.gpx` export**, route-thumbnail **shareable ride summary cards**, celebratory **Ride Complete** popup &amp; **Monthly Ride Stats / daily streak** dashboard. |
| **Smartwatch, Feedback &amp; OTA Updates** | WearOS `MessageClient` + Apple Watch Ultra BLE GATT bridge, direct in-app feedback to [FEEDBACK_AND_SUGGESTIONS.md](FEEDBACK_AND_SUGGESTIONS.md), CA-pinned **GitHub Releases (`latest`)** auto-updater, &amp; **What's New** popup (compact single-update or multi-update timeline when 2+ updates are installed). |

<br/>

<img src="docs/assets/shift_divider.svg" alt="F1 Shift Light Divider" width="100%"/>

<div align="center">

## System Architecture

</div>

```mermaid
flowchart LR
    UI["Dual Compose Cockpit UI<br/>(Liquid Glass ↔ Horizon Blueprint • OLED • Settings • SOS)"]
    THM["Adaptive Theme Engine<br/>(RedLineTheme + GlassModifiers • Daylight &amp; Horizon Clocks)"]
    SVC["Unified CockpitForegroundService<br/>(Calibrated GPS • Media • BT • Thermal)"]
    NAV["5-Engine Routing + 9-Engine Search<br/>(TomTom Live • Valhalla • OSRM • Curves • Speed Limits • Weather)"]
    MED["Media3 + MediaSession &amp; Call Bridge<br/>(Expanded Theater • 6 Lyrics Presets • Female TTS)"]
    IMU["50Hz Orientation-Aware IMU + OBD-II<br/>(Lean° • &gt;4.5G Crash • ELM327)"]
    DB["Room DB + DataStore<br/>(Rides • Monthly Stats • Garage • Pins • ICE • Horizon Pref)"]
    OTA["CA-Pinned GitHub OTA + Watch BLE<br/>(Multi-Update What's New • Direct Feedback)"]

    UI --> THM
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
| **1. Direct APK Install** | Grab **`RedLineOS-debug.apk`** from [**GitHub Releases (`latest`)**](https://github.com/theRedDragonEmperor/Red-Line-OS/releases/tag/latest) — rebuilt automatically on pushes to `main` via [release-apk.yml](.github/workflows/release-apk.yml) (`prerelease: false`, shared keystore). |
| **2. Build in Android Studio** | Open this repo with **Gradle JDK → Eclipse Temurin 17** (`compileSdk 35`, `minSdk 26`, Gradle `8.13`, AGP `8.13.2`, Kotlin `2.0.21`). |
| **3. Verify Locally** | Run `.\gradlew.bat testDebugUnitTest assembleDebug lintDebug --no-daemon` (currently **37 / 37** unit tests passing, **0** Android Lint errors). |

<details>
<summary><b>Optional API Keys (<code>local.properties</code> / GitHub Secrets) — safe fallbacks!</b></summary>

<br/>

Leave any key blank and RedLine OS falls back cleanly to keyless open-source maps, weather &amp; routing:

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
