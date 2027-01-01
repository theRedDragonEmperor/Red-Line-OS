package com.redline.os.core.database

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.redline.os.core.model.BrandAccent
import com.redline.os.core.model.DuckingMode
import com.redline.os.core.model.LyricsAnimationStyle
import com.redline.os.core.model.LyricsFontSize
import com.redline.os.core.model.MapOrientationMode
import com.redline.os.core.model.MapStyleOption
import com.redline.os.core.model.RiderMarkerStyle
import com.redline.os.core.model.TaskbarShortcut
import com.redline.os.core.model.ThermalChimeMode
import com.redline.os.core.model.UserPrefs
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.redLineDataStore: DataStore<Preferences> by preferencesDataStore("redline_prefs")

@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val FLIPPED = booleanPreferencesKey("is_map_right_flipped")
        val DAYLIGHT = booleanPreferencesKey("is_daylight")
        val AUTO_DAYLIGHT = booleanPreferencesKey("auto_daylight_enabled")
        val AUTO_PAUSE_RIDE = booleanPreferencesKey("auto_pause_ride_enabled")
        val AVOID_TOLLS = booleanPreferencesKey("route_avoid_tolls")
        val AVOID_HIGHWAYS = booleanPreferencesKey("route_avoid_highways")
        val AVOID_UNPAVED = booleanPreferencesKey("route_avoid_unpaved")
        val SAVED_PLACES = stringPreferencesKey("route_saved_places_json")
        val TASKBAR_SHORTCUTS = stringPreferencesKey("taskbar_shortcuts_csv")
        val ACCENT = stringPreferencesKey("brand_accent")
        val MAP_STYLE = stringPreferencesKey("preferred_map_style")
        val MAP_ORIENTATION = stringPreferencesKey("map_orientation_mode")
        val RIDER_MARKER = stringPreferencesKey("rider_marker_style")
        val OVERSPEED_LIMIT = intPreferencesKey("overspeed_limit_kmh")
        val AUTO_SPEED_LIMIT = booleanPreferencesKey("auto_speed_limit_enabled")
        val OVERSPEED_ROAST_ENABLED = booleanPreferencesKey("overspeed_roast_enabled")
        val OVERSPEED_ROAST_MODE = stringPreferencesKey("overspeed_roast_mode")
        val WATCH_VIBE = booleanPreferencesKey("watch_overspeed_vibe")
        val WATCH_BLE_ADV = booleanPreferencesKey("watch_ble_advertise")
        val WATCH_SHOW_SPEED = booleanPreferencesKey("watch_show_speed")
        val WATCH_SHOW_TURN = booleanPreferencesKey("watch_show_turn")
        val WATCH_SHOW_ETA = booleanPreferencesKey("watch_show_eta")
        val WATCH_SHOW_MEDIA = booleanPreferencesKey("watch_show_media")
        val WATCH_SHOW_SOS = booleanPreferencesKey("watch_show_sos")
        val MOVING_LOCKOUT = booleanPreferencesKey("moving_lockout_enabled")
        val BT_AUTO_RESUME = booleanPreferencesKey("bt_auto_resume_enabled")
        val NAV_MUTED = booleanPreferencesKey("nav_voice_muted")
        val OBD_SYNC = booleanPreferencesKey("obd_sync_enabled")
        val THERMAL_CHIME = stringPreferencesKey("thermal_chime_mode")
        val HYDRATION_MINS = intPreferencesKey("hydration_interval_mins")
        val MUSIC_BALANCE = intPreferencesKey("music_balance_pct")
        val TTS_BALANCE = intPreferencesKey("tts_balance_pct")
        val TTS_RATE = floatPreferencesKey("tts_speech_rate")
        val DUCKING_MODE = stringPreferencesKey("ducking_mode")
        val LYRICS_WIPE_FILL = booleanPreferencesKey("lyrics_wipe_fill")
        val LYRICS_BLUR_DEPTH = booleanPreferencesKey("lyrics_blur_depth")
        val LYRICS_SCALE_GLOW = booleanPreferencesKey("lyrics_scale_glow")
        val LYRICS_SPRING_SLIDE = booleanPreferencesKey("lyrics_spring_slide")
        val LYRICS_BEAT_GLOW = booleanPreferencesKey("lyrics_beat_glow")
        val LYRICS_TYPEWRITER = booleanPreferencesKey("lyrics_typewriter")
        val LYRICS_TILT_FLIP = booleanPreferencesKey("lyrics_tilt_flip")
        val LYRICS_ANIM_STYLE = stringPreferencesKey("lyrics_animation_style")
        val LYRICS_FONT_SIZE = stringPreferencesKey("lyrics_font_size")
        val ROAD_ALERTS = booleanPreferencesKey("road_alerts_enabled")
        val TRAFFIC_OVERLAY = booleanPreferencesKey("traffic_overlay_enabled")
        val MAP_HEADING_CONE = booleanPreferencesKey("map_heading_cone_enabled")
        val MAP_RANGE_RINGS = booleanPreferencesKey("map_range_rings_enabled")
        val MAP_LEAN_HORIZON = booleanPreferencesKey("map_lean_horizon_enabled")
        val MAP_COMPASS_ROSE = booleanPreferencesKey("map_compass_rose_enabled")
        val HORIZON_LYRICS_FX = stringPreferencesKey("horizon_lyrics_fx_mode")
        val SMART_MOOD = booleanPreferencesKey("smart_mood_enabled")
        val SPEED_ADAPTIVE_VOL = booleanPreferencesKey("speed_adaptive_vol_enabled")
        val ACTIVE_BIKE_ID = longPreferencesKey("active_bike_id")
        val BRIGHTNESS = floatPreferencesKey("screen_brightness")
        val HORIZON_HUD = booleanPreferencesKey("horizon_hud_enabled")
    }

    val prefs: Flow<UserPrefs> = context.redLineDataStore.data.map { p ->
        UserPrefs(
            isMapRightFlipped = p[Keys.FLIPPED] ?: false,
            isDaylight = p[Keys.DAYLIGHT] ?: false,
            autoDaylightEnabled = p[Keys.AUTO_DAYLIGHT] ?: false,
            autoPauseRideEnabled = p[Keys.AUTO_PAUSE_RIDE] ?: true,
            avoidTolls = p[Keys.AVOID_TOLLS] ?: false,
            avoidHighways = p[Keys.AVOID_HIGHWAYS] ?: false,
            avoidUnpaved = p[Keys.AVOID_UNPAVED] ?: false,
            savedPlacesCsv = p[Keys.SAVED_PLACES] ?: "",
            taskbarShortcuts = p[Keys.TASKBAR_SHORTCUTS]
                ?.split(",")
                ?.mapNotNull { name -> runCatching { TaskbarShortcut.valueOf(name.trim()) }.getOrNull() }
                ?.distinct()
                ?.take(TaskbarShortcut.MAX_VISIBLE)
                ?.takeIf { it.isNotEmpty() }
                ?: listOf(TaskbarShortcut.DAYLIGHT, TaskbarShortcut.VOICE, TaskbarShortcut.BEACON, TaskbarShortcut.TORCH),
            brandAccent = runCatching { BrandAccent.valueOf(p[Keys.ACCENT] ?: "") }.getOrDefault(BrandAccent.REDLINE),
            mapStyle = runCatching { MapStyleOption.valueOf(p[Keys.MAP_STYLE] ?: "") }.getOrDefault(MapStyleOption.STEALTH),
            mapOrientation = runCatching { MapOrientationMode.valueOf(p[Keys.MAP_ORIENTATION] ?: "") }.getOrDefault(MapOrientationMode.AUTO),
            riderMarker = runCatching { RiderMarkerStyle.valueOf(p[Keys.RIDER_MARKER] ?: "") }.getOrDefault(RiderMarkerStyle.DELTA),
            overspeedLimitKmh = p[Keys.OVERSPEED_LIMIT] ?: 80,
            autoSpeedLimitEnabled = p[Keys.AUTO_SPEED_LIMIT] ?: true,
            overspeedRoastEnabled = p[Keys.OVERSPEED_ROAST_ENABLED] ?: true,
            overspeedRoastMode = p[Keys.OVERSPEED_ROAST_MODE] ?: "ALL",
            watchOverspeedVibe = p[Keys.WATCH_VIBE] ?: true,
            watchBleAdvertise = p[Keys.WATCH_BLE_ADV] ?: false,
            watchShowSpeed = p[Keys.WATCH_SHOW_SPEED] ?: true,
            watchShowTurn = p[Keys.WATCH_SHOW_TURN] ?: true,
            watchShowEta = p[Keys.WATCH_SHOW_ETA] ?: true,
            watchShowMedia = p[Keys.WATCH_SHOW_MEDIA] ?: true,
            watchShowSos = p[Keys.WATCH_SHOW_SOS] ?: true,
            movingLockoutEnabled = p[Keys.MOVING_LOCKOUT] ?: true,
            btAutoResumeEnabled = p[Keys.BT_AUTO_RESUME] ?: true,
            navVoiceMuted = p[Keys.NAV_MUTED] ?: false,
            obdSyncEnabled = p[Keys.OBD_SYNC] ?: false,
            thermalChimeMode = runCatching { ThermalChimeMode.valueOf(p[Keys.THERMAL_CHIME] ?: "") }.getOrDefault(ThermalChimeMode.DUAL),
            hydrationMins = p[Keys.HYDRATION_MINS] ?: 90,
            musicBalancePct = p[Keys.MUSIC_BALANCE] ?: 25,
            ttsBalancePct = p[Keys.TTS_BALANCE] ?: 100,
            ttsSpeechRate = p[Keys.TTS_RATE] ?: 1.0f,
            duckingMode = runCatching { DuckingMode.valueOf(p[Keys.DUCKING_MODE] ?: "") }.getOrDefault(DuckingMode.DUCK_SOFT),
            lyricsWipeFill = p[Keys.LYRICS_WIPE_FILL] ?: true,
            lyricsBlurDepth = p[Keys.LYRICS_BLUR_DEPTH] ?: true,
            lyricsScaleGlow = p[Keys.LYRICS_SCALE_GLOW] ?: true,
            lyricsSpringSlide = p[Keys.LYRICS_SPRING_SLIDE] ?: true,
            lyricsBeatGlow = p[Keys.LYRICS_BEAT_GLOW] ?: true,
            lyricsTypewriter = p[Keys.LYRICS_TYPEWRITER] ?: false,
            lyricsTiltFlip = p[Keys.LYRICS_TILT_FLIP] ?: true,
            lyricsAnimationStyle = runCatching { LyricsAnimationStyle.valueOf(p[Keys.LYRICS_ANIM_STYLE] ?: "") }.getOrDefault(LyricsAnimationStyle.KINETIC_POP),
            lyricsFontSize = runCatching { LyricsFontSize.valueOf(p[Keys.LYRICS_FONT_SIZE] ?: "") }.getOrDefault(LyricsFontSize.NORMAL),
            roadAlertsEnabled = p[Keys.ROAD_ALERTS] ?: true,
            trafficOverlayEnabled = p[Keys.TRAFFIC_OVERLAY] ?: false,
            mapHeadingConeEnabled = p[Keys.MAP_HEADING_CONE] ?: false,
            mapRangeRingsEnabled = p[Keys.MAP_RANGE_RINGS] ?: true,
            mapLeanHorizonEnabled = p[Keys.MAP_LEAN_HORIZON] ?: true,
            mapCompassRoseEnabled = p[Keys.MAP_COMPASS_ROSE] ?: true,
            horizonLyricsFxMode = p[Keys.HORIZON_LYRICS_FX] ?: "MORPH_INFLATE",
            smartMoodEnabled = p[Keys.SMART_MOOD] ?: false,
            speedAdaptiveVolEnabled = p[Keys.SPEED_ADAPTIVE_VOL] ?: false,
            activeBikeId = p[Keys.ACTIVE_BIKE_ID] ?: 1L,
            screenBrightness = p[Keys.BRIGHTNESS] ?: -1f,
            horizonHudEnabled = p[Keys.HORIZON_HUD] ?: false
        )
    }

    suspend fun setFlipped(value: Boolean) = context.redLineDataStore.edit { it[Keys.FLIPPED] = value }
    suspend fun setDaylight(value: Boolean) = context.redLineDataStore.edit { it[Keys.DAYLIGHT] = value }
    suspend fun setAutoDaylight(value: Boolean) = context.redLineDataStore.edit { it[Keys.AUTO_DAYLIGHT] = value }
    suspend fun setAutoPauseRide(value: Boolean) = context.redLineDataStore.edit { it[Keys.AUTO_PAUSE_RIDE] = value }
    suspend fun setAvoidTolls(value: Boolean) = context.redLineDataStore.edit { it[Keys.AVOID_TOLLS] = value }
    suspend fun setAvoidHighways(value: Boolean) = context.redLineDataStore.edit { it[Keys.AVOID_HIGHWAYS] = value }
    suspend fun setAvoidUnpaved(value: Boolean) = context.redLineDataStore.edit { it[Keys.AVOID_UNPAVED] = value }
    suspend fun setSavedPlacesCsv(value: String) = context.redLineDataStore.edit { it[Keys.SAVED_PLACES] = value }
    suspend fun setTaskbarShortcuts(list: List<TaskbarShortcut>) = context.redLineDataStore.edit {
        val clean = list.distinct().take(TaskbarShortcut.MAX_VISIBLE)
        it[Keys.TASKBAR_SHORTCUTS] = clean.joinToString(",") { s -> s.name }
    }
    suspend fun setAccent(value: BrandAccent) = context.redLineDataStore.edit { it[Keys.ACCENT] = value.name }
    suspend fun setMapStyle(value: MapStyleOption) = context.redLineDataStore.edit { it[Keys.MAP_STYLE] = value.name }
    suspend fun setMapOrientation(value: MapOrientationMode) = context.redLineDataStore.edit { it[Keys.MAP_ORIENTATION] = value.name }
    suspend fun setRiderMarker(value: RiderMarkerStyle) = context.redLineDataStore.edit { it[Keys.RIDER_MARKER] = value.name }
    suspend fun setOverspeedLimit(value: Int) = context.redLineDataStore.edit { it[Keys.OVERSPEED_LIMIT] = value }
    suspend fun setAutoSpeedLimit(value: Boolean) = context.redLineDataStore.edit { it[Keys.AUTO_SPEED_LIMIT] = value }
    suspend fun setOverspeedRoastEnabled(value: Boolean) = context.redLineDataStore.edit { it[Keys.OVERSPEED_ROAST_ENABLED] = value }
    suspend fun setOverspeedRoastMode(value: String) = context.redLineDataStore.edit { it[Keys.OVERSPEED_ROAST_MODE] = value }
    suspend fun setWatchOverspeedVibe(value: Boolean) = context.redLineDataStore.edit { it[Keys.WATCH_VIBE] = value }
    suspend fun setWatchBleAdvertise(value: Boolean) = context.redLineDataStore.edit { it[Keys.WATCH_BLE_ADV] = value }
    suspend fun setWatchShowSpeed(value: Boolean) = context.redLineDataStore.edit { it[Keys.WATCH_SHOW_SPEED] = value }
    suspend fun setWatchShowTurn(value: Boolean) = context.redLineDataStore.edit { it[Keys.WATCH_SHOW_TURN] = value }
    suspend fun setWatchShowEta(value: Boolean) = context.redLineDataStore.edit { it[Keys.WATCH_SHOW_ETA] = value }
    suspend fun setWatchShowMedia(value: Boolean) = context.redLineDataStore.edit { it[Keys.WATCH_SHOW_MEDIA] = value }
    suspend fun setWatchShowSos(value: Boolean) = context.redLineDataStore.edit { it[Keys.WATCH_SHOW_SOS] = value }
    suspend fun setMovingLockout(value: Boolean) = context.redLineDataStore.edit { it[Keys.MOVING_LOCKOUT] = value }
    suspend fun setBtAutoResume(value: Boolean) = context.redLineDataStore.edit { it[Keys.BT_AUTO_RESUME] = value }
    suspend fun setNavMuted(value: Boolean) = context.redLineDataStore.edit { it[Keys.NAV_MUTED] = value }
    suspend fun setObdSync(value: Boolean) = context.redLineDataStore.edit { it[Keys.OBD_SYNC] = value }
    suspend fun setThermalChime(value: ThermalChimeMode) = context.redLineDataStore.edit { it[Keys.THERMAL_CHIME] = value.name }
    suspend fun setHydrationMins(value: Int) = context.redLineDataStore.edit { it[Keys.HYDRATION_MINS] = value }
    suspend fun setMusicBalancePct(value: Int) = context.redLineDataStore.edit { it[Keys.MUSIC_BALANCE] = value.coerceIn(10, 100) }
    suspend fun setTtsBalancePct(value: Int) = context.redLineDataStore.edit { it[Keys.TTS_BALANCE] = value.coerceIn(20, 100) }
    suspend fun setTtsSpeechRate(value: Float) = context.redLineDataStore.edit { it[Keys.TTS_RATE] = value.coerceIn(0.75f, 1.4f) }
    suspend fun setDuckingMode(value: DuckingMode) = context.redLineDataStore.edit { it[Keys.DUCKING_MODE] = value.name }
    suspend fun setLyricsWipeFill(value: Boolean) = context.redLineDataStore.edit { it[Keys.LYRICS_WIPE_FILL] = value }
    suspend fun setLyricsBlurDepth(value: Boolean) = context.redLineDataStore.edit { it[Keys.LYRICS_BLUR_DEPTH] = value }
    suspend fun setLyricsScaleGlow(value: Boolean) = context.redLineDataStore.edit { it[Keys.LYRICS_SCALE_GLOW] = value }
    suspend fun setLyricsSpringSlide(value: Boolean) = context.redLineDataStore.edit { it[Keys.LYRICS_SPRING_SLIDE] = value }
    suspend fun setLyricsBeatGlow(value: Boolean) = context.redLineDataStore.edit { it[Keys.LYRICS_BEAT_GLOW] = value }
    suspend fun setLyricsTypewriter(value: Boolean) = context.redLineDataStore.edit { it[Keys.LYRICS_TYPEWRITER] = value }
    suspend fun setLyricsTiltFlip(value: Boolean) = context.redLineDataStore.edit { it[Keys.LYRICS_TILT_FLIP] = value }
    suspend fun setLyricsAnimationStyle(value: LyricsAnimationStyle) = context.redLineDataStore.edit { it[Keys.LYRICS_ANIM_STYLE] = value.name }
    suspend fun setLyricsFontSize(value: LyricsFontSize) = context.redLineDataStore.edit { it[Keys.LYRICS_FONT_SIZE] = value.name }
    suspend fun setRoadAlertsEnabled(value: Boolean) = context.redLineDataStore.edit { it[Keys.ROAD_ALERTS] = value }
    suspend fun setTrafficOverlay(value: Boolean) = context.redLineDataStore.edit { it[Keys.TRAFFIC_OVERLAY] = value }
    suspend fun setMapHeadingCone(value: Boolean) = context.redLineDataStore.edit { it[Keys.MAP_HEADING_CONE] = value }
    suspend fun setMapRangeRings(value: Boolean) = context.redLineDataStore.edit { it[Keys.MAP_RANGE_RINGS] = value }
    suspend fun setMapLeanHorizon(value: Boolean) = context.redLineDataStore.edit { it[Keys.MAP_LEAN_HORIZON] = value }
    suspend fun setMapCompassRose(value: Boolean) = context.redLineDataStore.edit { it[Keys.MAP_COMPASS_ROSE] = value }
    suspend fun setHorizonLyricsFxMode(value: String) = context.redLineDataStore.edit { it[Keys.HORIZON_LYRICS_FX] = value }
    suspend fun setSmartMood(value: Boolean) = context.redLineDataStore.edit { it[Keys.SMART_MOOD] = value }
    suspend fun setSpeedAdaptiveVol(value: Boolean) = context.redLineDataStore.edit { it[Keys.SPEED_ADAPTIVE_VOL] = value }
    suspend fun setActiveBikeId(value: Long) = context.redLineDataStore.edit { it[Keys.ACTIVE_BIKE_ID] = value }
    suspend fun setScreenBrightness(value: Float) = context.redLineDataStore.edit { it[Keys.BRIGHTNESS] = value }
    suspend fun setHorizonHudEnabled(value: Boolean) = context.redLineDataStore.edit { it[Keys.HORIZON_HUD] = value }
    suspend fun resetDefaults() = context.redLineDataStore.edit { it.clear() }
}
