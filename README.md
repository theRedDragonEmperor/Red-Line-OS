# RedLine OS

> **Status:** Planning & Architecture Phase  
> A distraction-free, glove-friendly **motorcycling cockpit OS** for handlebar-mounted Android phones — uniting offline MapLibre navigation, auto-detected media control (**Mochy**, Spotify, Local FLAC/MP3), helmet Bluetooth audio routing, and phone-sensor ride telemetry.

---

## Why RedLine OS?

Standard phone navigation and music apps aren't built for riding with gloves at highway speeds or on zero-signal mountain passes. **RedLine OS** turns a handlebar-mounted Android phone into a dedicated **Tactical Motorsport** instrument cluster:

- **60 / 40 Landscape Split Cockpit:** 60% MapLibre navigation + 40% oversized (`64dp–80dp`) glove-friendly media controls, with a **1-tap Map ↔ Media flip** for left or right handlebar mounts.
- **2-Layer OS Telemetry Taskbar:** Full-width bottom bar — **Layer 1** shows `Speed (km/h)`, live **`COV km`** (distance covered), `ALT`, `● GPS`, Clock/Battery, and a dynamic route slot (`LEAN°` in Free Ride -> auto-swaps to live **`ETA`** + **`LEFT km`** countdown when a route is active); **Layer 2** gives equal-width `Nav / Library / Rides` dock buttons, live along-route **`⛽ Next Fuel`** & **`🍽 Next Hotel/Dhaba`** distances, and Quick Shortcuts (`Camera`, `Dialer`, `Flashlight`).
- **Zero-Signal Ready:** Offline vector maps, offline twisty-road routing, GPX tracks, and built-in FLAC/MP3 playback.
- **100% Phone-Sensor Telemetry:** Lean angle (`0°` upright calibration), `0–60` / `0–100 km/h`, cornering/braking G-force, and crash detection powered by the phone's built-in GPS, Accelerometer, Gyroscope, and Barometer — no extra hardware required.

---

## Tech Stack & Architecture Choices

| Layer                    | Technology                                                          | Why It Was Chosen                                                                                                                                                  |
| :----------------------- | :------------------------------------------------------------------ | :----------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Language & UI**        | **Kotlin + Jetpack Compose**                                        | Declarative 60fps cockpit layouts, smooth `Crossfade`/`Scale` transitions, and Material 3 theming                                                                  |
| **Architecture & DI**    | **Clean Architecture + MVI + Hilt**                                 | Unidirectional `StateFlow` state across UI and background services with zero race conditions                                                                       |
| **Background Lifecycle** | **Unified `CockpitForegroundService`**                              | Runs `location`, `mediaPlayback`, and `connectedDevice` in one lifecycle to prevent Android OS kills and audio/sensor conflicts                                    |
| **Maps & Rendering**     | **MapLibre Native Android + OpenStreetMap**                         | Free, hardware-accelerated vector maps with 1-tap style switching (`Stealth`, `Terrain`, `Satellite`, `Daylight`) and regional `.pmtiles`/`.mbtiles` offline packs |
| **Routing & GPX**        | **BRouter (Offline) + GPX Parser**                                  | Lightweight on-device routing supporting **Twisty/Scenic**, **Fastest**, and **Gravel** profiles, multi-stop trips, and `.gpx` import/export                       |
| **Media — External**     | **`MediaSessionManager` + `NotificationListenerService` + `Palette`** | **Auto-detects** whichever player is active (**Mochy**, Spotify, YT Music), syncs 3-tier **live Album Art** + ambient cover glow, and mirrors **Seek / Shuffle / Repeat / Queue** without proprietary APIs |
| **Media — Local**        | **AndroidX Media3 (`ExoPlayer`)**                                   | Gapless offline FLAC/MP3 playback with `MediaStore` scanning and embedded cover art                                                                                |
| **Helmet Audio & Voice** | **`TextToSpeech` + `AudioFocus` (`MAY_DUCK`) + `SpeechRecognizer`** | Smoothly ducks music during turn prompts over Bluetooth intercom, supports speed-adaptive volume (`>80 km/h`), and helmet mic voice search                         |
| **Telemetry & Storage**  | **`FusedLocationProviderClient` + `SensorManager` + Room DB**       | 1 Hz GPS + 50 Hz IMU complementary filter for lean angle, batched 10s track-point writes (crash-safe), bike service logs, and document vault                       |

---

## Visual Design System ("Tactical Motorsport")

- **Themes & Transitions:** **RedLine Dark** (`#070709` OLED), **Sun Daylight** high-contrast light mode, **OLED Minimal HUD** (`#000000` battery/thermal saver with turn arrow + speed only, using smooth two-way `450ms–500ms` `Crossfade + Scale` transitions on Overheat and Cooldown), and customizable **Bike Brand Accents** (RedLine Red, KTM Orange, Kawasaki Green, Yamaha Blue).
- **Typography:** Bold geometric sans (`Space Grotesk` / `Inter`) with **tabular numerals (`tnum`)** so live speed and lean numbers never jitter horizontally.
- **Boot Experience:** Landscape Cinematic Intro (Carbon laser glitch + Netflix-style `R` ribbons + Particle shockwave + 4-layer Starter/Turbo/Exhaust/`"TU-DUM"` audio, no RPM band) that crossfades into the pre-warmed Cockpit HUD.

---

## Phased Roadmap

1. **Phase 1 — Cockpit Shell & Media Deck (MVP):** 60/40 Landscape HUD (+ flip), 2-Layer OS Taskbar (`Speed`, `COV`, `ALT`, **Signal Watchdog**, `Nav/Library/Rides` dock, Quick-Launch shortcuts), **Overspeed Visual Alert**, live MapLibre GPS canvas + 4-Style Switcher + edge brightness swipe, **Auto-detect Media** (**Mochy** / Spotify / YT Music) + 3-tier **live Album Art** + Album-Art Hero Deck (**Shuffle/Repeat**, **Seek Bar + Timestamps**, **Up Next Queue**, dynamic `Open <App>`), Built-in Media3 Local FLAC/MP3 player.
2. **Phase 2 — Navigation & Offline Touring:** BRouter offline twisty/fastest/gravel routing, Taskbar **`ETA`** + live **`LEFT km`** + along-route **`⛽ Next Fuel`** & **`🍽 Next Hotel/Dhaba`** pills, multi-stop planner (`A → B → C → D`), `.gpx` import & waypoints, offline POI search, **Daylight/Sunset Countdown**, **Voice Memo GPS Pins**, TTS audio ducking, Regional Offline Map Manager.
3. **Phase 3 — Telemetry & Garage:** Phone-native IMU lean angle (`0°` calibration -> Taskbar **`LEAN°`**), auto ride recorder (10s batched writes + GPX export), personal Weekly/Monthly Riding Stats, **Fuel Mileage (`km/L`) & Expense Tracker**, **Pre-Ride Checklist**, **Hydration/Break Reminder**, Bike Service km tracker, Document Vault (RC, Insurance, PUC).
4. **Phase 4 — OS Polish:** Landscape Boot Intro (Carbon glitch + Netflix `R` ribbons + Particle shockwave + 4-layer Turbo/Exhaust/`"TU-DUM"` audio -> buttery `Crossfade/Scale`), Auto Day/Night switch, OLED Minimal HUD, **Overheating Protection** (two-way smooth `Crossfade + Scale` between 60/40 Cockpit and OLED HUD with `10s` cooldown hysteresis), Speed-adaptive volume, Auto-launch & auto-play on Helmet BT connect, Brand Accent Themes, Auto-backup `.zip`.
5. **Phase 5 — Safety, Convoy & Pro Telemetry (v2):** Crash/Fall Detection + 15s SOS SMS + **Medical/ICE Card**, Fuel Range & Pump Alerts, Lightweight Convoy Mode (6-digit code), **WearOS Smartwatch Mirror**, `0–60` / `0–100 km/h` & G-Force stats, optional OBD-II Bluetooth dongle support.

---

## Project Documentation

- [Master Plan & Locked Decisions](PLAN.md)
- [01 — Android Architecture & Foreground Services](docs/01_architecture_services.md)
- [02 — Room Database Schema, Preferences & Storage Layout](docs/02_database_schema.md)
- [03 — Screen Flow, Navigation Graph & Safety Rules](docs/03_screens_and_navigation.md)
- [04 — Android Permissions, Manifest Queries & Edge Case Matrix](docs/04_permissions_and_edge_cases.md)
- [05 — UI Design System ("Tactical Motorsport")](docs/05_ui_design_system.md)
- [Interactive OS Prototype (HTML Simulator)](docs/prototypes/redline_os_prototype.html)
- [Interactive Boot Splash Prototype (HTML)](docs/prototypes/splash_screen.html)
