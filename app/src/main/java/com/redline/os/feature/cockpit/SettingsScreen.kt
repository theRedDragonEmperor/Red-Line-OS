package com.redline.os.feature.cockpit

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.redline.os.BuildConfig
import com.redline.os.core.model.BrandAccent
import com.redline.os.core.model.CockpitTelemetryState
import com.redline.os.core.model.DuckingMode
import com.redline.os.core.model.LyricsAnimationStyle
import com.redline.os.core.model.LyricsFontSize
import com.redline.os.core.model.MediaUiState
import com.redline.os.core.model.RiderMarkerStyle
import com.redline.os.core.model.TaskbarShortcut
import com.redline.os.core.model.ThermalChimeMode
import com.redline.os.core.model.UserPrefs
import com.redline.os.core.ui.theme.GlassTopReflection
import com.redline.os.core.ui.theme.LocalRedLineBrushes
import com.redline.os.core.ui.theme.LocalRedLineColors
import com.redline.os.core.ui.theme.LocalRedLineUiTokens
import com.redline.os.core.ui.theme.redLineGlassChip
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import com.redline.os.core.ui.theme.redLineInsetCard
import com.redline.os.feature.navigation.createRiderMarkerBitmap
import com.redline.os.feature.watch.WatchBridgeState
import com.redline.os.feature.watch.WatchSettingsTab
import kotlin.math.abs

enum class SettingsTab(
    val label: String,
    val subtitle: String,
    val icon: ImageVector,
    val count: Int
) {
    DISPLAY("Display", "Daylight, Sun-Sync, shortcuts & accents", Icons.Rounded.BrightnessMedium, 5),
    MAP_NAV("Map & Nav", "Auto limits, marker, offline cache & traffic", Icons.Rounded.Navigation, 7),
    AUDIO_LYRICS("Audio & Lyrics", "Helmet voice ducking, lyrics FX & font", Icons.Rounded.Subtitles, 11),
    ALERTS("Alerts", "Chimes, hydration, OBD-II & safety", Icons.Rounded.NotificationsActive, 5),
    WATCH("Watch", "WearOS & Apple Watch sync, preview & pairing", Icons.Rounded.Watch, 7),
    SYSTEM("System", "Test bench, updates, feedback & about", Icons.Rounded.Settings, 9)
}

/**
 * Reworked RedLine OS Settings Overlay:
 * - Sticky Header with live global Search Bar (filters across all categories)
 * - Smoothly scrollable Left Sidebar with icon badges, active pill & item count badges
 * - Scrollable right pane with icon-badged section cards & descriptive toggle subtitles
 * - Sticky Footer with Reset Defaults & Done always accessible
 */
@Composable
fun SettingsOverlay(
    prefs: UserPrefs,
    telemetry: CockpitTelemetryState,
    media: MediaUiState,
    watchState: WatchBridgeState,
    onClose: () -> Unit,
    onToggleDaylight: () -> Unit,
    onToggleAutoDaylight: () -> Unit = {},
    onToggleAutoPauseRide: () -> Unit = {},
    onToggleTaskbarShortcut: (TaskbarShortcut) -> Unit = {},
    onToggleFlip: () -> Unit,
    onSelectAccent: (BrandAccent) -> Unit,
    onSelectRiderMarker: (RiderMarkerStyle) -> Unit,
    onToggleTraffic: () -> Unit,
    onToggleRoadAlerts: () -> Unit,
    onToggleAutoSpeedLimit: () -> Unit = {},
    onSelectSpeedLimit: (Int) -> Unit,
    onSelectHydrationMins: (Int) -> Unit,
    onToggleWatchVibe: () -> Unit,
    onToggleWatchBleAdvertise: () -> Unit,
    onToggleWatchShowSpeed: () -> Unit,
    onToggleWatchShowTurn: () -> Unit,
    onToggleWatchShowEta: () -> Unit,
    onToggleWatchShowMedia: () -> Unit,
    onToggleWatchShowSos: () -> Unit,
    onTestWatchBuzz: () -> Unit,
    onTestWatchSosSync: () -> Unit,
    onToggleMovingLockout: () -> Unit,
    onToggleObdSync: () -> Unit,
    onSelectThermalChime: (ThermalChimeMode) -> Unit,
    onSelectDuckingMode: (DuckingMode) -> Unit,
    onTtsVolumeChange: (Int) -> Unit,
    onMusicDuckChange: (Int) -> Unit,
    onTtsSpeechRateChange: (Float) -> Unit,
    onToggleLyricsWipeFill: () -> Unit,
    onToggleLyricsBlurDepth: () -> Unit,
    onToggleLyricsScaleGlow: () -> Unit,
    onToggleLyricsSpringSlide: () -> Unit,
    onToggleLyricsBeatGlow: () -> Unit,
    onToggleLyricsTypewriter: () -> Unit,
    onToggleLyricsTiltFlip: () -> Unit,
    onSelectLyricsAnimationStyle: (LyricsAnimationStyle) -> Unit,
    onSelectLyricsFontSize: (LyricsFontSize) -> Unit,
    onTestNavChime: () -> Unit,
    onTestOverspeedAlert: () -> Unit,
    onTestCall: () -> Unit,
    onTestNotification: () -> Unit,
    onCheckUpdates: () -> Unit,
    onOpenOledHud: () -> Unit,
    onSetHorizonHudEnabled: (Boolean) -> Unit = {},
    onOpenHorizonHud: () -> Unit = {},
    onTriggerTestSos: () -> Unit,
    onOpenFeedback: () -> Unit = {},
    onReset: () -> Unit
) {
    val c = LocalRedLineColors.current
    val ui = LocalRedLineUiTokens.current
    val brushes = LocalRedLineBrushes.current
    var activeTab by remember { mutableStateOf(SettingsTab.DISPLAY) }
    var searchQuery by remember { mutableStateOf("") }
    val q = searchQuery.trim().lowercase()
    val searching = q.isNotEmpty()

    Surface(
        modifier = Modifier.fillMaxSize().padding(bottom = 86.dp),
        color = Color.Transparent
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(c.bgCockpit.copy(alpha = 0.52f))
                .background(brushes.ambientBackdrop)
        ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. STICKY HEADER: Title + Live Search Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(brushes.cardFill)
                    .border(ui.borderWidth, brushes.cardBorder, RoundedCornerShape(0.dp))
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(ui.controlCorner * 0.8f))
                            .background(c.accent.copy(alpha = 0.16f))
                            .border(1.dp, c.accent.copy(alpha = 0.5f), RoundedCornerShape(ui.controlCorner * 0.8f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = c.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            "RedLine OS Settings",
                            color = c.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            if (searching) "Searching all categories for \"$searchQuery\"" else activeTab.subtitle,
                            color = c.textSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Compact live search input pill
                Row(
                    modifier = Modifier
                        .width(248.dp)
                        .height(36.dp)
                        .clip(RoundedCornerShape(ui.controlCorner))
                        .background(c.surfaceElevated)
                        .border(
                            width = ui.borderWidth,
                            color = if (searching) c.accent.copy(alpha = 0.7f) else c.borderHairline,
                            shape = RoundedCornerShape(ui.controlCorner)
                        )
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search settings",
                        tint = if (searching) c.accent else c.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                "Search settings...",
                                color = c.textSecondary,
                                fontSize = 11.5.sp
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = c.textPrimary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            cursorBrush = SolidColor(c.accent),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (searching) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            tint = c.textSecondary,
                            modifier = Modifier
                                .size(15.dp)
                                .clickable { searchQuery = "" }
                        )
                    }
                }
            }

            // 2. SPLIT BODY: Scrollable Sidebar (Left) | Scrollable Content Pane (Right)
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                // Scrollable Left Sidebar with Icon Badges & Setting Count Chips
                Column(
                    modifier = Modifier
                        .width(196.dp)
                        .fillMaxHeight()
                        .background(c.bgPanel.copy(alpha = 0.88f))
                        .border(ui.borderWidth, c.borderHairline, RoundedCornerShape(0.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SettingsTab.entries.forEach { tab ->
                        val selected = !searching && activeTab == tab
                        val bg by animateColorAsState(
                            targetValue = if (selected) c.accent.copy(alpha = 0.16f) else Color.Transparent,
                            animationSpec = tween(180, easing = FastOutSlowInEasing),
                            label = "settingsTabBg"
                        )
                        val borderCol by animateColorAsState(
                            targetValue = if (selected) c.accent.copy(alpha = 0.72f) else Color.Transparent,
                            animationSpec = tween(180, easing = FastOutSlowInEasing),
                            label = "settingsTabBorder"
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(ui.controlCorner))
                                .background(bg)
                                .border(ui.borderWidth, borderCol, RoundedCornerShape(ui.controlCorner))
                                .clickable {
                                    searchQuery = ""
                                    activeTab = tab
                                }
                                .padding(horizontal = 9.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            // Icon badge
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) c.accent.copy(alpha = 0.25f) else c.surfaceElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label,
                                    tint = if (selected) c.accent else c.textSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            Text(
                                text = tab.label,
                                color = if (selected) c.textPrimary else c.textSecondary,
                                fontSize = 11.5.sp,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = tab.count.toString(),
                                color = if (selected) Color.White else c.textSecondary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (selected) c.accent else c.surfaceElevated)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                // Right Scrollable Pane (switches smoothly between tabs OR shows live search results)
                if (searching) {
                    val quickResults = remember(q, prefs) {
                        buildList {
                            fun addIf(key: String, title: String, subtitle: String, tab: SettingsTab, checked: Boolean?, action: () -> Unit) {
                                if (q in key.lowercase() || q in title.lowercase() || q in subtitle.lowercase() || q in tab.label.lowercase()) {
                                    add(SearchSettingItem(title, subtitle, tab, checked, action))
                                }
                            }
                            addIf("daylight sun theme light dark", "Sun Daylight Mode", "High-contrast light palette for direct sunlight", SettingsTab.DISPLAY, prefs.isDaylight, onToggleDaylight)
                            addIf("auto sun sync sunrise sunset dark light", "Sun-Synced Auto Theme", "Smoothly switch Dark/Light via GPS sunrise & sunset", SettingsTab.DISPLAY, prefs.autoDaylightEnabled, onToggleAutoDaylight)
                            addIf("taskbar shortcuts icons quick camera torch voice beacon", "Taskbar Quick Shortcuts", "Choose up to 5 right-side icons (Settings pinned)", SettingsTab.DISPLAY, null) { searchQuery = ""; activeTab = SettingsTab.DISPLAY }
                            addIf("flip cockpit layout 60 40 map left right", "Flip Cockpit (40/60)", "Swap map & media deck sides", SettingsTab.DISPLAY, prefs.isMapRightFlipped, onToggleFlip)
                            addIf("auto pause ride stop traffic timer", "Auto-Pause Ride Recording", "Pause timer & avg speed at traffic lights", SettingsTab.MAP_NAV, prefs.autoPauseRideEnabled, onToggleAutoPauseRide)
                            addIf("brand accent color red ktm green blue", "Brand Accent Theme", "Jump to accent color selector", SettingsTab.DISPLAY, null) { searchQuery = ""; activeTab = SettingsTab.DISPLAY }
                            addIf("traffic tomtom live layer", "TomTom Live Traffic Layer", "Show real-time traffic congestion overlay on map", SettingsTab.MAP_NAV, prefs.trafficOverlayEnabled, onToggleTraffic)
                            addIf("speed camera toll road alerts", "Speed Camera & Toll Alerts", "Offline OSM warnings + voice chime", SettingsTab.MAP_NAV, prefs.roadAlertsEnabled, onToggleRoadAlerts)
                            addIf("auto speed limit osm highway city zone voice", "Auto Speed Limits", "Update limit live from OSM roads & city zones with voice announcement", SettingsTab.MAP_NAV, prefs.autoSpeedLimitEnabled, onToggleAutoSpeedLimit)
                            addIf("offline map cache tiles storage clear delete corridors", "Offline Map Cache", "Inspect cached corridor sizes & clear old tiles", SettingsTab.MAP_NAV, null) { searchQuery = ""; activeTab = SettingsTab.MAP_NAV }
                            addIf("rider marker delta sportbike helmet naked", "Rider Marker Style", "Jump to map marker picker", SettingsTab.MAP_NAV, null) { searchQuery = ""; activeTab = SettingsTab.MAP_NAV }
                            addIf("overspeed limit kmh", "Speed Limit Threshold", "Current limit: ${prefs.overspeedLimitKmh} km/h", SettingsTab.MAP_NAV, null) { searchQuery = ""; activeTab = SettingsTab.MAP_NAV }
                            addIf("lyrics karaoke wipe fill", "Karaoke Wipe Fill", "Smooth horizontal progress fill on active lyric", SettingsTab.AUDIO_LYRICS, prefs.lyricsWipeFill, onToggleLyricsWipeFill)
                            addIf("lyrics blur depth fade", "Blur / Depth Fade", "Soft focus falloff on inactive lyrics lines", SettingsTab.AUDIO_LYRICS, prefs.lyricsBlurDepth, onToggleLyricsBlurDepth)
                            addIf("lyrics scale glow active", "Scale & Glow Active Line", "Emphasize the currently sung line", SettingsTab.AUDIO_LYRICS, prefs.lyricsScaleGlow, onToggleLyricsScaleGlow)
                            addIf("lyrics spring slide scroll", "Spring Slide Scroll", "Bouncy vertical choreography between lines", SettingsTab.AUDIO_LYRICS, prefs.lyricsSpringSlide, onToggleLyricsSpringSlide)
                            addIf("lyrics neon pulse beat glow", "Neon Pulse Beat Glow", "Ambient accent halo synced to playback", SettingsTab.AUDIO_LYRICS, prefs.lyricsBeatGlow, onToggleLyricsBeatGlow)
                            addIf("lyrics typewriter reveal", "Typewriter Reveal", "Animate characters revealing smoothly", SettingsTab.AUDIO_LYRICS, prefs.lyricsTypewriter, onToggleLyricsTypewriter)
                            addIf("lyrics 3d tilt flip", "3D Tilt Flip-In", "Perspective flip entrance for new lines", SettingsTab.AUDIO_LYRICS, prefs.lyricsTiltFlip, onToggleLyricsTiltFlip)
                            addIf("voice ducking helmet intercom tts volume speed", "Voice & Ducking Controls", "Jump to helmet audio balance & speed", SettingsTab.AUDIO_LYRICS, null) { searchQuery = ""; activeTab = SettingsTab.AUDIO_LYRICS }
                            addIf("watch overspeed vibration buzz", "Watch Overspeed Vibration", "Pulse wrist haptics when exceeding limit", SettingsTab.ALERTS, prefs.watchOverspeedVibe, onToggleWatchVibe)
                            addIf("obd elm327 rpm coolant gear", "OBD-II Bike Sync (ELM327)", "Show live Gear, RPM & Coolant chip", SettingsTab.ALERTS, prefs.obdSyncEnabled, onToggleObdSync)
                            addIf("moving typing lockout safety keyboard", "Moving Typing Lockout (>10 km/h)", "Prevent typing while bike is moving", SettingsTab.ALERTS, prefs.movingLockoutEnabled, onToggleMovingLockout)
                            addIf("thermal chime overheat mode", "Thermal Chime Mode", "Current: ${prefs.thermalChimeMode.label}", SettingsTab.ALERTS, null) { searchQuery = ""; activeTab = SettingsTab.ALERTS }
                            addIf("hydration reminder break timer", "Hydration Reminder", "Current: every ${prefs.hydrationMins} min", SettingsTab.ALERTS, null) { searchQuery = ""; activeTab = SettingsTab.ALERTS }
                            addIf("ble advertise watch pair bluetooth apple ultra wearos", "BLE Advertise (Pair Watch)", "Broadcast encrypted GATT service 0000AB00", SettingsTab.WATCH, prefs.watchBleAdvertise, onToggleWatchBleAdvertise)
                            addIf("watch speed limit", "Watch: Speed & Limit", "Show live speed & limit badge on wrist", SettingsTab.WATCH, prefs.watchShowSpeed, onToggleWatchShowSpeed)
                            addIf("watch turn arrow navigation", "Watch: Turn Arrow & Dist", "Show next maneuver on wrist", SettingsTab.WATCH, prefs.watchShowTurn, onToggleWatchShowTurn)
                            addIf("watch eta distance left", "Watch: ETA & Dist Left", "Display remaining time & km on watch", SettingsTab.WATCH, prefs.watchShowEta, onToggleWatchShowEta)
                            addIf("watch media now playing music", "Watch: Now Playing", "Mirror song title & playback controls", SettingsTab.WATCH, prefs.watchShowMedia, onToggleWatchShowMedia)
                            addIf("watch crash sos sync", "Watch: Crash SOS Sync", "Bidirectional cancel / send from wrist", SettingsTab.WATCH, prefs.watchShowSos, onToggleWatchShowSos)
                            addIf("update github check version", "Check Updates", "Query latest GitHub release APK", SettingsTab.SYSTEM, null, onCheckUpdates)
                            addIf("oled minimal hud night saver", "OLED Minimal HUD", "Open pure-black battery/thermal saver mode", SettingsTab.SYSTEM, null, onOpenOledHud)
                            addIf("sos crash test emergency", "Trigger Test Crash SOS", "Safely preview countdown overlay", SettingsTab.SYSTEM, null, onTriggerTestSos)
                            addIf("feedback bug report feature suggestion issue", "Send Feedback / Report Bug", "Submit bugs, ideas & UI feedback", SettingsTab.SYSTEM, null, onOpenFeedback)
                            addIf("about version credits github", "About RedLine OS", "Version ${BuildConfig.VERSION_NAME} • @theRedDragonEmperor", SettingsTab.SYSTEM, null) { searchQuery = ""; activeTab = SettingsTab.SYSTEM }
                        }
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (quickResults.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.Search, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(30.dp))
                                Text("No settings match \"$searchQuery\"", color = c.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text("Try searching \"lyrics\", \"watch\", \"traffic\", \"speed\", or \"theme\"", color = c.textSecondary, fontSize = 11.sp)
                            }
                        } else {
                            Text(
                                "${quickResults.size} MATCHING SETTINGS",
                                color = c.textSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.sp
                            )
                            quickResults.forEach { item ->
                                if (item.checked != null) {
                                    SettingToggleTile(
                                        title = item.title,
                                        subtitle = "${item.tab.label} • ${item.subtitle}",
                                        checked = item.checked,
                                        onToggle = item.onAction
                                    )
                                } else {
                                    SettingsActionRow(
                                        title = item.title,
                                        subtitle = "${item.tab.label} • ${item.subtitle}",
                                        accent = c.accent,
                                        onClick = item.onAction
                                    )
                                }
                            }
                        }
                    }
                } else {
                    AnimatedContent(
                        targetState = activeTab,
                        transitionSpec = {
                            (fadeIn(tween(210, easing = FastOutSlowInEasing)) +
                                slideInVertically(tween(220, easing = FastOutSlowInEasing)) { it / 22 }) togetherWith
                                (fadeOut(tween(130, easing = FastOutSlowInEasing)) +
                                    slideOutVertically(tween(130, easing = FastOutSlowInEasing)) { -it / 28 })
                        },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        label = "settingsTabPane"
                    ) { tab ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            when (tab) {
                                SettingsTab.DISPLAY -> {
                                    SettingsBadgedCard(
                                        title = "APPEARANCE & LAYOUT",
                                        icon = Icons.Rounded.BrightnessMedium
                                    ) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            SettingToggleTile(
                                                title = "Sun Daylight Mode",
                                                subtitle = "High-contrast light palette for bright rides",
                                                checked = prefs.isDaylight,
                                                modifier = Modifier.weight(1f),
                                                leadingIcon = Icons.Rounded.LightMode,
                                                onToggle = onToggleDaylight
                                            )
                                            SettingToggleTile(
                                                title = "Sun-Sync Auto Theme",
                                                subtitle = "Auto Dark/Light via GPS sunrise & sunset",
                                                checked = prefs.autoDaylightEnabled,
                                                modifier = Modifier.weight(1f),
                                                leadingIcon = Icons.Rounded.WbTwilight,
                                                onToggle = onToggleAutoDaylight
                                            )
                                        }
                                        SettingToggleTile(
                                            title = "Flip Cockpit (40/60)",
                                            subtitle = "Swap map panel and media deck positions",
                                            checked = prefs.isMapRightFlipped,
                                            modifier = Modifier.fillMaxWidth(),
                                            leadingIcon = Icons.Rounded.SwapHoriz,
                                            onToggle = onToggleFlip
                                        )
                                        SettingsChipRow("Dashboard UI Mode", "Persisted across app restarts") {
                                            SettingsChip("Liquid Glass", !prefs.horizonHudEnabled) { onSetHorizonHudEnabled(false) }
                                            SettingsChip("Horizon Blueprint", prefs.horizonHudEnabled) {
                                                onSetHorizonHudEnabled(true)
                                                onClose()
                                            }
                                        }
                                    }

                                    SettingsBadgedCard(
                                        title = "TASKBAR QUICK SHORTCUTS (MAX ${TaskbarShortcut.MAX_VISIBLE})",
                                        icon = Icons.Rounded.Tune
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                                        ) {
                                            TaskbarShortcut.entries.forEach { shortcut ->
                                                val active = shortcut in prefs.taskbarShortcuts
                                                SettingsChip(shortcut.label, active) { onToggleTaskbarShortcut(shortcut) }
                                            }
                                        }
                                        Text(
                                            "Settings icon always stays pinned on the far right.",
                                            color = c.textSecondary,
                                            fontSize = 9.5.sp,
                                        )
                                    }

                                    SettingsBadgedCard(
                                        title = "BRAND ACCENT THEME",
                                        icon = Icons.Rounded.Tune
                                    ) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            BrandAccent.entries.forEach { acc ->
                                                val isSelected = prefs.brandAccent == acc
                                                Row(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .redLineInsetCard(
                                                            accentRim = if (isSelected) Color(acc.hex) else null,
                                                        )
                                                        .background(
                                                            if (isSelected) Color(acc.hex).copy(alpha = 0.20f) else Color.Transparent,
                                                        )
                                                        .clickable { onSelectAccent(acc) }
                                                        .padding(horizontal = 10.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(16.dp)
                                                            .clip(CircleShape)
                                                            .background(Color(acc.hex))
                                                            .border(1.2.dp, Color.White.copy(alpha = 0.78f), CircleShape)
                                                    )
                                                    Text(
                                                        acc.label,
                                                        color = if (isSelected) Color(acc.hex) else c.textPrimary,
                                                        fontSize = 11.sp,
                                                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                SettingsTab.MAP_NAV -> {
                                    SettingsBadgedCard(
                                        title = "LIVE MAP LAYERS & SAFETY",
                                        icon = Icons.Rounded.Navigation
                                    ) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            SettingToggleTile(
                                                title = "TomTom Live Traffic",
                                                subtitle = "Show real-time congestion flow overlay",
                                                checked = prefs.trafficOverlayEnabled,
                                                modifier = Modifier.weight(1f),
                                                leadingIcon = Icons.Rounded.Traffic,
                                                onToggle = onToggleTraffic
                                            )
                                            SettingToggleTile(
                                                title = "Speed Cam & Toll Alerts",
                                                subtitle = "Offline OSM warnings with voice chime",
                                                checked = prefs.roadAlertsEnabled,
                                                modifier = Modifier.weight(1f),
                                                leadingIcon = Icons.Rounded.Speed,
                                                onToggle = onToggleRoadAlerts
                                            )
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            val extra = LocalCockpitExtraActions.current
                                            SettingToggleTile(
                                                title = "Range Rings",
                                                subtitle = "500m / 1km / 2km scale rings",
                                                checked = prefs.mapRangeRingsEnabled,
                                                modifier = Modifier.weight(1f),
                                                leadingIcon = Icons.Rounded.Explore,
                                                onToggle = { extra.onSetMapRangeRings(!prefs.mapRangeRingsEnabled) }
                                            )
                                            SettingToggleTile(
                                                title = "Bank Horizon Tilt",
                                                subtitle = "Live corner lean horizon line",
                                                checked = prefs.mapLeanHorizonEnabled,
                                                modifier = Modifier.weight(1f),
                                                leadingIcon = Icons.Rounded.Speed,
                                                onToggle = { extra.onSetMapLeanHorizon(!prefs.mapLeanHorizonEnabled) }
                                            )
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            val extra = LocalCockpitExtraActions.current
                                            SettingToggleTile(
                                                title = "Compass Tape",
                                                subtitle = "Top scrolling N/E/S/W heading bar",
                                                checked = prefs.mapCompassRoseEnabled,
                                                modifier = Modifier.weight(1f),
                                                leadingIcon = Icons.Rounded.Explore,
                                                onToggle = { extra.onSetMapCompassRose(!prefs.mapCompassRoseEnabled) }
                                            )
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            SettingToggleTile(
                                                title = "Auto-Pause Ride Recording",
                                                subtitle = "Pause timer & avg speed when stopped >10s",
                                                checked = prefs.autoPauseRideEnabled,
                                                modifier = Modifier.weight(1f),
                                                leadingIcon = Icons.Rounded.PauseCircle,
                                                onToggle = onToggleAutoPauseRide
                                            )
                                            SettingToggleTile(
                                                title = "Auto Speed Limits",
                                                subtitle = "Update limit live from OSM roads & city zones with voice announcement",
                                                checked = prefs.autoSpeedLimitEnabled,
                                                modifier = Modifier.weight(1f),
                                                leadingIcon = Icons.Rounded.Navigation,
                                                onToggle = onToggleAutoSpeedLimit
                                            )
                                        }
                                    }

                                    SettingsBadgedCard(
                                        title = "MARKER & SPEED LIMIT",
                                        icon = Icons.Rounded.Speed
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text("Rider Marker Style", color = c.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                            Text("Live HD GPS avatar previewed with your active accent color", color = c.textSecondary, fontSize = 9.5.sp)
                                            Row(
                                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                RiderMarkerStyle.entries.forEach { mk ->
                                                    val isSelected = prefs.riderMarker == mk
                                                    val previewBmp = remember(mk, prefs.brandAccent) {
                                                        createRiderMarkerBitmap(mk, prefs.brandAccent.hex.toInt()).asImageBitmap()
                                                    }
                                                    Column(
                                                        modifier = Modifier
                                                            .width(78.dp)
                                                            .redLineInsetCard(
                                                                cornerOverride = 16.dp,
                                                                accentRim = if (isSelected) c.accent else null,
                                                            )
                                                            .background(if (isSelected) c.accent.copy(alpha = 0.16f) else Color.Transparent)
                                                            .clickable { onSelectRiderMarker(mk) }
                                                            .padding(vertical = 8.dp, horizontal = 6.dp),
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                                    ) {
                                                        Image(
                                                            bitmap = previewBmp,
                                                            contentDescription = mk.label,
                                                            modifier = Modifier.size(42.dp),
                                                        )
                                                        Text(
                                                            mk.label,
                                                            color = if (isSelected) c.accent else c.textPrimary,
                                                            fontSize = 9.5.sp,
                                                            fontWeight = if (isSelected) FontWeight.Black else FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        SettingsChipRow("Overspeed Limit (km/h)", "Triggers full-screen flash & shift chime") {
                                            listOf(40, 50, 60, 80, 100, 120).forEach { lim ->
                                                SettingsChip("$lim", prefs.overspeedLimitKmh == lim) { onSelectSpeedLimit(lim) }
                                            }
                                        }
                                        run {
                                            val extra = LocalCockpitExtraActions.current
                                            SettingToggleTile(
                                                title = "Overspeed Roast Voice",
                                                subtitle = "Funny Hyderabadi / Hinglish scolding with chime (12s cooldown)",
                                                checked = prefs.overspeedRoastEnabled,
                                                leadingIcon = Icons.Rounded.RecordVoiceOver,
                                                onToggle = { extra.onSetOverspeedRoastEnabled(!prefs.overspeedRoastEnabled) },
                                            )
                                            if (prefs.overspeedRoastEnabled) {
                                                SettingsChipRow("Roast Style", "Choose overspeed announcement vibe") {
                                                    com.redline.os.core.audio.OverspeedRoastHelper.RoastMode.entries.forEach { mode ->
                                                        SettingsChip(mode.label, prefs.overspeedRoastMode.equals(mode.name, ignoreCase = true)) {
                                                            extra.onSelectOverspeedRoastMode(mode.name)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    OfflineMapCacheCard()
                                }

                                SettingsTab.AUDIO_LYRICS -> {
                                    SettingsBadgedCard(
                                        title = "LYRICS ANIMATIONS & FONT SIZE",
                                        icon = Icons.Rounded.Subtitles
                                    ) {
                                        LyricsAnimationDropdown(
                                            selected = prefs.lyricsAnimationStyle,
                                            onSelect = onSelectLyricsAnimationStyle
                                        )
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            SettingToggleTile("Karaoke Wipe Fill", "Smooth sweep fill across active line", prefs.lyricsWipeFill, Modifier.weight(1f), onToggleLyricsWipeFill)
                                            SettingToggleTile("Blur / Depth Fade", "Soft focus fade on inactive lines", prefs.lyricsBlurDepth, Modifier.weight(1f), onToggleLyricsBlurDepth)
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            SettingToggleTile("Scale & Glow Active", "Zoom & halo current lyric line", prefs.lyricsScaleGlow, Modifier.weight(1f), onToggleLyricsScaleGlow)
                                            SettingToggleTile("Spring Slide Scroll", "Bouncy glide between lyric lines", prefs.lyricsSpringSlide, Modifier.weight(1f), onToggleLyricsSpringSlide)
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            SettingToggleTile("Neon Pulse Beat Glow", "Ambient accent glow behind lyrics", prefs.lyricsBeatGlow, Modifier.weight(1f), onToggleLyricsBeatGlow)
                                            SettingToggleTile("Typewriter Reveal", "Character-by-character entrance", prefs.lyricsTypewriter, Modifier.weight(1f), onToggleLyricsTypewriter)
                                        }
                                        SettingToggleTile("3D Tilt Flip-In", "Subtle perspective flip on new lines", prefs.lyricsTiltFlip, Modifier.fillMaxWidth(), onToggleLyricsTiltFlip)
                                        SettingsChipRow("Lyrics Font Size", "Pick readability for handlebar mount") {
                                            LyricsFontSize.entries.forEach { fs ->
                                                SettingsChip(fs.label, prefs.lyricsFontSize == fs) { onSelectLyricsFontSize(fs) }
                                            }
                                        }
                                    }

                                    SettingsBadgedCard(
                                        title = "VOICE & HELMET INTERCOM DUCKING",
                                        icon = Icons.Rounded.RecordVoiceOver
                                    ) {
                                        SettingsChipRow("Ducking Mode", "How music lowers during announcements") {
                                            DuckingMode.entries.forEach { mode ->
                                                SettingsChip(mode.label, prefs.duckingMode == mode) { onSelectDuckingMode(mode) }
                                            }
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text("Voice ${prefs.ttsBalancePct}%", color = c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, style = TextStyle(fontFeatureSettings = "tnum"), modifier = Modifier.width(74.dp))
                                                SettingsSlider(
                                                    value = ((prefs.ttsBalancePct - 20) / 80f).coerceIn(0f, 1f),
                                                    accentColor = c.accent,
                                                    trackColor = c.surfaceElevated,
                                                    onValueChange = { onTtsVolumeChange((20 + it * 80).toInt()) },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text("Duck ${prefs.musicBalancePct}%", color = c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, style = TextStyle(fontFeatureSettings = "tnum"), modifier = Modifier.width(68.dp))
                                                SettingsSlider(
                                                    value = ((prefs.musicBalancePct - 10) / 80f).coerceIn(0f, 1f),
                                                    accentColor = Color(0xFF38BDF8),
                                                    trackColor = c.surfaceElevated,
                                                    onValueChange = { onMusicDuckChange((10 + it * 80).toInt()) },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                        SettingsChipRow("Voice Speed", "TTS speaking pace for helmet audio") {
                                            listOf(0.85f to "0.85x", 1.0f to "1.0x", 1.15f to "1.15x", 1.3f to "1.3x").forEach { (rate, label) ->
                                                SettingsChip(label, abs(prefs.ttsSpeechRate - rate) < 0.05f) { onTtsSpeechRateChange(rate) }
                                            }
                                        }
                                    }
                                }

                                SettingsTab.ALERTS -> {
                                    SettingsBadgedCard(
                                        title = "RIDER SAFETY & SENSORS",
                                        icon = Icons.Rounded.NotificationsActive
                                    ) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            SettingToggleTile(
                                                "Watch Overspeed Buzz", "Haptic wrist pulse above speed limit",
                                                prefs.watchOverspeedVibe, Modifier.weight(1f),
                                                leadingIcon = Icons.Rounded.Vibration,
                                                onToggle = onToggleWatchVibe
                                            )
                                            SettingToggleTile(
                                                "OBD-II Bike Sync", "Show Gear, RPM & Coolant chip if paired",
                                                prefs.obdSyncEnabled, Modifier.weight(1f),
                                                leadingIcon = Icons.Rounded.DirectionsCar,
                                                onToggle = onToggleObdSync
                                            )
                                        }
                                        SettingToggleTile(
                                            "Moving Typing Lockout (>10 km/h)", "Block keyboard entry while riding for safety",
                                            prefs.movingLockoutEnabled, Modifier.fillMaxWidth(),
                                            leadingIcon = Icons.Rounded.Keyboard,
                                            onToggle = onToggleMovingLockout
                                        )
                                    }

                                    SettingsBadgedCard(
                                        title = "CHIMES & REMINDERS",
                                        icon = Icons.Rounded.Speed
                                    ) {
                                        SettingsChipRow("Thermal Warning Chime", "Alert sound when device overheats") {
                                            ThermalChimeMode.entries.forEach { mode ->
                                                SettingsChip(mode.label, prefs.thermalChimeMode == mode) { onSelectThermalChime(mode) }
                                            }
                                        }
                                        SettingsChipRow("Hydration / Break Reminder", "Gentle banner prompt during long rides") {
                                            listOf(30, 60, 90, 120).forEach { mins ->
                                                SettingsChip("${mins}m", prefs.hydrationMins == mins) { onSelectHydrationMins(mins) }
                                            }
                                        }
                                    }
                                }

                                SettingsTab.WATCH -> {
                                    WatchSettingsTab(
                                        prefs = prefs,
                                        telemetry = telemetry,
                                        media = media,
                                        watchState = watchState,
                                        onToggleBleAdvertise = onToggleWatchBleAdvertise,
                                        onToggleShowSpeed = onToggleWatchShowSpeed,
                                        onToggleShowTurn = onToggleWatchShowTurn,
                                        onToggleOverspeedVibe = onToggleWatchVibe,
                                        onToggleShowEta = onToggleWatchShowEta,
                                        onToggleShowMedia = onToggleWatchShowMedia,
                                        onToggleShowSos = onToggleWatchShowSos,
                                        onTestBuzz = onTestWatchBuzz,
                                        onTestSosSync = onTestWatchSosSync
                                    )
                                }

                                SettingsTab.SYSTEM -> {
                                    SettingsBadgedCard(
                                        title = "DIAGNOSTICS, UPDATES & TEST BENCH",
                                        icon = Icons.Rounded.Settings
                                    ) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            SettingsTileButton(
                                                "Nav Chime", "Test turn alert SFX", c.accent, Modifier.weight(1f),
                                                visual = { SystemTileVisualGlyph(SystemVisualKind.NAV_CHIME, c.accent) },
                                                onClick = onTestNavChime
                                            )
                                            SettingsTileButton(
                                                "Overspeed Alert", "Test shift beep & flash", Color(0xFFF59E0B), Modifier.weight(1f),
                                                visual = { SystemTileVisualGlyph(SystemVisualKind.OVERSPEED, Color(0xFFF59E0B)) },
                                                onClick = onTestOverspeedAlert
                                            )
                                            SettingsTileButton(
                                                "Test Call", "Preview incoming popup", Color(0xFF22C55E), Modifier.weight(1f),
                                                visual = { SystemTileVisualGlyph(SystemVisualKind.TEST_CALL, Color(0xFF22C55E)) },
                                                onClick = onTestCall
                                            )
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            SettingsTileButton(
                                                "Test Notification", "Preview taskbar toast", Color(0xFF38BDF8), Modifier.weight(1f),
                                                visual = { SystemTileVisualGlyph(SystemVisualKind.TEST_NOTIF, Color(0xFF38BDF8)) },
                                                onClick = onTestNotification
                                            )
                                            SettingsTileButton(
                                                "Check Updates", "Query GitHub Releases", c.accent, Modifier.weight(1f),
                                                visual = { SystemTileVisualGlyph(SystemVisualKind.CHECK_UPDATES, c.accent) },
                                                onClick = onCheckUpdates
                                            )
                                            SettingsTileButton(
                                                "OLED Minimal HUD", "Open night saver mode", Color(0xFFE4E4E7), Modifier.weight(1f),
                                                visual = { SystemTileVisualGlyph(SystemVisualKind.OLED_HUD, Color(0xFFE4E4E7)) },
                                                onClick = onOpenOledHud
                                            )
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            SettingsTileButton(
                                                "Horizon Schematic UI", "Test blueprint dashboard overlay", Color(0xFF93C5FD), Modifier.weight(1f),
                                                visual = { SystemTileVisualGlyph(SystemVisualKind.HORIZON_HUD, Color(0xFF93C5FD)) },
                                                onClick = onOpenHorizonHud
                                            )
                                            SettingsTileButton(
                                                "Trigger Test Crash SOS", "Safely preview countdown overlay", Color(0xFFEF4444), Modifier.weight(1f),
                                                visual = { SystemTileVisualGlyph(SystemVisualKind.CRASH_SOS, Color(0xFFEF4444)) },
                                                onClick = onTriggerTestSos
                                            )
                                        }
                                    }

                                    // Minimal About Card (App Version + Developer Credentials only)
                                    val aboutCtx = LocalContext.current
                                    val shortSha = remember { BuildConfig.BUILD_GIT_SHA.take(7) }
                                    val versionLabel = remember {
                                        buildString {
                                            append("v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                                            if (shortSha.isNotBlank()) append(" • $shortSha")
                                        }
                                    }
                                    SettingsBadgedCard(
                                        title = "ABOUT",
                                        icon = Icons.Rounded.Info
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                SystemTileVisualGlyph(SystemVisualKind.APP_MARK, c.accent)
                                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text("RedLine OS", color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Black)
                                                        Text(
                                                            versionLabel,
                                                            color = c.accent,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            style = TextStyle(fontFeatureSettings = "tnum")
                                                        )
                                                    }
                                                    Text("Built by @theRedDragonEmperor", color = c.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                                }
                                            }
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(ui.controlCorner))
                                                        .background(c.accent.copy(alpha = 0.16f))
                                                        .border(ui.borderWidth, c.accent.copy(alpha = 0.72f), RoundedCornerShape(ui.controlCorner))
                                                        .clickable(onClick = onOpenFeedback)
                                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(Icons.Rounded.BugReport, contentDescription = null, tint = c.accent, modifier = Modifier.size(14.dp))
                                                    Text("Send Feedback / Report Bug", color = c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                                                }
                                                Row(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(ui.controlCorner))
                                                        .background(c.surfaceElevated)
                                                        .border(ui.borderWidth, c.borderHairline, RoundedCornerShape(ui.controlCorner))
                                                        .clickable {
                                                            runCatching {
                                                                val intent = Intent(
                                                                    Intent.ACTION_VIEW,
                                                                    "https://github.com/theRedDragonEmperor/Red-Line-OS".toUri()
                                                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                                aboutCtx.startActivity(intent)
                                                            }
                                                        }
                                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(Icons.Rounded.Code, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(14.dp))
                                                    Text("GitHub", color = c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                                                    Text("↗", color = c.accent, fontSize = 11.sp, fontWeight = FontWeight.Black)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. STICKY FOOTER: Always-visible Reset Defaults & Done
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.bgPanel)
                    .border(ui.borderWidth, ui.cardBorderBrush(c), RoundedCornerShape(0.dp))
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Liquid Glass • v${BuildConfig.VERSION_NAME}",
                        color = c.textSecondary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(ui.controlCorner))
                            .background(c.surfaceElevated)
                            .border(ui.borderWidth, c.borderHairline, RoundedCornerShape(ui.controlCorner))
                            .clickable(onClick = onReset)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(14.dp))
                        Text("Reset Defaults", color = c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = onClose,
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                        shape = RoundedCornerShape(ui.controlCorner),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text("Done", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                }
            }
        }
        }
    }
}

private data class SearchSettingItem(
    val title: String,
    val subtitle: String,
    val tab: SettingsTab,
    val checked: Boolean?,
    val onAction: () -> Unit
)

@Composable
private fun SettingsBadgedCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    val c = LocalRedLineColors.current
    val ui = LocalRedLineUiTokens.current
    val brushes = LocalRedLineBrushes.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ui.cardCorner))
            .background(brushes.cardFill)
            .border(ui.borderWidth, brushes.cardBorder, RoundedCornerShape(ui.cardCorner))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GlassTopReflection()
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(c.accent.copy(alpha = 0.16f))
                    .border(1.dp, c.accent.copy(alpha = 0.38f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = c.accent, modifier = Modifier.size(13.dp))
            }
            Text(title, color = c.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.1.sp)
        }
        content()
    }
}

@Composable
private fun SettingToggleTile(
    title: String,
    subtitle: String,
    checked: Boolean,
    modifier: Modifier = Modifier,
    onToggle: () -> Unit,
    leadingIcon: ImageVector? = null
) {
    val c = LocalRedLineColors.current
    val tint by animateColorAsState(
        targetValue = if (checked) c.accent.copy(alpha = 0.15f) else Color.Transparent,
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "toggleTileTint",
    )
    Row(
        modifier = modifier
            .redLineInsetCard(accentRim = if (checked) c.accent else null)
            .background(tint)
            .clickable(onClick = onToggle)
            .padding(horizontal = 11.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            Box(
                modifier = Modifier
                    .padding(end = 9.dp)
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (checked) c.accent.copy(alpha = 0.16f) else c.textPrimary.copy(alpha = 0.08f))
                    .border(0.9.dp, if (checked) c.accent.copy(alpha = 0.72f) else c.borderHairline.copy(alpha = 0.50f), RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(leadingIcon, contentDescription = null, tint = if (checked) c.accent else c.textPrimary, modifier = Modifier.size(16.dp))
            }
        }
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = c.textSecondary, fontSize = 9.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Switch(checked = checked, onCheckedChange = { onToggle() })
    }
}

@Composable
private fun SettingsChipRow(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    val c = LocalRedLineColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, color = c.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = c.textSecondary, fontSize = 9.5.sp)
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            content()
        }
    }
}

@Composable
private fun SettingsChip(label: String, active: Boolean, onClick: () -> Unit) {
    val c = LocalRedLineColors.current
    Text(
        text = label,
        color = if (active) Color.White else c.textPrimary,
        fontSize = 11.sp,
        fontWeight = if (active) FontWeight.Black else FontWeight.SemiBold,
        style = TextStyle(fontFeatureSettings = "tnum"),
        modifier = Modifier
            .redLineGlassChip(active = active)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp)
    )
}

@Composable
private fun SettingsTileButton(
    title: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier,
    visual: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val c = LocalRedLineColors.current
    Row(
        modifier = modifier
            .redLineInsetCard(accentRim = accent)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (visual != null) {
            visual()
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f, fill = false)) {
            Text(title, color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = c.textSecondary, fontSize = 9.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private enum class SystemVisualKind {
    NAV_CHIME,
    OVERSPEED,
    TEST_CALL,
    TEST_NOTIF,
    CHECK_UPDATES,
    OLED_HUD,
    HORIZON_HUD,
    CRASH_SOS,
    APP_MARK
}

@Composable
private fun SystemTileVisualGlyph(kind: SystemVisualKind, accent: Color) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color.Black.copy(alpha = 0.36f))
            .border(1.dp, accent.copy(alpha = 0.58f), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(20.dp)) {
            val w = size.width
            val h = size.height
            val white = Color.White
            val stroke = 1.8.dp.toPx()
            when (kind) {
                SystemVisualKind.NAV_CHIME -> {
                    // Turn arrow + white sound arc
                    val arrow = Path().apply {
                        moveTo(w * 0.24f, h * 0.80f)
                        lineTo(w * 0.24f, h * 0.34f)
                        lineTo(w * 0.56f, h * 0.34f)
                    }
                    drawPath(arrow, white, style = Stroke(stroke, cap = StrokeCap.Round))
                    drawLine(white, Offset(w * 0.44f, h * 0.20f), Offset(w * 0.58f, h * 0.34f), stroke, StrokeCap.Round)
                    drawLine(white, Offset(w * 0.44f, h * 0.48f), Offset(w * 0.58f, h * 0.34f), stroke, StrokeCap.Round)
                    drawArc(white.copy(alpha = 0.82f), -42f, 84f, false, Offset(w * 0.48f, h * 0.16f), Size(w * 0.42f, h * 0.68f), style = Stroke(stroke * 0.8f, cap = StrokeCap.Round))
                }
                SystemVisualKind.OVERSPEED -> {
                    // Tachometer arc + angled needle + alert dot
                    drawArc(white.copy(alpha = 0.45f), 150f, 240f, false, Offset(w * 0.10f, h * 0.16f), Size(w * 0.80f, h * 0.80f), style = Stroke(stroke, cap = StrokeCap.Round))
                    drawArc(white, 290f, 95f, false, Offset(w * 0.10f, h * 0.16f), Size(w * 0.80f, h * 0.80f), style = Stroke(stroke * 1.15f, cap = StrokeCap.Round))
                    drawLine(white, Offset(w * 0.50f, h * 0.58f), Offset(w * 0.80f, h * 0.30f), stroke, StrokeCap.Round)
                    drawCircle(white, w * 0.09f, Offset(w * 0.50f, h * 0.58f))
                }
                SystemVisualKind.TEST_CALL -> {
                    // Handset silhouette + ring arcs
                    drawArc(white, 190f, 110f, false, Offset(w * 0.12f, h * 0.24f), Size(w * 0.62f, h * 0.62f), style = Stroke(stroke * 1.25f, cap = StrokeCap.Round))
                    drawArc(white.copy(alpha = 0.82f), -50f, 80f, false, Offset(w * 0.44f, h * 0.08f), Size(w * 0.46f, h * 0.46f), style = Stroke(stroke * 0.78f, cap = StrokeCap.Round))
                    drawArc(white.copy(alpha = 0.55f), -50f, 80f, false, Offset(w * 0.32f, h * -0.02f), Size(w * 0.66f, h * 0.66f), style = Stroke(stroke * 0.65f, cap = StrokeCap.Round))
                }
                SystemVisualKind.TEST_NOTIF -> {
                    // Floating pill toast banner with dot + bars
                    drawRoundRect(white.copy(alpha = 0.90f), Offset(w * 0.06f, h * 0.28f), Size(w * 0.88f, h * 0.44f), CornerRadius(h * 0.22f), style = Stroke(stroke * 0.9f))
                    drawCircle(white, w * 0.09f, Offset(w * 0.25f, h * 0.50f))
                    drawLine(white, Offset(w * 0.42f, h * 0.43f), Offset(w * 0.78f, h * 0.43f), stroke * 0.85f, StrokeCap.Round)
                    drawLine(white.copy(alpha = 0.6f), Offset(w * 0.42f, h * 0.59f), Offset(w * 0.66f, h * 0.59f), stroke * 0.7f, StrokeCap.Round)
                }
                SystemVisualKind.CHECK_UPDATES -> {
                    // Clean circular sync arc + downward arrow
                    drawArc(white.copy(alpha = 0.85f), -40f, 260f, false, Offset(w * 0.12f, h * 0.12f), Size(w * 0.76f, h * 0.76f), style = Stroke(stroke * 0.9f, cap = StrokeCap.Round))
                    drawLine(white, Offset(w * 0.50f, h * 0.28f), Offset(w * 0.50f, h * 0.66f), stroke, StrokeCap.Round)
                    drawLine(white, Offset(w * 0.36f, h * 0.54f), Offset(w * 0.50f, h * 0.68f), stroke, StrokeCap.Round)
                    drawLine(white, Offset(w * 0.64f, h * 0.54f), Offset(w * 0.50f, h * 0.68f), stroke, StrokeCap.Round)
                }
                SystemVisualKind.OLED_HUD -> {
                    // Monochrome night screen frame with big speed bar
                    drawRoundRect(white, Offset(w * 0.08f, h * 0.20f), Size(w * 0.84f, h * 0.60f), CornerRadius(3.dp.toPx()), style = Stroke(stroke * 0.9f))
                    drawLine(white, Offset(w * 0.22f, h * 0.46f), Offset(w * 0.58f, h * 0.46f), stroke * 1.4f, StrokeCap.Round)
                    drawLine(white.copy(alpha = 0.55f), Offset(w * 0.22f, h * 0.64f), Offset(w * 0.74f, h * 0.64f), stroke * 0.75f, StrokeCap.Round)
                }
                SystemVisualKind.HORIZON_HUD -> {
                    // Technical blueprint frame + horizon perspective grid lines
                    drawRoundRect(white, Offset(w * 0.08f, h * 0.18f), Size(w * 0.84f, h * 0.64f), CornerRadius(2.5.dp.toPx()), style = Stroke(stroke * 0.85f))
                    drawLine(white.copy(alpha = 0.75f), Offset(w * 0.10f, h * 0.46f), Offset(w * 0.90f, h * 0.46f), stroke * 0.65f, StrokeCap.Round)
                    drawLine(white.copy(alpha = 0.55f), Offset(w * 0.50f, h * 0.46f), Offset(w * 0.20f, h * 0.80f), stroke * 0.6f, StrokeCap.Round)
                    drawLine(white.copy(alpha = 0.55f), Offset(w * 0.50f, h * 0.46f), Offset(w * 0.80f, h * 0.80f), stroke * 0.6f, StrokeCap.Round)
                    drawCircle(white, w * 0.09f, Offset(w * 0.28f, h * 0.34f), style = Stroke(stroke * 0.7f))
                }
                SystemVisualKind.CRASH_SOS -> {
                    // Warning triangle + exclamation bar
                    val tri = Path().apply {
                        moveTo(w * 0.50f, h * 0.14f)
                        lineTo(w * 0.90f, h * 0.84f)
                        lineTo(w * 0.10f, h * 0.84f)
                        close()
                    }
                    drawPath(tri, white, style = Stroke(stroke, cap = StrokeCap.Round))
                    drawLine(white, Offset(w * 0.50f, h * 0.40f), Offset(w * 0.50f, h * 0.60f), stroke, StrokeCap.Round)
                    drawCircle(white, w * 0.06f, Offset(w * 0.50f, h * 0.73f))
                }
                SystemVisualKind.APP_MARK -> {
                    // RedLine OS speed-slash emblem in white
                    drawArc(white.copy(alpha = 0.55f), 145f, 250f, false, Offset(w * 0.08f, h * 0.08f), Size(w * 0.84f, h * 0.84f), style = Stroke(stroke, cap = StrokeCap.Round))
                    drawLine(white, Offset(w * 0.30f, h * 0.72f), Offset(w * 0.74f, h * 0.28f), stroke * 1.35f, StrokeCap.Round)
                    drawCircle(accent, w * 0.12f, Offset(w * 0.74f, h * 0.28f))
                }
            }
        }
    }
}

@Composable
private fun LyricsAnimationDropdown(
    selected: LyricsAnimationStyle,
    onSelect: (LyricsAnimationStyle) -> Unit
) {
    val c = LocalRedLineColors.current
    val ui = LocalRedLineUiTokens.current
    var expanded by remember { mutableStateOf(false) }
    val chevronDeg by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "lyricsAnimChevron"
    )

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "Animation Style",
            color = c.textPrimary,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold
        )
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ui.controlCorner))
                    .background(c.surfaceElevated)
                    .border(
                        width = if (expanded) 1.3.dp else ui.borderWidth,
                        color = if (expanded) c.accent.copy(alpha = 0.82f) else c.borderHairline,
                        shape = RoundedCornerShape(ui.controlCorner)
                    )
                    .clickable { expanded = true }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LyricsAnimationPreviewGlyph(style = selected)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        selected.label,
                        color = c.textPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        selected.subtitle,
                        color = c.textSecondary,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Choose lyrics animation",
                    tint = c.accent,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer { rotationZ = chevronDeg }
                )
            }

            val ui = LocalRedLineUiTokens.current
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier
                    .widthIn(min = 270.dp)
                    .background(c.bgPanel.copy(alpha = 0.96f))
                    .border(ui.borderWidth, c.borderHairline.copy(alpha = 0.55f), RoundedCornerShape(ui.controlCorner))
            ) {
                LyricsAnimationStyle.entries.forEach { option ->
                    val isSelected = option == selected
                    DropdownMenuItem(
                        onClick = {
                            onSelect(option)
                            expanded = false
                        },
                        text = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                LyricsAnimationPreviewGlyph(style = option)
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        option.label,
                                        color = if (isSelected) c.textPrimary else c.textPrimary.copy(alpha = 0.86f),
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Black else FontWeight.SemiBold
                                    )
                                    Text(
                                        option.subtitle,
                                        color = c.textSecondary,
                                        fontSize = 9.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = c.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

/**
 * Crisp white small visual representation of each lyrics animation preset.
 */
@Composable
private fun LyricsAnimationPreviewGlyph(style: LyricsAnimationStyle) {
    Box(
        modifier = Modifier
            .width(46.dp)
            .height(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.Black.copy(alpha = 0.55f))
            .border(0.9.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 5.dp)) {
            val w = size.width
            val h = size.height
            val white = Color.White
            when (style) {
                LyricsAnimationStyle.KINETIC_POP -> {
                    // Top dim bar, middle popped right + thick bright bar, bottom dim bar + snap tick
                    drawLine(white.copy(alpha = 0.35f), Offset(0f, h * 0.18f), Offset(w * 0.52f, h * 0.18f), 1.6.dp.toPx(), StrokeCap.Round)
                    drawLine(white, Offset(w * 0.20f, h * 0.50f), Offset(w * 0.94f, h * 0.50f), 2.8.dp.toPx(), StrokeCap.Round)
                    drawLine(white.copy(alpha = 0.85f), Offset(w * 0.04f, h * 0.42f), Offset(w * 0.12f, h * 0.50f), 1.4.dp.toPx(), StrokeCap.Round)
                    drawLine(white.copy(alpha = 0.85f), Offset(w * 0.04f, h * 0.58f), Offset(w * 0.12f, h * 0.50f), 1.4.dp.toPx(), StrokeCap.Round)
                    drawLine(white.copy(alpha = 0.35f), Offset(0f, h * 0.82f), Offset(w * 0.48f, h * 0.82f), 1.6.dp.toPx(), StrokeCap.Round)
                }
                LyricsAnimationStyle.KARAOKE_WIPE -> {
                    // Dim full lyric track + bright filled left portion + wipe cursor line
                    drawLine(white.copy(alpha = 0.28f), Offset(0f, h * 0.50f), Offset(w, h * 0.50f), 3.dp.toPx(), StrokeCap.Round)
                    drawLine(white, Offset(0f, h * 0.50f), Offset(w * 0.62f, h * 0.50f), 3.dp.toPx(), StrokeCap.Round)
                    drawLine(white, Offset(w * 0.64f, h * 0.16f), Offset(w * 0.64f, h * 0.84f), 1.6.dp.toPx(), StrokeCap.Round)
                }
                LyricsAnimationStyle.TILT_3D -> {
                    // Perspective tilted white trapezoid card lines
                    val topLine = Path().apply {
                        moveTo(w * 0.14f, h * 0.20f)
                        lineTo(w * 0.86f, h * 0.20f)
                    }
                    val card = Path().apply {
                        moveTo(w * 0.06f, h * 0.36f)
                        lineTo(w * 0.94f, h * 0.36f)
                        lineTo(w * 0.84f, h * 0.72f)
                        lineTo(w * 0.16f, h * 0.72f)
                        close()
                    }
                    drawPath(topLine, white.copy(alpha = 0.40f), style = Stroke(1.4.dp.toPx(), cap = StrokeCap.Round))
                    drawPath(card, white, style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round))
                    drawLine(white.copy(alpha = 0.90f), Offset(w * 0.22f, h * 0.54f), Offset(w * 0.78f, h * 0.54f), 1.8.dp.toPx(), StrokeCap.Round)
                }
                LyricsAnimationStyle.TYPEWRITER -> {
                    // Typed white dashes + vertical blinking-style caret
                    drawLine(white, Offset(0f, h * 0.36f), Offset(w * 0.76f, h * 0.36f), 2.1.dp.toPx(), StrokeCap.Round)
                    drawLine(white, Offset(0f, h * 0.68f), Offset(w * 0.44f, h * 0.68f), 2.1.dp.toPx(), StrokeCap.Round)
                    drawLine(white, Offset(w * 0.54f, h * 0.48f), Offset(w * 0.54f, h * 0.88f), 2.dp.toPx(), StrokeCap.Round)
                }
                LyricsAnimationStyle.FLOAT_GLIDE -> {
                    // Smooth stacked vertical glide bars + upward chevron arc
                    drawLine(white.copy(alpha = 0.30f), Offset(w * 0.06f, h * 0.84f), Offset(w * 0.66f, h * 0.84f), 1.6.dp.toPx(), StrokeCap.Round)
                    drawLine(white, Offset(w * 0.06f, h * 0.46f), Offset(w * 0.74f, h * 0.46f), 2.6.dp.toPx(), StrokeCap.Round)
                    drawLine(white.copy(alpha = 0.55f), Offset(w * 0.06f, h * 0.14f), Offset(w * 0.58f, h * 0.14f), 1.6.dp.toPx(), StrokeCap.Round)
                    val up = Path().apply {
                        moveTo(w * 0.82f, h * 0.44f)
                        lineTo(w * 0.90f, h * 0.24f)
                        lineTo(w * 0.98f, h * 0.44f)
                    }
                    drawPath(up, white.copy(alpha = 0.92f), style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round))
                    drawLine(white.copy(alpha = 0.82f), Offset(w * 0.90f, h * 0.26f), Offset(w * 0.90f, h * 0.82f), 1.3.dp.toPx(), StrokeCap.Round)
                }
                LyricsAnimationStyle.MINIMAL_FADE -> {
                    // Clean centered bars fading smoothly top → center → bottom
                    drawLine(white.copy(alpha = 0.28f), Offset(w * 0.20f, h * 0.18f), Offset(w * 0.80f, h * 0.18f), 1.6.dp.toPx(), StrokeCap.Round)
                    drawLine(white, Offset(w * 0.08f, h * 0.50f), Offset(w * 0.92f, h * 0.50f), 2.7.dp.toPx(), StrokeCap.Round)
                    drawLine(white.copy(alpha = 0.28f), Offset(w * 0.20f, h * 0.82f), Offset(w * 0.80f, h * 0.82f), 1.6.dp.toPx(), StrokeCap.Round)
                }
            }
        }
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit
) {
    val c = LocalRedLineColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .redLineInsetCard(accentRim = accent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = c.textSecondary, fontSize = 9.5.sp)
        }
        Text("Open →", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Black)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSlider(
    value: Float,
    accentColor: Color,
    trackColor: Color,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Slider(
        value = value.coerceIn(0f, 1f),
        onValueChange = onValueChange,
        modifier = modifier.height(22.dp),
        colors = SliderDefaults.colors(
            thumbColor = accentColor,
            activeTrackColor = accentColor,
            inactiveTrackColor = trackColor
        ),
        thumb = {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(2.dp, accentColor, CircleShape)
            )
        }
    )
}

@Composable
private fun OfflineMapCacheCard() {
    val c = LocalRedLineColors.current
    val ctx = LocalContext.current
    var summary by remember { mutableStateOf(com.redline.os.feature.navigation.OfflineCacheSummary()) }
    var isLoading by remember { mutableStateOf(true) }
    var confirmClearAll by remember { mutableStateOf(false) }
    var refreshNonce by remember { mutableIntStateOf(0) }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(refreshNonce) {
        isLoading = true
        com.redline.os.feature.navigation.OfflineRouteTileCache.listCachedRegions(ctx) { res ->
            summary = res
            isLoading = false
        }
    }

    SettingsBadgedCard(
        title = "OFFLINE MAP CACHE",
        icon = Icons.Rounded.Navigation,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isLoading) "Calculating storage..."
                    else "${com.redline.os.feature.navigation.OfflineRouteTileCache.formatBytes(summary.totalSizeBytes)} • ${summary.regions.size} corridor(s)",
                    color = c.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black,
                )
                Text(
                    text = "${summary.totalTiles} cached tiles • auto-keeps up to 3 routes",
                    color = c.textSecondary,
                    fontSize = 9.5.sp,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .redLineGlassChip()
                        .clickable {
                            confirmClearAll = false
                            statusMsg = null
                            refreshNonce++
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text("Refresh", color = c.textPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
                if (confirmClearAll) {
                    Box(
                        modifier = Modifier
                            .redLineGlassChip(active = true, accentColor = c.danger)
                            .clickable {
                                confirmClearAll = false
                                isLoading = true
                                com.redline.os.feature.navigation.OfflineRouteTileCache.clearAllRegions(ctx) { count ->
                                    statusMsg = if (count > 0) "Cleared $count route corridor(s) & cache" else "Cleared ambient tile cache"
                                    refreshNonce++
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text("Confirm Clear", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    }
                    Box(
                        modifier = Modifier
                            .redLineGlassChip()
                            .clickable { confirmClearAll = false }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                    ) {
                        Text("Cancel", color = c.textPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .redLineGlassChip(accentColor = c.danger)
                            .clickable { confirmClearAll = true }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text("Clear All", color = c.danger, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }

        statusMsg?.let { msg ->
            Text(msg, color = c.success, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        }

        if (!isLoading && summary.regions.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .redLineInsetCard()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            ) {
                Text(
                    "No offline route corridors cached yet. Start any route to auto-cache map tiles.",
                    color = c.textSecondary,
                    fontSize = 10.5.sp,
                )
            }
        } else {
            summary.regions.forEach { reg ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .redLineInsetCard()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            reg.label,
                            color = c.textPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "${com.redline.os.feature.navigation.OfflineRouteTileCache.formatBytes(reg.sizeBytes)} • ${reg.tileCount} tiles • ${if (reg.isComplete) "READY" else "SYNCING"}",
                            color = if (reg.isComplete) c.success else c.warning,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .redLineGlassChip(accentColor = c.danger)
                            .clickable {
                                com.redline.os.feature.navigation.OfflineRouteTileCache.deleteRegion(ctx, reg.id) { ok ->
                                    statusMsg = if (ok) "Deleted '${reg.label}'" else "Could not delete '${reg.label}'"
                                    refreshNonce++
                                }
                            }
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        Text("Delete", color = c.danger, fontSize = 9.5.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}

