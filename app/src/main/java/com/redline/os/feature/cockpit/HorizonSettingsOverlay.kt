package com.redline.os.feature.cockpit

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.redline.os.BuildConfig
import com.redline.os.core.model.BrandAccent
import com.redline.os.core.model.DuckingMode
import com.redline.os.core.model.LyricsAnimationStyle
import com.redline.os.core.model.LyricsFontSize
import com.redline.os.core.model.MapOrientationMode
import com.redline.os.core.model.MapStyleOption
import com.redline.os.core.model.ThermalChimeMode
import com.redline.os.core.model.UserPrefs
import com.redline.os.feature.navigation.OfflineCacheSummary
import com.redline.os.feature.navigation.OfflineRouteTileCache
import com.redline.os.feature.navigation.RouteResult
import kotlin.math.abs

internal data class HorizonPalette(
    val bg: Color,
    val panel: Color,
    val disc: Color,
    val ink: Color,
    val line: Color,
    val lineSoft: Color,
    val lineDim: Color,
    val warn: Color,
    val danger: Color,
    val ok: Color,
    val isDay: Boolean,
)

/**
 * Shared 620ms synchronized optical clock palette for all Horizon Blueprint OS screens
 * (Cockpit HUD, Route Planner, Media Library, Garage & Logs, Settings).
 */
@Composable
internal fun rememberHorizonPalette(isDay: Boolean): HorizonPalette {
    val dayT by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isDay) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(
            durationMillis = 620,
            easing = com.redline.os.core.ui.theme.RedLineThemeTransitionEasing,
        ),
        label = "horizonSharedDayT",
    )
    val textT = ((dayT - 0.14f) / 0.72f).coerceIn(0f, 1f).let { (it * it) * (3f - (2f * it)) }
    return remember(dayT, textT, isDay) {
        val lineCol = androidx.compose.ui.graphics.lerp(Color(0xFFE6EEF7), Color(0xFF1E3A5F), dayT)
        HorizonPalette(
            bg = androidx.compose.ui.graphics.lerp(Color(0xFF0E161F), Color(0xFFEFF4FA), dayT),
            panel = androidx.compose.ui.graphics.lerp(Color(0xE8101821), Color(0xF7FFFFFF), dayT),
            disc = androidx.compose.ui.graphics.lerp(Color(0xDC0C131B), Color(0xF0EDF4FB), dayT),
            ink = androidx.compose.ui.graphics.lerp(Color(0xFFFFFFFF), Color(0xFF0B1726), textT),
            line = lineCol,
            lineSoft = lineCol.copy(alpha = 0.34f + 0.16f * dayT),
            lineDim = lineCol.copy(alpha = 0.16f + 0.08f * dayT),
            warn = androidx.compose.ui.graphics.lerp(Color(0xFFF59E0B), Color(0xFFB45309), dayT),
            danger = androidx.compose.ui.graphics.lerp(Color(0xFFEF4444), Color(0xFFB91C1C), dayT),
            ok = androidx.compose.ui.graphics.lerp(Color(0xFF34D399), Color(0xFF047857), dayT),
            isDay = isDay,
        )
    }
}

internal val HorizonTnum = TextStyle(fontFeatureSettings = "tnum")

private enum class HorizonSettingsTab(val label: String, val icon: ImageVector) {
    DISPLAY("Display", Icons.Rounded.BrightnessMedium),
    MAP_NAV("Map & Nav", Icons.Rounded.Navigation),
    AUDIO("Audio", Icons.Rounded.RecordVoiceOver),
    SAFETY("Safety", Icons.Rounded.NotificationsActive),
    SYSTEM("System", Icons.Rounded.Settings),
}

/**
 * Dedicated Blueprint Technical Schematic Settings Screen for Horizon OS.
 * Every control is live and wired directly to RedLine OS DataStore & controllers.
 */
@Composable
internal fun HorizonSettingsOverlay(
    prefs: UserPrefs,
    activeRoute: RouteResult?,
    palette: HorizonPalette,
    onSwitchToLiquidGlass: () -> Unit,
    onToggleDaylight: () -> Unit,
    onToggleAutoDaylight: () -> Unit,
    onToggleFlip: () -> Unit,
    onSelectAccent: (BrandAccent) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onSelectMapStyle: (MapStyleOption) -> Unit,
    onToggleOrientation: () -> Unit,
    onSelectSpeedLimit: (Int) -> Unit,
    onToggleAutoSpeedLimit: () -> Unit,
    onToggleTraffic: () -> Unit,
    onToggleRoadAlerts: () -> Unit,
    onToggleAutoPauseRide: () -> Unit,
    onSelectDuckingMode: (DuckingMode) -> Unit,
    onTtsVolumeChange: (Int) -> Unit,
    onMusicDuckChange: (Int) -> Unit,
    onTtsSpeechRateChange: (Float) -> Unit,
    onToggleNavMute: () -> Unit,
    onToggleBtAutoResume: () -> Unit,
    onToggleSmartMood: () -> Unit,
    onToggleSpeedAdaptiveVol: () -> Unit,
    onSelectLyricsAnimationStyle: (LyricsAnimationStyle) -> Unit,
    onSelectLyricsFontSize: (LyricsFontSize) -> Unit,
    onToggleWatchVibe: () -> Unit,
    onToggleObdSync: () -> Unit,
    onToggleMovingLockout: () -> Unit,
    onSelectThermalChime: (ThermalChimeMode) -> Unit,
    onSelectHydrationMins: (Int) -> Unit,
    onTestNavChime: () -> Unit,
    onTestOverspeedAlert: () -> Unit,
    onTestCall: () -> Unit,
    onTestNotification: () -> Unit,
    onCheckUpdates: () -> Unit,
    onOpenOledHud: () -> Unit,
    onOpenFeedback: () -> Unit,
    onTriggerTestSos: () -> Unit,
    onResetSettings: () -> Unit,
    onClose: () -> Unit,
) {
    var activeTab by remember { mutableStateOf(HorizonSettingsTab.DISPLAY) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg.copy(alpha = 0.94f))
            .clickable(enabled = false) {}
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.panel)
                .border(1.2.dp, palette.line.copy(alpha = 0.85f), RoundedCornerShape(16.dp)),
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, palette.line, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Settings, null, tint = palette.ink, modifier = Modifier.size(16.dp))
                    }
                    Column {
                        Text("HORIZON OS // SETTINGS", color = palette.ink, fontSize = 13.5.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                        Text("Blueprint schematic controls • synced with RedLine OS", color = palette.ink.copy(alpha = 0.62f), fontSize = 9.5.sp)
                    }
                }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .border(1.dp, palette.line.copy(alpha = 0.72f), CircleShape)
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Close, "Close settings", tint = palette.ink, modifier = Modifier.size(15.dp))
                }
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.lineDim))

            // Body: Left Tab Rail + Right Scrollable Settings Content
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .width(156.dp)
                        .fillMaxHeight()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    HorizonSettingsTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (selected) palette.line.copy(alpha = if (palette.isDay) 0.14f else 0.20f) else Color.Transparent)
                                .border(
                                    if (selected) 1.dp else 0.7.dp,
                                    if (selected) palette.line else palette.lineDim,
                                    RoundedCornerShape(9.dp),
                                )
                                .clickable { activeTab = tab }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(tab.icon, null, tint = if (selected) palette.ink else palette.ink.copy(alpha = 0.62f), modifier = Modifier.size(15.dp))
                            Text(
                                tab.label.uppercase(),
                                color = if (selected) palette.ink else palette.ink.copy(alpha = 0.68f),
                                fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.Black else FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                            )
                        }
                    }
                }
                Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(palette.lineDim))

                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = { fadeIn(tween(180, easing = FastOutSlowInEasing)) togetherWith fadeOut(tween(120)) },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    label = "horizonSettingsTab",
                ) { tab ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        when (tab) {
                            HorizonSettingsTab.DISPLAY -> HorizonDisplayTab(
                                prefs, palette, onSwitchToLiquidGlass, onToggleDaylight, onToggleAutoDaylight, onToggleFlip, onSelectAccent, onBrightnessChange,
                            )
                            HorizonSettingsTab.MAP_NAV -> HorizonMapTab(
                                prefs, activeRoute, palette, onSelectMapStyle, onToggleOrientation, onSelectSpeedLimit, onToggleAutoSpeedLimit, onToggleTraffic, onToggleRoadAlerts, onToggleAutoPauseRide,
                            )
                            HorizonSettingsTab.AUDIO -> HorizonAudioTab(
                                prefs, palette, onSelectDuckingMode, onTtsVolumeChange, onMusicDuckChange, onTtsSpeechRateChange, onToggleNavMute, onToggleBtAutoResume, onToggleSmartMood, onToggleSpeedAdaptiveVol, onSelectLyricsAnimationStyle, onSelectLyricsFontSize,
                            )
                            HorizonSettingsTab.SAFETY -> HorizonSafetyTab(
                                prefs, palette, onToggleWatchVibe, onToggleObdSync, onToggleMovingLockout, onSelectThermalChime, onSelectHydrationMins,
                            )
                            HorizonSettingsTab.SYSTEM -> HorizonSystemTab(
                                palette, onTestNavChime, onTestOverspeedAlert, onTestCall, onTestNotification, onCheckUpdates, onOpenOledHud, onOpenFeedback, onTriggerTestSos,
                            )
                        }
                    }
                }
            }

            // Sticky Footer
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.lineDim))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .border(0.9.dp, palette.line.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                        .clickable(onClick = onSwitchToLiquidGlass)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(Icons.Rounded.SwapHoriz, null, tint = palette.ink, modifier = Modifier.size(14.dp))
                    Text("SWITCH TO LIQUID GLASS", color = palette.ink, fontSize = 9.5.sp, fontWeight = FontWeight.Black, letterSpacing = 0.6.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .border(0.9.dp, palette.lineDim, RoundedCornerShape(8.dp))
                            .clickable(onClick = onResetSettings)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.RestartAlt, null, tint = palette.ink.copy(alpha = 0.78f), modifier = Modifier.size(13.dp))
                        Text("RESET", color = palette.ink.copy(alpha = 0.85f), fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.ink)
                            .clickable(onClick = onClose)
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                    ) {
                        Text("DONE", color = palette.bg, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun HorizonDisplayTab(
    prefs: UserPrefs,
    palette: HorizonPalette,
    onSwitchToLiquidGlass: () -> Unit,
    onToggleDaylight: () -> Unit,
    onToggleAutoDaylight: () -> Unit,
    onToggleFlip: () -> Unit,
    onSelectAccent: (BrandAccent) -> Unit,
    onBrightnessChange: (Float) -> Unit,
) {
    HorizonWireSection("UI SYSTEM", palette) {
        HorizonWireChipRow("Dashboard UI Mode", "Saved across restarts", palette) {
            HorizonWireChip("Liquid Glass", false, palette, onSwitchToLiquidGlass)
            HorizonWireChip("Horizon Blueprint", true, palette) {}
        }
    }
    HorizonWireSection("BLUEPRINT THEME & LAYOUT", palette) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HorizonWireToggle("Daylight Paper Theme", "Switch Night / Day blueprint", prefs.isDaylight, palette, Modifier.weight(1f), onToggleDaylight)
            HorizonWireToggle("Auto Sun-Sync", "Auto via GPS sunrise & sunset", prefs.autoDaylightEnabled, palette, Modifier.weight(1f), onToggleAutoDaylight)
        }
        HorizonWireToggle("Flip Liquid Layout (40/60)", "Applies when using Liquid Glass UI", prefs.isMapRightFlipped, palette, Modifier.fillMaxWidth(), onToggleFlip)
        HorizonWireSliderRow(
            label = "Night Dimmer",
            valueText = "${((if (prefs.screenBrightness < 0f) 0.75f else prefs.screenBrightness) * 100).toInt()}%",
            value = if (prefs.screenBrightness < 0f) 0.75f else prefs.screenBrightness,
            palette = palette,
            onValueChange = { onBrightnessChange(it.coerceIn(0.10f, 1.0f)) },
        )
    }
    HorizonWireSection("SHARED ACCENT COLOR", palette) {
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            BrandAccent.entries.forEach { acc ->
                HorizonWireChip(acc.label, prefs.brandAccent == acc, palette) { onSelectAccent(acc) }
            }
        }
    }
}

@Composable
private fun HorizonMapTab(
    prefs: UserPrefs,
    activeRoute: RouteResult?,
    palette: HorizonPalette,
    onSelectMapStyle: (MapStyleOption) -> Unit,
    onToggleOrientation: () -> Unit,
    onSelectSpeedLimit: (Int) -> Unit,
    onToggleAutoSpeedLimit: () -> Unit,
    onToggleTraffic: () -> Unit,
    onToggleRoadAlerts: () -> Unit,
    onToggleAutoPauseRide: () -> Unit,
) {
    val context = LocalContext.current
    var cacheSummary by remember { mutableStateOf(OfflineCacheSummary()) }
    var cacheStatus by remember { mutableStateOf("Checking cache...") }
    var refreshNonce by remember { mutableIntStateOf(0) }
    LaunchedEffect(refreshNonce) {
        OfflineRouteTileCache.listCachedRegions(context) { res ->
            cacheSummary = res
            cacheStatus = if (res.regions.isEmpty()) "No offline route regions cached"
            else "${res.regions.size} region(s) • ${OfflineRouteTileCache.formatBytes(res.totalSizeBytes)} • ${res.totalTiles} tiles"
        }
    }

    HorizonWireSection("MAP ENGINE", palette) {
        HorizonWireChipRow("Map Style", "Live background tile layer", palette) {
            MapStyleOption.entries.forEach { s -> HorizonWireChip(s.label, prefs.mapStyle == s, palette) { onSelectMapStyle(s) } }
        }
        HorizonWireChipRow("Orientation", "Heading-up vs North-up", palette) {
            HorizonWireChip("Auto", prefs.mapOrientation == MapOrientationMode.AUTO, palette) { if (prefs.mapOrientation != MapOrientationMode.AUTO) onToggleOrientation() }
            HorizonWireChip("North", prefs.mapOrientation == MapOrientationMode.NORTH, palette) { if (prefs.mapOrientation != MapOrientationMode.NORTH) onToggleOrientation() }
        }
        HorizonWireChipRow("Speed Limit", "Overspeed gauge ring threshold", palette) {
            listOf(40, 60, 80, 100, 120).forEach { lim -> HorizonWireChip("$lim", prefs.overspeedLimitKmh == lim, palette) { onSelectSpeedLimit(lim) } }
        }
        val roastExtra = LocalCockpitExtraActions.current
        HorizonWireToggle("Overspeed Roast Voice", "Funny scolding line with chime (12s cooldown)", prefs.overspeedRoastEnabled, palette, Modifier.fillMaxWidth()) {
            roastExtra.onSetOverspeedRoastEnabled(!prefs.overspeedRoastEnabled)
        }
        if (prefs.overspeedRoastEnabled) {
            HorizonWireChipRow("Roast Style", "Voice announcement pack", palette) {
                com.redline.os.core.audio.OverspeedRoastHelper.RoastMode.entries.forEach { mode ->
                    HorizonWireChip(mode.label, prefs.overspeedRoastMode.equals(mode.name, ignoreCase = true), palette) {
                        roastExtra.onSelectOverspeedRoastMode(mode.name)
                    }
                }
            }
        }
    }
    HorizonWireSection("LIVE LAYERS & TRACKING", palette) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HorizonWireToggle("TomTom Live Traffic", "Real-time road flow overlay", prefs.trafficOverlayEnabled, palette, Modifier.weight(1f), onToggleTraffic)
            HorizonWireToggle("Speed Cam & Tolls", "Offline OSM alert nodes", prefs.roadAlertsEnabled, palette, Modifier.weight(1f), onToggleRoadAlerts)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HorizonWireToggle("Auto Speed Limits", "Live OSM + city-zone updates", prefs.autoSpeedLimitEnabled, palette, Modifier.weight(1f), onToggleAutoSpeedLimit)
            HorizonWireToggle("Auto-Pause Recording", "Pause timer when stopped >10s", prefs.autoPauseRideEnabled, palette, Modifier.weight(1f), onToggleAutoPauseRide)
        }
    }
    val extra = LocalCockpitExtraActions.current
    HorizonWireSection("TACTICAL MAP FX", palette) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HorizonWireToggle("Range Rings", "500m / 1km / 2km scale rings", prefs.mapRangeRingsEnabled, palette, Modifier.weight(1f)) { extra.onSetMapRangeRings(!prefs.mapRangeRingsEnabled) }
            HorizonWireToggle("Lean Horizon Tilt", "Corner bank horizon wing arc", prefs.mapLeanHorizonEnabled, palette, Modifier.weight(1f)) { extra.onSetMapLeanHorizon(!prefs.mapLeanHorizonEnabled) }
        }
        HorizonWireToggle("Compass Tape", "Top scrolling N/E/S/W heading bar", prefs.mapCompassRoseEnabled, palette, Modifier.fillMaxWidth()) { extra.onSetMapCompassRose(!prefs.mapCompassRoseEnabled) }
    }
    HorizonWireSection("OFFLINE MAP CACHE", palette) {
        var confirmClearAll by remember { mutableStateOf(false) }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.CloudDownload, null, tint = palette.ok, modifier = Modifier.size(15.dp))
                Text(cacheStatus, color = palette.ink.copy(alpha = 0.85f), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, style = HorizonTnum)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                HorizonWireChip("Refresh", false, palette) {
                    confirmClearAll = false
                    cacheStatus = "Checking cache..."
                    refreshNonce++
                }
                if (activeRoute != null && activeRoute.coordinates.size >= 2) {
                    HorizonWireChip("Cache Route", true, palette) {
                        confirmClearAll = false
                        cacheStatus = "Caching corridor..."
                        OfflineRouteTileCache.cacheRouteCorridor(context, activeRoute.coordinates, prefs.mapStyle, activeRoute.destinationLabel) { msg ->
                            cacheStatus = msg
                            refreshNonce++
                        }
                    }
                }
                if (confirmClearAll) {
                    HorizonWireChip("Confirm", true, palette) {
                        confirmClearAll = false
                        OfflineRouteTileCache.clearAllRegions(context) { removed ->
                            cacheStatus = "Cleared $removed region(s) & ambient cache"
                            refreshNonce++
                        }
                    }
                    HorizonWireChip("Cancel", false, palette) { confirmClearAll = false }
                } else {
                    HorizonWireChip("Clear", false, palette) { confirmClearAll = true }
                }
            }
        }
        if (cacheSummary.regions.isNotEmpty()) {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                cacheSummary.regions.forEach { reg ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.disc)
                            .border(0.8.dp, palette.lineSoft, RoundedCornerShape(6.dp))
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                reg.label.uppercase(java.util.Locale.US),
                                color = palette.ink,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "${OfflineRouteTileCache.formatBytes(reg.sizeBytes)} • ${reg.tileCount} tiles • ${if (reg.isComplete) "READY" else "SYNCING"}",
                                color = if (reg.isComplete) palette.ok else palette.warn,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = HorizonTnum,
                            )
                        }
                        HorizonWireChip("Del", false, palette) {
                            OfflineRouteTileCache.deleteRegion(context, reg.id) { ok ->
                                cacheStatus = if (ok) "Deleted '${reg.label}'" else "Could not delete '${reg.label}'"
                                refreshNonce++
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HorizonAudioTab(
    prefs: UserPrefs,
    palette: HorizonPalette,
    onSelectDuckingMode: (DuckingMode) -> Unit,
    onTtsVolumeChange: (Int) -> Unit,
    onMusicDuckChange: (Int) -> Unit,
    onTtsSpeechRateChange: (Float) -> Unit,
    onToggleNavMute: () -> Unit,
    onToggleBtAutoResume: () -> Unit,
    onToggleSmartMood: () -> Unit,
    onToggleSpeedAdaptiveVol: () -> Unit,
    onSelectLyricsAnimationStyle: (LyricsAnimationStyle) -> Unit,
    onSelectLyricsFontSize: (LyricsFontSize) -> Unit,
) {
    HorizonWireSection("HELMET VOICE & DUCKING", palette) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HorizonWireToggle("Mute Nav Voice", "Silence turn & alert announcements", prefs.navVoiceMuted, palette, Modifier.weight(1f), onToggleNavMute)
            HorizonWireToggle("BT Auto-Resume", "Resume audio on helmet connect", prefs.btAutoResumeEnabled, palette, Modifier.weight(1f), onToggleBtAutoResume)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HorizonWireToggle("Smart Mood (>70 km/h)", "Highway vs city audio cues", prefs.smartMoodEnabled, palette, Modifier.weight(1f), onToggleSmartMood)
            HorizonWireToggle("Speed-Adaptive Volume", "Boost at highway speeds", prefs.speedAdaptiveVolEnabled, palette, Modifier.weight(1f), onToggleSpeedAdaptiveVol)
        }
        HorizonWireChipRow("Ducking Mode", "Lower music during speech", palette) {
            DuckingMode.entries.forEach { m -> HorizonWireChip(m.label, prefs.duckingMode == m, palette) { onSelectDuckingMode(m) } }
        }
        HorizonWireSliderRow("Voice Level", "${prefs.ttsBalancePct}%", ((prefs.ttsBalancePct - 20) / 80f).coerceIn(0f, 1f), palette) {
            onTtsVolumeChange((20 + it * 80).toInt())
        }
        HorizonWireSliderRow("Music Duck", "${prefs.musicBalancePct}%", ((prefs.musicBalancePct - 10) / 80f).coerceIn(0f, 1f), palette) {
            onMusicDuckChange((10 + it * 80).toInt())
        }
        HorizonWireChipRow("Speech Rate", "Helmet TTS pace", palette) {
            listOf(0.85f to "0.85x", 1.0f to "1.0x", 1.15f to "1.15x", 1.3f to "1.3x").forEach { (r, label) ->
                HorizonWireChip(label, abs(prefs.ttsSpeechRate - r) < 0.05f, palette) { onTtsSpeechRateChange(r) }
            }
        }
    }
    HorizonWireSection("LYRICS ENGINE", palette) {
        HorizonWireChipRow("Animation Style", "Synced lyrics entrance", palette) {
            LyricsAnimationStyle.entries.forEach { st -> HorizonWireChip(st.label, prefs.lyricsAnimationStyle == st, palette) { onSelectLyricsAnimationStyle(st) } }
        }
        HorizonWireChipRow("Font Size", "Shared handlebar readability", palette) {
            LyricsFontSize.entries.forEach { fs -> HorizonWireChip(fs.label, prefs.lyricsFontSize == fs, palette) { onSelectLyricsFontSize(fs) } }
        }
    }
}

@Composable
private fun HorizonSafetyTab(
    prefs: UserPrefs,
    palette: HorizonPalette,
    onToggleWatchVibe: () -> Unit,
    onToggleObdSync: () -> Unit,
    onToggleMovingLockout: () -> Unit,
    onSelectThermalChime: (ThermalChimeMode) -> Unit,
    onSelectHydrationMins: (Int) -> Unit,
) {
    HorizonWireSection("RIDER PROTECTION", palette) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HorizonWireToggle("Watch Overspeed Buzz", "Wrist haptic above limit", prefs.watchOverspeedVibe, palette, Modifier.weight(1f), onToggleWatchVibe)
            HorizonWireToggle("OBD-II Bike Sync", "Show gear, RPM & coolant", prefs.obdSyncEnabled, palette, Modifier.weight(1f), onToggleObdSync)
        }
        HorizonWireToggle("Moving Typing Lockout (>10 km/h)", "Prevents unsafe typing while moving", prefs.movingLockoutEnabled, palette, Modifier.fillMaxWidth(), onToggleMovingLockout)
    }
    HorizonWireSection("CHIMES & REMINDERS", palette) {
        HorizonWireChipRow("Thermal Warning", "Overheat alert tone", palette) {
            ThermalChimeMode.entries.forEach { m -> HorizonWireChip(m.label, prefs.thermalChimeMode == m, palette) { onSelectThermalChime(m) } }
        }
        HorizonWireChipRow("Hydration Break", "Reminder interval", palette) {
            listOf(30, 60, 90, 120).forEach { mins -> HorizonWireChip("${mins}m", prefs.hydrationMins == mins, palette) { onSelectHydrationMins(mins) } }
        }
    }
}

@Composable
private fun HorizonSystemTab(
    palette: HorizonPalette,
    onTestNavChime: () -> Unit,
    onTestOverspeedAlert: () -> Unit,
    onTestCall: () -> Unit,
    onTestNotification: () -> Unit,
    onCheckUpdates: () -> Unit,
    onOpenOledHud: () -> Unit,
    onOpenFeedback: () -> Unit,
    onTriggerTestSos: () -> Unit,
) {
    val ctx = LocalContext.current
    val shortSha = remember { BuildConfig.BUILD_GIT_SHA.take(7) }
    HorizonWireSection("DIAGNOSTICS & TEST BENCH", palette) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HorizonWireButton("Nav Chime", "Turn alert SFX", palette.ok, palette, Modifier.weight(1f), onTestNavChime)
            HorizonWireButton("Overspeed", "Beep & red ring", palette.warn, palette, Modifier.weight(1f), onTestOverspeedAlert)
            HorizonWireButton("Test Call", "Popup preview", palette.ok, palette, Modifier.weight(1f), onTestCall)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HorizonWireButton("Test Toast", "Banner preview", palette.ink, palette, Modifier.weight(1f), onTestNotification)
            HorizonWireButton("Check Updates", "GitHub Releases", palette.ink, palette, Modifier.weight(1f), onCheckUpdates)
            HorizonWireButton("OLED HUD", "Night saver", palette.ink, palette, Modifier.weight(1f), onOpenOledHud)
        }
        HorizonWireButton("TRIGGER TEST CRASH SOS", "Preview 15–20s cancel countdown safely", palette.danger, palette, Modifier.fillMaxWidth(), onTriggerTestSos)
    }
    HorizonWireSection("ABOUT REDLINE OS", palette) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("RedLine OS • v${BuildConfig.VERSION_NAME} ${if (shortSha.isNotBlank()) "($shortSha)" else ""}", color = palette.ink, fontSize = 11.5.sp, fontWeight = FontWeight.Black, style = HorizonTnum)
                Text("Built by @theRedDragonEmperor • Horizon Blueprint UI", color = palette.ink.copy(alpha = 0.65f), fontSize = 9.5.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HorizonWireChip("Feedback", true, palette, onOpenFeedback)
                HorizonWireChip("GitHub ↗", false, palette) {
                    runCatching {
                        ctx.startActivity(Intent(Intent.ACTION_VIEW, "https://github.com/theRedDragonEmperor/Red-Line-OS".toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }
            }
        }
    }
}

@Composable
private fun HorizonWireSection(title: String, palette: HorizonPalette, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(0.9.dp, palette.line.copy(alpha = 0.42f), RoundedCornerShape(12.dp))
            .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, color = palette.ink.copy(alpha = 0.62f), fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
        content()
    }
}

@Composable
private fun HorizonWireToggle(title: String, subtitle: String, checked: Boolean, palette: HorizonPalette, modifier: Modifier, onToggle: () -> Unit) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (checked) palette.line.copy(alpha = if (palette.isDay) 0.12f else 0.16f) else Color.Transparent)
            .border(0.9.dp, if (checked) palette.line else palette.lineDim, RoundedCornerShape(9.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, color = palette.ink, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = palette.ink.copy(alpha = 0.60f), fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(
            modifier = Modifier
                .width(34.dp)
                .height(18.dp)
                .clip(CircleShape)
                .background(if (checked) palette.ok else Color.Transparent)
                .border(1.dp, if (checked) palette.ok else palette.lineSoft, CircleShape)
                .padding(2.dp),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(if (checked) Color.White else palette.lineSoft))
        }
    }
}

@Composable
private fun HorizonWireChipRow(title: String, subtitle: String, palette: HorizonPalette, content: @Composable () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.padding(end = 10.dp)) {
            Text(title, color = palette.ink, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = palette.ink.copy(alpha = 0.58f), fontSize = 8.8.sp)
        }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { content() }
    }
}

@Composable
internal fun HorizonWireChip(label: String, active: Boolean, palette: HorizonPalette, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (active) palette.ink else Color.Transparent)
            .border(0.9.dp, if (active) palette.ink else palette.lineSoft, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.5.dp),
    ) {
        Text(
            label,
            color = if (active) palette.bg else palette.ink,
            fontSize = 9.5.sp,
            fontWeight = if (active) FontWeight.Black else FontWeight.SemiBold,
        )
    }
}

@Composable
private fun HorizonWireButton(title: String, subtitle: String, tone: Color, palette: HorizonPalette, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .border(0.9.dp, tone.copy(alpha = 0.72f), RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(title, color = tone, fontSize = 10.5.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, color = palette.ink.copy(alpha = 0.62f), fontSize = 8.8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun HorizonWireSliderRow(label: String, valueText: String, value: Float, palette: HorizonPalette, onValueChange: (Float) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, color = palette.ink, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(78.dp))
        Slider(
            value = value.coerceIn(0f, 1f),
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f).height(20.dp),
            colors = SliderDefaults.colors(thumbColor = palette.ink, activeTrackColor = palette.ink, inactiveTrackColor = palette.lineDim),
        )
        Text(valueText, color = palette.ink.copy(alpha = 0.78f), fontSize = 9.5.sp, fontWeight = FontWeight.Bold, style = HorizonTnum, modifier = Modifier.width(38.dp))
    }
}
