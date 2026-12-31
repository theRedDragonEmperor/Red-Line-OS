# 05 — UI Design System ("Tactical Motorsport")

> **Visual Identity:** Deep OLED dark surfaces, crisp `1dp` hairline borders, high-contrast tabular telemetry, and oversized glove-friendly touch targets across Night, Daylight, and OLED modes.  
> **Implementation Status:** Live in `app/src/main/java/com/redline/os/core/ui/theme/RedLineTheme.kt`, `MotoGpBootOverlay.kt`, `OledMinimalHud.kt`, `HorizonSchematicHud.kt`, `HorizonSettingsOverlay.kt`, `SettingsScreen.kt`, and `CockpitScreen.kt`.

---

## 1. Color Tokens

### RedLine Dark (Default Night / Tunnel)
| Token | Hex | Usage |
| :--- | :--- | :--- |
| `BgVoid` | `#000000` | OLED Minimal HUD & Boot Intro background |
| `BgCockpit` | `#070709` | Main cockpit canvas |
| `BgPanel` | `#0C0C10` | Media Deck panel background |
| `SurfaceCard` | `#121217` | Turn card, Track card, Taskbar |
| `SurfaceElevated` | `#1A1A22` | Buttons, inactive chips, pills |
| `BorderHairline` | `#26262F` | `1dp` card & divider borders |
| `TextPrimary` | `#FFFFFF` | Speedometer, track title, active turns |
| `TextSecondary` | `#9CA3AF` | Artists, secondary labels (`COV`, `LEFT`, `LEAN`, `ETA`) |
| `AccentPrimary` | `#FF2A2A` | Default **RedLine Red** (Play/Pause, route line, active dock) |
| `StatusSuccess` | `#22C55E` | GPS Locked, BT Connected, `ETA`, `RIDE` CTA |
| `StatusWarning` | `#F59E0B` | Fuel alert, Chain lube due, GPS searching |

### Sun Daylight Mode (High-Contrast Light)
| Token | Hex | Notes |
| :--- | :--- | :--- |
| `BgCockpit` | `#F4F4F6` | Anti-glare off-white canvas |
| `BgPanel` | `#EAEAEF` | Media Deck surface |
| `SurfaceCard` | `#FFFFFF` | High-contrast cards, Turn banner, Taskbar |
| `SurfaceElevated` | `#E4E4EA` | Buttons & inactive chips |
| `BorderHairline` | `#D1D5DB` | `1dp` crisp light borders |
| `TextPrimary` | `#09090B` | Deep charcoal-black for direct sunlight readability |
| `TextSecondary` | `#52525B` | High-contrast muted labels |
| `AccentPrimary` | `#DC2626` | Boosted contrast Red (or active brand accent) |
| `StatusSuccess` | `#16A34A` | Darker green for white-surface contrast |
| `StatusWarning` | `#D97706` | Darker amber for white-surface contrast |

### Custom Bike Brand Accent Overrides (Phase 4)
- **RedLine Red (Default):** `#FF2A2A` (Crimson `#E50914` on Boot Intro)
- **KTM Orange:** `#FF6600`
- **Kawasaki Green:** `#22C55E`
- **Yamaha Blue:** `#2563EB`

---

## 2. MapLibre 4-Style Spec (+ Watermark-Free Prototype Tile Grid)

1. **Stealth Dark:** `#090B10` background, `#1F2430` minor roads, `#333A4C` highways, glowing `AccentPrimary` route line (*Prototype:* `MapTiler Dark` → fallback `Esri World_Dark_Gray_Base`).
2. **Terrain Topo:** Dark forest `#0C1C14`, multi-ring elevation contour bands & dashed ridge lines (*Prototype:* `MapTiler Topo` → fallback `OpenTopoMap`).
3. **Satellite Hybrid:** Aerial imagery tiles with river/terrain contrast and bright `#F1F5F9` road overlay (*Prototype:* `MapTiler Hybrid` → fallback `Esri World_Imagery`).
4. **Daylight:** `#EEF1F5` light map canvas, soft park/river tints, `#64748B` major roads, dark `#0F172A` route casing (*Prototype:* `MapTiler Streets` → fallback `Esri World_Street_Map`).

> Rendered on a **`5×3` wide-landscape Slippy Map tile grid (`zoom 3–17`)** with automatic offline SVG fallback. Optional private keys (`MapTiler`, `Geoapify`, `TomTom`) live strictly in git-ignored `docs/prototypes/local_keys.js` (prototype) or `local.properties` (Android).

---

## 3. Typography (`Space Grotesk` / `Inter` bundled in `res/font/`)

> All live numbers (`Speed`, `Distance`, `Lean°`, `ETA`, `Clock`) **must** use `fontFeatureSettings = "tnum"` (tabular numerals) so digits never jitter horizontally while accelerating.

| Role | Size / Weight | Usage |
| :--- | :--- | :--- |
| `TelemetryHero` | `40sp–56sp` Black (`900`) | Speedometer (`km/h`) in OLED HUD |
| `TaskbarSpeed` | `20sp` Black (`900`) | Live speed in bottom OS Taskbar |
| `TurnDistance` | `20sp` Bold (`700`) | Next turn distance (`350 m`) |
| `MediaTitle` | `16sp` Bold (`700`) | Active song title |
| `BodyControl` | `14sp` SemiBold (`600`) | Street names, button labels, playlist tiles |
| `MicroTelemetry` | `12sp` Medium (`500`) | `LEAN`, `ETA`, `LEFT`, `COV`, `ALT`, clock/battery (`>= 12sp` minimum!) |

---

## 4. Shape, Touch Targets & Motion

- **Corner Radii (Rounded Sport):** Panels `16dp`, Action buttons & Turn card `12dp`, Status pills & Taskbar chips `8dp`.
- **Borders:** `1dp` solid `BorderHairline` instead of heavy drop shadows.
- **Touch Targets:**
  - **Primary Ride Controls** (`Play/Pause`, `Prev`, `Next`, `START RIDE`): **`64dp–80dp`** height.
  - **Secondary Controls** (`Mute Nav`, `Recenter`, `Taskbar tabs`): **`48dp–56dp`** height.
  - **Minimum Spacing:** `8dp–12dp` gap between touch targets.
- **Motion:**
  - **Boot -> Cockpit:** `~2.5s` Landscape **MotoGP Check** intro (diagonal checkered apex grid + dual IMU/GPS calibration waveforms + 8-LED shift strobe + 5 red gantry pods -> laser/glitch lock + "Lights Out" blackout launch) -> `450ms` `Crossfade` + `scaleIn(0.95f -> 1.0f)` into pre-warmed Cockpit.
  - **Map Camera Follow & Active Route Glow:** GPU-composited (`translate3d`, `will-change: transform`, `720ms linear`) sub-pixel camera follow + `AUTO` Heading-Up compass rotation synced to Ride Sim ticks; active path ahead renders animated flowing glow (`speed`-reactive pulse + amber/red turn glow), traveled path behind renders flat muted grey.
  - **Normal <-> OLED Minimal HUD (Manual & Thermal Guard):** Smooth two-way `450ms–500ms` `Crossfade` + subtle `Scale (0.97f <-> 1.0f, CubicBezierEasing(0.22f, 1f, 0.36f, 1f))` both when entering OLED on overheat and when restoring Cockpit after cooling down.
  - **Responsive Auto-Scaling & Orientation:** Fluid UI scaling across landscape screens (`--rl-ui-scale` `0.76–1.08`, `--watch-scale` `0.70–1.05`) with hard `sensorLandscape` lock (portrait overlay fallback on web).
  - **In-Ride UI:** Snappy `150ms–200ms` transitions; zero heavy/bouncy animations while `speedKmh > 10f`.
- **Alert & Toast Placement:**
  - All transient alerts (`No Signal`, `Sunset Countdown`, `TTS Ducking`, `Break Reminder`) anchor in the **bottom-right of the Map beside/above `⌖ Recenter`** (never overlapping the top `Next Turn`, `Route / GPX`, or `Speed Limit` indicators).
