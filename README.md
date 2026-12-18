<div align="center">

<img src="docs/assets/hero_banner.svg" alt="RedLine OS Hero Banner" width="100%"/>

<br/>

[![Status](https://img.shields.io/badge/Status-Planning_%26_Architecture-FF2A2A?style=for-the-badge&logo=target&logoColor=white)](PLAN.md)
[![Platform](https://img.shields.io/badge/Android-Kotlin_%2B_Compose-22C55E?style=for-the-badge&logo=android&logoColor=white)](docs/01_architecture_services.md)
[![Maps](https://img.shields.io/badge/Maps-MapLibre_%2B_BRouter-38BDF8?style=for-the-badge&logo=openstreetmap&logoColor=white)](docs/03_screens_and_navigation.md)
[![Media](https://img.shields.io/badge/Media-Mochy_%2B_Media3-F59E0B?style=for-the-badge&logo=musicbrainz&logoColor=white)](docs/01_architecture_services.md)
[![Telemetry](https://img.shields.io/badge/Telemetry-Phone_IMU_%2B_Room-A855F7?style=for-the-badge&logo=speedtest&logoColor=white)](docs/02_database_schema.md)

<br/>

**A distraction-free, glove-friendly motorcycling cockpit OS for handlebar-mounted Android phones.**  
*Uniting offline MapLibre navigation, auto-detected media control (**Mochy**, Spotify, Local FLAC/MP3), helmet Bluetooth audio routing, and 100% phone-sensor ride telemetry.*

</div>

---

## Live Cockpit Layout Preview

<div align="center">
  <img src="docs/assets/cockpit_preview.svg" alt="RedLine OS 60/40 Cockpit & 2-Layer Taskbar Preview" width="100%"/>
</div>

---

## Why RedLine OS?

Standard phone maps and music players aren't built for riding with thick gloves at highway speeds or across zero-signal mountain passes. **RedLine OS** turns any handlebar-mounted Android phone into a dedicated **Tactical Motorsport** instrument cluster:

| Pillar | What It Solves |
| :--- | :--- |
| **60 / 40 Landscape Split** | 60% interactive MapLibre navigation + 40% oversized (`64dp–80dp`) Album-Art Hero media controls, with a **1-tap Map ↔ Media flip** for left or right mounts. |
| **2-Layer OS Taskbar** | **Layer 1:** Live `Speed`, dynamic **`LEAN°` ↔ `ETA + LEFT km`**, `COV km`, `ALT`, `● GPS`, **Signal Watchdog**, Clock/Battery.<br/>**Layer 2:** Equal-width `Nav / Library / Rides` dock, live along-route **`⛽ Next Fuel`** & **`🍽 Next Hotel/Dhaba`** pills, and Quick Shortcuts (`Camera`, `Dialer`, `Flashlight`). |
| **Zero-Signal Offline Touring** | On-device **BRouter** (`Twisty`, `Fastest`, `Gravel`), regional `.pmtiles`/`.mbtiles` packs, offline POIs, **Daylight Sunset Countdown**, **Toll/Border alerts**, and **Voice/Hazard GPS pins**. |
| **Auto-Detect Media & Mochy** | Automatically detects whichever app is playing (**Mochy**, Spotify, YT Music, Podcasts) with 3-tier **live Album Art**, `Palette` cover glow, `Seek / Shuffle / Repeat / Queue`, and `±15s` podcast skips. |
| **100% Phone-Sensor Telemetry** | Lean angle (`0°` calibrate), `0–60` / `0–100 km/h`, cornering/braking G-force, and crash detection via built-in GPS + Accel + Gyro + Barometer — **zero external hardware required**. |

---

## System Architecture

```mermaid
flowchart LR
    UI["Compose Cockpit UI<br/>(60/40 HUD • 2-Layer Taskbar • OLED)"]
    SVC["Unified CockpitForegroundService<br/>(location | mediaPlayback | connectedDevice)"]
    NAV["MapLibre Native + BRouter<br/>(Offline Maps • Twisty • GPX • Solar)"]
    MED["Auto-Detect Media Bridge<br/>(Mochy/Spotify + Media3 + AudioFocus)"]
    IMU["Phone Sensor Engine<br/>(GPS 1Hz + Accel/Gyro 50Hz + Thermal)"]
    DB["Room DB + DataStore<br/>(Rides • Fuel • Docs • Memos • Hazards)"]

    UI <-->|"StateFlow / MVI"| SVC
    SVC --> NAV
    SVC --> MED
    SVC --> IMU
    SVC <--> DB
```

---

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
| **Helmet Audio & Voice** | **`TextToSpeech` + `AudioFocus` (`MAY_DUCK`) + `SpeechRecognizer`** | Smooth music ducking during turn prompts, speed-adaptive boost (`>80 km/h`), **traffic-stop `-30%` dip (`<5 km/h`)** |
| **Telemetry & Storage** | **`FusedLocationProviderClient` + `SensorManager` + Room DB + `DataStore`** | 50 Hz IMU complementary filter, 10s batched crash-safe DB writes, fuel mileage, service & document vault |

---

## Visual Design System ("Tactical Motorsport")

<details>
<summary><b>Click to expand Themes, Typography, Boot Intro & Smooth Thermal Transitions</b></summary>

- **Color Modes:** **RedLine Dark** (`#070709` OLED), **Sun Daylight** high-contrast light mode, **OLED Minimal HUD** (`#000000` turn arrow + speed only), and **Brand Accents** (`RedLine Red`, `KTM Orange`, `Kawasaki Green`, `Yamaha Blue`).
- **Two-Way Thermal Transition:** Overheating (`THERMAL_STATUS_SEVERE`) smoothly crossfades (`450ms–500ms` `Crossfade + Scale`) into **OLED Minimal HUD**, and cooling down (`10s` hysteresis) smoothly restores the full 60/40 Cockpit.
- **Typography & Ergonomics:** Bundled `Space Grotesk` / `Inter` with **tabular numerals (`tnum`)** so speed/lean digits never jitter; `64dp–80dp` glove-friendly primary buttons; `>10 km/h` moving keyboard lockout.
- **Landscape Boot Intro (`~2.2s`):** Carbon laser scanline & ignition glitch → Netflix-style `R + REDLINE OS` zooming ribbons → speed-streak particle shockwave + 4-layer startup audio → buttery `450ms` `Crossfade/Scale` into pre-warmed Cockpit.

</details>

---

## 5-Phase Roadmap

<details open>
<summary><b>Click to collapse/expand Phased Build Plan & Phase Gates</b></summary>

1. **Phase 1 — Cockpit Shell & Media Deck (MVP):** 60/40 Landscape HUD (+ flip), 2-Layer OS Taskbar (`Speed`, `COV`, `ALT`, **Signal Watchdog**, `Nav/Library/Rides` dock, Quick-Launch shortcuts), **Overspeed Visual Alert**, live MapLibre GPS canvas + 4-Style Switcher + **Tactical Brightness Pill** (drag/tap) + Recenter-anchored map alerts, **Auto-detect Media** (**Mochy** / Spotify / YT Music / Podcasts) + 3-tier **live Album Art** + Album-Art Hero Deck (**Shuffle/Repeat**, **Podcast `±15s` Skip**, **Seek Bar + Timestamps**, **Up Next Queue**, dynamic `Open <App>`), Built-in Media3 Local FLAC/MP3 player.
2. **Phase 2 — Navigation & Offline Touring:** BRouter offline twisty/fastest/gravel routing, Taskbar **`ETA`** + live **`LEFT km`** + along-route **`⛽ Next Fuel`** & **`🍽 Next Hotel/Dhaba`** pills, multi-stop planner (`A → B → C → D`), `.gpx` import & waypoints, offline POI search, **Daylight/Sunset Countdown**, **Offline Toll & State Border Alerts (`2 km`)**, **Voice Memo & 1-Tap Hazard/Pothole GPS Pins**, TTS audio ducking, Regional Offline Map Manager.
3. **Phase 3 — Telemetry & Garage:** Phone-native IMU lean angle (`0°` calibration → Taskbar **`LEAN°`**), auto ride recorder (10s batched writes + GPX export), personal Weekly/Monthly Riding Stats, **Shareable Ride Summary Card**, **"Where Did I Park?" Auto-Pin**, **Fuel Mileage (`km/L`) & Expense Tracker**, **Pre-Ride Checklist**, **Hydration/Break Reminder**, Bike Service km tracker, Document Vault (RC, Insurance, PUC).
4. **Phase 4 — OS Polish:** Landscape Boot Intro (`450ms` buttery `Crossfade/Scale` into Cockpit), Auto Day/Night switch, OLED Minimal HUD, **Overheating Protection** (two-way smooth `Crossfade + Scale` with `10s` hysteresis), Speed-adaptive volume (`>80 km/h` boost + **`<5 km/h` Traffic-Stop `-30%` Dip**), **Riding Auto-Reply SMS** (on missed call while moving), Auto-launch & auto-play on Helmet BT connect, Brand Accent Themes, Auto-backup `.zip`.
5. **Phase 5 — Safety, Convoy & Pro Telemetry (v2):** Crash/Fall Detection + 15s SOS SMS + **Medical/ICE Card**, Fuel Range & Pump Alerts, Lightweight Convoy Mode (6-digit code), **WearOS Smartwatch Mirror**, `0–60` / `0–100 km/h` & G-Force stats, optional OBD-II Bluetooth dongle support.

</details>

---

## Project Blueprint & Interactive Prototypes

| File | Description |
| :--- | :--- |
| **[PLAN.md](PLAN.md)** | Master roadmap, locked decisions, and Phase Gates |
| **[01 — Architecture & Services](docs/01_architecture_services.md)** | Unified `CockpitForegroundService`, Mochy/Media3 bridge, AudioFocus & Traffic Dip |
| **[02 — Database & Storage](docs/02_database_schema.md)** | Room entities (`rides`, `track_points`, `fuel_logs`, `voice_memos`, `hazard_pins`, etc.) & `DataStore` |
| **[03 — Screens & Navigation](docs/03_screens_and_navigation.md)** | Compose Navigation Graph, 2-Layer Taskbar, Map touches & Safety Lockout |
| **[04 — Permissions & Edge Cases](docs/04_permissions_and_edge_cases.md)** | Android 11–14 permissions, `<queries>`, and 10 real-world failure mitigations |
| **[05 — UI Design System](docs/05_ui_design_system.md)** | Tactical Motorsport tokens (Dark/Daylight/Accents), Typography, Motion & Toast rules |
| **[Interactive OS Simulator](docs/prototypes/redline_os_prototype.html)** | Full HTML prototype (open locally in browser to test every screen & simulator toggle) |
| **[Interactive Boot Intro](docs/prototypes/splash_screen.html)** | Standalone Landscape Boot Intro + Web Audio synthesizer preview |
