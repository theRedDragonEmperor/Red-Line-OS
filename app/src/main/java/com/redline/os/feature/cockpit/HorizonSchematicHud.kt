package com.redline.os.feature.cockpit

import android.content.Context
import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Earbuds
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HeadsetMic
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SignalCellular4Bar
import androidx.compose.material.icons.rounded.SignalCellularOff
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.redline.os.core.database.BikeProfileEntity
import com.redline.os.core.database.FuelLogEntity
import com.redline.os.core.database.HazardPinEntity
import com.redline.os.core.database.IceCardEntity
import com.redline.os.core.database.ParkingPinEntity
import com.redline.os.core.database.RideEntity
import com.redline.os.core.database.VoiceMemoEntity
import com.redline.os.core.model.AlertSeverity
import com.redline.os.core.model.BrandAccent
import com.redline.os.core.model.BtDeviceBattery
import com.redline.os.core.model.BtDeviceType
import com.redline.os.core.model.CockpitAlert
import com.redline.os.core.model.CockpitTelemetryState
import com.redline.os.core.model.DuckingMode
import com.redline.os.core.model.LiveRideStats
import com.redline.os.core.model.LyricsAnimationStyle
import com.redline.os.core.model.LyricsFontSize
import com.redline.os.core.model.MapOrientationMode
import com.redline.os.core.model.MapStyleOption
import com.redline.os.core.model.MediaUiState
import com.redline.os.core.model.ThermalChimeMode
import com.redline.os.core.model.UserPrefs
import com.redline.os.core.ui.theme.RedLineThemeTransitionEasing
import com.redline.os.feature.calls.IncomingCallState
import com.redline.os.feature.calls.PhoneNotificationToast
import com.redline.os.feature.media.AudioOutputHelper
import com.redline.os.feature.media.LocalPlayerState
import com.redline.os.feature.media.LyricsResult
import com.redline.os.feature.navigation.FuelStop
import com.redline.os.feature.navigation.GeoPoint
import com.redline.os.feature.navigation.MapArrivalEtaPill
import com.redline.os.feature.navigation.MapContentPadding
import com.redline.os.feature.navigation.MapHorizonCompassTape
import com.redline.os.feature.navigation.MapLeanHorizonOverlay
import com.redline.os.feature.navigation.MapLibreMapView
import com.redline.os.feature.navigation.MapNextTurnEdgeSweep
import com.redline.os.feature.navigation.MapRainAtmosphereOverlay
import com.redline.os.feature.navigation.MapTimeOfDayAtmosphereOverlay
import com.redline.os.feature.navigation.OfflineCacheSummary
import com.redline.os.feature.navigation.OfflineRouteTileCache
import com.redline.os.feature.navigation.OpenMeteoWeatherRepository
import com.redline.os.feature.navigation.RoadAlertNode
import com.redline.os.feature.navigation.RouteElevationProfile
import com.redline.os.feature.navigation.RouteResult
import com.redline.os.feature.navigation.RouteWeatherAlert
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private enum class HorizonModal { NONE, SETTINGS, GARAGE, LIBRARY }

/**
 * Second full switchable UI option in RedLine OS: "Horizon OS" Blueprint Schematic.
 * Every control, overlay, and settings screen stays inside the unified Blueprint wireframe style.
 */
@Composable
fun HorizonSchematicHud(
    prefs: UserPrefs,
    telemetry: CockpitTelemetryState,
    liveStats: LiveRideStats,
    activeBike: BikeProfileEntity?,
    rides: List<RideEntity>,
    fuelLogs: List<FuelLogEntity>,
    iceCard: IceCardEntity,
    isRideRecording: Boolean,
    media: MediaUiState,
    localPlayerState: LocalPlayerState,
    lyrics: LyricsResult,
    activeAlert: CockpitAlert?,
    routeWeatherAlert: RouteWeatherAlert?,
    activeRoute: RouteResult?,
    routeProgressIndex: Int,
    hazardPins: List<HazardPinEntity>,
    memoPins: List<VoiceMemoEntity> = emptyList(),
    parkingPin: ParkingPinEntity?,
    roadAlertNodes: List<RoadAlertNode>,
    fuelStops: List<FuelStop>,
    recenterNonce: Int,
    onDeleteHazardPin: (Long) -> Unit = {},
    onDeleteVoiceMemoPin: (Long) -> Unit = {},
    onClearParkingPin: () -> Unit = {},
    onClearAllPins: () -> Unit = {},
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onMediaPrev: () -> Unit,
    onMediaSeekTo: (Long) -> Unit,
    onMediaToggleShuffle: () -> Unit,
    onMediaCycleRepeat: () -> Unit,
    onLocalTogglePlayPause: () -> Unit,
    onLocalNext: () -> Unit,
    onLocalPrev: () -> Unit,
    onRequestLyrics: (Boolean) -> Unit,
    onOpenExpandedMedia: () -> Unit,
    onToggleDaylight: () -> Unit,
    onToggleAutoDaylight: () -> Unit,
    onToggleFlip: () -> Unit,
    onSelectAccent: (BrandAccent) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onToggleNavMute: () -> Unit,
    onCycleSpeedLimit: () -> Unit,
    onSelectSpeedLimit: (Int) -> Unit,
    onToggleAutoSpeedLimit: () -> Unit,
    onToggleRoadAlerts: () -> Unit,
    onToggleAutoPauseRide: () -> Unit,
    onRecenter: () -> Unit,
    onSelectMapStyle: (MapStyleOption) -> Unit,
    onToggleTraffic: () -> Unit,
    onToggleOrientation: () -> Unit,
    onResetPeakLean: () -> Unit,
    onSelectDuckingMode: (DuckingMode) -> Unit,
    onTtsVolumeChange: (Int) -> Unit,
    onMusicDuckChange: (Int) -> Unit,
    onTtsSpeechRateChange: (Float) -> Unit,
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
    onResetSettings: () -> Unit,
    onDropHazardPin: () -> Unit,
    onFindFuelStops: () -> Unit,
    onTriggerVoice: () -> Unit,
    onShareBeacon: () -> Unit,
    onDismissAlert: () -> Unit,
    onDismissRouteWeather: () -> Unit,
    onToggleRideRecording: () -> Unit,
    onExportRideGpx: (RideEntity) -> Unit,
    onDeleteRide: (RideEntity) -> Unit,
    onOpenFullGarage: () -> Unit,
    onOpenFullLibrary: () -> Unit,
    onNotify: (String, String) -> Unit,
    onEndRoute: () -> Unit,
    onTriggerSos: () -> Unit,
    onOpenRouteLauncher: () -> Unit,
    onSwitchToLiquidGlass: () -> Unit,
    incomingCall: IncomingCallState? = null,
    activeNotification: PhoneNotificationToast? = null,
    onAnswerCall: () -> Unit = {},
    onDeclineCall: () -> Unit = {},
    onOpenNotification: () -> Unit = {},
    onDismissNotification: () -> Unit = {},
    onMediaSkipQueueItem: (Long) -> Unit = {},
    isMapActive: Boolean = true,
) {
    val isDay = prefs.isDaylight
    // Single synchronized 620ms optical clock eliminates abrupt snaps during Dark ↔ Light morph
    val dayT by animateFloatAsState(
        targetValue = if (isDay) 1f else 0f,
        animationSpec = tween(durationMillis = 620, easing = RedLineThemeTransitionEasing),
        label = "horizonDaylightOpticalClock",
    )
    val textT = ((dayT - 0.14f) / 0.72f).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
    val pal = remember(dayT, textT, isDay) {
        val lineCol = lerp(Color(0xFFE6EEF7), Color(0xFF1E3A5F), dayT)
        HorizonPalette(
            bg = lerp(Color(0xFF141D26), Color(0xFFEFF4FA), dayT),
            panel = lerp(Color(0xC2101821), Color(0xF5FFFFFF), dayT),
            disc = lerp(Color(0xC20E161F), Color(0xEEEDF4FB), dayT),
            ink = lerp(Color(0xFFFFFFFF), Color(0xFF0B1726), textT),
            line = lineCol,
            lineSoft = lineCol.copy(alpha = 0.34f + 0.16f * dayT),
            lineDim = lineCol.copy(alpha = 0.17f + 0.08f * dayT),
            warn = lerp(Color(0xFFF59E0B), Color(0xFFB45309), dayT),
            danger = lerp(Color(0xFFEF4444), Color(0xFFB91C1C), dayT),
            ok = lerp(Color(0xFF34D399), Color(0xFF047857), dayT),
            isDay = isDay,
        )
    }

    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val isCompactScreen = screenWidthDp < 780

    var gaugeMode by remember { mutableStateOf(true) }
    var activeModal by remember { mutableStateOf(HorizonModal.NONE) }
    var showWeatherPopover by remember { mutableStateOf(false) }
    var showStepsDrawer by remember { mutableStateOf(false) }
    var showCachePopover by remember { mutableStateOf(false) }
    var showPinManager by remember { mutableStateOf(false) }
    var mediaDeckView by remember { mutableStateOf(HorizonMediaView.DECK) }
    var localRecenterNonce by remember { mutableIntStateOf(0) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var elevationProfile by remember { mutableStateOf<RouteElevationProfile?>(null) }
    val elevationRepo = remember { OpenMeteoWeatherRepository() }

    LaunchedEffect(activeRoute) {
        if (activeRoute == null) {
            showStepsDrawer = false
            elevationProfile = null
        } else {
            elevationProfile = runCatching {
                elevationRepo.fetchRouteElevationProfile(activeRoute.coordinates)
            }.getOrNull()
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    LaunchedEffect(hazardPins.size, memoPins.size, parkingPin) {
        if (hazardPins.isEmpty() && memoPins.isEmpty() && parkingPin == null) showPinManager = false
    }

    BackHandler(enabled = true) {
        when {
            activeModal != HorizonModal.NONE -> activeModal = HorizonModal.NONE
            showPinManager -> showPinManager = false
            showWeatherPopover -> showWeatherPopover = false
            showCachePopover -> showCachePopover = false
            showStepsDrawer -> showStepsDrawer = false
            mediaDeckView != HorizonMediaView.DECK -> mediaDeckView = HorizonMediaView.DECK
            else -> onSwitchToLiquidGlass()
        }
    }

    val isOverspeed = prefs.overspeedLimitKmh > 0 && telemetry.gpsLocked && telemetry.speedKmh > prefs.overspeedLimitKmh
    val nextTurnHint = remember(activeRoute, routeProgressIndex) {
        findNextRouteTurnHint(activeRoute, routeProgressIndex)
    }
    val odoKm = (activeBike?.odometerKm ?: 0.0) + telemetry.coveredKm

    Box(modifier = Modifier.fillMaxSize().background(pal.bg)) {
        MapLibreMapView(
            modifier = Modifier.fillMaxSize().alpha(if (pal.isDay) 0.90f else 0.78f),
            styleOption = prefs.mapStyle,
            brandAccent = prefs.brandAccent,
            orientationMode = prefs.mapOrientation,
            riderMarkerStyle = prefs.riderMarker,
            trafficOverlayEnabled = prefs.trafficOverlayEnabled,
            headingConeEnabled = false,
            rangeRingsEnabled = prefs.mapRangeRingsEnabled,
            contentPadding = MapContentPadding(leftFrac = 0.26f, topFrac = 0.09f, rightFrac = 0.27f, bottomFrac = 0.11f),
            isActive = isMapActive,
            riderLocation = GeoPoint(telemetry.latitude, telemetry.longitude),
            gpsLocked = telemetry.gpsLocked,
            riderBearingDeg = telemetry.bearingDeg,
            riderSpeedKmh = telemetry.speedKmh,
            speedLimitKmh = prefs.overspeedLimitKmh,
            activeRoute = activeRoute,
            routeProgressIndex = routeProgressIndex,
            nextTurnDistMeters = nextTurnHint?.first,
            nextTurnPoint = nextTurnHint?.second,
            hazardPins = hazardPins,
            parkingPin = parkingPin,
            roadAlertNodes = roadAlertNodes,
            fuelStops = fuelStops,
            recenterNonce = recenterNonce + localRecenterNonce,
        )

        // Subtle time-of-day atmospheric horizon wash (golden hour dawn/dusk, indigo night)
        MapTimeOfDayAtmosphereOverlay(modifier = Modifier.fillMaxSize())

        // Live Rain / Storm diagonal streaks when weather API reports precipitation (zero cost when dry)
        val isStormWx = remember(routeWeatherAlert, telemetry.weatherText) {
            routeWeatherAlert?.kind == com.redline.os.feature.navigation.WeatherHazardKind.STORM ||
                telemetry.weatherText.contains("storm", ignoreCase = true)
        }
        val isRainWx = remember(isStormWx, routeWeatherAlert, telemetry.weatherText) {
            isStormWx ||
                routeWeatherAlert?.kind == com.redline.os.feature.navigation.WeatherHazardKind.RAIN ||
                telemetry.weatherText.contains("rain", ignoreCase = true) ||
                telemetry.weatherText.contains("shower", ignoreCase = true)
        }
        MapRainAtmosphereOverlay(
            isRaining = isRainWx,
            isStorm = isStormWx,
            isDaylight = pal.isDay,
            modifier = Modifier.fillMaxSize(),
        )

        // Lean-Responsive Bank Horizon Tilt arc mirroring live motorcycle corner lean angle
        if (prefs.mapLeanHorizonEnabled) {
            MapLeanHorizonOverlay(
                leanDeg = telemetry.leanDeg,
                accentColor = pal.warn,
                isHorizonStyle = true,
                isDaylight = pal.isDay,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Subtle low-opacity edge vignette so roads & satellite stay vivid while cards stay legible
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(
                        pal.bg.copy(alpha = if (pal.isDay) 0.24f else 0.36f),
                        pal.bg.copy(alpha = 0.03f),
                        pal.bg.copy(alpha = if (pal.isDay) 0.28f else 0.40f),
                    ),
                ),
            ),
        )

        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = if (isCompactScreen) 8.dp else 12.dp, vertical = if (isCompactScreen) 6.dp else 8.dp),
            verticalArrangement = Arrangement.spacedBy(if (isCompactScreen) 6.dp else 8.dp),
        ) {
            HorizonTopBar(
                palette = pal,
                gaugeMode = gaugeMode,
                nowMs = nowMs,
                telemetry = telemetry,
                hasWeatherAlert = routeWeatherAlert != null,
                speedLimitKmh = prefs.overspeedLimitKmh,
                navVoiceMuted = prefs.navVoiceMuted,
                isOverspeed = isOverspeed,
                onSelectGaugeMode = { gaugeMode = it },
                onToggleWeather = { showWeatherPopover = !showWeatherPopover },
                onCycleSpeedLimit = onCycleSpeedLimit,
                onToggleNavMute = onToggleNavMute,
            )

            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HorizonLeftSpeedColumn(
                    palette = pal,
                    gaugeMode = gaugeMode,
                    speedKmh = telemetry.speedKmh,
                    leanDeg = telemetry.leanDeg,
                    peakLeanLeftDeg = telemetry.peakLeanLeftDeg,
                    peakLeanRightDeg = telemetry.peakLeanRightDeg,
                    limitKmh = prefs.overspeedLimitKmh,
                    isOverspeed = isOverspeed,
                    liveStats = liveStats,
                    tripKm = telemetry.coveredKm,
                    odoKm = odoKm,
                    onResetPeakLean = onResetPeakLean,
                    modifier = Modifier.weight(0.26f).fillMaxHeight(),
                )

                HorizonCenterNavStage(
                    palette = pal,
                    prefs = prefs,
                    telemetry = telemetry,
                    activeAlert = activeAlert,
                    routeWeatherAlert = routeWeatherAlert,
                    activeRoute = activeRoute,
                    routeProgressIndex = routeProgressIndex,
                    elevationProfile = elevationProfile,
                    hazardPins = hazardPins,
                    memoPins = memoPins,
                    parkingPin = parkingPin,
                    isOverspeed = isOverspeed,
                    showStepsDrawer = showStepsDrawer,
                    showCachePopover = showCachePopover,
                    showPinManager = showPinManager,
                    onToggleSteps = { showStepsDrawer = !showStepsDrawer },
                    onToggleCache = { showCachePopover = !showCachePopover; if (showCachePopover) showPinManager = false },
                    onTogglePinManager = { showPinManager = !showPinManager; if (showPinManager) showCachePopover = false },
                    onCloseSteps = { showStepsDrawer = false },
                    onCloseCache = { showCachePopover = false },
                    onClosePinManager = { showPinManager = false },
                    onDeleteHazardPin = onDeleteHazardPin,
                    onDeleteVoiceMemoPin = onDeleteVoiceMemoPin,
                    onClearParkingPin = onClearParkingPin,
                    onClearAllPins = onClearAllPins,
                    onRecenter = { localRecenterNonce++; onRecenter() },
                    onSelectMapStyle = onSelectMapStyle,
                    onToggleTraffic = onToggleTraffic,
                    onToggleOrientation = onToggleOrientation,
                    onCycleSpeedLimit = onCycleSpeedLimit,
                    onDismissAlert = onDismissAlert,
                    onDismissRouteWeather = onDismissRouteWeather,
                    onOpenRouteLauncher = onOpenRouteLauncher,
                    modifier = Modifier.weight(0.47f).fillMaxHeight(),
                )

                HorizonRightDeckColumn(
                    palette = pal,
                    telemetry = telemetry,
                    iceCard = iceCard,
                    media = media,
                    localPlayerState = localPlayerState,
                    lyrics = lyrics,
                    deckView = mediaDeckView,
                    savedLyricsFxModeName = prefs.horizonLyricsFxMode,
                    onSelectDeckView = { mediaDeckView = it },
                    onMediaPlayPause = onMediaPlayPause,
                    onMediaNext = onMediaNext,
                    onMediaPrev = onMediaPrev,
                    onMediaSeekTo = onMediaSeekTo,
                    onMediaToggleShuffle = onMediaToggleShuffle,
                    onMediaCycleRepeat = onMediaCycleRepeat,
                    onMediaSkipQueueItem = onMediaSkipQueueItem,
                    onLocalTogglePlayPause = onLocalTogglePlayPause,
                    onLocalNext = onLocalNext,
                    onLocalPrev = onLocalPrev,
                    onRequestLyrics = onRequestLyrics,
                    onOpenExpandedMedia = onOpenExpandedMedia,
                    onDropHazardPin = onDropHazardPin,
                    onFindFuelStops = onFindFuelStops,
                    onTriggerVoice = onTriggerVoice,
                    onShareBeacon = onShareBeacon,
                    onTriggerSos = onTriggerSos,
                    modifier = Modifier.weight(0.27f).fillMaxHeight(),
                )
            }

            HorizonBottomBar(
                palette = pal,
                brightness = if (prefs.screenBrightness < 0f) 0.75f else prefs.screenBrightness,
                isRouteActive = telemetry.isRouteActive,
                onBrightnessChange = onBrightnessChange,
                onOpenLibrary = { activeModal = HorizonModal.LIBRARY },
                onOpenGarage = { activeModal = HorizonModal.GARAGE },
                onOpenSettings = { activeModal = HorizonModal.SETTINGS },
                onEndOrSwitch = { if (telemetry.isRouteActive) onEndRoute() else onSwitchToLiquidGlass() },
                onToggleDaylight = onToggleDaylight,
                onSwitchToLiquidGlass = onSwitchToLiquidGlass,
            )
        }

        // Weather Corridor Popover anchored below the Top Bar
        AnimatedVisibility(
            visible = showWeatherPopover && activeModal == HorizonModal.NONE,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 48.dp),
        ) {
            HorizonWeatherPopover(
                telemetry = telemetry,
                routeWeatherAlert = routeWeatherAlert,
                palette = pal,
                onDismissAlert = onDismissRouteWeather,
                onClose = { showWeatherPopover = false },
            )
        }

        // Wireframe Incoming/Ongoing Call Popup OR Notification Toast (mirrors Liquid Glass popups)
        AnimatedVisibility(
            visible = incomingCall != null || activeNotification != null,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 46.dp, start = 16.dp, end = 16.dp),
        ) {
            when {
                incomingCall != null -> HorizonCallPopupBanner(
                    call = incomingCall,
                    palette = pal,
                    onAnswer = onAnswerCall,
                    onDecline = onDeclineCall,
                )
                activeNotification != null -> HorizonNotificationToastBanner(
                    toast = activeNotification,
                    palette = pal,
                    onOpen = onOpenNotification,
                    onDismiss = onDismissNotification,
                )
            }
        }

        // Dedicated Blueprint Settings Screen
        AnimatedVisibility(visible = activeModal == HorizonModal.SETTINGS, enter = fadeIn(tween(200)), exit = fadeOut(tween(160))) {
            HorizonSettingsOverlay(
                prefs = prefs,
                activeRoute = activeRoute,
                palette = pal,
                onSwitchToLiquidGlass = { activeModal = HorizonModal.NONE; onSwitchToLiquidGlass() },
                onToggleDaylight = onToggleDaylight,
                onToggleAutoDaylight = onToggleAutoDaylight,
                onToggleFlip = onToggleFlip,
                onSelectAccent = onSelectAccent,
                onBrightnessChange = onBrightnessChange,
                onSelectMapStyle = onSelectMapStyle,
                onToggleOrientation = onToggleOrientation,
                onSelectSpeedLimit = onSelectSpeedLimit,
                onToggleAutoSpeedLimit = onToggleAutoSpeedLimit,
                onToggleTraffic = onToggleTraffic,
                onToggleRoadAlerts = onToggleRoadAlerts,
                onToggleAutoPauseRide = onToggleAutoPauseRide,
                onSelectDuckingMode = onSelectDuckingMode,
                onTtsVolumeChange = onTtsVolumeChange,
                onMusicDuckChange = onMusicDuckChange,
                onTtsSpeechRateChange = onTtsSpeechRateChange,
                onToggleNavMute = onToggleNavMute,
                onToggleBtAutoResume = onToggleBtAutoResume,
                onToggleSmartMood = onToggleSmartMood,
                onToggleSpeedAdaptiveVol = onToggleSpeedAdaptiveVol,
                onSelectLyricsAnimationStyle = onSelectLyricsAnimationStyle,
                onSelectLyricsFontSize = onSelectLyricsFontSize,
                onToggleWatchVibe = onToggleWatchVibe,
                onToggleObdSync = onToggleObdSync,
                onToggleMovingLockout = onToggleMovingLockout,
                onSelectThermalChime = onSelectThermalChime,
                onSelectHydrationMins = onSelectHydrationMins,
                onTestNavChime = onTestNavChime,
                onTestOverspeedAlert = onTestOverspeedAlert,
                onTestCall = onTestCall,
                onTestNotification = onTestNotification,
                onCheckUpdates = onCheckUpdates,
                onOpenOledHud = onOpenOledHud,
                onOpenFeedback = onOpenFeedback,
                onTriggerTestSos = onTriggerTestSosFromHorizon(onTriggerSos) { activeModal = HorizonModal.NONE },
                onResetSettings = onResetSettings,
                onClose = { activeModal = HorizonModal.NONE },
            )
        }

        // Wireframe Garage & Rides Overlay
        AnimatedVisibility(visible = activeModal == HorizonModal.GARAGE, enter = fadeIn(tween(200)), exit = fadeOut(tween(160))) {
            HorizonGarageOverlay(
                activeBike = activeBike,
                rides = rides,
                fuelLogs = fuelLogs,
                liveStats = liveStats,
                coveredKm = telemetry.coveredKm,
                isRideRecording = isRideRecording,
                palette = pal,
                onToggleRideRecording = onToggleRideRecording,
                onExportRideGpx = onExportRideGpx,
                onDeleteRide = onDeleteRide,
                onOpenFullGarage = onOpenFullGarage,
                onClose = { activeModal = HorizonModal.NONE },
            )
        }

        // Wireframe Media Library Overlay
        AnimatedVisibility(visible = activeModal == HorizonModal.LIBRARY, enter = fadeIn(tween(200)), exit = fadeOut(tween(160))) {
            val useLocal = localPlayerState.isPlaying || (localPlayerState.currentTrack != null && !media.isPlaying)
            HorizonLibraryOverlay(
                media = media,
                localPlayer = localPlayerState,
                prefs = prefs,
                palette = pal,
                onPlayPause = if (useLocal) onLocalTogglePlayPause else onMediaPlayPause,
                onNext = if (useLocal) onLocalNext else onMediaNext,
                onPrev = if (useLocal) onLocalPrev else onMediaPrev,
                onToggleSmartMood = onToggleSmartMood,
                onToggleSpeedAdaptiveVol = onToggleSpeedAdaptiveVol,
                onToggleBtAutoResume = onToggleBtAutoResume,
                onOpenFullLibrary = onOpenFullLibrary,
                onNotify = onNotify,
                onClose = { activeModal = HorizonModal.NONE },
            )
        }
    }
}

private fun onTriggerTestSosFromHorizon(trigger: () -> Unit, dismissModal: () -> Unit): () -> Unit = {
    dismissModal()
    trigger()
}

@Composable
private fun HorizonTopBar(
    palette: HorizonPalette,
    gaugeMode: Boolean,
    nowMs: Long,
    telemetry: CockpitTelemetryState,
    hasWeatherAlert: Boolean,
    speedLimitKmh: Int,
    navVoiceMuted: Boolean,
    isOverspeed: Boolean,
    onSelectGaugeMode: (Boolean) -> Unit,
    onToggleWeather: () -> Unit,
    onCycleSpeedLimit: () -> Unit,
    onToggleNavMute: () -> Unit,
) {
    val clockText = remember(nowMs) { SimpleDateFormat("HH:mm", Locale.US).format(Date(nowMs)) }
    val compassText = remember(telemetry.bearingDeg) {
        val dirs = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        dirs[((((telemetry.bearingDeg % 360f) + 360f) % 360f + 22.5f) / 45f).toInt() % 8]
    }
    Row(
        modifier = Modifier.fillMaxWidth().height(34.dp).padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.clip(CircleShape).background(palette.panel).border(1.dp, palette.line.copy(alpha = 0.78f), CircleShape).padding(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(true to "GAUGE", false to "DIGITAL").forEach { (isGauge, label) ->
                val active = gaugeMode == isGauge
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (active) palette.line.copy(alpha = if (palette.isDay) 0.16f else 0.24f) else Color.Transparent)
                        .clickable { onSelectGaugeMode(isGauge) }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, color = if (active) palette.ink else palette.ink.copy(alpha = 0.56f), fontSize = 9.5.sp, fontWeight = if (active) FontWeight.Black else FontWeight.SemiBold, letterSpacing = 0.8.sp)
                }
            }
        }

        Row(
            modifier = Modifier
                .weight(1f, fill = false)
                .padding(horizontal = 6.dp)
                .clip(CircleShape)
                .background(palette.panel)
                .border(0.9.dp, palette.line.copy(alpha = 0.48f), CircleShape)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 11.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(clockText, color = palette.ink, fontSize = 10.5.sp, fontWeight = FontWeight.Black, style = HorizonTnum)
            Text(compassText, color = palette.ink.copy(alpha = 0.78f), fontSize = 9.5.sp, fontWeight = FontWeight.Black)
            Text(if (telemetry.gpsLocked) "GPS: LOCK" else "GPS: SRCH", color = if (telemetry.gpsLocked) palette.ok else palette.warn, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
            // Compact Weather & Altitude Pill (tap for route weather corridor popover)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable(onClick = onToggleWeather)
                    .padding(horizontal = 3.dp, vertical = 1.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(Icons.Rounded.Cloud, null, tint = if (hasWeatherAlert) palette.warn else palette.ink.copy(alpha = 0.82f), modifier = Modifier.size(11.dp))
                Text("${telemetry.weatherText} • ${telemetry.altitudeM}m", color = if (hasWeatherAlert) palette.warn else palette.ink.copy(alpha = 0.88f), fontSize = 9.5.sp, fontWeight = FontWeight.Bold, style = HorizonTnum)
            }
            Text("LIM:$speedLimitKmh", color = if (isOverspeed) palette.danger else palette.ink.copy(alpha = 0.88f), fontSize = 9.5.sp, fontWeight = FontWeight.Bold, style = HorizonTnum, modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable(onClick = onCycleSpeedLimit).padding(horizontal = 2.dp))
            Text(if (navVoiceMuted) "MUTE" else "AUDIO", color = if (navVoiceMuted) palette.warn else palette.ink.copy(alpha = 0.88f), fontSize = 9.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable(onClick = onToggleNavMute).padding(horizontal = 2.dp))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
            if (telemetry.deviceTempC > 0f) {
                val tempCol = when {
                    telemetry.deviceTempC >= 42f -> palette.danger
                    telemetry.deviceTempC >= 38f -> palette.warn
                    else -> palette.ink.copy(alpha = 0.90f)
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.panel)
                        .border(0.8.dp, tempCol.copy(alpha = 0.48f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(Icons.Rounded.DeviceThermostat, contentDescription = "Phone temp", tint = tempCol, modifier = Modifier.size(11.dp))
                    Text("${telemetry.deviceTempC.toInt()}°C", color = tempCol, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, style = HorizonTnum)
                }
            }
            Icon(if (telemetry.hasCellular) Icons.Rounded.Wifi else Icons.Rounded.WifiOff, null, tint = if (telemetry.hasCellular) palette.ink else palette.warn, modifier = Modifier.size(14.dp))
            Icon(if (telemetry.hasCellular) Icons.Rounded.SignalCellular4Bar else Icons.Rounded.SignalCellularOff, null, tint = if (telemetry.hasCellular) palette.ink else palette.warn, modifier = Modifier.size(14.dp))
            val lowBatt = telemetry.batteryPct <= 20
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Icon(if (lowBatt) Icons.Rounded.BatteryAlert else Icons.Rounded.BatteryFull, null, tint = if (lowBatt) palette.danger else palette.ink, modifier = Modifier.size(15.dp))
                Text("${telemetry.batteryPct}%", color = if (lowBatt) palette.danger else palette.ink, fontSize = 10.sp, fontWeight = FontWeight.Bold, style = HorizonTnum)
            }
        }
    }
}

@Composable
private fun HorizonLeftSpeedColumn(
    palette: HorizonPalette,
    gaugeMode: Boolean,
    speedKmh: Float,
    leanDeg: Float,
    peakLeanLeftDeg: Float,
    peakLeanRightDeg: Float,
    limitKmh: Int,
    isOverspeed: Boolean,
    liveStats: LiveRideStats,
    tripKm: Double,
    odoKm: Double,
    onResetPeakLean: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val flashAlpha = if (isOverspeed) {
        val inf = rememberInfiniteTransition(label = "hOverspeedFlash")
        val v by inf.animateFloat(0.28f, 0.95f, infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "hFlashA")
        v
    } else 0f

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth().padding(2.dp), contentAlignment = Alignment.Center) {
            val availW = maxWidth
            val availH = maxHeight
            AnimatedContent(
                targetState = gaugeMode,
                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
                label = "horizonSpeedMode",
            ) { isGauge ->
                if (isGauge) {
                    val gaugeSize = minOf(availW, availH) * 0.96f
                    WireframeSpeedometerGauge(palette, speedKmh, leanDeg, peakLeanLeftDeg, peakLeanRightDeg, limitKmh, isOverspeed, flashAlpha, onResetPeakLean, Modifier.size(gaugeSize))
                } else {
                    Box(modifier = Modifier.width(availW), contentAlignment = Alignment.Center) {
                        WireframeDigitalSpeed(palette, speedKmh, leanDeg, peakLeanLeftDeg, peakLeanRightDeg, limitKmh, isOverspeed, flashAlpha, onResetPeakLean)
                    }
                }
            }
        }
        Box(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(palette.panel).border(1.dp, palette.line.copy(alpha = 0.72f), RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    SchematicStatPair("Top Spd", "${liveStats.maxSpeedKmh.toInt()}", palette)
                    SchematicStatPair("Avg Spd", "${liveStats.avgSpeedKmh.toInt()}", palette)
                }
                Box(modifier = Modifier.padding(horizontal = 8.dp).width(1.dp).height(34.dp).background(palette.lineSoft))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    SchematicStatPair("Trip", String.format(Locale.US, "%.1f km", tripKm), palette)
                    SchematicStatPair("Odo", String.format(Locale.US, "%.0f km", odoKm), palette)
                }
            }
        }
    }
}

@Composable
private fun WireframeSpeedometerGauge(
    palette: HorizonPalette,
    speedKmh: Float,
    leanDeg: Float,
    peakLeftDeg: Float,
    peakRightDeg: Float,
    limitKmh: Int,
    isOverspeed: Boolean,
    flashAlpha: Float,
    onResetPeakLean: () -> Unit,
    modifier: Modifier,
) {
    val maxScale = (limitKmh * 1.6f).coerceAtLeast(120f)
    val animFrac by animateFloatAsState((speedKmh / maxScale).coerceIn(0f, 1f), tween(260, easing = FastOutSlowInEasing), label = "hSweep")
    val animLean by animateFloatAsState((leanDeg / 45f).coerceIn(-1f, 1f), tween(140, easing = FastOutSlowInEasing), label = "hGaugeLean")
    val limitFrac = (limitKmh / maxScale).coerceIn(0f, 1f)
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val radius = size.minDimension * 0.45f
            val startDeg = 150f
            val sweepTotal = 240f
            drawCircle(palette.disc, radius * 1.02f, Offset(cx, cy))
            if (isOverspeed) drawCircle(palette.danger.copy(alpha = flashAlpha), radius * 1.04f, Offset(cx, cy), style = Stroke(3.2.dp.toPx()))
            drawArc(palette.line.copy(alpha = 0.85f), startDeg, sweepTotal, false, Offset(cx - radius, cy - radius), Size(radius * 2f, radius * 2f), style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round))
            drawCircle(palette.line.copy(alpha = 0.62f), radius * 0.72f, Offset(cx, cy), style = Stroke(1.3.dp.toPx()))

            // Dual cornering lean arc along the bottom opening (90° = upright center)
            val leanR = radius * 0.90f
            drawArc(palette.lineDim, 45f, 90f, false, Offset(cx - leanR, cy - leanR), Size(leanR * 2f, leanR * 2f), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
            val leanSweep = animLean * 44f
            if (abs(leanSweep) > 0.8f) {
                val leanCol = when { abs(leanDeg) >= 30f -> palette.danger; abs(leanDeg) >= 12f -> palette.warn; else -> palette.ok }
                drawArc(leanCol, 90f, leanSweep, false, Offset(cx - leanR, cy - leanR), Size(leanR * 2f, leanR * 2f), style = Stroke(3.6.dp.toPx(), cap = StrokeCap.Round))
            }
            // Peak Left / Right Lean Marker Ticks
            val peakLRad = Math.toRadians((90.0 + (peakLeftDeg.coerceIn(0f, 45f) / 45.0) * 44.0))
            val peakRRad = Math.toRadians((90.0 - (peakRightDeg.coerceIn(0f, 45f) / 45.0) * 44.0))
            if (peakLeftDeg > 3f) drawCircle(palette.warn, 2.8.dp.toPx(), Offset(cx + cos(peakLRad).toFloat() * leanR, cy + sin(peakLRad).toFloat() * leanR))
            if (peakRightDeg > 3f) drawCircle(palette.warn, 2.8.dp.toPx(), Offset(cx + cos(peakRRad).toFloat() * leanR, cy + sin(peakRRad).toFloat() * leanR))

            for (i in 0..60) {
                val frac = i / 60f
                val rad = Math.toRadians((startDeg + frac * sweepTotal).toDouble())
                val major = i % 10 == 0
                val innerR = radius * (if (major) 0.81f else 0.86f)
                val lit = frac <= animFrac
                drawLine(
                    when { lit && isOverspeed -> palette.danger; lit -> palette.ink; else -> palette.line.copy(alpha = 0.30f) },
                    Offset(cx + cos(rad).toFloat() * innerR, cy + sin(rad).toFloat() * innerR),
                    Offset(cx + cos(rad).toFloat() * radius * 0.96f, cy + sin(rad).toFloat() * radius * 0.96f),
                    if (major) 2.dp.toPx() else 1.1.dp.toPx(),
                    StrokeCap.Round,
                )
            }
            val limRad = Math.toRadians((startDeg + limitFrac * sweepTotal).toDouble())
            drawLine(palette.warn, Offset(cx + cos(limRad).toFloat() * radius * 0.76f, cy + sin(limRad).toFloat() * radius * 0.76f), Offset(cx + cos(limRad).toFloat() * radius, cy + sin(limRad).toFloat() * radius), 2.6.dp.toPx(), StrokeCap.Round)
            if (animFrac > 0.01f) {
                drawArc(if (isOverspeed) palette.danger else palette.ink, startDeg, sweepTotal * animFrac, false, Offset(cx - radius * 0.98f, cy - radius * 0.98f), Size(radius * 1.96f, radius * 1.96f), style = Stroke(2.6.dp.toPx(), cap = StrokeCap.Round))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${speedKmh.toInt()}", color = if (isOverspeed) palette.danger else palette.ink, fontSize = 42.sp, fontWeight = FontWeight.Black, style = HorizonTnum, lineHeight = 42.sp)
            Text("km/h", color = palette.ink.copy(alpha = 0.75f), fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Text(
                "L ${peakLeftDeg.toInt()}° • R ${peakRightDeg.toInt()}°",
                color = palette.warn.copy(alpha = 0.92f),
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Black,
                style = HorizonTnum,
                modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable(onClick = onResetPeakLean).padding(horizontal = 4.dp, vertical = 1.dp),
            )
        }
    }
}

@Composable
private fun WireframeDigitalSpeed(
    palette: HorizonPalette,
    speedKmh: Float,
    leanDeg: Float,
    peakLeftDeg: Float,
    peakRightDeg: Float,
    limitKmh: Int,
    isOverspeed: Boolean,
    flashAlpha: Float,
    onResetPeakLean: () -> Unit,
) {
    val animLean by animateFloatAsState((leanDeg / 45f).coerceIn(-1f, 1f), tween(140, easing = FastOutSlowInEasing), label = "hLean")
    val borderCol = if (isOverspeed) palette.danger.copy(alpha = flashAlpha.coerceAtLeast(0.45f)) else palette.line.copy(alpha = 0.80f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.panel)
            .border(if (isOverspeed) 2.2.dp else 1.2.dp, borderCol, RoundedCornerShape(16.dp))
            .clickable(onClick = onResetPeakLean)
            .padding(vertical = 18.dp, horizontal = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("${speedKmh.toInt()}", color = if (isOverspeed) palette.danger else palette.ink, fontSize = 62.sp, fontWeight = FontWeight.Black, style = HorizonTnum, lineHeight = 62.sp)
        Text("KM/H", color = palette.ink.copy(alpha = 0.75f), fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.6.sp)
        Canvas(modifier = Modifier.fillMaxWidth(0.86f).height(8.dp)) {
            val midX = size.width / 2f
            val midY = size.height / 2f
            drawLine(palette.lineDim, Offset(0f, midY), Offset(size.width, midY), 3.dp.toPx(), StrokeCap.Round)
            drawLine(palette.line, Offset(midX, 0f), Offset(midX, size.height), 1.4.dp.toPx(), StrokeCap.Round)
            val tipX = midX + animLean * (size.width * 0.48f)
            val lc = when { abs(leanDeg) >= 30f -> palette.danger; abs(leanDeg) >= 12f -> palette.warn; else -> palette.ink }
            drawLine(lc, Offset(midX, midY), Offset(tipX, midY), 3.8.dp.toPx(), StrokeCap.Round)
            drawCircle(lc, 3.6.dp.toPx(), Offset(tipX, midY))
        }
        Text("PK ${peakLeftDeg.toInt()}°/${peakRightDeg.toInt()}° • LIM $limitKmh", color = palette.ink.copy(alpha = 0.74f), fontSize = 9.sp, fontWeight = FontWeight.Bold, style = HorizonTnum)
    }
}

@Composable
private fun HorizonCenterNavStage(
    palette: HorizonPalette,
    prefs: UserPrefs,
    telemetry: CockpitTelemetryState,
    activeAlert: CockpitAlert?,
    routeWeatherAlert: RouteWeatherAlert?,
    activeRoute: RouteResult?,
    routeProgressIndex: Int,
    elevationProfile: RouteElevationProfile?,
    hazardPins: List<HazardPinEntity>,
    memoPins: List<VoiceMemoEntity>,
    parkingPin: ParkingPinEntity?,
    isOverspeed: Boolean,
    showStepsDrawer: Boolean,
    showCachePopover: Boolean,
    showPinManager: Boolean,
    onToggleSteps: () -> Unit,
    onToggleCache: () -> Unit,
    onTogglePinManager: () -> Unit,
    onCloseSteps: () -> Unit,
    onCloseCache: () -> Unit,
    onClosePinManager: () -> Unit,
    onDeleteHazardPin: (Long) -> Unit,
    onDeleteVoiceMemoPin: (Long) -> Unit,
    onClearParkingPin: () -> Unit,
    onClearAllPins: () -> Unit,
    onRecenter: () -> Unit,
    onSelectMapStyle: (MapStyleOption) -> Unit,
    onToggleTraffic: () -> Unit,
    onToggleOrientation: () -> Unit,
    onCycleSpeedLimit: () -> Unit,
    onDismissAlert: () -> Unit,
    onDismissRouteWeather: () -> Unit,
    onOpenRouteLauncher: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val routeProgFrac = if (activeRoute != null && activeRoute.coordinates.size >= 2) {
        (routeProgressIndex.toFloat() / activeRoute.coordinates.lastIndex).coerceIn(0f, 1f)
    } else 0f
    val nextTurnDistM = remember(activeRoute, routeProgressIndex) {
        findNextRouteTurnHint(activeRoute, routeProgressIndex)?.first
    }
    val bannerSpec: HorizonAlertSpec? = when {
        activeAlert != null -> HorizonAlertSpec(
            title = activeAlert.title.uppercase(Locale.US),
            detail = activeAlert.message.takeIf { it.isNotBlank() },
            accent = when (activeAlert.severity) {
                AlertSeverity.DANGER -> palette.danger
                AlertSeverity.SUCCESS -> palette.ok
                AlertSeverity.INFO -> Color(0xFF38BDF8)
                AlertSeverity.WARNING -> palette.warn
            },
            icon = when (activeAlert.severity) {
                AlertSeverity.DANGER -> Icons.Rounded.ErrorOutline
                AlertSeverity.SUCCESS -> Icons.Rounded.CheckCircle
                AlertSeverity.INFO -> Icons.Rounded.Info
                AlertSeverity.WARNING -> Icons.Rounded.Warning
            },
            onClick = onDismissAlert,
        )
        routeWeatherAlert != null -> HorizonAlertSpec(
            title = routeWeatherAlert.title.uppercase(Locale.US),
            detail = routeWeatherAlert.checkpointLabel,
            accent = palette.warn,
            icon = Icons.Rounded.Cloud,
            onClick = onDismissRouteWeather,
        )
        isOverspeed -> HorizonAlertSpec(
            title = "SPEED LIMIT ${prefs.overspeedLimitKmh} KM/H",
            detail = "Slow down",
            accent = palette.danger,
            icon = Icons.Rounded.ErrorOutline,
            onClick = onCycleSpeedLimit,
        )
        else -> null
    }
    // Read animated pulse strictly in Draw phase so HorizonCenterNavStage never recomposes at 60 FPS
    val pulseState = if (telemetry.isRouteActive) {
        val inf = rememberInfiniteTransition(label = "hRoutePulse")
        inf.animateFloat(0f, 1f, infiniteRepeatable(tween(2200, easing = LinearEasing)), label = "hPulseX")
    } else null

    Box(modifier = modifier) {
        // Next-Turn Directional Edge Sweep inside the Horizon center map stage (within 120m of turn)
        if (telemetry.isRouteActive) {
            MapNextTurnEdgeSweep(
                turnDirectionText = telemetry.nextTurnStreet,
                turnDistMeters = nextTurnDistM,
                accentColor = palette.warn,
                isHorizonStyle = true,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
            val turnIcon = resolveCockpitTurnIcon(telemetry.nextTurnStreet, telemetry.isRouteActive)
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.96f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.panel)
                    .border(1.2.dp, palette.line.copy(alpha = 0.85f), RoundedCornerShape(12.dp))
                    .clickable { if (activeRoute != null && activeRoute.steps.isNotEmpty()) onToggleSteps() else onOpenRouteLauncher() },
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(turnIcon, null, tint = palette.ink, modifier = Modifier.size(28.dp))
                    Text(if (telemetry.isRouteActive) telemetry.nextTurnText.ifBlank { "--" } else "FREE", color = palette.ink, fontSize = 18.sp, fontWeight = FontWeight.Black, style = HorizonTnum)
                    Box(modifier = Modifier.width(1.dp).height(26.dp).background(palette.line.copy(alpha = 0.55f)))
                    Text(
                        if (telemetry.isRouteActive) telemetry.nextTurnStreet.ifBlank { activeRoute?.destinationLabel ?: "Proceed on route" } else "Tap to set destination or GPX",
                        color = palette.ink, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                    )
                }
                if (telemetry.isRouteActive) {
                    Canvas(modifier = Modifier.fillMaxWidth().height(3.dp)) {
                        drawRect(palette.lineDim, size = size)
                        val fillW = size.width * routeProgFrac.coerceIn(0.03f, 1f)
                        drawRect(palette.ok, size = Size(fillW, size.height))
                        val p = pulseState?.value ?: 0f
                        drawCircle(palette.ink, radius = 3.2.dp.toPx(), center = Offset(fillW * p, size.height / 2f))
                    }
                }
            }
            if (prefs.mapCompassRoseEnabled) {
                MapHorizonCompassTape(
                    bearingDeg = telemetry.bearingDeg,
                    accentColor = palette.warn,
                    isHorizonStyle = true,
                    isDaylight = palette.isDay,
                    modifier = Modifier.padding(top = 5.dp),
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (bannerSpec != null) HorizonAlertBanner(bannerSpec, palette)
                if (activeRoute != null && telemetry.isRouteActive) {
                    val remainMins = remember(telemetry.distLeftKm, activeRoute) {
                        val ratio = if (activeRoute.distanceKm > 0.1) (telemetry.distLeftKm / activeRoute.distanceKm).coerceIn(0.0, 1.0) else 0.0
                        (activeRoute.durationMinutes * ratio).toInt().coerceAtLeast(1)
                    }
                    MapArrivalEtaPill(
                        remainingKm = telemetry.distLeftKm,
                        durationMinutes = remainMins,
                        trafficDelayMinutes = activeRoute.trafficDelayMinutes,
                        accentColor = palette.warn,
                        isHorizonStyle = true,
                        isDaylight = palette.isDay,
                        modifier = Modifier.clickable(onClick = onOpenRouteLauncher),
                    )
                    if (elevationProfile != null) {
                        HorizonElevationMiniSpark(elevationProfile, routeProgFrac, palette)
                    }
                } else {
                    Row(
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(palette.panel).border(1.dp, palette.line.copy(alpha = 0.78f), RoundedCornerShape(10.dp)).clickable(onClick = onOpenRouteLauncher).padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(Icons.Rounded.Flag, null, tint = palette.ink, modifier = Modifier.size(12.dp))
                            Text(String.format(Locale.US, "%.1f km", telemetry.coveredKm), color = palette.ink, fontSize = 10.sp, fontWeight = FontWeight.Bold, style = HorizonTnum)
                        }
                        Text("|", color = palette.lineSoft, fontSize = 10.sp)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(Icons.Rounded.HourglassBottom, null, tint = palette.ink, modifier = Modifier.size(12.dp))
                            Text("FREE", color = palette.ink, fontSize = 10.sp, fontWeight = FontWeight.Bold, style = HorizonTnum)
                        }
                        Text("|", color = palette.lineSoft, fontSize = 10.sp)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(Icons.Rounded.Schedule, null, tint = palette.ink, modifier = Modifier.size(12.dp))
                            Text("${telemetry.altitudeM}m", color = palette.ink, fontSize = 10.sp, fontWeight = FontWeight.Bold, style = HorizonTnum)
                        }
                        if (elevationProfile != null) {
                            Text("|", color = palette.lineSoft, fontSize = 10.sp)
                            HorizonElevationMiniSpark(elevationProfile, routeProgFrac, palette)
                        }
                    }
                }
            }
        }
        AnimatedVisibility(visible = showStepsDrawer && activeRoute != null && activeRoute.steps.isNotEmpty(), enter = fadeIn(tween(180)), exit = fadeOut(tween(140)), modifier = Modifier.align(Alignment.TopCenter).padding(top = 60.dp)) {
            activeRoute?.let { HorizonStepsDrawer(it, palette, onOpenRouteLauncher, onCloseSteps) }
        }
        val totalPins = hazardPins.size + memoPins.size + (if (parkingPin != null) 1 else 0)
        AnimatedVisibility(visible = showCachePopover, enter = fadeIn(tween(180)), exit = fadeOut(tween(140)), modifier = Modifier.align(Alignment.CenterEnd).padding(end = 42.dp)) {
            HorizonOfflineCacheCard(palette, prefs.mapStyle, activeRoute, onCloseCache)
        }
        AnimatedVisibility(visible = showPinManager, enter = fadeIn(tween(180)), exit = fadeOut(tween(140)), modifier = Modifier.align(Alignment.CenterEnd).padding(end = 42.dp)) {
            HorizonPinManagerPopover(
                hazardPins = hazardPins,
                memoPins = memoPins,
                parkingPin = parkingPin,
                palette = palette,
                onDeleteHazardPin = onDeleteHazardPin,
                onDeleteVoiceMemoPin = onDeleteVoiceMemoPin,
                onClearParkingPin = onClearParkingPin,
                onClearAllPins = onClearAllPins,
                onClose = onClosePinManager,
            )
        }
        Column(modifier = Modifier.align(Alignment.CenterEnd).padding(end = 2.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            MapDockIconButton(Icons.Rounded.MyLocation, "Recenter", false, palette, onRecenter)
            MapDockIconButton(Icons.Rounded.Layers, "Style", false, palette) {
                val list = MapStyleOption.entries
                onSelectMapStyle(list[(list.indexOf(prefs.mapStyle) + 1) % list.size])
            }
            MapDockIconButton(Icons.Rounded.Traffic, "Traffic", prefs.trafficOverlayEnabled, palette, onToggleTraffic)
            MapDockIconButton(Icons.Rounded.Explore, "Orient", prefs.mapOrientation == MapOrientationMode.NORTH, palette, onToggleOrientation)
            MapDockIconButton(Icons.Rounded.CloudDownload, "Offline Cache", showCachePopover, palette, onToggleCache)
            Box {
                MapDockIconButton(Icons.Rounded.PushPin, "Pins", showPinManager, palette, onTogglePinManager)
                if (totalPins > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(13.dp)
                            .clip(CircleShape)
                            .background(palette.danger),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(totalPins.coerceAtMost(9).toString(), color = Color.White, fontSize = 7.5.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}

@Composable
private fun HorizonBottomBar(
    palette: HorizonPalette,
    brightness: Float,
    isRouteActive: Boolean,
    onBrightnessChange: (Float) -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenGarage: () -> Unit,
    onOpenSettings: () -> Unit,
    onEndOrSwitch: () -> Unit,
    onToggleDaylight: () -> Unit,
    onSwitchToLiquidGlass: () -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth().height(34.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(palette.panel)
                .border(1.dp, palette.line.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Minimal Night Dimmer Slider
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.width(82.dp)) {
                Icon(Icons.Rounded.BrightnessMedium, "Dimmer", tint = palette.ink.copy(alpha = 0.78f), modifier = Modifier.size(13.dp))
                Slider(
                    value = brightness.coerceIn(0.10f, 1.0f),
                    onValueChange = { onBrightnessChange(it.coerceIn(0.10f, 1.0f)) },
                    modifier = Modifier.weight(1f).height(18.dp),
                    colors = SliderDefaults.colors(thumbColor = palette.ink, activeTrackColor = palette.ink, inactiveTrackColor = palette.lineDim),
                )
            }
            BottomActionChip("LIB", palette, onOpenLibrary)
            BottomActionChip("RIDES", palette, onOpenGarage)
            BottomActionChip("SETTINGS", palette, onOpenSettings)
            if (isRouteActive) {
                BottomActionChip("END RIDE", palette, onEndOrSwitch)
            }
            BottomActionChip(if (palette.isDay) "DAY" else "NIGHT", palette, onToggleDaylight)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(palette.line.copy(alpha = if (palette.isDay) 0.14f else 0.18f))
                    .border(1.dp, palette.line.copy(alpha = 0.72f), RoundedCornerShape(5.dp))
                    .clickable(onClick = onSwitchToLiquidGlass)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) { Text("GLASS ⇄", color = palette.ink, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp) }
        }
    }
}

@Composable
private fun HorizonPinManagerPopover(
    hazardPins: List<HazardPinEntity>,
    memoPins: List<VoiceMemoEntity>,
    parkingPin: ParkingPinEntity?,
    palette: HorizonPalette,
    onDeleteHazardPin: (Long) -> Unit,
    onDeleteVoiceMemoPin: (Long) -> Unit,
    onClearParkingPin: () -> Unit,
    onClearAllPins: () -> Unit,
    onClose: () -> Unit,
) {
    val total = hazardPins.size + memoPins.size + (if (parkingPin != null) 1 else 0)
    Column(
        modifier = Modifier
            .width(236.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.panel.copy(alpha = 0.96f))
            .border(1.dp, palette.line.copy(alpha = 0.85f), RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("SAVED PINS ($total)", color = palette.ink, fontSize = 9.5.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (total > 0) {
                    Text("Clear All", color = palette.danger, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onClearAllPins))
                }
                Icon(Icons.Rounded.Close, "Close pins", tint = palette.ink, modifier = Modifier.size(14.dp).clickable(onClick = onClose))
            }
        }
        if (total == 0) {
            Text("No user pins yet. Tap Hazard or park after a ride.", color = palette.ink.copy(alpha = 0.65f), fontSize = 9.sp)
        } else {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (parkingPin != null) {
                    HorizonPinRow("PARKING", parkingPin.label.ifBlank { "Parked Bike" }, palette.ok, palette, onClearParkingPin)
                }
                hazardPins.take(6).forEach { h ->
                    HorizonPinRow("HAZARD", h.label.ifBlank { "Hazard Pin" }, palette.warn, palette) { onDeleteHazardPin(h.id) }
                }
                memoPins.take(6).forEach { m ->
                    HorizonPinRow("MEMO", m.note.ifBlank { "Voice Memo" }, Color(0xFF38BDF8), palette) { onDeleteVoiceMemoPin(m.id) }
                }
            }
        }
    }
}

@Composable
private fun HorizonPinRow(tag: String, label: String, tagColor: Color, palette: HorizonPalette, onDelete: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(7.dp))
            .border(0.75.dp, palette.line.copy(alpha = 0.35f), RoundedCornerShape(7.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(tag, color = tagColor, fontSize = 7.5.sp, fontWeight = FontWeight.Black)
        Text(label, color = palette.ink, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Icon(Icons.Rounded.Delete, "Delete pin", tint = palette.danger, modifier = Modifier.size(14.dp).clickable(onClick = onDelete))
    }
}

@Composable
private fun HorizonElevationMiniSpark(profile: RouteElevationProfile, progressFrac: Float, palette: HorizonPalette) {
    val path = remember { Path() }
    val span = (profile.peakM - profile.minM).coerceAtLeast(15f)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(modifier = Modifier.width(38.dp).height(12.dp)) {
            val pts = profile.samplesM
            val stepX = size.width / (pts.size - 1).coerceAtLeast(1)
            path.reset()
            pts.forEachIndexed { idx, alt ->
                val x = idx * stepX
                val norm = ((alt - profile.minM) / span).coerceIn(0f, 1f)
                val y = size.height - (norm * size.height * 0.85f)
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color = palette.ok, style = Stroke(1.3.dp.toPx(), cap = StrokeCap.Round))
            val dotIdx = (progressFrac * pts.lastIndex).toInt().coerceIn(0, pts.lastIndex)
            val dy = size.height - (((pts[dotIdx] - profile.minM) / span).coerceIn(0f, 1f) * size.height * 0.85f)
            drawCircle(palette.ink, 2.dp.toPx(), Offset(dotIdx * stepX, dy))
        }
        Text(String.format(Locale.US, "+%.0fm", profile.totalClimbM), color = palette.ok, fontSize = 8.5.sp, fontWeight = FontWeight.Black, style = HorizonTnum)
    }
}

@Composable
private fun HorizonStepsDrawer(route: RouteResult, palette: HorizonPalette, onChangeRoute: () -> Unit, onClose: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(0.90f).clip(RoundedCornerShape(12.dp)).background(palette.panel.copy(alpha = 0.96f)).border(1.1.dp, palette.line.copy(alpha = 0.85f), RoundedCornerShape(12.dp)).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("UPCOMING TURNS", color = palette.ink, fontSize = 9.5.sp, fontWeight = FontWeight.Black, letterSpacing = 0.9.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Change Route", color = palette.ok, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onClose(); onChangeRoute() })
                Icon(Icons.Rounded.Close, "Close", tint = palette.ink, modifier = Modifier.size(15.dp).clickable(onClick = onClose))
            }
        }
        Column(modifier = Modifier.height(140.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            route.steps.take(10).forEachIndexed { idx, step ->
                val d = if (step.distanceMeters >= 1000.0) String.format(Locale.US, "%.1f km", step.distanceMeters / 1000.0) else "${step.distanceMeters.toInt().coerceAtLeast(10)} m"
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).border(0.8.dp, if (idx == 0) palette.line else palette.lineDim, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Icon(resolveCockpitTurnIcon(step.instruction, true), null, tint = palette.ink, modifier = Modifier.size(14.dp))
                    Text(step.instruction, color = palette.ink, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(d, color = palette.ink.copy(alpha = 0.72f), fontSize = 9.5.sp, fontWeight = FontWeight.Bold, style = HorizonTnum)
                }
            }
        }
    }
}

@Composable
private fun HorizonOfflineCacheCard(palette: HorizonPalette, styleOption: MapStyleOption, activeRoute: RouteResult?, onClose: () -> Unit) {
    val context = LocalContext.current
    var summary by remember { mutableStateOf(OfflineCacheSummary()) }
    var statusMsg by remember { mutableStateOf("Checking cache...") }
    var refreshNonce by remember { mutableIntStateOf(0) }
    LaunchedEffect(refreshNonce) {
        OfflineRouteTileCache.listCachedRegions(context) { res ->
            summary = res
            statusMsg = if (res.regions.isEmpty()) "No cached routes yet" else "${res.regions.size} region(s) • ${OfflineRouteTileCache.formatBytes(res.totalSizeBytes)}"
        }
    }
    Column(
        modifier = Modifier.width(210.dp).clip(RoundedCornerShape(12.dp)).background(palette.panel.copy(alpha = 0.96f)).border(1.1.dp, palette.line.copy(alpha = 0.85f), RoundedCornerShape(12.dp)).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("OFFLINE MAP CACHE", color = palette.ink, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp)
            Icon(Icons.Rounded.Close, "Close", tint = palette.ink, modifier = Modifier.size(14.dp).clickable(onClick = onClose))
        }
        Text(statusMsg, color = palette.ink.copy(alpha = 0.82f), fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, style = HorizonTnum)
        Text("${summary.totalTiles} tiles cached", color = palette.ink.copy(alpha = 0.58f), fontSize = 8.5.sp, style = HorizonTnum)
        if (activeRoute != null && activeRoute.coordinates.size >= 2) {
            Box(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(7.dp)).background(palette.ok.copy(alpha = 0.18f)).border(0.9.dp, palette.ok.copy(alpha = 0.72f), RoundedCornerShape(7.dp)).clickable {
                    statusMsg = "Caching corridor..."
                    OfflineRouteTileCache.cacheRouteCorridor(context, activeRoute.coordinates, styleOption, activeRoute.destinationLabel) { msg -> statusMsg = msg; refreshNonce++ }
                }.padding(vertical = 5.dp),
                contentAlignment = Alignment.Center,
            ) { Text("PRE-DOWNLOAD ROUTE", color = palette.ink, fontSize = 8.5.sp, fontWeight = FontWeight.Black) }
        }
        Box(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(7.dp)).border(0.8.dp, palette.danger.copy(alpha = 0.72f), RoundedCornerShape(7.dp)).clickable {
                statusMsg = "Clearing..."
                OfflineRouteTileCache.clearAllRegions(context) { removed -> statusMsg = "Cleared $removed region(s)"; refreshNonce++ }
            }.padding(vertical = 5.dp),
            contentAlignment = Alignment.Center,
        ) { Text("CLEAR CACHE", color = palette.danger, fontSize = 8.5.sp, fontWeight = FontWeight.Black) }
    }
}

@Composable
private fun HorizonRightDeckColumn(
    palette: HorizonPalette,
    telemetry: CockpitTelemetryState,
    iceCard: IceCardEntity,
    media: MediaUiState,
    localPlayerState: LocalPlayerState,
    lyrics: LyricsResult,
    deckView: HorizonMediaView,
    onSelectDeckView: (HorizonMediaView) -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onMediaPrev: () -> Unit,
    onMediaSeekTo: (Long) -> Unit,
    onMediaToggleShuffle: () -> Unit,
    onMediaCycleRepeat: () -> Unit,
    onLocalTogglePlayPause: () -> Unit,
    onLocalNext: () -> Unit,
    onLocalPrev: () -> Unit,
    onRequestLyrics: (Boolean) -> Unit,
    onOpenExpandedMedia: () -> Unit,
    onDropHazardPin: () -> Unit,
    onFindFuelStops: () -> Unit,
    onTriggerVoice: () -> Unit,
    onShareBeacon: () -> Unit,
    onTriggerSos: () -> Unit,
    modifier: Modifier = Modifier,
    savedLyricsFxModeName: String = "MORPH_INFLATE",
    onMediaSkipQueueItem: (Long) -> Unit = {},
) {
    val context = LocalContext.current
    val useLocal = localPlayerState.isPlaying || (localPlayerState.currentTrack != null && !media.isPlaying)
    val effTitle = if (useLocal) localPlayerState.currentTrack?.title ?: media.title else media.title
    val effArtist = if (useLocal) localPlayerState.currentTrack?.artist ?: media.artist else media.artist
    val effPlaying = if (useLocal) localPlayerState.isPlaying else media.isPlaying
    val effPosMs = if (useLocal) localPlayerState.positionMs else media.positionMs
    val effDurMs = (if (useLocal) localPlayerState.durationMs else media.durationMs).coerceAtLeast(0L)
    val effPlayPause = if (useLocal) onLocalTogglePlayPause else onMediaPlayPause
    val effNext = if (useLocal) onLocalNext else onMediaNext
    val effPrev = if (useLocal) onLocalPrev else onMediaPrev
    val extraActions = LocalCockpitExtraActions.current
    val lyricsFxMode = remember(savedLyricsFxModeName) {
        runCatching { HorizonLyricsFxMode.valueOf(savedLyricsFxModeName) }.getOrDefault(HorizonLyricsFxMode.MORPH_INFLATE)
    }
    val accentColor = palette.warn
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    var gestureHint by remember { mutableStateOf<String?>(null) }
    var gestureHintNonce by remember { mutableIntStateOf(0) }
    var draggingSeek by remember { mutableStateOf(false) }
    var dragSeekFrac by remember { mutableFloatStateOf(0f) }

    val curPlayPause by rememberUpdatedState(effPlayPause)
    val curNext by rememberUpdatedState(effNext)
    val curPrev by rememberUpdatedState(effPrev)
    val curPlaying by rememberUpdatedState(effPlaying)
    val curOnSelectDeckView by rememberUpdatedState(onSelectDeckView)
    val curOnOpenExpanded by rememberUpdatedState(onOpenExpandedMedia)
    val curOnSeekTo by rememberUpdatedState(onMediaSeekTo)
    val curDurMs by rememberUpdatedState(effDurMs)

    fun flashGesture(label: String) {
        gestureHint = label
        gestureHintNonce++
    }
    fun stepVolume(up: Boolean) {
        val am = audioManager ?: return
        runCatching {
            am.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                if (up) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
                0,
            )
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            val pct = ((cur * 100f) / max).toInt().coerceIn(0, 100)
            flashGesture("VOL $pct%")
        }
    }

    LaunchedEffect(gestureHintNonce) {
        if (gestureHint != null) {
            delay(1_000L)
            gestureHint = null
        }
    }

    LaunchedEffect(deckView, effTitle, effArtist) {
        if (deckView == HorizonMediaView.LYRICS && effTitle.isNotBlank()) onRequestLyrics(false)
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(palette.panel).border(1.dp, palette.line.copy(alpha = 0.78f), RoundedCornerShape(14.dp)).padding(horizontal = 10.dp, vertical = 7.dp)) {
            if (deckView == HorizonMediaView.DECK) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val r = size.minDimension * 0.29f
                    val c = Offset(size.width * 0.5f, size.height * 0.42f)
                    drawCircle(palette.lineDim.copy(alpha = palette.lineDim.alpha * 0.75f), radius = r, center = c, style = Stroke(1.1.dp.toPx()))
                    drawCircle(palette.lineSoft.copy(alpha = palette.lineSoft.alpha * 0.65f), radius = r * 0.80f, center = c, style = Stroke(0.8.dp.toPx()))
                }
            }
            Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (useLocal) "LOCAL" else media.sourceLabel.ifBlank { "MEDIA" }.uppercase(Locale.US), color = palette.ink.copy(alpha = 0.62f), fontSize = 8.sp, fontWeight = FontWeight.Black, letterSpacing = 0.6.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (deckView == HorizonMediaView.LYRICS) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(accentColor.copy(alpha = 0.16f))
                                    .border(0.8.dp, accentColor.copy(alpha = 0.72f), RoundedCornerShape(999.dp))
                                    .clickable { extraActions.onSelectHorizonLyricsFxMode(lyricsFxMode.next().name) }
                                    .padding(horizontal = 5.dp, vertical = 2.dp),
                            ) {
                                Text(lyricsFxMode.shortLabel, color = accentColor, fontSize = 7.sp, fontWeight = FontWeight.Black, letterSpacing = 0.4.sp)
                            }
                        }
                        val outRoute = remember(telemetry.btDevices.size) { AudioOutputHelper.currentRoute(context) }
                        Icon(
                            Icons.Rounded.BluetoothAudio,
                            contentDescription = "Audio output: ${outRoute.label}",
                            tint = if (outRoute.isBluetooth) Color(0xFF38BDF8) else palette.ink.copy(alpha = 0.72f),
                            modifier = Modifier
                                .size(15.dp)
                                .clip(CircleShape)
                                .clickable { AudioOutputHelper.openOutputSwitcher(context) },
                        )
                        Box(modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(if (deckView == HorizonMediaView.LYRICS) palette.line.copy(alpha = 0.22f) else Color.Transparent).border(0.8.dp, palette.line.copy(alpha = if (deckView == HorizonMediaView.LYRICS) 0.9f else 0.42f), RoundedCornerShape(999.dp)).clickable { onSelectDeckView(if (deckView == HorizonMediaView.LYRICS) HorizonMediaView.DECK else HorizonMediaView.LYRICS) }.padding(horizontal = 6.dp, vertical = 2.dp)) {
                            Text("LYR", color = palette.ink, fontSize = 7.5.sp, fontWeight = FontWeight.Black)
                        }
                        Box(modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(if (deckView == HorizonMediaView.QUEUE) accentColor.copy(alpha = 0.22f) else Color.Transparent).border(0.8.dp, if (deckView == HorizonMediaView.QUEUE) accentColor else palette.line.copy(alpha = 0.42f), RoundedCornerShape(999.dp)).clickable { onSelectDeckView(if (deckView == HorizonMediaView.QUEUE) HorizonMediaView.DECK else HorizonMediaView.QUEUE) }.padding(horizontal = 6.dp, vertical = 2.dp)) {
                            Text(if (media.queue.isNotEmpty()) "Q:${media.queue.size}" else "Q", color = if (deckView == HorizonMediaView.QUEUE) accentColor else palette.ink, fontSize = 7.5.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
                when (deckView) {
                    HorizonMediaView.LYRICS -> {
                        HorizonMiniLyricsView(
                            lyrics = lyrics,
                            positionMs = effPosMs,
                            palette = palette,
                            accentColor = accentColor,
                            fxMode = lyricsFxMode,
                            cacheKey = "${effTitle}|${effArtist}",
                            onSeekTo = onMediaSeekTo,
                            modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 4.dp),
                        )
                    }
                    HorizonMediaView.QUEUE -> {
                        HorizonMiniQueueView(
                            queueTitle = media.queueTitle,
                            queue = media.queue,
                            palette = palette,
                            accentColor = accentColor,
                            onSkipTo = { qId ->
                                onMediaSkipQueueItem(qId)
                                onSelectDeckView(HorizonMediaView.DECK)
                            },
                            modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 4.dp),
                        )
                    }
                    HorizonMediaView.DECK -> {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onTap = { curOnOpenExpanded() },
                                        onDoubleTap = {
                                            curPlayPause()
                                            flashGesture(if (curPlaying) "PAUSED" else "PLAYING")
                                        },
                                        onLongPress = {
                                            curOnSelectDeckView(HorizonMediaView.LYRICS)
                                            flashGesture("LYRICS")
                                        },
                                    )
                                }
                                .pointerInput(Unit) {
                                    var totalDx = 0f
                                    var accumY = 0f
                                    var axis = 0 // 0=unset, 1=horizontal(skip), 2=vertical(volume)
                                    detectDragGestures(
                                        onDragStart = {
                                            totalDx = 0f
                                            accumY = 0f
                                            axis = 0
                                        },
                                        onDragCancel = {
                                            totalDx = 0f
                                            accumY = 0f
                                            axis = 0
                                        },
                                        onDragEnd = {
                                            if (axis == 1 && kotlin.math.abs(totalDx) >= 55f) {
                                                if (totalDx < 0f) {
                                                    curNext()
                                                    flashGesture("NEXT ⏭")
                                                } else {
                                                    curPrev()
                                                    flashGesture("⏮ PREV")
                                                }
                                            }
                                            totalDx = 0f
                                            accumY = 0f
                                            axis = 0
                                        },
                                        onDrag = { _, dragAmount ->
                                            if (axis == 0) {
                                                val ax = kotlin.math.abs(dragAmount.x)
                                                val ay = kotlin.math.abs(dragAmount.y)
                                                if (ax >= 6f || ay >= 6f) {
                                                    axis = if (ax >= ay * 1.1f) 1 else 2
                                                }
                                            }
                                            when (axis) {
                                                1 -> totalDx += dragAmount.x
                                                2 -> {
                                                    accumY += dragAmount.y
                                                    if (accumY <= -42f) {
                                                        stepVolume(up = true)
                                                        accumY = 0f
                                                    } else if (accumY >= 42f) {
                                                        stepVolume(up = false)
                                                        accumY = 0f
                                                    }
                                                }
                                            }
                                        },
                                    )
                                }
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    effTitle.ifBlank { "NO TRACK" }.uppercase(Locale.US),
                                    color = palette.ink,
                                    fontSize = 12.5.sp,
                                    lineHeight = 14.5.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    effArtist.ifBlank { "Tap to expand" }.uppercase(Locale.US),
                                    color = palette.ink.copy(alpha = 0.68f),
                                    fontSize = 8.5.sp,
                                    lineHeight = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(5.dp))
                                Text(
                                    "2× PLAY  •  ⇄ SKIP  •  ⇅ VOL",
                                    color = palette.ink.copy(alpha = 0.36f),
                                    fontSize = 6.8.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp,
                                )
                            }

                            androidx.compose.animation.AnimatedVisibility(
                                visible = gestureHint != null,
                                enter = fadeIn(tween(120)),
                                exit = fadeOut(tween(180)),
                                modifier = Modifier.align(Alignment.TopCenter),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(palette.bg.copy(alpha = 0.90f))
                                        .border(1.dp, accentColor.copy(alpha = 0.85f), RoundedCornerShape(5.dp))
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = "[ ${gestureHint.orEmpty()} ]",
                                        color = accentColor,
                                        fontSize = 8.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 0.8.sp,
                                    )
                                }
                            }
                        }
                    }
                }
                val prog = if (draggingSeek) {
                    dragSeekFrac
                } else if (effDurMs > 0L) {
                    (effPosMs.toFloat() / effDurMs).coerceIn(0f, 1f)
                } else 0f
                val shownPosMs = if (draggingSeek && effDurMs > 0L) (dragSeekFrac * effDurMs).toLong() else effPosMs
                Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                            .pointerInput(effDurMs) {
                                detectTapGestures { offset ->
                                    if (effDurMs > 0L && size.width > 0) {
                                        curOnSeekTo(((offset.x / size.width).coerceIn(0f, 1f) * effDurMs).toLong())
                                    }
                                }
                            }
                            .pointerInput(effDurMs) {
                                if (effDurMs <= 0L) return@pointerInput
                                detectHorizontalDragGestures(
                                    onDragStart = { offset ->
                                        draggingSeek = true
                                        dragSeekFrac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    },
                                    onHorizontalDrag = { change, _ ->
                                        change.consume()
                                        dragSeekFrac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    },
                                    onDragCancel = { draggingSeek = false },
                                    onDragEnd = {
                                        curOnSeekTo((dragSeekFrac * curDurMs).toLong())
                                        draggingSeek = false
                                    },
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(modifier = Modifier.fillMaxWidth().height(if (draggingSeek) 4.dp else 2.5.dp).clip(CircleShape).background(palette.lineDim)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = prog.coerceIn(0f, 1f)
                                        transformOrigin = TransformOrigin(0f, 0.5f)
                                    }
                                    .clip(CircleShape)
                                    .background(if (draggingSeek) accentColor else palette.ink),
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(formatHorizonMs(shownPosMs), color = if (draggingSeek) accentColor else palette.ink.copy(alpha = 0.60f), fontSize = 8.sp, style = HorizonTnum)
                        Text(formatHorizonMs(effDurMs), color = palette.ink.copy(alpha = 0.60f), fontSize = 8.sp, style = HorizonTnum)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth().padding(top = 3.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Shuffle, "Shuffle", tint = if (media.shuffleEnabled) palette.ink else palette.ink.copy(alpha = 0.45f), modifier = Modifier.size(18.dp).clickable(onClick = onMediaToggleShuffle))
                    Icon(Icons.Rounded.SkipPrevious, "Previous", tint = palette.ink, modifier = Modifier.size(22.dp).clickable(onClick = effPrev))
                    Icon(if (effPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play/Pause", tint = palette.ink, modifier = Modifier.size(26.dp).clickable(onClick = effPlayPause))
                    Icon(Icons.Rounded.SkipNext, "Next", tint = palette.ink, modifier = Modifier.size(22.dp).clickable(onClick = effNext))
                    Icon(if (media.repeatMode == 2) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, "Repeat", tint = if (media.repeatMode > 0) palette.ink else palette.ink.copy(alpha = 0.45f), modifier = Modifier.size(18.dp).clickable(onClick = onMediaCycleRepeat))
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.panel)
                .border(1.dp, palette.line.copy(alpha = 0.78f), RoundedCornerShape(12.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.5.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("SAFETY & LINK", color = palette.ink, fontSize = 8.5.sp, fontWeight = FontWeight.Black, letterSpacing = 0.9.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(5.dp).clip(CircleShape).background(if (telemetry.gpsLocked) palette.ok else palette.warn))
                        Text("GPS", color = palette.ink.copy(alpha = 0.76f), fontSize = 8.sp, fontWeight = FontWeight.Black)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                        val iceOk = iceCard.emergencyPhone.isNotBlank()
                        Box(Modifier.size(5.dp).clip(CircleShape).background(if (iceOk) palette.ok else palette.danger))
                        Text("ICE", color = palette.ink.copy(alpha = 0.76f), fontSize = 8.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
            if (telemetry.btDevices.isNotEmpty()) {
                telemetry.btDevices.take(2).forEach { dev -> HorizonBtDeviceRow(dev, palette) }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                QuickToolWireChip(Icons.Rounded.Warning, "Hazard", palette, Modifier.weight(1f), onDropHazardPin)
                QuickToolWireChip(Icons.Rounded.LocalGasStation, "Fuel", palette, Modifier.weight(1f), onFindFuelStops)
                QuickToolWireChip(Icons.Rounded.Mic, "Voice", palette, Modifier.weight(1f), onTriggerVoice)
                QuickToolWireChip(Icons.Rounded.Share, "Beacon", palette, Modifier.weight(1f), onShareBeacon)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(palette.danger.copy(alpha = if (palette.isDay) 0.14f else 0.24f))
                    .border(1.dp, palette.danger.copy(alpha = 0.78f), RoundedCornerShape(7.dp))
                    .clickable(onClick = onTriggerSos),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(5.dp).clip(CircleShape).background(palette.danger))
                Spacer(Modifier.width(5.dp))
                Text(
                    "SOS BROADCAST",
                    color = if (palette.isDay) palette.danger else Color.White,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp,
                )
            }
        }
    }
}

@Composable
private fun HorizonBtDeviceRow(dev: BtDeviceBattery, palette: HorizonPalette) {
    val icon = when (dev.deviceType) {
        BtDeviceType.EARBUDS -> Icons.Rounded.Earbuds
        BtDeviceType.HEADPHONES -> Icons.Rounded.Headphones
        BtDeviceType.INTERCOM -> Icons.Rounded.HeadsetMic
        BtDeviceType.WATCH -> Icons.Rounded.Watch
        BtDeviceType.SPEAKER -> Icons.Rounded.Speaker
        BtDeviceType.CAR -> Icons.Rounded.DirectionsCar
        BtDeviceType.GENERIC -> Icons.Rounded.BluetoothConnected
    }
    val pctText = if (dev.batteryPct in 0..100) "${dev.batteryPct}%" else "--%"
    val pctColor = when { dev.batteryPct in 0..20 -> palette.danger; dev.batteryPct in 21..45 -> palette.warn; else -> palette.ok }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Icon(icon, null, tint = palette.ink.copy(alpha = 0.85f), modifier = Modifier.size(12.dp))
        Text(dev.name, color = palette.ink.copy(alpha = 0.85f), fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text(pctText, color = pctColor, fontSize = 9.5.sp, fontWeight = FontWeight.Black, style = HorizonTnum)
    }
}

/** Correctly parses ETA labels like "45m", "32 mins", "1h 12m", "2h" into total minutes. */
internal fun parseEtaMinutes(etaText: String): Int? {
    val t = etaText.trim().lowercase(Locale.US)
    if (t.isEmpty() || "--" in t) return null
    val hours = Regex("""(\d+)\s*h""").find(t)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    val mins = Regex("""(\d+)\s*m""").find(t)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    if (hours > 0 || mins > 0) return hours * 60 + mins
    return t.filter { it.isDigit() }.toIntOrNull()?.takeIf { it > 0 }
}

private fun formatHorizonMs(ms: Long): String {
    val sec = (ms / 1000L).coerceAtLeast(0L)
    return String.format(Locale.US, "%d:%02d", sec / 60L, sec % 60L)
}

@Composable
private fun HorizonMiniLyricsView(
    lyrics: LyricsResult,
    positionMs: Long,
    palette: HorizonPalette,
    accentColor: Color,
    fxMode: HorizonLyricsFxMode,
    cacheKey: String,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier,
) {
    val listState = rememberLazyListState()
    val rawSynced = remember(lyrics.syncedLines) { lyrics.syncedLines.map { it.text } }
    val rawPlain = lyrics.plainLines

    var hinglishSynced by remember(cacheKey, rawSynced) { mutableStateOf(rawSynced) }
    var hinglishPlain by remember(cacheKey, rawPlain) { mutableStateOf(rawPlain) }

    LaunchedEffect(cacheKey, rawSynced) {
        if (rawSynced.isNotEmpty()) {
            hinglishSynced = com.redline.os.feature.media.HinglishLyricsTranslator.toHinglish(
                cacheKey = "s_$cacheKey",
                lines = rawSynced,
            )
        }
    }
    LaunchedEffect(cacheKey, rawPlain) {
        if (!lyrics.hasSynced && rawPlain.isNotEmpty()) {
            hinglishPlain = com.redline.os.feature.media.HinglishLyricsTranslator.toHinglish(
                cacheKey = "p_$cacheKey",
                lines = rawPlain,
            )
        }
    }

    val activeIdx = remember(lyrics.syncedLines, positionMs) {
        if (!lyrics.hasSynced) -1 else lyrics.syncedLines.indexOfLast { it.timestampMs <= positionMs + 250L }.coerceAtLeast(0)
    }
    LaunchedEffect(activeIdx) { if (activeIdx >= 0 && lyrics.hasSynced) listState.animateScrollToItem((activeIdx - 1).coerceAtLeast(0)) }

    when {
        lyrics.hasSynced -> LazyColumn(
            state = listState,
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            itemsIndexed(lyrics.syncedLines, key = { i, l -> "hl_${i}_${l.timestampMs}" }) { i, line ->
                val isCur = i == activeIdx
                val shownText = hinglishSynced.getOrNull(i) ?: line.text
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onSeekTo(line.timestampMs) }
                        .padding(vertical = if (isCur) 3.dp else 1.dp, horizontal = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isCur) {
                        RenderHorizonAnimatedLyric(
                            text = shownText,
                            activeKey = "${cacheKey}_${i}_$fxMode",
                            fxMode = fxMode,
                            color = palette.ink,
                            accentColor = accentColor,
                            fontSize = 11.5.sp,
                        )
                    } else {
                        Text(
                            shownText,
                            color = palette.ink.copy(alpha = 0.42f),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
        lyrics.hasPlain -> LazyColumn(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            itemsIndexed(hinglishPlain, key = { i, _ -> "hlp_$i" }) { i, line ->
                if (i == 0) {
                    RenderHorizonAnimatedLyric(
                        text = line,
                        activeKey = "${cacheKey}_p_$fxMode",
                        fxMode = fxMode,
                        color = palette.ink,
                        accentColor = accentColor,
                        fontSize = 10.5.sp,
                    )
                } else {
                    Text(line, color = palette.ink.copy(alpha = 0.78f), fontSize = 9.5.sp, textAlign = TextAlign.Center)
                }
            }
        }
        else -> Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text(
                if (lyrics.isLoading) "Syncing Hinglish lyrics..." else (lyrics.error ?: "No lyrics available"),
                color = palette.ink.copy(alpha = 0.60f),
                fontSize = 10.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun MapDockIconButton(icon: ImageVector, contentDescription: String, active: Boolean, palette: HorizonPalette, onClick: () -> Unit) {
    Box(modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(if (active) palette.line.copy(alpha = 0.22f) else palette.panel).border(1.dp, if (active) palette.ink else palette.line.copy(alpha = 0.62f), RoundedCornerShape(8.dp)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription, tint = palette.ink, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun QuickToolWireChip(icon: ImageVector, contentDescription: String, palette: HorizonPalette, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier = modifier.height(26.dp).clip(RoundedCornerShape(6.dp)).border(0.8.dp, palette.line.copy(alpha = 0.48f), RoundedCornerShape(6.dp)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription, tint = palette.ink, modifier = Modifier.size(13.dp))
    }
}

private data class HorizonAlertSpec(
    val title: String,
    val detail: String?,
    val accent: Color,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

@Composable
private fun HorizonAlertBanner(spec: HorizonAlertSpec, palette: HorizonPalette) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.panel.copy(alpha = if (palette.isDay) 0.96f else 0.94f))
            .border(1.dp, spec.accent.copy(alpha = 0.72f), RoundedCornerShape(10.dp))
            .clickable(onClick = spec.onClick)
            .height(34.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Crisp 3dp CAD severity edge bar replaces legacy diagonal caution hatching
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(spec.accent),
        )
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(spec.accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(spec.icon, null, tint = spec.accent, modifier = Modifier.size(13.dp))
            }
            Text(
                spec.title,
                color = palette.ink,
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.6.sp,
                maxLines = 1,
                softWrap = false,
            )
            if (!spec.detail.isNullOrBlank()) {
                Text("•", color = spec.accent.copy(alpha = 0.85f), fontSize = 10.sp, fontWeight = FontWeight.Black)
                Text(
                    spec.detail,
                    color = palette.ink.copy(alpha = 0.78f),
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                Icons.Rounded.Close,
                contentDescription = "Dismiss",
                tint = palette.ink.copy(alpha = 0.56f),
                modifier = Modifier.size(13.dp),
            )
        }
    }
}

@Composable
private fun SchematicStatPair(label: String, value: String, palette: HorizonPalette) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = palette.ink.copy(alpha = 0.68f), fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
        Text(value, color = palette.ink, fontSize = 11.5.sp, fontWeight = FontWeight.Black, style = HorizonTnum)
    }
}

@Composable
private fun BottomActionChip(label: String, palette: HorizonPalette, onClick: () -> Unit) {
    Row(modifier = Modifier.clip(RoundedCornerShape(5.dp)).clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = palette.ink, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
        Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(palette.ink))
    }
}

private enum class HorizonMediaView { DECK, LYRICS, QUEUE }

@Composable
private fun HorizonMiniQueueView(
    queueTitle: String,
    queue: List<com.redline.os.core.model.QueueTrack>,
    palette: HorizonPalette,
    accentColor: Color,
    onSkipTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val activeIdx = remember(queue) { queue.indexOfFirst { it.isCurrent } }
    LaunchedEffect(activeIdx) {
        if (activeIdx > 1) listState.scrollToItem((activeIdx - 1).coerceAtLeast(0))
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = (queueTitle.takeIf { it.isNotBlank() }?.uppercase(Locale.US) ?: "UP NEXT") +
                    if (queue.isNotEmpty()) " • ${queue.size}" else "",
                color = palette.ink.copy(alpha = 0.65f),
                fontSize = 8.sp,
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (activeIdx >= 0) {
                Text(
                    "${activeIdx + 1}/${queue.size}",
                    color = accentColor,
                    fontSize = 7.5.sp,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                )
            }
        }
        if (queue.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "NO QUEUE EXPOSED",
                    color = palette.ink.copy(alpha = 0.52f),
                    fontSize = 9.sp,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                itemsIndexed(items = queue, key = { idx, q -> "hq_${q.id}_$idx" }) { idx, q ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (q.isCurrent) accentColor.copy(alpha = 0.20f) else palette.disc)
                            .border(
                                0.8.dp,
                                if (q.isCurrent) accentColor else palette.lineSoft.copy(alpha = 0.55f),
                                RoundedCornerShape(5.dp),
                            )
                            .clickable { onSkipTo(q.id) }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (q.isCurrent) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = accentColor, modifier = Modifier.size(11.dp))
                        } else {
                            Text(
                                "${idx + 1}",
                                color = palette.ink.copy(alpha = 0.52f),
                                fontSize = 7.5.sp,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                q.title.uppercase(Locale.US),
                                color = palette.ink,
                                fontSize = 8.5.sp,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                fontWeight = if (q.isCurrent) FontWeight.Black else FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                q.subtitle,
                                color = palette.ink.copy(alpha = 0.58f),
                                fontSize = 7.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HorizonCallPopupBanner(
    call: IncomingCallState,
    palette: HorizonPalette,
    onAnswer: () -> Unit,
    onDecline: () -> Unit,
) {
    val accentTone = if (call.isOngoing) Color(0xFF38BDF8) else palette.ok
    val inf = rememberInfiniteTransition(label = "hCallPulse")
    val pulseAlpha = inf.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(620, easing = LinearEasing),
            RepeatMode.Reverse,
        ),
        label = "hCallDot",
    )
    Row(
        modifier = Modifier
            .widthIn(min = 320.dp, max = 560.dp)
            .fillMaxWidth(0.72f)
            .clip(RoundedCornerShape(8.dp))
            .background(palette.panel.copy(alpha = 0.96f))
            .border(1.3.dp, accentTone, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Draw-phase pulse read — zero 60 FPS recomposition
        Box(
            modifier = Modifier
                .size(8.dp)
                .graphicsLayer { alpha = pulseAlpha.value }
                .clip(CircleShape)
                .background(accentTone),
        )
        Text(
            text = if (call.isOngoing) "[ ACTIVE CALL ]" else "[ ${call.sourceApp.uppercase(Locale.US)} ]",
            color = accentTone,
            fontSize = 8.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Black,
        )
        Text(
            text = call.callerName.uppercase(Locale.US),
            color = palette.ink,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (!call.isOngoing) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(palette.ok)
                    .clickable(onClick = onAnswer)
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(Icons.Rounded.Call, contentDescription = "Pick up", tint = Color.Black, modifier = Modifier.size(12.dp))
                Text("PICK", color = Color.Black, fontSize = 9.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black)
            }
        }
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(5.dp))
                .background(palette.danger)
                .clickable(onClick = onDecline)
                .padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(Icons.Rounded.CallEnd, contentDescription = if (call.isOngoing) "End" else "Decline", tint = Color.White, modifier = Modifier.size(12.dp))
            Text(if (call.isOngoing) "END" else "DECL", color = Color.White, fontSize = 9.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
private fun HorizonNotificationToastBanner(
    toast: PhoneNotificationToast,
    palette: HorizonPalette,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    val cyan = Color(0xFF38BDF8)
    Row(
        modifier = Modifier
            .widthIn(min = 290.dp, max = 560.dp)
            .fillMaxWidth(0.68f)
            .clip(RoundedCornerShape(8.dp))
            .background(palette.panel.copy(alpha = 0.96f))
            .border(1.2.dp, cyan.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
            .clickable(onClick = onOpen)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = cyan, modifier = Modifier.size(13.dp))
        Text(
            text = "[ ${toast.appLabel.uppercase(Locale.US)} ]",
            color = palette.warn,
            fontSize = 8.sp,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
            fontWeight = FontWeight.Black,
            maxLines = 1,
        )
        Text(
            text = toast.title,
            color = palette.ink,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (toast.text.isNotBlank()) {
            Text(
                text = "• ${toast.text}",
                color = palette.ink.copy(alpha = 0.72f),
                fontSize = 9.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
        Icon(
            Icons.Rounded.Close,
            contentDescription = "Dismiss notification",
            tint = palette.ink.copy(alpha = 0.65f),
            modifier = Modifier
                .size(14.dp)
                .clip(CircleShape)
                .clickable(onClick = onDismiss),
        )
    }
}
