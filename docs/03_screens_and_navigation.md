# 03 — Screen Flow, Navigation Graph & Safety Rules

> **Goal:** Predictable, shallow navigation in a locked Landscape OS shell where every primary riding action is at most 1 tap away from the Cockpit HUD.

---

## 1. App Navigation Graph

```text
[BootSplash (Landscape)] ──(Permissions Missing?)──► [PermissionWizard]
      │ (Pre-warmed Map + Service)                          │
      ▼ (450ms Crossfade + Scale)                           ▼
┌────────────────────────────────────────────────────────────────┐
│                  MAIN OS SHELL (Landscape Locked)              │
│                                                                │
│  ┌──────────────┐   ┌──────────────┐   ┌──────────────┐        │
│  │   COCKPIT    │◄─►│   LIBRARY    │◄─►│ RIDES/GARAGE │        │
│  │ (60/40 HUD)  │   │(Auto/Local)  │   │(Logs/Service)│        │
│  └──────┬───────┘   └──────────────┘   └──────────────┘        │
│         │                                                      │
│         ├──► [Route & GPX Launcher] (Modal Overlay)            │
│         ├──► [Offline Map Packs]                               │
│         └──► [OLED Minimal HUD] (Full-screen #000000)          │
│                                                                │
│  ┌────────────────────────────────────────────────────────────┐│
│  │ L1: Speed | (LEAN / ETA+LEFT) | COV | ALT     ● GPS | Clock ││
│  │ L2: [Nav][Library][Rides]  [⛽ 4.2km][🍽 7.8km]  [📷][📞][🔦]││
│  └────────────────────────────────────────────────────────────┘│
└────────────────────────────────────────────────────────────────┘
```

---

## 2. Screen Responsibilities

1. **Boot / Splash (`BootRoute`):**
   - **Landscape Boot Intro (`~2.2s`):** Carbon-fiber laser scanline & brief ignition glitch -> Netflix-style `R + REDLINE OS` zooming light ribbons + speed-streak particle shockwave burst, synced with 4-layer startup audio (Starter Click + Turbo Spool + Exhaust Rev/Pops + `"TU-DUM"` sub-bass).
   - **Buttery Smooth Transition:** `CockpitForegroundService` and MapLibre initialize underneath during the intro; splash dissolves with a `450ms` `Crossfade` + `scaleIn(0.95f -> 1.0f, CubicBezierEasing(0.22f, 1f, 0.36f, 1f))` directly into the `60/40` Cockpit HUD with zero flicker. Tap anywhere skips directly to Cockpit.
2. **Permission Wizard (`OnboardingRoute`):**
   - Shown only when mandatory permissions are missing (`Location`, `Notification Access`, `Bluetooth`, `Notifications`).
3. **Cockpit HUD (`CockpitRoute` — Home):**
   - **60% MapLibre + Nav Banner** / **40% Album-Art Hero Media Deck** (auto-detected **Mochy** / Spotify / YT Music / Podcasts or Built-in Local FLAC, live Album Art + cover glow, **Shuffle/Repeat**, **Podcast `±15s` Skip**, draggable **Seek Bar + Timestamps**, **Up Next Queue** popup, `Prev/Play/Next`, `Nav Voice` mute, & dynamic `Open <App>`).
   - **1-tap Map <-> Media Flip** (`DataStore`) for left- or right-side handlebar mounts.
   - **1-tap Map Style Switcher:** Cycles `Stealth Dark` -> `Terrain Topo` -> `Satellite Hybrid` -> `Daylight`.
   - **Map Touch & Indicators:** Pan, pinch-zoom, 2-finger tilt; panning enters `"Free Look"` and highlights `⌖ Recenter` (auto-recenters after `8s` if moving). Left-edge vertical swipe adjusts screen brightness. Shows **Overspeed Visual Alert** (pulsing red border above limit), **Daylight / Sunset Countdown** (`🌅 42m`), **Offline Toll & State Border Alerts (`2 km` ahead)**, and 1-tap **Voice Memo** & **Hazard/Pothole Pin** drops.
   - **OS Taskbar (Persistent 2-Layer Full-Width Bar):**
     - *Layer 1 (Telemetry & Status):* `Speed (km/h)`, **Dynamic Slot** (`LEAN°` in Free Ride -> automatically swaps to live **`ETA`** + **`LEFT km`** distance remaining when a route is active; lean keeps logging in background), **`COV km`** (live distance covered), `ALT` on left; `● GPS`, **Signal Watchdog** (`OFFLINE` badge when no cell signal), Clock & Battery flush-right.
     - *Layer 2 (Glove-Friendly Dock + Along-Route Stops + Shortcuts):* Equal-width `Nav / Library / Rides` dock buttons on left, live along-route **`⛽ Next Fuel (km)`** & **`🍽 Next Hotel/Dhaba (km)`** pills in center (queried along active BRouter/GPX polyline; 1-tap pins as stop), and Quick-Launch (`Camera`, `Dialer`, `Flashlight`) on right.
4. **Route & GPX Launcher (`NavPlannerRoute`):**
   - Destination search (Voice or Keyboard when stopped), **1-tap Home / Work / Garage**, **Multi-stop (`A -> B -> C -> D`)**, **Twisty / Fastest / Gravel** profile, **Avoid Tolls/Highways** toggle, **`.gpx` Import**, **Offline POI Search** (Petrol pumps, Puncture/Mechanic, Hospitals, ATMs), and optional **5-sec Pre-Ride Walkaround Checklist** (`Tyres`, `Chain`, `Straps`, `Rain Gear`, `Docs`).
   - **Offline Map Packs (`OfflineMapsRoute`):** Download/delete regional `.pmtiles`/`.mbtiles` + BRouter `.rd5` packs.
5. **Music Library (`LibraryRoute`):**
   - Shows currently auto-detected app + 1-tap switch to Built-in Local FLAC/MP3 folders.
   - Big `2x2` glove-friendly playlist/folder tiles + Helmet Audio toggles (`Auto-Play on BT`, `Speed Volume >80 km/h`, `Traffic-Stop Dip <5 km/h`, `TTS Ducking`, `BT Hardware Shortcuts`).
6. **Rides & Garage (`GarageRoute`):**
   - **Rides:** Auto-logged ride cards, `0–60` / `0–100 km/h`, max lean, G-force, `.gpx` export, **Shareable Ride Summary Card** (dark Tactical Motorsport image export), Weekly/Monthly Personal Stats, Auto-backup `.zip`.
   - **Bike Service, Fuel & Parking:** Odometer-based `Chain Lube`, `Engine Oil`, `Brake Pads` progress bars, **Fuel Mileage (`km/L`) & Trip Expense Log**, plus **"Where Did I Park?" Auto-Pin** (auto-saved on BT disconnect/ride end).
   - **Document Vault & Medical ICE Card:** `RC`, `Insurance`, `PUC` expiry reminders (`15d` & `3d` alerts) + offline viewer + 1-tap **Emergency Medical / ICE Card** (also shown automatically during Crash SOS).
   - **IMU & Break Alerts:** 1-tap `Calibrate Lean 0°` button (`DataStore`) + configurable **Hydration / Stretch Break Reminder** (`90 min` / `120 km`).
7. **OLED Minimal HUD (`OledHudRoute`):**
   - Pure `#000000` background with only Next Turn Arrow + Distance + Speed (`km/h`). Enters & exits via a smooth two-way `450ms–500ms` `Crossfade + Scale (0.97 <-> 1.0)` transition (triggered manually or automatically by Thermal Guard with `10s` cooldown hysteresis). Tap anywhere to exit back to 60/40 Cockpit.

---

## 3. Moving Safety Lockout (`speedKmh > 10f`)

- **Blocked while moving:** On-screen keyboard typing, editing Bike Service/Documents, starting Offline Map pack downloads.
- **Allowed while moving:** Voice destination search, 1-tap Home/Work/Garage, Media Play/Pause/Next/Prev, Mute Nav, Map Style switch, Recenter, OLED HUD toggle, Brightness edge-swipe.
