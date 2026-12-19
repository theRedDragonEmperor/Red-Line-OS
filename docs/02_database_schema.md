# 02 — Room Database Schema, Preferences & Storage Layout

> **Goal:** Fast batched writes during 1 Hz GPS + 50 Hz IMU logging, crash-safe ride recovery, and clean separation between structured Room tables and lightweight `DataStore` preferences.  
> **Implementation Status:** Live in `app/src/main/java/com/redline/os/core/database/` (`RedLineDatabase.kt`, `DatabaseModule.kt`, `RedLineRepository.kt`, and `UserPreferencesRepository.kt`).

---

## 1. Room Entities (`RedLineDatabase`)

### `rides` (`RideEntity`)
| Column | Type | Notes |
| :--- | :--- | :--- |
| `id` | `Long` (PK, Auto) | Unique ride ID |
| `title` | `String` | e.g., `"Lavasa Ghats Morning Run"` |
| `startedAt` | `Long` | Epoch ms |
| `endedAt` | `Long?` | `null` while ride is active (crash recovery!) |
| `distanceMeters` | `Double` | Total distance |
| `durationMovingMs` | `Long` | Excludes stops (`speedKmh > 3f`) |
| `maxSpeedKmh` | `Float` | Peak GPS speed |
| `avgSpeedKmh` | `Float` | Moving average |
| `maxLeanLeftDeg` | `Float` | Peak left lean angle |
| `maxLeanRightDeg` | `Float` | Peak right lean angle |
| `maxAccelG` | `Float` | Peak longitudinal G |
| `maxBrakeG` | `Float` | Peak braking G |
| `zeroToSixtyMs` | `Long?` | Best `0–60 km/h` time in ride |
| `zeroToHundredMs` | `Long?` | Best `0–100 km/h` time in ride |
| `gpxFilePath` | `String?` | Auto-exported `.gpx` path |

### `track_points` (`TrackPointEntity`)
*Foreign key `rideId -> rides.id` (`ON DELETE CASCADE`), indexed on `(rideId, timestamp)`.*
| Column | Type | Notes |
| :--- | :--- | :--- |
| `id` | `Long` (PK, Auto) | |
| `rideId` | `Long` (FK) | Indexed |
| `timestamp` | `Long` | Epoch ms |
| `lat` | `Double` | |
| `lng` | `Double` | |
| `altitudeM` | `Float` | GPS / Barometer fused |
| `speedKmh` | `Float` | |
| `leanDeg` | `Float` | Negative = Left, Positive = Right |

> **Write Performance:** Buffer `TrackPointEntity` rows in memory and flush every `10` points (or `10 seconds`) inside a Room `@Transaction` to minimize flash wear and battery drain.

### `saved_places` (`SavedPlaceEntity`)
| Column | Type | Notes |
| :--- | :--- | :--- |
| `id` | `Long` (PK, Auto) | |
| `name` | `String` | `"Home"`, `"Work"`, `"Garage"`, or custom |
| `category` | `String` | `HOME`, `WORK`, `GARAGE`, `FAVORITE` |
| `lat` | `Double` | |
| `lng` | `Double` | |

### `gpx_routes` (`GpxRouteEntity`)
| Column | Type | Notes |
| :--- | :--- | :--- |
| `id` | `Long` (PK, Auto) | |
| `name` | `String` | Display name (e.g., `"Tamhini_Loop.gpx"`) |
| `filePath` | `String` | Path in app-scoped `/gpx/imported/` |
| `distanceMeters` | `Double` | Computed track length |
| `elevationGainM` | `Int` | Total climb |
| `waypointCount` | `Int` | Number of Fuel/Dhaba/Viewpoint stops |
| `importedAt` | `Long` | Epoch ms |

### `service_items` (`ServiceItemEntity`)
| Column | Type | Notes |
| :--- | :--- | :--- |
| `id` | `Long` (PK, Auto) | |
| `name` | `String` | `"Chain Lube"`, `"Engine Oil"`, `"Brake Pads"` |
| `intervalKm` | `Int` | e.g. `500`, `4000`, `8000` |
| `lastDoneOdoKm` | `Int` | Odometer at last service |
| `lastDoneAt` | `Long` | Epoch ms |

### `bike_docs` (`BikeDocEntity`)
| Column | Type | Notes |
| :--- | :--- | :--- |
| `id` | `Long` (PK, Auto) | |
| `docType` | `String` | `RC`, `INSURANCE`, `PUC`, `LICENSE` |
| `title` | `String` | Display label |
| `expiryAt` | `Long` | Epoch ms (triggers reminder 15d & 3d before) |
| `fileUri` | `String` | Local app-scoped PDF or image URI |

### `offline_packs` (`OfflinePackEntity`)
| Column | Type | Notes |
| :--- | :--- | :--- |
| `regionId` | `String` (PK) | e.g., `"in_maharashtra_west"` |
| `name` | `String` | `"Maharashtra & Western Ghats"` |
| `mapFilePath` | `String` | `.pmtiles` / `.mbtiles` |
| `routingFilePath` | `String` | BRouter `.rd5` segments |
| `sizeBytes` | `Long` | |
| `status` | `String` | `READY`, `DOWNLOADING`, `UPDATE_AVAILABLE` |

### `bike_profiles` (`BikeProfileEntity`)
| Column | Type | Notes |
| :--- | :--- | :--- |
| `id` | `Long` (PK, Auto) | Active bike selected in `DataStore` |
| `name` | `String` | e.g., `"Duke 390"`, `"Himalayan 450"` |
| `plate` | `String` | Synced to Medical ICE Card during Crash SOS |
| `odometerKm` | `Double` | Separate per-bike odometer |
| `avgKml` | `Float` | Rolling mileage from `fuel_logs` |
| `tankCapacityL` | `Float` | Used to compute estimated range |
| `tpmsFrontPsi` | `Float?` | Optional BLE TPMS target/last front reading |
| `tpmsRearPsi` | `Float?` | Optional BLE TPMS target/last rear reading |

### `rider_badges` (`RiderBadgeEntity`)
| Column | Type | Notes |
| :--- | :--- | :--- |
| `badgeId` | `String` (PK) | e.g., `"ghat_master"`, `"600km_club"`, `"iron_90m"`, `"zero_net_pro"` |
| `title` | `String` | Display label |
| `unlockedAt` | `Long?` | Epoch ms (`null` if locked) |

### `fuel_logs` (`FuelLogEntity`)
| Column | Type | Notes |
| :--- | :--- | :--- |
| `id` | `Long` (PK, Auto) | |
| `rideId` | `Long?` (FK) | Optional link to active ride |
| `odometerKm` | `Double` | Bike odometer at fill-up |
| `liters` | `Float` | Fuel added |
| `totalCost` | `Float` | Expense (`₹`) |
| `computedKml` | `Float?` | Calculated `km/L` since previous full tank |
| `loggedAt` | `Long` | Epoch ms |

### `voice_memos` (`VoiceMemoEntity`)
| Column | Type | Notes |
| :--- | :--- | :--- |
| `id` | `Long` (PK, Auto) | |
| `rideId` | `Long?` (FK) | Ride where memo was dropped |
| `lat` | `Double` | Pinned GPS latitude |
| `lng` | `Double` | Pinned GPS longitude |
| `audioFilePath` | `String` | `.m4a` clip in `/memos/` |
| `transcript` | `String?` | Optional offline/online speech transcript |
| `createdAt` | `Long` | Epoch ms |

### `hazard_pins` (`HazardPinEntity`)
| Column | Type | Notes |
| :--- | :--- | :--- |
| `id` | `Long` (PK, Auto) | |
| `type` | `String` | `POTHOLE`, `CHECKPOST`, `GRAVEL`, `HAZARD` |
| `lat` | `Double` | GPS latitude |
| `lng` | `Double` | GPS longitude |
| `createdAt` | `Long` | Epoch ms (alerts on future/return rides) |

---

## 2. Jetpack `DataStore` (`UserPreferences`)

Lightweight key-value preferences persisted across restarts:
- **Layout & Theme:** `isMapRightFlipped: Boolean`, `themeMode: DARK | DAYLIGHT | AUTO`, `tunnelAutoNightEnabled: Boolean`, `brandAccent: REDLINE | KTM | KAWA | YAMAHA`, `preferredMapStyle: STEALTH | TERRAIN | SATELLITE | DAYLIGHT`, `mapOrientationMode: AUTO | NORTH`, `riderMarkerStyle: DELTA | SPORTBIKE`.
- **Calibration, Alerts & Bike:** `leanZeroOffsetDeg: Float`, `overspeedLimitKmh: Int`, `hydrationIntervalMins: Int`, `obdSyncEnabled: Boolean`, `bikeOdometerKm: Double`, `tankRangeKm: Int`, `lastRefuelOdoKm: Double`, `lastParkedLat: Double?`, `lastParkedLng: Double?`, `lastParkedAt: Long?`.
- **Audio & BT:** `autoPlayOnBtConnect: Boolean`, `autoLaunchOnBtConnect: Boolean`, `pairedHelmetAddress: String?`, `speedVolumeEnabled: Boolean`, `trafficStopVolumeDipEnabled: Boolean`, `smartMoodEnabled: Boolean`, `musicBalancePct: Int`, `ttsBalancePct: Int`, `navVoiceMuted: Boolean`, `thermalChimeMode: DUAL | SONAR | KLAXON | OFF`.
- **Safety, Auto-Reply & ICE Card:** `crashDetectionEnabled: Boolean`, `emergencyContactPhone: String?`, `autoReplySmsEnabled: Boolean`, `autoReplySmsText: String`, `iceBloodGroup: String?`, `iceAllergies: String?`, `iceBikePlate: String?`.

---

## 3. File System Layout (App-Scoped Storage)

```text
/Android/data/com.redline.os/files/
├── maps/              # Regional .pmtiles / .mbtiles vector packs
├── routing/           # BRouter .rd5 offline routing segments + custom twisty.brf profile
├── gpx/
│   ├── imported/      # User-imported .gpx routes
│   ├── recorded/      # Auto-exported ride .gpx files
│   └── backups/       # Auto-backup .zip archives (DB JSON + GPX)
├── memos/             # Voice Memo GPS pin .m4a audio clips
└── docs/              # RC / Insurance / PUC scanned images or PDFs
```
