# RedLine OS — Master Plan

> A distraction-free, glove-friendly **motorcycling cockpit OS** for handlebar-mounted Android phones (Kotlin + Jetpack Compose).  
> **Build Status:** **Active Native Android Build** — All 5 phases implemented in `app/` (**87 Kotlin files**, `compileSdk 35`, `minSdk 26`, `Gradle 8.9`, `JDK 17`), incl. **Horizon Schematic HUD**, **Sidebar-Tabbed Settings**, **WhatsNew / ReleaseNotes**, **In-App Feedback (`cloudflare/` proxy + `FEEDBACK_AND_SUGGESTIONS.md`)**, and **GitHub Actions Auto-Release APK**. Optional keys live strictly in git-ignored `local.properties` (`BuildConfig`).

## Locked Design & UX Decisions

- **Orientation & Layout:** Landscape-locked **60% Map / 40% Music** split (with 1-tap left/right flip) + bottom **2-Layer Full-Width OS Taskbar**:
  - *Layer 1 (Telemetry & Status):* `Speed (km/h)`, dynamic slot (`LEAN°` in Free Ride -> auto-swaps to `ETA` + live `LEFT km` when a route is active), `COV km` (live distance covered), `ALT`, `● GPS`, Clock & Battery.
  - *Layer 2 (Glove-Friendly Dock + Along-Route Stops + Shortcuts):* Equal-width `Nav / Library / Rides` dock buttons + **Next Fuel (`⛽ km`) & Next Hotel/Dhaba (`🍽 km`)** along the active route (live countdown + 1-tap add stop) + Quick-Launch (`Camera`, `Dialer`, `Flashlight`).
- **Themes:** **RedLine Dark** (`#070709`), **Sun Daylight** high-contrast light mode, auto-switching via sunset/ambient light, **Brand Accents** (`RedLine Red`, `KTM Orange`, `Kawa Green`, `Yamaha Blue`), plus **OLED Minimal HUD** (`#000000` turn arrow + speed only, with smooth two-way `450ms–500ms` `Crossfade/Scale` transitions on manual toggle, Overheat, and Cooldown).
- **Glove-Friendly Ergonomics:** Oversized `64dp–80dp` primary touch targets, `8dp–12dp` spacing, and moving safety lockout (`speedKmh > 10f`).

## Core Modules & Tech Stack

| Module | Tech / Approach | Locked Features |
| :--- | :--- | :--- |
| **UI** | Kotlin + Jetpack Compose + Hilt | **Always-Landscape locked** (`android:screenOrientation="sensorLandscape"`) + **Auto-Scaling UI** (`--rl-ui-scale` / `WindowSizeClass`), 60/40 Cockpit HUD (+ flip), Album-Art Hero 40% Media Deck, 2-Layer OS Taskbar (`ETA ↔ LEAN`, unified pill chips), Single-Row Bottom Map Glass Capsules, Sun Daylight & Brand Accents, OLED Minimal HUD, Landscape **MotoGP Check** Boot Intro (5 Red Gantry Lights + Lights Out blackout, Checkered Telemetry Grid, 8-LED Shift Strobe, Live IMU/GPS Calibration Waveforms, Pit-Board Laser/Glitch Lock, no RPM band) |
| **Navigation & Maps** | MapLibre Native + OpenStreetMap + BRouter (offline) + OSRM (online) | **Clean Free-Ride Startup Map** (red route hidden until destination chosen), **Live OSRM Routing (`steps=true`)** w/ pixel-exact road line, real ETA & auto-advancing turn steps (`Twisty` alternates / `Fastest` / `Gravel`), **Live Autocomplete + Reverse-Geocoding (`Geoapify` / keyless `Nominatim`)** & **`SpeechRecognition` Voice Search**, **Full Tile Zoom (`3–17`, `0.5x–3.5x`)** + **`5×3` Wide Tile Grid** + **GPS-Anchored Silent `Recenter` (`z=14`)**, **Simplified Vertical Map Style Picker** (`Stealth`, `Terrain`, `Satellite`, `Daylight` — `MapTiler` w/ watermark-free `Esri` / `OpenTopoMap` fallback), **Open-Meteo Live Weather Pill** (keyless), **Smooth GPU Camera Follow**, **Compass `AUTO` Heading-Up ↔ `N` North-Up**, **Selectable Rider Marker**, **Fetch Current GPS Origin**, Multi-stop (`A->B->C->D`), `.gpx` import/export, Offline POIs, **Daylight / Sunset Countdown**, **Offline Toll & Border Alert**, **Voice Memo & Hazard Pins**, Regional Offline Map Packs |
| **Music & Media** | `MediaSessionManager` + `NotificationListenerService` + Media3 (`ExoPlayer`) + `Palette` | **Auto-detect** active player (**Mochy**, Spotify, YT Music, Podcasts, etc.) + 3-tier **live Album Art** sync from phone `MediaMetadata` + ambient cover glow, **Smart Playlist Mood Switch (`City` vs `Highway >70 km/h`)**, **Podcast / Audiobook `±15s` Skip Mode**, **Shuffle/Repeat**, draggable **Seek Bar + Timestamps**, **Up Next Queue**, Built-in Local FLAC/MP3 player, dynamic `Open <Active App>`, Auto-play on Helmet BT connect, Speed-adaptive volume (`+80 km/h`) |
| **Helmet Audio & Voice** | `TextToSpeech` + `AudioFocus` (`MAY_DUCK`) + `SpeechRecognizer` + Synthesized Chimes | Smooth music ducking during turn prompts, **Motorsport Alert Chimes (`<240ms`, subtle gain):** Pit-Radio Double Beep (`pit` nav), MotoGP Triple Chirp (`motogp` urgent/hazard), **Racing Shift-Light Triple Ping** (`shift` overspeed w/ `4.5s` cooldown), **Customizable Thermal Chime** (`Dual` / `Sonar` / `Klaxon` / `Off` in Settings), **Independent Music vs Nav TTS Volume Balance**, **Handlebar BT Remote Button Mapping** (`1× / 2× / Hold`), Voice destination search |
| **Telemetry & Bike (Phone-Native)** | `FusedLocationProviderClient` + `SensorManager` (Accel + Gyro + Baro) + Room DB + DataStore | 100% phone-sensor powered: GPS speed/altitude, **Overspeed Visual Alert**, **Cellular Signal Watchdog**, **Optional BLE TPMS Readout (`F/R PSI`)**, Lean angle + 1-tap `0°` calibration, `0–60` / `0–100 km/h`, Cornering/Braking G-Force, Crash/Fall Detection + **ICE Medical Card**, **Hydration/Break Reminder**, Auto ride recording (10s batched writes), **Multi-Bike Garage Profiles**, **Rider Badges & Milestones**, **Fuel Mileage (`km/L`) & Expense Tracker**, **Pre-Ride Checklist**, Bike Service tracker, Document Vault |

## Phased Roadmap & Phase Gates

### Phase 1 — Cockpit Shell & Media Deck (MVP)
- **Scope:**
  - Unified `CockpitForegroundService` (`location|mediaPlayback|connectedDevice`) + Permission Wizard (**with OEM Battery-Kill / Autostart Deep Links** for Xiaomi/OnePlus/Samsung).
  - Landscape 60/40 HUD (with 1-tap Map <-> Media flip), **2-Layer OS Taskbar** (`Speed`, **`COV`** distance covered, `ALT`, `● GPS`, **Cellular Signal Watchdog** `NO NET / OFFLINE`, `Nav/Library/Rides` dock, Quick-Launch `Camera/Dialer/Flashlight`), **Overspeed Visual Alert** (pulsing red border above limit), **Independent Music vs Nav TTS Volume Balance**, fast launch into Cockpit (full cinematic boot added in Phase 4).
  - Live MapLibre GPS canvas + `Recenter` + 1-tap 4-Style Map Switcher (`Stealth`, `Terrain`, `Satellite`, `Daylight`) + **Tactical Brightness Pill** (drag/tap) + Recenter-anchored map alerts.
  - **Auto-detect Media Bridge** (**Mochy** / Spotify / YT Music / Podcasts) + **live Album Art** + Album-Art Hero 40% Deck (**Shuffle / Repeat**, **Podcast `±15s` Skip Mode**, interactive **Seek Bar + Timestamps**, **Up Next Queue** popup, dynamic `Open <App>`) + Built-in Media3 Local FLAC/MP3 player (`Library` 2x2 tiles) + BT disconnect safety pause.
- **Phase 1 Gate (Done When):** Phone mounts in landscape on a real test ride, tracks live GPS speed/trip without OS kill, auto-detects Mochy/Spotify with album art, and pauses cleanly if Bluetooth drops.

### Phase 2 — Navigation & Offline Touring
- **Scope:**
  - Offline **BRouter** routing (`Twisty`, `Fastest`, `Gravel`) + auto-recalculate off-route (15s rate cap + breadcrumb fallback) + Toll/Highway avoid toggle + optional Live Traffic layer.
  - `.gpx` import & waypoints, Multi-stop trip planner (`A -> B -> C -> D`), 1-tap `Home / Work / Garage`, Offline POI search (Fuel, Puncture/Mechanic, Hospitals, ATMs), **Corner Difficulty & Hairpin Preview Badge** (`R3 HAIRPIN • 30 km/h` from polyline curvature), **Daylight / Sunset Countdown** (offline solar calc from GPS), **Offline Toll & State Border Alerts** (`2 km` heads-up), **Voice Memo & 1-Tap Hazard/Pothole Pins** (helmet mic / map tap -> GPS pin), speed camera alerts.
  - Taskbar dynamic slot activates **`ETA`** + live **`LEFT km`** countdown (updating with live **`COV km`**) + live along-route **`⛽ Next Fuel (km)`** & **`🍽 Next Hotel/Dhaba (km)`** pills, `AudioFocus` (`MAY_DUCK`) + TTS turn prompts, and Regional Offline Map Manager (`.pmtiles` + `.rd5`).
- **Phase 2 Gate (Done When):** Navigate a 30+ km route in Airplane Mode with zero signal using offline maps, BRouter twisty routing, and clean Bluetooth TTS music ducking.

### Phase 3 — Telemetry, Logs & Garage
- **Scope:**
  - Phone-native IMU lean-angle sensor fusion + 1-tap `0°` calibration (`DataStore`) -> Taskbar Free Ride **`LEAN°`** active.
  - Auto ride recorder (`RideEntity` + 10s batched `TrackPointEntity` writes + crash recovery + `.gpx` export) + **Multi-Bike Garage Profiles** (separate Odo, `km/L`, Tank Range, Chain Lube, Plate on ICE Card) + **Rider Badges & Touring Milestones** (`Ghat Master`, `600km Club`, `Iron 90m`, `Zero-Net Pro`) + Personal Weekly/Monthly Stats + **Shareable Ride Summary Card** (dark Tactical Motorsport image for WhatsApp/IG).
  - Bike Service km tracker (`Chain Lube`, `Engine Oil`, `Brake Pads`), **Fuel Mileage (`km/L`) & Trip Expense Tracker**, **Pre-Ride Walkaround Checklist** (`Tyres/Chain/Straps/Rain/Docs`), **Hydration / Stretch Break Reminder** (every `90 min` or `120 km`), **"Where Did I Park?" Auto-Pin** (auto-saves GPS on BT disconnect/ride end), + Bike Document Vault (`RC`, `Insurance`, `PUC` expiry alerts).
- **Phase 3 Gate (Done When):** Ride auto-starts/saves cleanly across app restarts, lean angle stays stable over handlebar vibrations, and GPX exports open accurately.

### Phase 4 — OS Polish & Automation
- **Scope:**
  - **Landscape MotoGP Check Boot Intro (`~2.5s`):** Subtle diagonal checkered/apex telemetry grid + live oscillating Dual 6-Axis IMU & GPS Calibration Waveforms -> 8-LED Shift Bar climb with **2x Redline Strobe** + sequential **5 Red Starting-Grid Gantry Lights** + Pit-Board laser scan & glitch snap locking `REDLINE OS` -> simultaneous **"LIGHTS OUT"** blackout + Fuel-Pump Prime / 5 Gantry Beeps / Sawtooth Exhaust Launch Blip audio -> buttery `450ms` `Crossfade/Scale` into pre-warmed Cockpit.
  - Auto Day/Night switch + **Tunnel / Fog Auto-Night Mode** (OSM `tunnel=yes` lookahead or rapid light-drop temporarily dips bright Daylight UI to dark cockpit), **OLED Minimal HUD** (`#000000`), **Overheating Protection** (`THERMAL_STATUS_SEVERE` -> 20fps + smooth `450ms` `Crossfade/Scale` into OLED HUD, and smooth two-way return to 60/40 Cockpit once cooled with thermal hysteresis), Speed-adaptive volume (`>80 km/h` boost + **`<5 km/h` Traffic-Stop `-30%` Volume Dip**), **Smart Playlist Mood Switch (`City` vs `Highway >70 km/h`)**, **Handlebar BT Remote Button Mapping** (`1× / 2× / Hold`), **Riding Auto-Reply SMS** (missed call while `speedKmh > 15f`), Auto-launch & auto-play on Helmet BT connect, Brand Accent Themes, Auto-backup `.zip`.
- **Phase 4 Gate (Done When):** Helmet BT connection launches RedLine OS with zero lag, boot dissolves smoothly into Cockpit, and 1-hour sunny handlebar test runs without thermal shutdown.

### Phase 5 — Safety, Convoy & Pro Telemetry (v2)
- **Scope:**
  - **Crash / Fall Detection + Radial SOS + Medical ICE Card:** `>4.5G` + lean drop + speed `~0` + stationary `15s` -> full obsidian SOS overlay with **Radial 15s Countdown Arc & Sonar Waves**, **Impact Telemetry chips**, **15s Blackbox Audio clip**, accelerated countdown siren (`<5s`) + **Beacon Strobe**, **Dedicated Watch SOS Takeover Face (`WearOS` + `Apple Watch BLE GATT`)** with bidirectional `I'M OK` / `SEND` & wrist trigger, 1-tap `I'M OK — CANCEL` / `CALL 112 / ICE` / `SEND SOS NOW` bar -> live GPS pin SMS + high-contrast **Medical ICE Card** (`O+`, Allergies, Emergency Contact, Bike Plate).
  - **Fuel Range & Pump Alert:** Tank-range tracker (fed by real `km/L` logs) + automatic nearest fuel pump highlights on route.
  - **Lightweight Convoy Mode & Regroup Alert:** 6-digit ride code for live buddy pins on map + automatic **Regroup Alert** when a buddy drops `>2 km` behind.
  - **Optional BLE Tire Pressure (TPMS) Readout:** Valve-cap BLE sensor readout (`F/R PSI`) on Taskbar + low-pressure puncture alert.
  - **Smartwatch Companion Mirror (WearOS + Apple Watch BLE GATT):** Companion wrist view showing Next Turn Arrow + Distance + Speed when phone is in pocket/tankbag, plus **haptic wrist vibration** on sharp turns and when crossing **`overspeedLimitKmh`** (WearOS native `MessageClient`; Apple Watch via Android `BluetoothGattServer` peripheral <-> lightweight `watchOS CoreBluetooth` app calling `WKInterfaceDevice` haptics).
  - **Performance & G-Force (Phone Sensors):** `0–60` / `0–100 km/h` timer & peak accel/brake/cornering G-force in ride logs.
  - **OBD-II Bluetooth Integration (Optional, Settings Toggle):** ELM327/BLE dongle (`BLUETOOTH_SCAN`/`CONNECT`, `ATZ/ATE0/ATL0/ATSP0` handshake, PIDs `010C` RPM / `0105` Coolant °C / `010D` Speed) syncing live Gear, RPM & Coolant °C to the Taskbar and OLED HUD.

## Technical Blueprint Docs

- [01 — Android Architecture & Foreground Services](docs/01_architecture_services.md)
- [02 — Room Database Schema, Preferences & Storage Layout](docs/02_database_schema.md)
- [03 — Screen Flow, Navigation Graph & Safety Rules](docs/03_screens_and_navigation.md)
- [04 — Android Permissions, Manifest Queries & Edge Case Matrix](docs/04_permissions_and_edge_cases.md)
- [05 — UI Design System ("Tactical Motorsport")](docs/05_ui_design_system.md)
