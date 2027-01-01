package com.redline.os.core.model

import android.graphics.Bitmap

enum class BrandAccent(val hex: Long, val label: String) {
    REDLINE(0xFFFF2A2A, "RedLine Red"),
    KTM(0xFFFF6600, "KTM Orange"),
    KAWA(0xFF22C55E, "Kawa Green"),
    YAMAHA(0xFF2563EB, "Yamaha Blue")
}

enum class MapStyleOption(val label: String) {
    STEALTH("Stealth"),
    TERRAIN("Terrain"),
    SATELLITE("Satellite"),
    DAYLIGHT("Daylight")
}

enum class MapOrientationMode { AUTO, NORTH }
enum class RiderMarkerStyle(val label: String) {
    DELTA("Delta"),
    SPORTBIKE("Sportbike"),
    NAKED("Naked"),
    HELMET("Helmet"),
    ADV("ADV"),
    CAFE_RACER("Cafe Racer")
}

enum class ThermalChimeMode(val label: String) {
    DUAL("Dual"), SONAR("Sonar"), KLAXON("Klaxon"), OFF("Off")
}

enum class ActiveTab { NAV, LIBRARY, RIDES }

data class QueueTrack(
    val id: Long,
    val title: String,
    val subtitle: String,
    val isCurrent: Boolean = false
)

data class MediaUiState(
    val sourceLabel: String = "NO PLAYER",
    val packageName: String? = null,
    val title: String = "No Track Playing",
    val artist: String = "Play Mochy / Spotify / Local",
    val isPlaying: Boolean = false,
    val isLocalSource: Boolean = false,
    val isPodcast: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = 0, // 0=off, 1=all, 2=one
    val artworkUri: String? = null,
    val artworkBitmap: Bitmap? = null,
    val queueTitle: String = "",
    val activeQueueItemId: Long = -1L,
    val queue: List<QueueTrack> = emptyList()
)

enum class BtDeviceType {
    EARBUDS,
    HEADPHONES,
    INTERCOM,
    WATCH,
    SPEAKER,
    CAR,
    GENERIC
}

data class BtDeviceBattery(
    val address: String,
    val name: String,
    val batteryPct: Int, // -1 if device does not report battery
    val deviceType: BtDeviceType = BtDeviceType.GENERIC
)

data class CityZonePrompt(
    val isExitingCity: Boolean,
    val cityName: String,
    val suggestedLimitKmh: Int,
    val safetyTip: String
)

data class CompletedRideBanner(
    val title: String,
    val distanceKm: Double,
    val maxSpeedKmh: Float,
    val avgSpeedKmh: Float,
    val peakLeanDeg: Float,
    val elapsedSec: Long,
    val rideId: Long? = null,
    val routeLabel: String = "",
    val bikeLabel: String? = null,
    val completedAtMs: Long = System.currentTimeMillis(),
    val speedSamples: List<Float> = emptyList(),
    val leanSamples: List<Float> = emptyList(),
    val routePoints: List<Pair<Double, Double>> = emptyList(),
    val elevationGainM: Float = 0f,
    val arrivalLat: Double? = null,
    val arrivalLng: Double? = null,
    val parkingSaved: Boolean = false
)

data class CockpitTelemetryState(
    val speedKmh: Float = 0f,
    val bearingDeg: Float = 0f,
    val altitudeM: Int = 0,
    val coveredKm: Double = 0.0,
    val distLeftKm: Double = 0.0,
    val nextFuelKm: Double = 0.0,
    val nextHotelKm: Double = 0.0,
    val leanDeg: Float = 0f,
    val peakLeanLeftDeg: Float = 0f,
    val peakLeanRightDeg: Float = 0f,
    val gpsLocked: Boolean = false,
    val hasCellular: Boolean = true,
    val btHelmetConnected: Boolean = false,
    val batteryPct: Int = 100,
    val deviceTempC: Float = 0f,
    val btDevices: List<BtDeviceBattery> = emptyList(),
    val isRouteActive: Boolean = false,
    val nextTurnText: String = "Free Ride",
    val nextTurnStreet: String = "Tap Route / GPX to navigate",
    val etaText: String = "--:--",
    val trafficDelayMin: Int = 0,
    val weatherText: String = "--°C",
    val latitude: Double = 18.5204,
    val longitude: Double = 73.8567
)

enum class DuckingMode(val label: String) {
    DUCK_STRONG("Strong"),
    DUCK_SOFT("Soft"),
    PAUSE("Pause"),
    OFF("Off")
}

enum class LyricsFontSize(
    val label: String,
    val activeSp: Float,
    val inactiveSp: Float,
    val translationSp: Float
) {
    COMPACT("Compact", 14.5f, 12.5f, 10.5f),
    NORMAL("Normal", 17f, 14f, 12f),
    LARGE("Large", 19.5f, 15.5f, 13f),
    XL("XL", 22.5f, 17.5f, 14.5f)
}

enum class LyricsAnimationStyle(
    val label: String,
    val subtitle: String
) {
    KINETIC_POP("Kinetic Pop", "Horizontal spring snap & scale"),
    KARAOKE_WIPE("Karaoke Wipe", "Smooth sweep fill across line"),
    TILT_3D("3D Tilt Flip", "Perspective flip on new lines"),
    TYPEWRITER("Typewriter", "Character-by-character reveal"),
    FLOAT_GLIDE("Float Glide", "Silky vertical slide & soft blur"),
    MINIMAL_FADE("Minimal Fade", "Calm cross-fade for night rides")
}

enum class TaskbarShortcut(val label: String) {
    CAMERA("Camera"),
    DIALER("Phone"),
    TORCH("Torch"),
    DAYLIGHT("Day/Night"),
    OLED("OLED"),
    VOICE("Voice"),
    BEACON("Beacon"),
    RAIN_LOCK("Rain Lock"),
    HAZARD("Hazard"),
    FUEL("Fuel");

    companion object {
        val DEFAULT_LIST: List<TaskbarShortcut> = listOf(DAYLIGHT, RAIN_LOCK, VOICE, BEACON, CAMERA, DIALER, TORCH)
        const val MAX_VISIBLE = 5
    }
}

data class UserPrefs(
    val isMapRightFlipped: Boolean = false,
    val isDaylight: Boolean = false,
    val autoDaylightEnabled: Boolean = false,
    val autoPauseRideEnabled: Boolean = true,
    val avoidTolls: Boolean = false,
    val avoidHighways: Boolean = false,
    val avoidUnpaved: Boolean = false,
    val savedPlacesCsv: String = "",
    val taskbarShortcuts: List<TaskbarShortcut> = TaskbarShortcut.DEFAULT_LIST.take(4),
    val brandAccent: BrandAccent = BrandAccent.REDLINE,
    val mapStyle: MapStyleOption = MapStyleOption.STEALTH,
    val mapOrientation: MapOrientationMode = MapOrientationMode.AUTO,
    val riderMarker: RiderMarkerStyle = RiderMarkerStyle.DELTA,
    val overspeedLimitKmh: Int = 80,
    val autoSpeedLimitEnabled: Boolean = true,
    val overspeedRoastEnabled: Boolean = true,
    val overspeedRoastMode: String = "ALL",
    val watchOverspeedVibe: Boolean = true,
    val watchBleAdvertise: Boolean = false,
    val watchShowSpeed: Boolean = true,
    val watchShowTurn: Boolean = true,
    val watchShowEta: Boolean = true,
    val watchShowMedia: Boolean = true,
    val watchShowSos: Boolean = true,
    val movingLockoutEnabled: Boolean = true,
    val btAutoResumeEnabled: Boolean = true,
    val navVoiceMuted: Boolean = false,
    val obdSyncEnabled: Boolean = false,
    val thermalChimeMode: ThermalChimeMode = ThermalChimeMode.DUAL,
    val hydrationMins: Int = 90,
    val musicBalancePct: Int = 25,
    val ttsBalancePct: Int = 100,
    val ttsSpeechRate: Float = 1.0f,
    val duckingMode: DuckingMode = DuckingMode.DUCK_SOFT,
    val lyricsWipeFill: Boolean = true,
    val lyricsBlurDepth: Boolean = true,
    val lyricsScaleGlow: Boolean = true,
    val lyricsSpringSlide: Boolean = true,
    val lyricsBeatGlow: Boolean = true,
    val lyricsTypewriter: Boolean = false,
    val lyricsTiltFlip: Boolean = true,
    val lyricsAnimationStyle: LyricsAnimationStyle = LyricsAnimationStyle.KINETIC_POP,
    val lyricsFontSize: LyricsFontSize = LyricsFontSize.NORMAL,
    val roadAlertsEnabled: Boolean = true,
    val trafficOverlayEnabled: Boolean = false,
    val mapHeadingConeEnabled: Boolean = false,
    val mapRangeRingsEnabled: Boolean = true,
    val mapLeanHorizonEnabled: Boolean = true,
    val mapCompassRoseEnabled: Boolean = true,
    val horizonLyricsFxMode: String = "MORPH_INFLATE",
    val smartMoodEnabled: Boolean = false,
    val speedAdaptiveVolEnabled: Boolean = false,
    val activeBikeId: Long = 1L,
    val screenBrightness: Float = -1f, // -1f = system default
    val horizonHudEnabled: Boolean = false // persistent switchable UI mode (Liquid Glass <-> Horizon Blueprint)
)

data class LiveRideStats(
    val elapsedSec: Long = 0L,
    val maxSpeedKmh: Float = 0f,
    val avgSpeedKmh: Float = 0f,
    val maxLeanDeg: Float = 0f,
    val isAutoPaused: Boolean = false
)

enum class AlertSeverity { INFO, SUCCESS, WARNING, DANGER }

data class CockpitAlert(
    val id: Long = System.currentTimeMillis(),
    val title: String,
    val message: String,
    val severity: AlertSeverity = AlertSeverity.INFO
)
