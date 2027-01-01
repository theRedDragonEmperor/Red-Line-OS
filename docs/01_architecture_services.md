# 01 — Android Architecture & Foreground Services

> **Goal:** Zero background kills, zero AudioFocus fights, clean Android 14+ service compliance, and strict separation between UI, Domain, and Hardware/Service layers.

---

> **Implementation Status:** Live in `app/src/main/java/com/redline/os/` (**84 Kotlin files**, incl. `RedLineRepository`, `LibraryScreen`, `GpxParser`, `GpxExporter`, `WatchCompanionBridge`, `AppUpdateManager`, `ReleaseNotes`, `WhatsNewOverlay`, `FeedbackRepository`, and `cloudflare/` Worker proxy).

---

## 1. Module / Package Architecture (Clean + MVI)

```text
com.redline.os/
├── app/                   # Application, Hilt setup, Boot/BT BroadcastReceivers
├── core/
│   ├── model/             # Pure Kotlin data classes (Ride, TrackPoint, MediaState, NavStep)
│   ├── database/          # Room DB, DAOs, TypeConverters + Proto/Preferences DataStore
│   └── audio/             # AudioFocusManager, SpeedVolumeController, TtsEngine
├── feature/
│   ├── cockpit/           # 60/40 Landscape HUD, OS Taskbar, OLED Minimal HUD, Boot Intro, Settings
│   ├── navigation/        # MapLibre wrapper, BRouter engine, GPX parser, Offline POI search
│   ├── media/             # MediaSessionManager auto-detect bridge + Media3 ExoPlayer
│   ├── telemetry/         # SensorManager (Accel+Gyro+Baro), LeanAngleFilter, CrashDetector
│   └── garage/            # Ride logs, Bike Service tracker, Document Vault, Convoy & Watch BLE Bridge (v2)
└── service/
    └── CockpitForegroundService.kt
```

---

## 2. Unified `CockpitForegroundService`

Running multiple foreground services causes notification clutter, lifecycle drift, and Android 14+ type errors. RedLine OS runs **one unified Foreground Service** whenever the cockpit or ride recorder is active:

- **Android Manifest `foregroundServiceType`:** `location|mediaPlayback|connectedDevice`
- **Owned Subsystems (Composition, NOT inheritance):**
  1. **Location & Ride Recorder:** `FusedLocationProviderClient` (1 Hz when moving `> 3 km/h`, throttled to 0.2 Hz when stationary `> 30s`).
  2. **IMU Telemetry Engine:** `SensorManager` (`TYPE_ACCELEROMETER` + `TYPE_GYROSCOPE` at `SENSOR_DELAY_GAME` ~50 Hz + optional `TYPE_PRESSURE` barometer) fed into a complementary filter for **Lean Angle**, **0–60/0–100 km/h**, **G-Force**, and **Crash Detection**.
  3. **Local Media Engine (Composition):** Hosts an `ExoPlayer` instance + `MediaSession` directly (instead of extending `MediaLibraryService`, avoiding invalid double-service inheritance) for gapless local FLAC/MP3 playback.
  4. **Thermal & Battery Monitor:** `PowerManager.OnThermalStatusChangedListener` + `BatteryManager` sticky broadcast.

> **Why this prevents rework:** Single lifecycle, single `CoroutineScope(SupervisorJob() + Dispatchers.Default)`, deterministic startup/teardown, and shared `StateFlow` cockpit state.

---

## 3. Auto-Detect Media Bridge & Live Album Art

RedLine OS automatically detects whichever music app is currently active via `MediaSessionManager.addOnActiveSessionsChangedListener` — zero manual tab switching while riding:

| Active Source | How RedLine OS Detects & Controls It | Album Art & Metadata |
| :--- | :--- | :--- |
| **Auto-Detected External App (Mochy / Spotify / YT Music / etc.)** | `MediaSessionManager` picks the top `MediaController` with `PlaybackState.STATE_PLAYING` (or most recently active excluding RedLine OS's own session) and maps `packageName` -> pill badge e.g. `AUTO • MOCHY` | Live phone-player artwork resolution chain: **1)** `METADATA_KEY_ALBUM_ART` (`Bitmap`) -> **2)** `METADATA_KEY_ART` (`Bitmap`) -> **3)** `METADATA_KEY_ALBUM_ART_URI` / `METADATA_KEY_ART_URI` (via `ContentResolver` for `content://` or Coil for `https://`), plus `Palette` API extracts dominant cover color for the ambient card glow |
| **Built-in Local (FLAC/MP3)** | `ExoPlayer` inside `CockpitForegroundService` (auto-activates when user taps a local folder/tile or when no external media session exists) | Reads embedded ID3/FLAC cover art (`MediaMetadata.artworkData`) |

**Smart Rules:**
- **1-Tap Open Active App:** `"Open <App>"` uses `PackageManager.getLaunchIntentForPackage(activePackage)` (requires `<queries>` declaration in `AndroidManifest.xml` for Android 11+ visibility).
- **Full Transport & Queue Sync:** `seekTo()`, `setShuffleMode()`, `setRepeatMode()`, and `MediaController.getQueue()` / `skipToQueueItem()` mirror directly with the phone's active music player (Mochy / Spotify / Local).
- **Podcast / Audiobook `±15s` Mode:** When active track duration `> 12 min` or metadata indicates podcast/speech, Media Deck exposes `-15s` / `+15s` `seekTo(pos ± 15_000L)` controls.
- **Zero Overlap:** Starting Built-in Local FLAC sends `transportControls.pause()` to any active external `MediaController` before calling `exoPlayer.play()`.

---

## 4. AudioFocus & Helmet TTS Ducking Flow

```text
[Music Playing (Mochy / Spotify / Local)]
        │
        ▼ (Approaching turn: 350m / 100m)
[NavEngine emits TtsPrompt("In 350m, turn right")]
        │
        ▼
[AudioFocusManager requests AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK]
        │
        ├─► Music volume ducks smoothly (100% -> 25%)
        ├─► TTS speaks over Bluetooth A2DP / HFP
        └─► On TTS UtteranceProgressListener.onDone():
                └─► abandonAudioFocusRequest() -> Music fades back to 100%
```

- **Independent Music vs Nav TTS Volume Balance:** `AudioFocusManager` + `TtsEngine` maintain independent `musicDuckLevelPct` (e.g., `25%`) and `ttsVoiceBoostPct` (via `TextToSpeech` `KEY_PARAM_VOLUME` / `AudioTrack` gain) so helmet turn prompts stay clear without deafening or muting the rider's mix.
- **Motorsport Pre-Prompt & Alert Chimes (`<240ms`, low gain):**
  - *Nav Turn (`pit` default):* Pit-Radio Double Beep (`1046.5 → 1318.5 Hz`, `~170ms`, `0.075` peak gain).
  - *Urgent / Hazard (`motogp`):* Race Comms Triple Chirp (`1244.5 → 1568 → 1975.5 Hz`, `~188ms`, `0.065` peak gain).
  - *Overspeed Limit (`shift`):* Racing Shift-Light Triple Ping (`2093 → 2349.3 → 2637 Hz`, `~164ms`) with a **`4.5s` cooldown gate** (resets immediately below limit).
  - *Overheat / Thermal (`Settings` customizable):* `Dual Pulse` (`523.25 → 440 Hz`, default), `Sonar` (`698.46 Hz`), `Klaxon` (`880/659/880 Hz`), or `Off`.
- **Speed-Adaptive Volume & Traffic-Stop Dip:** `SpeedVolumeController` reads smoothed GPS speed (`km/h`). Above `80 km/h`, it applies a user-configured `+10%` to `+20%` `STREAM_MUSIC` gain offset (`75 km/h` down-threshold). When stopped in traffic (`< 5 km/h` for `> 3s`), it gently dips music volume by **`-30%`** so surrounding traffic/voices are audible, smoothly restoring once rolling `> 10 km/h`.

---

## 5. Optional OBD-II Bluetooth Telemetry (`ELM327 / BLE`)

- **Discovery:** BLE `BluetoothLeScanner` (known service UUIDs `FFF0`/`FFE0` or names `OBDII`/`ELM327`/`V-LINK`/`Veepeak`) or Classic BT SPP RFCOMM (`00001101-0000-1000-8000-00805F9B34FB`) via `BLUETOOTH_SCAN` + `BLUETOOTH_CONNECT`. BS6/Euro5 bikes typically require a 6-pin to 16-pin adapter cable.
- **Handshake:** `ATZ` (reset) → `ATE0` (echo off) → `ATL0` (linefeeds off) → `ATSP0` (auto-detect ECU protocol, e.g. ISO 15765-4 CAN). Confirmed `ELM327` / `OK` marks status `ELM327 LIVE`.
- **Polling PIDs:** `010C` (RPM: `((A*256)+B)/4`), `0105` (Coolant °C: `A-40`), `010D` (ECU Speed: `A`), plus speed/RPM ratio gear estimate. Disconnect hides only the OBD pill while GPS/Nav/Music run uninterrupted.
