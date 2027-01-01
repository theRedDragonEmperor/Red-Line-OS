package com.redline.os.feature.cockpit

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import androidx.core.net.toUri
import android.provider.MediaStore
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material.icons.rounded.TurnLeft
import androidx.compose.material.icons.rounded.TurnRight
import androidx.compose.material.icons.rounded.TurnSharpLeft
import androidx.compose.material.icons.rounded.TurnSharpRight
import androidx.compose.material.icons.rounded.TurnSlightLeft
import androidx.compose.material.icons.rounded.TurnSlightRight
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material.icons.rounded.UTurnLeft
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.RoundaboutLeft
import androidx.compose.material.icons.rounded.Straight
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.redline.os.core.database.BikeProfileEntity
import com.redline.os.core.database.DocumentVaultEntity
import com.redline.os.core.database.FuelLogEntity
import com.redline.os.core.database.HazardPinEntity
import com.redline.os.core.database.IceCardEntity
import com.redline.os.core.database.ParkingPinEntity
import com.redline.os.core.database.RideEntity
import com.redline.os.core.database.RiderBadgeEntity
import com.redline.os.core.database.RouteHistoryEntity
import com.redline.os.core.database.ServiceItemEntity
import com.redline.os.core.database.VoiceMemoEntity
import com.redline.os.core.model.ActiveTab
import com.redline.os.core.model.AlertSeverity
import com.redline.os.core.model.BrandAccent
import com.redline.os.core.model.CityZonePrompt
import com.redline.os.core.model.CockpitAlert
import com.redline.os.core.model.CockpitTelemetryState
import com.redline.os.core.model.CompletedRideBanner
import com.redline.os.core.model.DuckingMode
import com.redline.os.core.model.LiveRideStats
import com.redline.os.core.model.LyricsAnimationStyle
import com.redline.os.core.model.LyricsFontSize
import com.redline.os.feature.navigation.FuelStop
import com.redline.os.core.model.MapOrientationMode
import com.redline.os.core.model.MapStyleOption
import com.redline.os.core.model.MediaUiState
import com.redline.os.core.model.RiderMarkerStyle
import com.redline.os.core.model.TaskbarShortcut
import com.redline.os.core.model.ThermalChimeMode
import com.redline.os.core.model.UserPrefs
import com.redline.os.core.ui.theme.GlassTopReflection
import com.redline.os.core.ui.theme.LocalRedLineBrushes
import com.redline.os.core.ui.theme.LocalRedLineColors
import com.redline.os.core.ui.theme.LocalRedLineUiTokens
import com.redline.os.core.ui.theme.redLineGlassCard
import com.redline.os.core.ui.theme.redLineGlassChip
import com.redline.os.core.ui.theme.redLineGlassControl
import com.redline.os.core.ui.theme.redLineHudPill
import com.redline.os.core.ui.theme.redLineInsetCard
import com.redline.os.core.ui.theme.redLineOverlayBackdrop
import com.redline.os.feature.calls.IncomingCallState
import com.redline.os.feature.calls.PhoneNotificationToast
import com.redline.os.feature.garage.GarageScreen
import com.redline.os.feature.media.ExpandedNowPlayingOverlay
import com.redline.os.feature.media.LibraryScreen
import com.redline.os.feature.media.LyricsResult
import com.redline.os.feature.navigation.GeoPoint
import com.redline.os.feature.navigation.MapArrivalEtaPill
import com.redline.os.feature.navigation.MapContentPadding
import com.redline.os.feature.navigation.MapHorizonCompassTape
import com.redline.os.feature.navigation.MapLeanHorizonOverlay
import com.redline.os.feature.navigation.MapLibreMapView
import com.redline.os.feature.navigation.MapNextTurnEdgeSweep
import com.redline.os.feature.navigation.MapRainAtmosphereOverlay
import com.redline.os.feature.navigation.MapTimeOfDayAtmosphereOverlay
import com.redline.os.feature.navigation.OpenMeteoWeatherRepository
import com.redline.os.feature.navigation.PlaceSuggestion
import com.redline.os.feature.navigation.RouteElevationProfile
import com.redline.os.feature.watch.WatchBridgeState
import com.redline.os.feature.navigation.RoadAlertNode
import com.redline.os.feature.navigation.RouteAvoidOptions
import com.redline.os.feature.navigation.RouteLauncherOverlay
import com.redline.os.feature.navigation.RoutePlanningHelpers
import com.redline.os.feature.navigation.RouteProfile
import com.redline.os.feature.navigation.RouteResult
import com.redline.os.feature.navigation.RouteWeatherAlert
import com.redline.os.feature.navigation.SavedPlace
import com.redline.os.feature.navigation.SavedPlaceSlot
import com.redline.os.feature.navigation.WeatherHazardKind
import com.redline.os.feature.update.AppUpdateInfo
import com.redline.os.feature.update.UpdateUiState
import androidx.compose.material3.LinearProgressIndicator
import java.io.File
import com.redline.os.feature.safety.CrashSosOverlay
import com.redline.os.feature.telemetry.ObdSnapshot
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CockpitScreen(
    prefs: UserPrefs,
    telemetry: CockpitTelemetryState,
    obdSnapshot: ObdSnapshot,
    media: MediaUiState,
    activeTab: ActiveTab,
    showSettings: Boolean,
    showStylePicker: Boolean,
    showRouteLauncher: Boolean,
    originLabel: String,
    searchQuery: String,
    suggestions: List<PlaceSuggestion>,
    routeProfile: RouteProfile,
    activeRoute: RouteResult?,
    routeProgressIndex: Int,
    isRouting: Boolean,
    routeError: String?,
    routeCandidates: List<RouteResult> = emptyList(),
    activeAlert: CockpitAlert?,
    activeSosImpactG: Float?,
    sosDispatchStatus: String? = null,
    localPlayerState: com.redline.os.feature.media.LocalPlayerState = com.redline.os.feature.media.LocalPlayerState(),
    feedbackRepository: com.redline.os.feature.feedback.FeedbackRepository? = null,
    showFeedbackDialog: Boolean = false,
    showOledHud: Boolean,
    isThermalAuto: Boolean,
    hydrationDue: Boolean,
    recenterNonce: Int,
    bikes: List<BikeProfileEntity>,
    services: List<ServiceItemEntity>,
    fuelLogs: List<FuelLogEntity>,
    rides: List<RideEntity>,
    badges: List<RiderBadgeEntity>,
    documents: List<DocumentVaultEntity>,
    hazards: List<HazardPinEntity>,
    memos: List<VoiceMemoEntity>,
    parkingPin: ParkingPinEntity?,
    routeHistory: List<RouteHistoryEntity>,
    lyrics: LyricsResult,
    incomingCall: IncomingCallState?,
    activeNotification: PhoneNotificationToast?,
    routeWeatherAlert: RouteWeatherAlert?,
    roadAlertNodes: List<RoadAlertNode>,
    fuelStops: List<FuelStop>,
    liveRideStats: LiveRideStats,
    testOverspeedActive: Boolean,
    cityZonePrompt: CityZonePrompt?,
    completedRideBanner: CompletedRideBanner?,
    updateState: UpdateUiState,
    watchState: WatchBridgeState,
    iceCard: IceCardEntity,
    isRideRecording: Boolean,
    onSelectTab: (ActiveTab) -> Unit,
    onToggleSettings: () -> Unit,
    onToggleStylePicker: () -> Unit,
    onOpenRouteLauncher: () -> Unit,
    onCloseRouteLauncher: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onClearSearchQuery: () -> Unit,
    onFetchGps: () -> Unit,
    onSelectRouteProfile: (RouteProfile) -> Unit,
    onSelectSuggestion: (PlaceSuggestion) -> Unit,
    onSelectHistory: (RouteHistoryEntity) -> Unit,
    onDeleteHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onSelectSavedPlace: (SavedPlace) -> Unit = {},
    onSavePlaceSlot: (SavedPlaceSlot) -> Unit = {},
    onQuickFindNearby: (String) -> Unit = {},
    onGenerateScenicLoop: (Int) -> Unit = {},
    onReverseActiveRoute: () -> Unit = {},
    onToggleAvoidTolls: () -> Unit = {},
    onToggleAvoidHighways: () -> Unit = {},
    onToggleAvoidUnpaved: () -> Unit = {},
    onCompareRoutes: () -> Unit = {},
    onSelectComparedRoute: (RouteResult) -> Unit = {},
    onClearRouteCandidates: () -> Unit = {},
    onStartRoute: () -> Unit,
    onImportGpx: (RouteResult) -> Unit,
    onGpxError: (String) -> Unit,
    onEndRoute: () -> Unit,
    onRecenter: () -> Unit,
    onDropHazardPin: () -> Unit,
    onDropVoiceMemoPin: () -> Unit,
    onDeleteHazardPin: (Long) -> Unit,
    onDeleteVoiceMemoPin: (Long) -> Unit,
    onClearParkingPin: () -> Unit,
    onClearAllPins: () -> Unit,
    onToggleTrafficOverlay: () -> Unit,
    onToggleRoadAlerts: () -> Unit,
    onToggleAutoSpeedLimit: () -> Unit = {},
    onFindFuelStops: () -> Unit,
    onDismissRouteWeather: () -> Unit,
    onDismissHydration: () -> Unit,
    onCalibrateLeanZero: () -> Unit,
    onResetPeakLean: () -> Unit,
    onLoadRidePoints: suspend (Long) -> List<com.redline.os.core.database.TrackPointEntity> = { emptyList() },
    onSelectMapStyle: (MapStyleOption) -> Unit,
    onSelectRiderMarker: (RiderMarkerStyle) -> Unit,
    onToggleOrientation: () -> Unit,
    onToggleFlip: () -> Unit,
    onToggleDaylight: () -> Unit,
    onToggleAutoDaylight: () -> Unit = {},
    onToggleAutoPauseRide: () -> Unit = {},
    onToggleTaskbarShortcut: (TaskbarShortcut) -> Unit = {},
    onTriggerVoiceCommand: () -> Unit = {},
    onShareRideBeacon: () -> Unit = {},
    onSelectAccent: (BrandAccent) -> Unit,
    onSelectSpeedLimit: (Int) -> Unit,
    onCycleSpeedLimit: () -> Unit,
    onApplyCityZoneLimit: (Int) -> Unit,
    onDismissCityZone: () -> Unit,
    onShareCompletedRide: () -> Unit,
    onShareCompletedRideGpx: () -> Unit,
    onSaveArrivalParkingPin: () -> Unit = {},
    onRenameCompletedRide: (String) -> Unit = {},
    onDismissCompletedRide: () -> Unit,
    onSelectHydrationMins: (Int) -> Unit,
    onToggleNavMute: () -> Unit,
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
    onToggleSmartMood: () -> Unit,
    onToggleSpeedAdaptiveVol: () -> Unit,
    onToggleBtAutoResume: () -> Unit,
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
    onSetHorizonHudEnabled: (Boolean) -> Unit = {},
    onBrightnessChange: (Float) -> Unit,
    onSelectThermalChime: (ThermalChimeMode) -> Unit,
    onResetSettings: () -> Unit,
    onDismissAlert: () -> Unit,
    onTestNavChime: () -> Unit,
    onTestOverspeedAlert: () -> Unit,
    onTestCall: () -> Unit,
    onTestNotification: () -> Unit,
    onOpenNotification: () -> Unit,
    onDismissNotification: () -> Unit,
    onAnswerCall: () -> Unit,
    onDeclineCall: () -> Unit,
    onCheckUpdates: () -> Unit,
    onStartUpdateDownload: (AppUpdateInfo) -> Unit,
    onInstallUpdate: (File) -> Unit,
    onDismissUpdate: () -> Unit,
    onOpenOledHud: () -> Unit,
    onCloseOledHud: () -> Unit,
    onTriggerTestSos: () -> Unit,
    onSosBeep: () -> Unit,
    onCancelSos: () -> Unit,
    onSosDispatched: () -> Unit,
    onSelectBike: (Long) -> Unit,
    onMarkServiceDone: (ServiceItemEntity, Int) -> Unit,
    onLogFuel: (Float, Float) -> Unit,
    onToggleRideRecording: () -> Unit,
    onExportRideGpx: (RideEntity) -> Unit,
    onShareRideCard: (RideEntity, com.redline.os.feature.garage.RideCardFormat) -> Unit,
    onDeleteRide: (RideEntity) -> Unit = {},
    onSaveIceCard: (IceCardEntity) -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onMediaPrev: () -> Unit,
    onMediaSeekBy: (Long) -> Unit,
    onMediaSeekTo: (Long) -> Unit,
    onMediaToggleShuffle: () -> Unit,
    onMediaCycleRepeat: () -> Unit,
    onMediaSkipQueueItem: (Long) -> Unit,
    onRequestLyrics: (Boolean) -> Unit,
    onOpenActiveMediaApp: () -> Unit,
    onPlayLocalQueue: (List<com.redline.os.feature.media.LocalAudioTrack>, Int) -> Unit = { _, _ -> },
    onLocalTogglePlayPause: () -> Unit = {},
    onLocalNext: () -> Unit = {},
    onLocalPrev: () -> Unit = {},
    onLocalSeekBy: (Long) -> Unit = {},
    onCycleLocalCrossfade: () -> Unit = {},
    onCycleLocalSleepTimer: () -> Unit = {},
    onNotify: (String, String) -> Unit = { _, _ -> },
    onOpenFeedback: () -> Unit = {},
    onCloseFeedback: () -> Unit = {}
) {
    val c = LocalRedLineColors.current
    val context = LocalContext.current
    val isOverspeed = prefs.overspeedLimitKmh > 0 && telemetry.gpsLocked && telemetry.speedKmh > prefs.overspeedLimitKmh
    val showOverspeedFlash = (isOverspeed || testOverspeedActive) && activeSosImpactG == null
    val activeBike = bikes.firstOrNull { it.id == prefs.activeBikeId } ?: bikes.firstOrNull()
    var torchOn by remember { mutableStateOf(false) }
    var rainLocked by remember { mutableStateOf(false) }
    var showExpandedMedia by remember { mutableStateOf(false) }
    var artColorSyncEnabled by remember { mutableStateOf(true) }
    var sharedArtGlow by remember { mutableStateOf<Color?>(null) }

    val showHorizonShell = prefs.horizonHudEnabled &&
        activeSosImpactG == null &&
        !showRouteLauncher &&
        !showFeedbackDialog &&
        !showOledHud &&
        activeTab == ActiveTab.NAV
    val uiMorphEase = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
    val mainDepthScale by animateFloatAsState(
        targetValue = if (showHorizonShell) 0.935f else 1f,
        animationSpec = tween(durationMillis = if (showHorizonShell) 560 else 440, easing = uiMorphEase),
        label = "mainUiDepthScale",
    )
    val mainDepthAlpha by animateFloatAsState(
        targetValue = if (showHorizonShell) 0.72f else 1f,
        animationSpec = tween(durationMillis = if (showHorizonShell) 500 else 400, easing = uiMorphEase),
        label = "mainUiDepthAlpha",
    )

    val brushes = LocalRedLineBrushes.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(brushes.ambientBackdrop)
            .then(if (isOverspeed) Modifier.border(3.dp, c.danger) else Modifier)
    ) {
        // Smooth two-way 450ms Crossfade + Scale transition between Full 60/40 Cockpit and OLED Minimal HUD
        AnimatedContent(
            targetState = showOledHud,
            modifier = Modifier.graphicsLayer {
                scaleX = mainDepthScale
                scaleY = mainDepthScale
                alpha = mainDepthAlpha
            },
            transitionSpec = {
                (fadeIn(tween(450, easing = FastOutSlowInEasing)) +
                    scaleIn(initialScale = 0.95f, animationSpec = tween(450, easing = FastOutSlowInEasing))) togetherWith
                    (fadeOut(tween(380, easing = FastOutSlowInEasing)) +
                        scaleOut(targetScale = 1.03f, animationSpec = tween(380, easing = FastOutSlowInEasing)))
            },
            label = "oledTransition"
        ) { inOled ->
            if (inOled) {
                OledMinimalHud(
                    telemetry = telemetry,
                    accentColor = c.accent,
                    isThermalAuto = isThermalAuto,
                    overspeedLimitKmh = prefs.overspeedLimitKmh,
                    obdSnapshot = if (prefs.obdSyncEnabled) obdSnapshot else null,
                    isHorizonStyle = prefs.horizonHudEnabled,
                    onExit = onCloseOledHud
                )
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Main 60/40 Landscape Split (1-tap Flippable)
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            val mapPanel: @Composable (Modifier) -> Unit = { mod ->
                                MapPanelContainer(
                                    modifier = mod,
                                    prefs = prefs,
                                    telemetry = telemetry,
                                    activeRoute = activeRoute,
                                    routeProgressIndex = routeProgressIndex,
                                    hazardPins = hazards,
                                    memoPins = memos,
                                    parkingPin = parkingPin,
                                    roadAlertNodes = if (prefs.roadAlertsEnabled) roadAlertNodes else emptyList(),
                                    fuelStops = fuelStops,
                                    routeWeatherAlert = routeWeatherAlert,
                                    onDismissRouteWeather = onDismissRouteWeather,
                                    recenterNonce = recenterNonce,
                                    showStylePicker = showStylePicker,
                                    hydrationDue = hydrationDue,
                                    onToggleStylePicker = onToggleStylePicker,
                                    onOpenRouteLauncher = onOpenRouteLauncher,
                                    onEndRoute = onEndRoute,
                                    onCycleSpeedLimit = onCycleSpeedLimit,
                                    onSelectMapStyle = onSelectMapStyle,
                                    onToggleOrientation = onToggleOrientation,
                                    onToggleNavMute = onToggleNavMute,
                                    onToggleTraffic = onToggleTrafficOverlay,
                                    onFindFuelStops = onFindFuelStops,
                                    onDropHazardPin = onDropHazardPin,
                                    onDropVoiceMemoPin = onDropVoiceMemoPin,
                                    onDeleteHazardPin = onDeleteHazardPin,
                                    onDeleteVoiceMemoPin = onDeleteVoiceMemoPin,
                                    onClearParkingPin = onClearParkingPin,
                                    onClearAllPins = onClearAllPins,
                                    onDismissHydration = onDismissHydration,
                                    onRecenter = onRecenter,
                                    renderMap = !prefs.horizonHudEnabled,
                                    isMapActive = !prefs.horizonHudEnabled && !showSettings && !showRouteLauncher && !showExpandedMedia && !showOledHud && activeTab == ActiveTab.NAV && completedRideBanner == null
                                )
                            }
                            val mediaPanel: @Composable (Modifier) -> Unit = { mod ->
                                MediaDeckPanel(
                                    modifier = mod,
                                    media = media,
                                    lyrics = lyrics,
                                    prefs = prefs,
                                    onPlayPause = onMediaPlayPause,
                                    onNext = onMediaNext,
                                    onPrev = onMediaPrev,
                                    onSeekBy = onMediaSeekBy,
                                    onSeekTo = onMediaSeekTo,
                                    onToggleShuffle = onMediaToggleShuffle,
                                    onCycleRepeat = onMediaCycleRepeat,
                                    onSkipQueueItem = onMediaSkipQueueItem,
                                    onRequestLyrics = onRequestLyrics,
                                    onOpenApp = onOpenActiveMediaApp,
                                    onExpand = { showExpandedMedia = true },
                                    onGlowColor = { sharedArtGlow = it },
                                )
                            }

                            if (prefs.isMapRightFlipped) {
                                mediaPanel(Modifier.weight(0.4f).fillMaxHeight())
                                mapPanel(Modifier.weight(0.6f).fillMaxHeight())
                            } else {
                                mapPanel(Modifier.weight(0.6f).fillMaxHeight())
                                mediaPanel(Modifier.weight(0.4f).fillMaxHeight())
                            }
                        }

                        // Persistent 2-Layer Full-Width OS Taskbar
                        OsTaskbar(
                            prefs = prefs,
                            telemetry = telemetry,
                            obdSnapshot = obdSnapshot,
                            incomingCall = incomingCall,
                            activeNotification = activeNotification,
                            isOverspeed = isOverspeed,
                            isRideAutoPaused = liveRideStats.isAutoPaused,
                            activeTab = activeTab,
                            onSelectTab = onSelectTab,
                            onBrightnessChange = onBrightnessChange,
                            onAnswerCall = onAnswerCall,
                            onDeclineCall = onDeclineCall,
                            onOpenNotification = onOpenNotification,
                            onDismissNotification = onDismissNotification,
                            onOpenCamera = {
                                runCatching { context.startActivity(Intent(MediaStore.ACTION_IMAGE_CAPTURE)) }
                            },
                            onOpenDialer = {
                                runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, "tel:".toUri())) }
                            },
                            onToggleTorch = {
                                torchOn = toggleTorch(context, !torchOn)
                            },
                            onToggleDaylight = onToggleDaylight,
                            onToggleRainLock = { rainLocked = true },
                            onOpenOledHud = onOpenOledHud,
                            onTriggerVoice = onTriggerVoiceCommand,
                            onShareBeacon = onShareRideBeacon,
                            onDropHazard = onDropHazardPin,
                            onFindFuel = onFindFuelStops,
                            onToggleSettings = onToggleSettings,
                            onSwitchToHorizon = { onSetHorizonHudEnabled(true) },
                            onResetPeakLean = onResetPeakLean
                        )
                    }

                    AnimatedVisibility(
                        visible = !prefs.horizonHudEnabled && activeTab == ActiveTab.LIBRARY && !showSettings && !showRouteLauncher,
                        enter = fadeIn(tween(220, easing = FastOutSlowInEasing)) + slideInVertically(tween(240, easing = FastOutSlowInEasing)) { it / 18 },
                        exit = fadeOut(tween(160)) + slideOutVertically(tween(180)) { it / 22 }
                    ) {
                        LibraryScreen(
                            media = media,
                            localPlayer = localPlayerState,
                            prefs = prefs,
                            speedKmh = telemetry.speedKmh,
                            onOpenActiveApp = onOpenActiveMediaApp,
                            onPlayLocalQueue = onPlayLocalQueue,
                            onLocalTogglePlayPause = onLocalTogglePlayPause,
                            onLocalNext = onLocalNext,
                            onLocalPrev = onLocalPrev,
                            onLocalSeekBy = onLocalSeekBy,
                            onToggleSmartMood = onToggleSmartMood,
                            onToggleSpeedAdaptiveVol = onToggleSpeedAdaptiveVol,
                            onToggleBtAutoResume = onToggleBtAutoResume,
                            onNotify = onNotify,
                            onClose = { onSelectTab(ActiveTab.NAV) }
                        )
                    }

                    AnimatedVisibility(
                        visible = !prefs.horizonHudEnabled && activeTab == ActiveTab.RIDES && !showSettings && !showRouteLauncher,
                        enter = fadeIn(tween(220, easing = FastOutSlowInEasing)) + slideInVertically(tween(240, easing = FastOutSlowInEasing)) { it / 18 },
                        exit = fadeOut(tween(160)) + slideOutVertically(tween(180)) { it / 22 }
                    ) {
                        GarageScreen(
                            bikes = bikes,
                            activeBikeId = prefs.activeBikeId,
                            services = services,
                            fuelLogs = fuelLogs,
                            rides = rides,
                            badges = badges,
                            documents = documents,
                            parkingPin = parkingPin,
                            iceCard = iceCard,
                            hazardCount = hazards.size,
                            memoCount = memos.size,
                            coveredKm = telemetry.coveredKm,
                            leanDeg = telemetry.leanDeg,
                            liveStats = liveRideStats,
                            isRideRecording = isRideRecording,
                            onSelectBike = onSelectBike,
                            onMarkServiceDone = onMarkServiceDone,
                            onLogFuel = onLogFuel,
                            onToggleRideRecording = onToggleRideRecording,
                            onExportRideGpx = onExportRideGpx,
                            onShareRideCard = onShareRideCard,
                            onDeleteRide = onDeleteRide,
                            onSaveIceCard = onSaveIceCard,
                            onCalibrateLeanZero = onCalibrateLeanZero,
                            onLoadRidePoints = onLoadRidePoints,
                            onClose = { onSelectTab(ActiveTab.NAV) }
                        )
                    }

                    AnimatedVisibility(
                        visible = !prefs.horizonHudEnabled && showRouteLauncher,
                        enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.96f, animationSpec = tween(220, easing = FastOutSlowInEasing)),
                        exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.97f, animationSpec = tween(160))
                    ) {
                        val savedPlaces = remember(prefs.savedPlacesCsv) {
                            RoutePlanningHelpers.decodeSavedPlaces(prefs.savedPlacesCsv)
                        }
                        val avoidOptions = remember(prefs.avoidTolls, prefs.avoidHighways, prefs.avoidUnpaved) {
                            RouteAvoidOptions(prefs.avoidTolls, prefs.avoidHighways, prefs.avoidUnpaved)
                        }
                        RouteLauncherOverlay(
                            originLabel = originLabel,
                            searchQuery = searchQuery,
                            suggestions = suggestions,
                            routeHistory = routeHistory,
                            activeRoute = activeRoute,
                            routeCandidates = routeCandidates,
                            savedPlaces = savedPlaces,
                            avoidOptions = avoidOptions,
                            selectedProfile = routeProfile,
                            typingLocked = prefs.movingLockoutEnabled && telemetry.speedKmh > 10f,
                            isRouting = isRouting,
                            routeError = routeError,
                            onQueryChange = onSearchQueryChange,
                            onClearQuery = onClearSearchQuery,
                            onFetchGps = onFetchGps,
                            onSelectProfile = onSelectRouteProfile,
                            onSelectSuggestion = onSelectSuggestion,
                            onSelectHistory = onSelectHistory,
                            onDeleteHistory = onDeleteHistory,
                            onClearHistory = onClearHistory,
                            onSelectSavedPlace = onSelectSavedPlace,
                            onSavePlaceSlot = onSavePlaceSlot,
                            onQuickFind = onQuickFindNearby,
                            onGenerateLoop = onGenerateScenicLoop,
                            onReverseRoute = onReverseActiveRoute,
                            onToggleAvoidTolls = onToggleAvoidTolls,
                            onToggleAvoidHighways = onToggleAvoidHighways,
                            onToggleAvoidUnpaved = onToggleAvoidUnpaved,
                            onCompareRoutes = onCompareRoutes,
                            onSelectComparedRoute = onSelectComparedRoute,
                            onClearCandidates = onClearRouteCandidates,
                            onStartRoute = onStartRoute,
                            onImportGpx = onImportGpx,
                            onGpxError = onGpxError,
                            onEndRoute = onEndRoute,
                            onClose = onCloseRouteLauncher
                        )
                    }

                    AnimatedVisibility(
                        visible = showSettings,
                        enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.96f, animationSpec = tween(220, easing = FastOutSlowInEasing)),
                        exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.97f, animationSpec = tween(160))
                    ) {
                        SettingsOverlay(
                            prefs = prefs,
                            telemetry = telemetry,
                            media = media,
                            watchState = watchState,
                            onClose = onToggleSettings,
                            onToggleDaylight = onToggleDaylight,
                            onToggleAutoDaylight = onToggleAutoDaylight,
                            onToggleAutoPauseRide = onToggleAutoPauseRide,
                            onToggleTaskbarShortcut = onToggleTaskbarShortcut,
                            onToggleFlip = onToggleFlip,
                            onSelectAccent = onSelectAccent,
                            onSelectRiderMarker = onSelectRiderMarker,
                            onToggleTraffic = onToggleTrafficOverlay,
                            onToggleRoadAlerts = onToggleRoadAlerts,
                            onToggleAutoSpeedLimit = onToggleAutoSpeedLimit,
                            onSelectSpeedLimit = onSelectSpeedLimit,
                            onSelectHydrationMins = onSelectHydrationMins,
                            onToggleWatchVibe = onToggleWatchVibe,
                            onToggleWatchBleAdvertise = onToggleWatchBleAdvertise,
                            onToggleWatchShowSpeed = onToggleWatchShowSpeed,
                            onToggleWatchShowTurn = onToggleWatchShowTurn,
                            onToggleWatchShowEta = onToggleWatchShowEta,
                            onToggleWatchShowMedia = onToggleWatchShowMedia,
                            onToggleWatchShowSos = onToggleWatchShowSos,
                            onTestWatchBuzz = onTestWatchBuzz,
                            onTestWatchSosSync = onTestWatchSosSync,
                            onToggleMovingLockout = onToggleMovingLockout,
                            onToggleObdSync = onToggleObdSync,
                            onSelectThermalChime = onSelectThermalChime,
                            onSelectDuckingMode = onSelectDuckingMode,
                            onTtsVolumeChange = onTtsVolumeChange,
                            onMusicDuckChange = onMusicDuckChange,
                            onTtsSpeechRateChange = onTtsSpeechRateChange,
                            onToggleLyricsWipeFill = onToggleLyricsWipeFill,
                            onToggleLyricsBlurDepth = onToggleLyricsBlurDepth,
                            onToggleLyricsScaleGlow = onToggleLyricsScaleGlow,
                            onToggleLyricsSpringSlide = onToggleLyricsSpringSlide,
                            onToggleLyricsBeatGlow = onToggleLyricsBeatGlow,
                            onToggleLyricsTypewriter = onToggleLyricsTypewriter,
                                    onToggleLyricsTiltFlip = onToggleLyricsTiltFlip,
                            onSelectLyricsAnimationStyle = onSelectLyricsAnimationStyle,
                            onSelectLyricsFontSize = onSelectLyricsFontSize,
                            onTestNavChime = onTestNavChime,
                            onTestOverspeedAlert = onTestOverspeedAlert,
                            onTestCall = onTestCall,
                            onTestNotification = onTestNotification,
                            onCheckUpdates = onCheckUpdates,
                            onOpenOledHud = onOpenOledHud,
                            onSetHorizonHudEnabled = onSetHorizonHudEnabled,
                            onOpenHorizonHud = {
                                onToggleSettings()
                                onSetHorizonHudEnabled(true)
                            },
                            onTriggerTestSos = onTriggerTestSos,
                            onOpenFeedback = onOpenFeedback,
                            onReset = onResetSettings
                        )
                    }

                    // In-app Feedback / Bug Report Dialog (overlays Settings cleanly, respects 86.dp bottom taskbar)
                    AnimatedVisibility(
                        visible = showFeedbackDialog && feedbackRepository != null,
                        enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.96f, animationSpec = tween(220, easing = FastOutSlowInEasing)),
                        exit = fadeOut(tween(150))
                    ) {
                        feedbackRepository?.let { repo ->
                            com.redline.os.feature.feedback.FeedbackDialog(
                                feedbackRepo = repo,
                                onClose = onCloseFeedback
                            )
                        }
                    }
                }
            }
        }

        // Floating Top-Center Liquid Glass Alert Toast (above map & media deck, never hides controls)
        AnimatedVisibility(
            visible = activeAlert != null && !showOverspeedFlash && activeSosImpactG == null && !showRouteLauncher && !showSettings,
            enter = fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                slideInVertically(tween(260, easing = FastOutSlowInEasing)) { -it } +
                scaleIn(
                    initialScale = 0.94f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                ),
            exit = fadeOut(tween(170, easing = FastOutSlowInEasing)) +
                slideOutVertically(tween(170, easing = FastOutSlowInEasing)) { -it / 2 } +
                scaleOut(targetScale = 0.94f, animationSpec = tween(160)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp, start = 16.dp, end = 16.dp)
        ) {
            activeAlert?.let { alert ->
                val tone = when (alert.severity) {
                    AlertSeverity.SUCCESS -> c.success
                    AlertSeverity.WARNING -> c.warning
                    AlertSeverity.DANGER -> c.danger
                    AlertSeverity.INFO -> Color(0xFF38BDF8)
                }
                val isHorizon = brushes.isHorizon
                Box(
                    modifier = Modifier
                        .height(40.dp)
                        .redLineHudPill(cornerOverride = if (isHorizon) 10.dp else 20.dp, borderAccent = tone)
                        .background(c.bgPanel.copy(alpha = if (isHorizon) 0.96f else 0.88f))
                        .clickable(onClick = onDismissAlert)
                ) {
                    if (!isHorizon) {
                        Box(
                            modifier = Modifier.matchParentSize(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            GlassTopReflection()
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxHeight(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isHorizon) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .fillMaxHeight()
                                    .background(tone)
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (isHorizon) 7.dp else 8.dp)
                                    .background(tone, if (isHorizon) RoundedCornerShape(2.dp) else CircleShape)
                            )
                            Text(
                                alert.title,
                                color = if (isHorizon) c.textPrimary else tone,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.8.sp,
                                maxLines = 1
                            )
                            if (alert.message.isNotBlank()) {
                                if (isHorizon) {
                                    Text("•", color = tone.copy(alpha = 0.85f), fontSize = 10.sp, fontWeight = FontWeight.Black)
                                }
                                Text(
                                    alert.message,
                                    color = if (isHorizon) c.textSecondary else c.textPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isHorizon) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Dismiss",
                                    tint = c.textSecondary.copy(alpha = 0.72f),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // (OverspeedFlashOverlay hoisted above HorizonSchematicHud so BOTH UI styles display cleanly!)

        // City Exit / Entry Announcement + Safety Reminder + 1-Tap Suggested Speed Limit
        AnimatedVisibility(
            visible = cityZonePrompt != null && !showOverspeedFlash && activeSosImpactG == null,
            enter = fadeIn(tween(240, easing = FastOutSlowInEasing)) + slideInVertically(tween(280, easing = FastOutSlowInEasing)) { -it },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 64.dp, start = 16.dp, end = 16.dp)
        ) {
            cityZonePrompt?.let { prompt ->
                val tone = if (prompt.isExitingCity) c.warning else Color(0xFF38BDF8)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(c.bgCockpit.copy(alpha = 0.96f))
                        .border(1.5.dp, tone.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = if (prompt.isExitingCity) Icons.Rounded.TwoWheeler else Icons.Rounded.Place,
                        contentDescription = null,
                        tint = tone,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (prompt.isExitingCity) "LEAVING ${prompt.cityName.uppercase(Locale.US)} • HIGHWAY MODE"
                            else "WELCOME TO ${prompt.cityName.uppercase(Locale.US)}",
                            color = tone,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = prompt.safetyTip,
                            color = c.textPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(tone)
                            .clickable { onApplyCityZoneLimit(prompt.suggestedLimitKmh) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Set ${prompt.suggestedLimitKmh}",
                            color = Color.Black,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Dismiss",
                        tint = c.textSecondary,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable(onClick = onDismissCityZone)
                    )
                }
            }
        }

        // (RideCompleteOverlay hoisted above HorizonSchematicHud so BOTH UI styles render cleanly!)

        // Full-Screen Expanded Now Playing Theater (visualizer + lyrics + color sync + gestures)
        AnimatedVisibility(
            visible = showExpandedMedia && activeSosImpactG == null,
            enter = fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                scaleIn(initialScale = 0.94f, animationSpec = tween(240, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(160)) + scaleOut(targetScale = 0.96f),
        ) {
            val audioMgr = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
            ExpandedNowPlayingOverlay(
                media = media,
                lyrics = lyrics,
                localState = localPlayerState,
                glowAccent = sharedArtGlow ?: c.accent,
                artColorSyncEnabled = artColorSyncEnabled,
                animationStyle = prefs.lyricsAnimationStyle,
                onToggleArtColorSync = { artColorSyncEnabled = !artColorSyncEnabled },
                onCycleCrossfade = {
                    onCycleLocalCrossfade()
                },
                onCycleSleepTimer = {
                    onCycleLocalSleepTimer()
                },
                onPlayPause = onMediaPlayPause,
                onNext = onMediaNext,
                onPrev = onMediaPrev,
                onSeekTo = onMediaSeekTo,
                onToggleShuffle = onMediaToggleShuffle,
                onCycleRepeat = onMediaCycleRepeat,
                onAdjustVolume = { raise ->
                    audioMgr.adjustStreamVolume(
                        AudioManager.STREAM_MUSIC,
                        if (raise) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
                        0,
                    )
                },
                onRequestLyrics = onRequestLyrics,
                onClose = { showExpandedMedia = false },
                isHorizonStyle = prefs.horizonHudEnabled,
                isDaylight = prefs.isDaylight,
                onSkipQueueItem = onMediaSkipQueueItem,
            )
        }

        // Persistent Switchable "Horizon OS" Blueprint Schematic (2nd full UI option)
        // Automatically yields cleanly to Route Launcher, Full Garage, Full Library, Feedback, and SOS overlays.
        AnimatedVisibility(
            visible = showHorizonShell,
            enter = fadeIn(tween(durationMillis = 480, easing = uiMorphEase)) +
                scaleIn(initialScale = 1.085f, animationSpec = tween(durationMillis = 560, easing = uiMorphEase)),
            exit = fadeOut(tween(durationMillis = 340, easing = FastOutSlowInEasing)) +
                scaleOut(targetScale = 1.06f, animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing)),
        ) {
            HorizonSchematicHud(
                prefs = prefs,
                telemetry = telemetry,
                liveStats = liveRideStats,
                activeBike = activeBike,
                rides = rides,
                fuelLogs = fuelLogs,
                iceCard = iceCard,
                isRideRecording = isRideRecording,
                media = media,
                localPlayerState = localPlayerState,
                lyrics = lyrics,
                activeAlert = activeAlert,
                routeWeatherAlert = routeWeatherAlert,
                activeRoute = activeRoute,
                routeProgressIndex = routeProgressIndex,
                hazardPins = hazards,
                memoPins = memos,
                parkingPin = parkingPin,
                roadAlertNodes = roadAlertNodes,
                fuelStops = fuelStops,
                recenterNonce = recenterNonce,
                onDeleteHazardPin = onDeleteHazardPin,
                onDeleteVoiceMemoPin = onDeleteVoiceMemoPin,
                onClearParkingPin = onClearParkingPin,
                onClearAllPins = onClearAllPins,
                onMediaPlayPause = onMediaPlayPause,
                onMediaNext = onMediaNext,
                onMediaPrev = onMediaPrev,
                onMediaSeekTo = onMediaSeekTo,
                onMediaToggleShuffle = onMediaToggleShuffle,
                onMediaCycleRepeat = onMediaCycleRepeat,
                onLocalTogglePlayPause = onLocalTogglePlayPause,
                onLocalNext = onLocalNext,
                onLocalPrev = onLocalPrev,
                onRequestLyrics = onRequestLyrics,
                onOpenExpandedMedia = { showExpandedMedia = true },
                onToggleDaylight = onToggleDaylight,
                onToggleAutoDaylight = onToggleAutoDaylight,
                onToggleFlip = onToggleFlip,
                onSelectAccent = onSelectAccent,
                onBrightnessChange = onBrightnessChange,
                onToggleNavMute = onToggleNavMute,
                onCycleSpeedLimit = onCycleSpeedLimit,
                onSelectSpeedLimit = onSelectSpeedLimit,
                onToggleAutoSpeedLimit = onToggleAutoSpeedLimit,
                onToggleRoadAlerts = onToggleRoadAlerts,
                onToggleAutoPauseRide = onToggleAutoPauseRide,
                onRecenter = onRecenter,
                onSelectMapStyle = onSelectMapStyle,
                onToggleTraffic = onToggleTrafficOverlay,
                onToggleOrientation = onToggleOrientation,
                onResetPeakLean = onResetPeakLean,
                onSelectDuckingMode = onSelectDuckingMode,
                onTtsVolumeChange = onTtsVolumeChange,
                onMusicDuckChange = onMusicDuckChange,
                onTtsSpeechRateChange = onTtsSpeechRateChange,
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
                onResetSettings = onResetSettings,
                onDropHazardPin = onDropHazardPin,
                onFindFuelStops = onFindFuelStops,
                onTriggerVoice = onTriggerVoiceCommand,
                onShareBeacon = onShareRideBeacon,
                onDismissAlert = onDismissAlert,
                onDismissRouteWeather = onDismissRouteWeather,
                onToggleRideRecording = onToggleRideRecording,
                onExportRideGpx = onExportRideGpx,
                onDeleteRide = onDeleteRide,
                onOpenFullGarage = { onSelectTab(ActiveTab.RIDES) },
                onOpenFullLibrary = { onSelectTab(ActiveTab.LIBRARY) },
                onNotify = onNotify,
                onEndRoute = onEndRoute,
                onTriggerSos = onTriggerTestSos,
                onOpenRouteLauncher = onOpenRouteLauncher,
                onSwitchToLiquidGlass = { onSetHorizonHudEnabled(false) },
                incomingCall = incomingCall,
                activeNotification = activeNotification,
                onAnswerCall = onAnswerCall,
                onDeclineCall = onDeclineCall,
                onOpenNotification = onOpenNotification,
                onDismissNotification = onDismissNotification,
                onMediaSkipQueueItem = onMediaSkipQueueItem,
                isMapActive = showHorizonShell && !showSettings && !showRouteLauncher && !showExpandedMedia && !showOledHud && completedRideBanner == null,
            )
        }

        // Dedicated Horizon Blueprint OS Screens (full-screen CAD layouts, zero Liquid Glass taskbar underneath)
        AnimatedVisibility(
            visible = prefs.horizonHudEnabled && activeTab == ActiveTab.LIBRARY && !showSettings && !showRouteLauncher,
            enter = fadeIn(tween(200, easing = FastOutSlowInEasing)) + scaleIn(initialScale = 0.97f, animationSpec = tween(220)),
            exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.98f, animationSpec = tween(160)),
        ) {
            HorizonLibraryScreen(
                isDaylight = prefs.isDaylight,
                accentColor = c.accent,
                media = media,
                localPlayer = localPlayerState,
                prefs = prefs,
                speedKmh = telemetry.speedKmh,
                onOpenActiveApp = onOpenActiveMediaApp,
                onPlayLocalQueue = onPlayLocalQueue,
                onLocalTogglePlayPause = onLocalTogglePlayPause,
                onLocalNext = onLocalNext,
                onLocalPrev = onLocalPrev,
                onLocalSeekBy = onLocalSeekBy,
                onToggleSmartMood = onToggleSmartMood,
                onToggleSpeedAdaptiveVol = onToggleSpeedAdaptiveVol,
                onToggleBtAutoResume = onToggleBtAutoResume,
                onNotify = onNotify,
                onClose = { onSelectTab(ActiveTab.NAV) },
            )
        }

        AnimatedVisibility(
            visible = prefs.horizonHudEnabled && activeTab == ActiveTab.RIDES && !showSettings && !showRouteLauncher,
            enter = fadeIn(tween(200, easing = FastOutSlowInEasing)) + scaleIn(initialScale = 0.97f, animationSpec = tween(220)),
            exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.98f, animationSpec = tween(160)),
        ) {
            HorizonGarageScreen(
                isDaylight = prefs.isDaylight,
                accentColor = c.accent,
                bikes = bikes,
                activeBikeId = prefs.activeBikeId,
                services = services,
                fuelLogs = fuelLogs,
                rides = rides,
                badges = badges,
                documents = documents,
                parkingPin = parkingPin,
                iceCard = iceCard,
                hazardCount = hazards.size,
                memoCount = memos.size,
                coveredKm = telemetry.coveredKm,
                leanDeg = telemetry.leanDeg,
                liveStats = liveRideStats,
                isRideRecording = isRideRecording,
                onSelectBike = onSelectBike,
                onMarkServiceDone = onMarkServiceDone,
                onLogFuel = onLogFuel,
                onToggleRideRecording = onToggleRideRecording,
                onExportRideGpx = onExportRideGpx,
                onShareRideCard = onShareRideCard,
                onDeleteRide = onDeleteRide,
                onCalibrateLeanZero = onCalibrateLeanZero,
                onClose = { onSelectTab(ActiveTab.NAV) },
            )
        }

        AnimatedVisibility(
            visible = prefs.horizonHudEnabled && showRouteLauncher,
            enter = fadeIn(tween(200, easing = FastOutSlowInEasing)) + scaleIn(initialScale = 0.97f, animationSpec = tween(220)),
            exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.98f, animationSpec = tween(160)),
        ) {
            val savedPlaces = remember(prefs.savedPlacesCsv) {
                RoutePlanningHelpers.decodeSavedPlaces(prefs.savedPlacesCsv)
            }
            val avoidOptions = remember(prefs.avoidTolls, prefs.avoidHighways, prefs.avoidUnpaved) {
                RouteAvoidOptions(prefs.avoidTolls, prefs.avoidHighways, prefs.avoidUnpaved)
            }
            HorizonRouteLauncherScreen(
                isDaylight = prefs.isDaylight,
                accentColor = c.accent,
                originLabel = originLabel,
                searchQuery = searchQuery,
                suggestions = suggestions,
                routeHistory = routeHistory,
                activeRoute = activeRoute,
                routeCandidates = routeCandidates,
                savedPlaces = savedPlaces,
                avoidOptions = avoidOptions,
                selectedProfile = routeProfile,
                typingLocked = prefs.movingLockoutEnabled && telemetry.speedKmh > 10f,
                isRouting = isRouting,
                routeError = routeError,
                onQueryChange = onSearchQueryChange,
                onClearQuery = onClearSearchQuery,
                onFetchGps = onFetchGps,
                onSelectProfile = onSelectRouteProfile,
                onSelectSuggestion = onSelectSuggestion,
                onSelectHistory = onSelectHistory,
                onDeleteHistory = onDeleteHistory,
                onClearHistory = onClearHistory,
                onSelectSavedPlace = onSelectSavedPlace,
                onSavePlaceSlot = onSavePlaceSlot,
                onQuickFind = onQuickFindNearby,
                onGenerateLoop = onGenerateScenicLoop,
                onReverseRoute = onReverseActiveRoute,
                onToggleAvoidTolls = onToggleAvoidTolls,
                onToggleAvoidHighways = onToggleAvoidHighways,
                onToggleAvoidUnpaved = onToggleAvoidUnpaved,
                onCompareRoutes = onCompareRoutes,
                onSelectComparedRoute = onSelectComparedRoute,
                onClearCandidates = onClearRouteCandidates,
                onStartRoute = onStartRoute,
                onImportGpx = onImportGpx,
                onGpxError = onGpxError,
                onEndRoute = onEndRoute,
                onClose = onCloseRouteLauncher,
            )
        }

        // Floating Mini Player Pill when browsing non-media overlays (Route / Settings / Garage)
        val showMiniPill = (showSettings || showRouteLauncher || activeTab == ActiveTab.RIDES) &&
            !showExpandedMedia &&
            !showOledHud &&
            completedRideBanner == null &&
            activeSosImpactG == null &&
            (media.isPlaying || localPlayerState.isPlaying)
        AnimatedVisibility(
            visible = showMiniPill,
            enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 2 },
            exit = fadeOut(tween(140)) + slideOutVertically(tween(160)) { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = if (prefs.horizonHudEnabled) 56.dp else 92.dp),
        ) {
            val useLocalPill = localPlayerState.isPlaying || (localPlayerState.currentTrack != null && !media.isPlaying)
            val pillTitle = if (useLocalPill) localPlayerState.currentTrack?.title ?: media.title else media.title
            val pillArtist = if (useLocalPill) localPlayerState.currentTrack?.artist ?: media.artist else media.artist
            val pillPos = if (useLocalPill) localPlayerState.positionMs else media.positionMs
            val pillDur = if (useLocalPill) localPlayerState.durationMs else media.durationMs
            val pillPlaying = if (useLocalPill) localPlayerState.isPlaying else media.isPlaying
            val pillContext = LocalContext.current
            com.redline.os.feature.media.FloatingMiniPlayerPill(
                title = pillTitle,
                artist = pillArtist,
                isPlaying = pillPlaying,
                positionMs = pillPos,
                durationMs = pillDur,
                isHorizonStyle = prefs.horizonHudEnabled,
                horizonBg = if (prefs.isDaylight) Color(0xFFF6F9FC) else Color(0xFF0E161F),
                horizonInk = if (prefs.isDaylight) Color(0xFF0D1726) else Color(0xFFE6EEF7),
                horizonLine = if (prefs.isDaylight) Color(0xFF0D1726).copy(alpha = 0.28f) else Color(0xFFE6EEF7).copy(alpha = 0.45f),
                accent = c.accent,
                onPlayPause = if (useLocalPill) onLocalTogglePlayPause else onMediaPlayPause,
                onPrev = if (useLocalPill) onLocalPrev else onMediaPrev,
                onNext = if (useLocalPill) onLocalNext else onMediaNext,
                onOpenOutput = { com.redline.os.feature.media.AudioOutputHelper.openOutputSwitcher(pillContext) },
                onExpand = { showExpandedMedia = true },
            )
        }

        // Dramatic sci-fi dual-beam morph sweep played strictly on Liquid Glass ↔ Horizon OS switch
        HudMorphTransitionOverlay(
            horizonModeEnabled = prefs.horizonHudEnabled,
            accentColor = c.accent,
        )

        // Whisper-soft radial iris wash smoothing Dark ↔ Light transitions across the entire viewport
        ThemeIrisOverlay(isDaylight = prefs.isDaylight)

        // Redesigned High-Speed Flash Overlay — hoisted ABOVE BOTH Liquid Glass & Horizon Blueprint OS
        if (showOverspeedFlash) {
            val effSpeed = if (isOverspeed) telemetry.speedKmh else (prefs.overspeedLimitKmh + 12f)
            val roastCaption = LocalOverspeedRoastLine.current
            if (prefs.horizonHudEnabled) {
                HorizonOverspeedFlash(
                    speedKmh = effSpeed,
                    limitKmh = prefs.overspeedLimitKmh,
                    roastCaption = roastCaption,
                    isDaylight = prefs.isDaylight,
                )
            } else {
                LiquidGlassOverspeedFlash(
                    speedKmh = effSpeed,
                    limitKmh = prefs.overspeedLimitKmh,
                    roastCaption = roastCaption,
                    isDaylight = prefs.isDaylight,
                )
            }
        }

        // Ride Complete Debrief Overlay — hoisted ABOVE BOTH Liquid Glass & Horizon Blueprint OS
        AnimatedVisibility(
            visible = completedRideBanner != null && activeSosImpactG == null,
            enter = fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                scaleIn(initialScale = 0.92f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)),
            exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.95f)
        ) {
            completedRideBanner?.let { b ->
                if (prefs.horizonHudEnabled) {
                    HorizonRideCompleteOverlay(
                        banner = b,
                        isDaylight = prefs.isDaylight,
                        accentColor = c.accent,
                        onShareCard = onShareCompletedRide,
                        onShareGpx = onShareCompletedRideGpx,
                        onSaveParkingPin = onSaveArrivalParkingPin,
                        onRenameRide = onRenameCompletedRide,
                        onDismiss = onDismissCompletedRide
                    )
                } else {
                    RideCompleteOverlay(
                        banner = b,
                        onShareCard = onShareCompletedRide,
                        onShareGpx = onShareCompletedRideGpx,
                        onSaveParkingPin = onSaveArrivalParkingPin,
                        onRenameRide = onRenameCompletedRide,
                        onDismiss = onDismissCompletedRide
                    )
                }
            }
        }

        // GitHub Auto-Update Popup — hoisted above BOTH Liquid Glass and Horizon Blueprint OS
        val showUpdatePopup = updateState is UpdateUiState.Checking ||
            updateState is UpdateUiState.UpToDate ||
            updateState is UpdateUiState.Available ||
            updateState is UpdateUiState.Downloading ||
            updateState is UpdateUiState.ReadyToInstall ||
            updateState is UpdateUiState.SignatureMismatch ||
            (updateState is UpdateUiState.Error && !updateState.silent)

        AnimatedVisibility(
            visible = showUpdatePopup,
            enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.92f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)),
            exit = fadeOut(tween(160)) + scaleOut(targetScale = 0.94f, animationSpec = tween(160))
        ) {
            AppUpdatePopupOverlay(
                state = updateState,
                onDownloadAndInstall = onStartUpdateDownload,
                onInstallNow = onInstallUpdate,
                onRetry = onCheckUpdates,
                onDismiss = onDismissUpdate
            )
        }

        // Rain-Lock touch shield (absorbs stray raindrop taps; hold 1.1s to unlock; SOS still breaks through)
        AnimatedVisibility(
            visible = rainLocked && activeSosImpactG == null,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(180)),
        ) {
            RainLockOverlay(onUnlock = { rainLocked = false })
        }

        AnimatedVisibility(
            visible = activeSosImpactG != null,
            enter = fadeIn(tween(240)) + scaleIn(initialScale = 1.04f, animationSpec = tween(280, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(200))
        ) {
            activeSosImpactG?.let { g ->
                val gpsLabel = String.format(Locale.US, "%.4f, %.4f", telemetry.latitude, telemetry.longitude)
                CrashSosOverlay(
                    impactG = g,
                    gpsLabel = gpsLabel,
                    riderName = iceCard.riderName,
                    bloodGroup = iceCard.bloodGroup,
                    allergies = iceCard.allergies,
                    emergencyContactName = iceCard.emergencyContactName,
                    emergencyPhone = iceCard.emergencyPhone,
                    bikePlate = activeBike?.plate ?: "--",
                    dispatchStatus = sosDispatchStatus,
                    onSosBeep = onSosBeep,
                    onCancel = onCancelSos,
                    onDispatched = onSosDispatched
                )
            }
        }

    }
}

@Composable
private fun HudMorphTransitionOverlay(
    horizonModeEnabled: Boolean,
    accentColor: Color,
) {
    var initialized by remember { mutableStateOf(false) }
    var isSweeping by remember { mutableStateOf(false) }
    var toHorizon by remember { mutableStateOf(horizonModeEnabled) }
    val sweep = remember { Animatable(0f) }
    val ease = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }

    LaunchedEffect(horizonModeEnabled) {
        if (!initialized) {
            initialized = true
            return@LaunchedEffect
        }
        toHorizon = horizonModeEnabled
        isSweeping = true
        sweep.snapTo(0f)
        sweep.animateTo(1f, animationSpec = tween(durationMillis = 640, easing = ease))
        isSweeping = false
    }

    if (!isSweeping) return

    val beamTint = if (toHorizon) Color(0xFF38BDF8) else accentColor
    val secondaryTint = if (toHorizon) Color(0xFF93C5FD) else Color(0xFFF59E0B)
    Canvas(modifier = Modifier.fillMaxSize()) {
        val p = sweep.value
        val fadeEnvelope = when {
            p < 0.14f -> p / 0.14f
            p > 0.72f -> ((1f - p) / 0.28f).coerceIn(0f, 1f)
            else -> 1f
        }
        if (fadeEnvelope <= 0.005f) return@Canvas

        val w = size.width
        val h = size.height
        val x = if (toHorizon) p * w else (1f - p) * w
        val echoX = if (toHorizon) (p * w) - 34.dp.toPx() else ((1f - p) * w) + 34.dp.toPx()
        val trailW = 210.dp.toPx()
        val glowW = 34.dp.toPx()

        // 1. Momentary atmospheric flash wash (gives gaming/sci-fi impact with zero idle cost)
        drawRect(
            color = beamTint.copy(alpha = 0.09f * fadeEnvelope * (1f - p)),
            size = size,
        )

        // 2. Soft energy trailing wash behind leading laser beam
        val trailBrush = if (toHorizon) {
            Brush.horizontalGradient(
                colors = listOf(Color.Transparent, beamTint.copy(alpha = 0.28f * fadeEnvelope)),
                startX = x - trailW,
                endX = x,
            )
        } else {
            Brush.horizontalGradient(
                colors = listOf(beamTint.copy(alpha = 0.28f * fadeEnvelope), Color.Transparent),
                startX = x,
                endX = x + trailW,
            )
        }
        drawRect(
            brush = trailBrush,
            topLeft = Offset(if (toHorizon) x - trailW else x, 0f),
            size = Size(trailW, h),
        )

        // 3. Momentary tactical scan-line grid peeking through ONLY during the 640ms transition
        val gridSpacing = 38.dp.toPx()
        var gy = gridSpacing
        val gridColor = secondaryTint.copy(alpha = 0.16f * fadeEnvelope)
        while (gy < h) {
            val gStart = if (toHorizon) (x - trailW * 0.72f).coerceAtLeast(0f) else x
            val gEnd = if (toHorizon) x else (x + trailW * 0.72f).coerceAtMost(w)
            if (gEnd > gStart) drawLine(gridColor, Offset(gStart, gy), Offset(gEnd, gy), 0.9.dp.toPx())
            gy += gridSpacing
        }

        // 4. Primary outer glow + echo rail + hot white laser core
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    beamTint.copy(alpha = 0.68f * fadeEnvelope),
                    Color.Transparent,
                ),
                startX = x - glowW,
                endX = x + glowW,
            ),
            topLeft = Offset(x - glowW, 0f),
            size = Size(glowW * 2f, h),
        )
        drawLine(
            color = secondaryTint.copy(alpha = 0.56f * fadeEnvelope),
            start = Offset(echoX, 0f),
            end = Offset(echoX, h),
            strokeWidth = 1.1.dp.toPx(),
        )
        drawLine(
            color = Color.White.copy(alpha = 0.96f * fadeEnvelope),
            start = Offset(x, 0f),
            end = Offset(x, h),
            strokeWidth = 2.4.dp.toPx(),
        )

        // 5. Sci-fi lock-on corner reticle brackets
        val pad = 16.dp.toPx() + (1f - p) * 14.dp.toPx()
        val bl = 26.dp.toPx()
        val bStroke = 1.8.dp.toPx()
        val bCol = Color.White.copy(alpha = 0.78f * fadeEnvelope)
        drawLine(bCol, Offset(pad, pad), Offset(pad + bl, pad), bStroke)
        drawLine(bCol, Offset(pad, pad), Offset(pad, pad + bl), bStroke)
        drawLine(bCol, Offset(w - pad - bl, pad), Offset(w - pad, pad), bStroke)
        drawLine(bCol, Offset(w - pad, pad), Offset(w - pad, pad + bl), bStroke)
        drawLine(bCol, Offset(pad, h - pad), Offset(pad + bl, h - pad), bStroke)
        drawLine(bCol, Offset(pad, h - pad - bl), Offset(pad, h - pad), bStroke)
        drawLine(bCol, Offset(w - pad - bl, h - pad), Offset(w - pad, h - pad), bStroke)
        drawLine(bCol, Offset(w - pad, h - pad - bl), Offset(w - pad, h - pad), bStroke)

        // 6. Dual calibration ticks tracking the laser beam
        val tickHalf = 28.dp.toPx()
        val tickColor = Color.White.copy(alpha = 0.80f * fadeEnvelope)
        drawLine(tickColor, Offset(x - tickHalf, h * 0.14f), Offset(x + tickHalf, h * 0.14f), 1.5.dp.toPx())
        drawLine(tickColor, Offset(x - tickHalf, h * 0.86f), Offset(x + tickHalf, h * 0.86f), 1.5.dp.toPx())
    }
}

@Composable
private fun ThemeIrisOverlay(isDaylight: Boolean) {
    var initialized by remember { mutableStateOf(false) }
    var active by remember { mutableStateOf(false) }
    var goingLight by remember { mutableStateOf(isDaylight) }
    val p = remember { Animatable(0f) }
    val ease = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }

    LaunchedEffect(isDaylight) {
        if (!initialized) {
            initialized = true
            return@LaunchedEffect
        }
        goingLight = isDaylight
        active = true
        p.snapTo(0f)
        p.animateTo(1f, animationSpec = tween(durationMillis = 620, easing = ease))
        active = false
    }
    if (!active) return

    val washColor = if (goingLight) Color(0xFFFFF7ED) else Color(0xFF0F172A)
    Canvas(modifier = Modifier.fillMaxSize()) {
        val t = p.value
        val alpha = (1f - t) * (if (goingLight) 0.24f else 0.28f)
        val radius = size.maxDimension * (0.18f + t * 0.96f)
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(washColor.copy(alpha = alpha), Color.Transparent),
                center = Offset(size.width * 0.5f, size.height * 0.5f),
                radius = radius,
            ),
        )
    }
}

@Composable
private fun MapPanelContainer(
    modifier: Modifier,
    prefs: UserPrefs,
    telemetry: CockpitTelemetryState,
    activeRoute: RouteResult?,
    routeProgressIndex: Int,
    hazardPins: List<HazardPinEntity>,
    memoPins: List<VoiceMemoEntity>,
    parkingPin: ParkingPinEntity?,
    roadAlertNodes: List<RoadAlertNode>,
    fuelStops: List<FuelStop>,
    routeWeatherAlert: RouteWeatherAlert?,
    onDismissRouteWeather: () -> Unit,
    recenterNonce: Int,
    showStylePicker: Boolean,
    hydrationDue: Boolean,
    onToggleStylePicker: () -> Unit,
    onOpenRouteLauncher: () -> Unit,
    onEndRoute: () -> Unit,
    onCycleSpeedLimit: () -> Unit,
    onSelectMapStyle: (MapStyleOption) -> Unit,
    onToggleOrientation: () -> Unit,
    onToggleNavMute: () -> Unit,
    onToggleTraffic: () -> Unit,
    onFindFuelStops: () -> Unit,
    onDropHazardPin: () -> Unit,
    onDropVoiceMemoPin: () -> Unit,
    onDeleteHazardPin: (Long) -> Unit,
    onDeleteVoiceMemoPin: (Long) -> Unit,
    onClearParkingPin: () -> Unit,
    onClearAllPins: () -> Unit,
    onDismissHydration: () -> Unit,
    onRecenter: () -> Unit,
    renderMap: Boolean = true,
    isMapActive: Boolean = true
) {
    val c = LocalRedLineColors.current
    var showPinManager by remember { mutableStateOf(false) }
    var showStepsDrawer by remember { mutableStateOf(false) }
    var elevationProfile by remember { mutableStateOf<RouteElevationProfile?>(null) }
    val elevationRepo = remember { OpenMeteoWeatherRepository() }
    LaunchedEffect(activeRoute) {
        val coords = activeRoute?.coordinates
        elevationProfile = if (coords != null && coords.size >= 3) {
            elevationRepo.fetchRouteElevationProfile(coords)
        } else null
    }
    val totalPinCount = hazardPins.size + memoPins.size + (if (parkingPin != null) 1 else 0)
    LaunchedEffect(totalPinCount) {
        if (totalPinCount == 0) showPinManager = false
    }
    LaunchedEffect(activeRoute) {
        if (activeRoute == null) showStepsDrawer = false
    }
    val activeStepIdx = remember(activeRoute, telemetry.nextTurnStreet) {
        val steps = activeRoute?.steps ?: return@remember -1
        steps.indexOfFirst { it.instruction == telemetry.nextTurnStreet }.takeIf { it >= 0 } ?: 0
    }
    val thenStep = remember(activeRoute, activeStepIdx) {
        val steps = activeRoute?.steps ?: return@remember null
        if (activeStepIdx >= 0) steps.getOrNull(activeStepIdx + 1) else null
    }
    val mapBgTarget = when (prefs.mapStyle) {
        MapStyleOption.STEALTH -> Color(0xFF090B10)
        MapStyleOption.TERRAIN -> Color(0xFF0C1C14)
        MapStyleOption.SATELLITE -> Color(0xFF12231B)
        MapStyleOption.DAYLIGHT -> Color(0xFFEEF1F5)
    }
    val mapBg by animateColorAsState(
        targetValue = mapBgTarget,
        animationSpec = tween(560, easing = com.redline.os.core.ui.theme.RedLineThemeTransitionEasing),
        label = "mapBgSmooth",
    )
    val nextTurnHint = remember(activeRoute, routeProgressIndex) {
        findNextRouteTurnHint(activeRoute, routeProgressIndex)
    }

    Box(
        modifier = modifier
            .background(mapBg)
            .border(1.dp, c.borderHairline)
    ) {
        if (renderMap) {
            MapLibreMapView(
                modifier = Modifier.fillMaxSize(),
                styleOption = prefs.mapStyle,
                brandAccent = prefs.brandAccent,
                orientationMode = prefs.mapOrientation,
                riderMarkerStyle = prefs.riderMarker,
                trafficOverlayEnabled = prefs.trafficOverlayEnabled,
                headingConeEnabled = false,
                rangeRingsEnabled = prefs.mapRangeRingsEnabled,
                contentPadding = MapContentPadding(topFrac = 0.10f, bottomFrac = 0.09f),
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
                recenterNonce = recenterNonce
            )
        }

        // Subtle time-of-day atmospheric edge tint (dawn/dusk golden hour, indigo night)
        MapTimeOfDayAtmosphereOverlay(modifier = Modifier.fillMaxSize())

        // Live Rain / Storm diagonal streaks when weather API reports precipitation (zero cost when dry)
        val isStormWx = remember(routeWeatherAlert, telemetry.weatherText) {
            routeWeatherAlert?.kind == WeatherHazardKind.STORM ||
                telemetry.weatherText.contains("storm", ignoreCase = true)
        }
        val isRainWx = remember(isStormWx, routeWeatherAlert, telemetry.weatherText) {
            isStormWx ||
                routeWeatherAlert?.kind == WeatherHazardKind.RAIN ||
                telemetry.weatherText.contains("rain", ignoreCase = true) ||
                telemetry.weatherText.contains("shower", ignoreCase = true)
        }
        MapRainAtmosphereOverlay(
            isRaining = isRainWx,
            isStorm = isStormWx,
            isDaylight = prefs.isDaylight,
            modifier = Modifier.fillMaxSize(),
        )

        // Lean-Responsive Bank Horizon Tilt arc mirroring live motorcycle corner lean angle
        if (prefs.mapLeanHorizonEnabled) {
            MapLeanHorizonOverlay(
                leanDeg = telemetry.leanDeg,
                accentColor = c.accent,
                isHorizonStyle = false,
                isDaylight = prefs.isDaylight,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Zero-allocation edge effects: High-Speed Vignette + Overspeed Pulse + Live Lean Corner Glow
        MapSpeedAndLeanEdgeGlow(
            modifier = Modifier.fillMaxSize(),
            speedKmh = telemetry.speedKmh,
            overspeedLimitKmh = prefs.overspeedLimitKmh,
            leanDeg = telemetry.leanDeg,
            accentColor = c.accent
        )

        // Next-Turn Directional Edge Sweep within 120m of a left/right turn
        if (telemetry.isRouteActive) {
            MapNextTurnEdgeSweep(
                turnDirectionText = telemetry.nextTurnStreet,
                turnDistMeters = nextTurnHint?.first,
                accentColor = c.accent,
                isHorizonStyle = false,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Box(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            // Sleek scrolling Horizon Compass Tape centered below the top turn bar
            if (prefs.mapCompassRoseEnabled) {
                MapHorizonCompassTape(
                    bearingDeg = telemetry.bearingDeg,
                    accentColor = c.accent,
                    isHorizonStyle = false,
                    isDaylight = prefs.isDaylight,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 60.dp),
                )
            }
            // Live Arrival Clock & Traffic Delay Pill along bottom center when routing
            if (activeRoute != null && telemetry.isRouteActive) {
                val remainMins = remember(telemetry.distLeftKm, activeRoute) {
                    val ratio = if (activeRoute.distanceKm > 0.1) (telemetry.distLeftKm / activeRoute.distanceKm).coerceIn(0.0, 1.0) else 0.0
                    (activeRoute.durationMinutes * ratio).toInt().coerceAtLeast(1)
                }
                MapArrivalEtaPill(
                    remainingKm = telemetry.distLeftKm,
                    durationMinutes = remainMins,
                    trafficDelayMinutes = activeRoute.trafficDelayMinutes,
                    accentColor = c.accent,
                    isHorizonStyle = false,
                    isDaylight = prefs.isDaylight,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp),
                )
            }
            // Top HUD Strip: Turn Banner + Route / GPX + Speed Sign + Compass (balanced center axis)
            Row(
                modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val turnIcon = resolveCockpitTurnIcon(telemetry.nextTurnStreet, telemetry.isRouteActive)
                val turnDistM = parseCockpitTurnMeters(telemetry.nextTurnText)
                val turnProgress = if (telemetry.isRouteActive && turnDistM != null) {
                    (1f - (turnDistM / 500f).coerceIn(0f, 1f)).coerceIn(0.06f, 1f)
                } else 0f
                val smoothTurnProgress by animateFloatAsState(
                    targetValue = turnProgress,
                    animationSpec = tween(320, easing = FastOutSlowInEasing),
                    label = "turnDistBar",
                )
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .redLineHudPill(cornerOverride = 20.dp)
                            .clickable(enabled = activeRoute != null && (activeRoute.steps.isNotEmpty())) {
                                showStepsDrawer = !showStepsDrawer
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(38.dp).background(c.accent, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(turnIcon, contentDescription = telemetry.nextTurnStreet, tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                telemetry.nextTurnText,
                                color = c.textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                            )
                            Text(
                                telemetry.nextTurnStreet,
                                color = c.textSecondary,
                                fontSize = 10.sp,
                                maxLines = 1,
                                modifier = Modifier
                                    .widthIn(max = 180.dp)
                                    .basicMarquee(
                                        iterations = Int.MAX_VALUE,
                                        repeatDelayMillis = 1200,
                                        initialDelayMillis = 900,
                                        velocity = 34.dp,
                                    ),
                            )
                            if (telemetry.isRouteActive && turnDistM != null) {
                                Box(
                                    modifier = Modifier
                                        .width(124.dp)
                                        .height(3.5.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.22f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(smoothTurnProgress)
                                            .clip(CircleShape)
                                            .background(if (turnDistM <= 120f) c.warning else c.accent)
                                    )
                                }
                            }
                        }
                    }

                    // Next-After-Next Turn Hint mini-pill ("Then Left / Right") with smooth marquee scroll
                    AnimatedVisibility(
                        visible = telemetry.isRouteActive && thenStep != null && !showStepsDrawer,
                        enter = fadeIn(tween(180)) + expandVertically(tween(200)),
                        exit = fadeOut(tween(120)) + shrinkVertically(tween(140)),
                    ) {
                        thenStep?.let { nextUp ->
                            Row(
                                modifier = Modifier
                                    .widthIn(max = 230.dp)
                                    .redLineHudPill(cornerOverride = 999.dp)
                                    .clickable { showStepsDrawer = true }
                                    .padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Text("THEN", color = c.textSecondary, fontSize = 8.sp, fontWeight = FontWeight.Black, letterSpacing = 0.7.sp)
                                Icon(
                                    resolveCockpitTurnIcon(nextUp.instruction, true),
                                    contentDescription = nextUp.instruction,
                                    tint = c.accent,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    nextUp.instruction,
                                    color = c.textPrimary,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .basicMarquee(
                                            iterations = Int.MAX_VALUE,
                                            repeatDelayMillis = 1200,
                                            initialDelayMillis = 700,
                                            velocity = 32.dp,
                                        ),
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        modifier = Modifier
                            .height(38.dp)
                            .redLineHudPill()
                            .clickable(onClick = onOpenRouteLauncher)
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = "Route", tint = c.accent, modifier = Modifier.size(14.dp))
                        Text("Route / GPX", color = c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    AnimatedVisibility(
                        visible = telemetry.isRouteActive,
                        enter = fadeIn(tween(200, easing = FastOutSlowInEasing)) + scaleIn(
                            initialScale = 0.88f,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                        ),
                        exit = fadeOut(tween(150, easing = FastOutSlowInEasing)) + scaleOut(targetScale = 0.88f, animationSpec = tween(150))
                    ) {
                        Row(
                            modifier = Modifier
                                .height(38.dp)
                                .redLineHudPill(cornerOverride = 999.dp, borderAccent = c.danger)
                                .clickable(onClick = onEndRoute)
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = "End Ride", tint = c.danger, modifier = Modifier.size(15.dp))
                            Text("End Ride", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
                        }
                    }
                    val badgeOverspeed = prefs.overspeedLimitKmh > 0 && telemetry.gpsLocked && telemetry.speedKmh > prefs.overspeedLimitKmh
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .border(3.dp, if (badgeOverspeed) c.danger else c.accent, CircleShape)
                            .clickable(onClick = onCycleSpeedLimit),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("${prefs.overspeedLimitKmh}", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(LocalRedLineBrushes.current.hudPillFill)
                            .border(1.dp, if (prefs.mapOrientation == MapOrientationMode.AUTO) c.accent else LocalRedLineBrushes.current.controlRim, CircleShape)
                            .clickable(onClick = onToggleOrientation),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.Explore, contentDescription = "Compass", tint = c.accent, modifier = Modifier.size(13.dp))
                            Text(
                                if (prefs.mapOrientation == MapOrientationMode.AUTO) "AUTO" else "N",
                                color = c.textPrimary,
                                fontSize = 7.sp,
                                lineHeight = 8.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }

            // Tappable Turn-by-Turn Step List Drawer
            AnimatedVisibility(
                visible = showStepsDrawer && activeRoute != null && activeRoute.steps.isNotEmpty(),
                enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.94f, animationSpec = tween(200, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(130)) + scaleOut(targetScale = 0.94f, animationSpec = tween(140)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 68.dp)
            ) {
                val upcomingSteps = remember(activeRoute, activeStepIdx) {
                    val all = activeRoute?.steps.orEmpty()
                    val start = activeStepIdx.coerceAtLeast(0).coerceAtMost((all.size - 1).coerceAtLeast(0))
                    all.drop(start).take(12)
                }
                Column(
                    modifier = Modifier
                        .width(292.dp)
                        .heightIn(max = 260.dp)
                        .redLineHudPill(cornerOverride = 20.dp)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "UPCOMING TURNS (${upcomingSteps.size})",
                            color = c.textPrimary,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.9.sp,
                        )
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Close turns",
                            tint = c.textSecondary,
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .clickable { showStepsDrawer = false },
                        )
                    }
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        upcomingSteps.forEachIndexed { idx, step ->
                            val isNow = idx == 0
                            val distLabel = if (step.distanceMeters >= 1000.0) {
                                String.format(Locale.US, "%.1f km", step.distanceMeters / 1000.0)
                            } else {
                                "${step.distanceMeters.toInt().coerceAtLeast(10)} m"
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .redLineInsetCard(
                                        cornerOverride = 12.dp,
                                        accentRim = if (isNow) c.accent else null,
                                    )
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                Icon(
                                    resolveCockpitTurnIcon(step.instruction, true),
                                    contentDescription = null,
                                    tint = if (isNow) c.accent else c.textPrimary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    step.instruction,
                                    color = c.textPrimary,
                                    fontSize = 10.5.sp,
                                    fontWeight = if (isNow) FontWeight.Black else FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    distLabel,
                                    color = if (isNow) c.accent else c.textSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                )
                            }
                        }
                    }
                }
            }

            // Live Weather Hazard Banner along active route (Rain / Fog / Storm / High Wind)
            AnimatedVisibility(
                visible = routeWeatherAlert != null && !showStepsDrawer,
                enter = fadeIn(tween(220)) + slideInVertically(tween(240, easing = FastOutSlowInEasing)) { -it / 2 },
                exit = fadeOut(tween(160)) + slideOutVertically(tween(160)) { -it / 2 },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 86.dp)
            ) {
                routeWeatherAlert?.let { wx ->
                    val tone = when (wx.kind) {
                        WeatherHazardKind.STORM -> c.danger
                        WeatherHazardKind.RAIN -> Color(0xFF38BDF8)
                        WeatherHazardKind.FOG -> c.warning
                        WeatherHazardKind.HIGH_WIND -> Color(0xFFA855F7)
                    }
                    Row(
                        modifier = Modifier
                            .redLineHudPill(borderAccent = tone)
                            .clickable(onClick = onDismissRouteWeather)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = tone, modifier = Modifier.size(14.dp))
                        Column {
                            Text(wx.title, color = tone, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp)
                            Text(wx.detail, color = c.textPrimary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            // Live Route Mini-Card (Bottom-Left): ETA, remaining km, arrival clock, progress ribbon & tappable elevation spark
            var showFullElevation by remember { mutableStateOf(false) }
            AnimatedVisibility(
                visible = activeRoute != null && !showPinManager && !hydrationDue && !showStylePicker,
                enter = fadeIn(tween(240)) + slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it / 2 },
                exit = fadeOut(tween(160)) + slideOutVertically(tween(160)) { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = 48.dp)
            ) {
                activeRoute?.let { route ->
                    val progFrac = if (route.coordinates.size >= 2) {
                        (routeProgressIndex.toFloat() / route.coordinates.lastIndex).coerceIn(0f, 1f)
                    } else 0f
                    LiveRouteMiniCard(
                        route = route,
                        telemetry = telemetry,
                        progressFrac = progFrac,
                        nextTurnDistMeters = nextTurnHint?.first,
                        elevationProfile = elevationProfile,
                        onToggleElevation = { showFullElevation = !showFullElevation },
                    )
                }
            }

            // Expanded Ghat / Elevation Profile Strip (tap mini-card spark to toggle)
            AnimatedVisibility(
                visible = activeRoute != null && elevationProfile != null && showFullElevation && !hydrationDue && !showStylePicker,
                enter = fadeIn(tween(240)) + slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it / 2 },
                exit = fadeOut(tween(160)) + slideOutVertically(tween(160)) { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 48.dp)
            ) {
                elevationProfile?.let { prof ->
                    val progFrac = if (activeRoute != null && activeRoute.coordinates.size >= 2) {
                        (routeProgressIndex.toFloat() / activeRoute.coordinates.lastIndex).coerceIn(0f, 1f)
                    } else 0f
                    Box(modifier = Modifier.clickable { showFullElevation = false }) {
                        UpcomingElevationStrip(profile = prof, progressFrac = progFrac)
                    }
                }
            }

            // Hydration / Break Reminder banner anchored directly above Recenter
            AnimatedVisibility(
                visible = hydrationDue,
                enter = fadeIn(tween(220)) + slideInVertically(tween(240, easing = FastOutSlowInEasing)) { it / 2 },
                exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 48.dp)
            ) {
                Row(
                    modifier = Modifier
                        .redLineHudPill(cornerOverride = 999.dp, borderAccent = Color(0xFF38BDF8))
                        .clickable(onClick = onDismissHydration)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.WaterDrop, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(14.dp))
                    Text("Hydration Break (${prefs.hydrationMins}m) — Tap OK", color = c.textPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Simplified vertical Map Style Picker popup
            AnimatedVisibility(
                visible = showStylePicker,
                enter = fadeIn(tween(160)) + scaleIn(initialScale = 0.92f, animationSpec = tween(180, easing = FastOutSlowInEasing)) + expandVertically(expandFrom = Alignment.Bottom),
                exit = fadeOut(tween(120)) + shrinkVertically(shrinkTowards = Alignment.Bottom),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 46.dp)
            ) {
                Column(
                    modifier = Modifier
                        .width(132.dp)
                        .redLineHudPill()
                        .padding(4.dp)
                ) {
                    MapStyleOption.entries.forEach { style ->
                        val selected = style == prefs.mapStyle
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) c.surfaceElevated else Color.Transparent)
                                .clickable { onSelectMapStyle(style) }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                style.label,
                                color = if (selected) c.accent else c.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                            if (selected) Text("✓", color = c.accent, fontSize = 12.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }

            // Floating Saved Pins Manager Card (anchored directly above bottom-left pins capsule)
            AnimatedVisibility(
                visible = showPinManager && totalPinCount > 0,
                enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.92f, animationSpec = tween(200, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.92f, animationSpec = tween(140)),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = 48.dp)
            ) {
                Column(
                    modifier = Modifier
                        .width(248.dp)
                        .redLineHudPill(cornerOverride = LocalRedLineUiTokens.current.cardCorner)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "SAVED PINS ($totalPinCount)",
                            color = c.textPrimary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Clear All",
                                color = c.danger,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable {
                                    onClearAllPins()
                                    showPinManager = false
                                }
                            )
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Close pins",
                                tint = c.textSecondary,
                                modifier = Modifier.size(15.dp).clickable { showPinManager = false }
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((totalPinCount * 42).coerceIn(42, 168).dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        parkingPin?.let { pin ->
                            SavedPinRow(
                                icon = Icons.Rounded.Place,
                                tint = Color(0xFF38BDF8),
                                title = pin.label,
                                coords = String.format(Locale.US, "%.4f, %.4f", pin.lat, pin.lng),
                                onDelete = onClearParkingPin
                            )
                        }
                        hazardPins.forEach { h ->
                            SavedPinRow(
                                icon = Icons.Rounded.Warning,
                                tint = c.warning,
                                title = h.label,
                                coords = String.format(Locale.US, "%.4f, %.4f", h.lat, h.lng),
                                onDelete = { onDeleteHazardPin(h.id) }
                            )
                        }
                        memoPins.forEach { m ->
                            SavedPinRow(
                                icon = Icons.Rounded.Mic,
                                tint = Color(0xFF38BDF8),
                                title = m.note,
                                coords = String.format(Locale.US, "%.4f, %.4f", m.lat, m.lng),
                                onDelete = { onDeleteVoiceMemoPin(m.id) }
                            )
                        }
                    }
                }
            }

            // Bottom Map Controls Row: Left Pins | Center Alert Toast | Right Style/Mute/Recenter
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Bottom-left 1-tap offline pins: Hazard + Voice Memo + Traffic + Manage/Delete Pins badge
                Row(
                    modifier = Modifier
                        .height(38.dp)
                        .redLineHudPill()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    SmallMapAction(Icons.Rounded.Warning, c.warning, "Hazard", onDropHazardPin)
                    SmallMapAction(Icons.Rounded.Mic, Color(0xFF38BDF8), "Memo", onDropVoiceMemoPin)
                    SmallMapAction(
                        Icons.Rounded.LocalGasStation,
                        if (fuelStops.isNotEmpty()) Color(0xFF10B981) else c.textSecondary,
                        "Fuel",
                        onFindFuelStops
                    )
                    SmallMapAction(
                        Icons.Rounded.Traffic,
                        if (prefs.trafficOverlayEnabled) c.success else c.textSecondary,
                        "Traffic",
                        onToggleTraffic
                    )
                    AnimatedVisibility(
                        visible = totalPinCount > 0,
                        enter = fadeIn(tween(200, easing = FastOutSlowInEasing)) + scaleIn(
                            initialScale = 0.85f,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                        ),
                        exit = fadeOut(tween(150, easing = FastOutSlowInEasing)) + scaleOut(targetScale = 0.85f, animationSpec = tween(150))
                    ) {
                        Row(
                            modifier = Modifier
                                .height(30.dp)
                                .redLineGlassChip(active = showPinManager, accentColor = if (showPinManager) c.danger else null)
                                .clickable { showPinManager = !showPinManager }
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                Icons.Rounded.PushPin,
                                contentDescription = "Manage pins",
                                tint = if (showPinManager) Color.White else c.textPrimary,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                "$totalPinCount",
                                color = if (showPinManager) Color.White else c.textPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // Bottom-right glass capsules: Style | TTS Mute | Recenter
                Row(
                    modifier = Modifier
                        .height(38.dp)
                        .redLineHudPill()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    MiniPillButton(prefs.mapStyle.label, onClick = onToggleStylePicker)
                    SmallMapAction(
                        if (prefs.navVoiceMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        c.textPrimary,
                        "Mute",
                        onToggleNavMute
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onRecenter)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.MyLocation, contentDescription = "Recenter", tint = c.textPrimary, modifier = Modifier.size(14.dp))
                        Text("Recenter", color = c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

    }
}

@Composable
private fun SmallMapAction(icon: ImageVector, tint: Color, desc: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(16.dp))
    }
}


@Composable
private fun SavedPinRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    coords: String,
    onDelete: () -> Unit
) {
    val c = LocalRedLineColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .redLineInsetCard(cornerOverride = 12.dp)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(coords, color = c.textSecondary, fontSize = 9.sp, maxLines = 1)
        }
        Box(
            modifier = Modifier
                .size(28.dp)
                .redLineGlassControl(accentColor = c.danger, shapeOverride = CircleShape)
                .clickable(onClick = onDelete),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Delete, contentDescription = "Delete pin", tint = c.danger, modifier = Modifier.size(14.dp))
        }
    }
}


/**
 * Lightweight Compose overlay rendering:
 * 1. High-speed edge vignette (>75 km/h) shifting to pulsing red on overspeed.
 * 2. Directional corner glow on left/right map edge driven by live IMU lean angle (>10 deg).
 */
@Composable
private fun MapSpeedAndLeanEdgeGlow(
    modifier: Modifier = Modifier,
    speedKmh: Float,
    overspeedLimitKmh: Int,
    leanDeg: Float,
    accentColor: Color
) {
    val isOverspeed = speedKmh > overspeedLimitKmh && overspeedLimitKmh > 0
    val targetSpeedAlpha = when {
        isOverspeed -> 0.44f
        speedKmh >= 75f -> ((speedKmh - 75f) / 60f).coerceIn(0f, 1f) * 0.28f
        else -> 0f
    }
    val smoothSpeedAlphaState = animateFloatAsState(
        targetValue = targetSpeedAlpha,
        animationSpec = tween(durationMillis = 360),
        label = "mapSpeedGlow"
    )
    val smoothLeanState = animateFloatAsState(
        targetValue = leanDeg.coerceIn(-55f, 55f),
        animationSpec = tween(durationMillis = 160),
        label = "mapLeanGlow"
    )

    // Gate 60 FPS infinite pulse strictly on actual overspeed — zero idle animation heat!
    val pulseMulState = if (isOverspeed) {
        val pulseInf = rememberInfiniteTransition(label = "overspeedEdgePulse")
        pulseInf.animateFloat(
            initialValue = 0.72f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 480, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "overspeedEdgeMul"
        )
    } else null

    // Fast path: unmount Canvas completely when cruising below 75 km/h and upright
    if (targetSpeedAlpha <= 0.01f && kotlin.math.abs(leanDeg) <= 10f) return

    Canvas(modifier = modifier) {
        val smoothSpeedAlpha = smoothSpeedAlphaState.value
        val smoothLean = smoothLeanState.value
        val hasLeanGlow = kotlin.math.abs(smoothLean) > 10f
        if (smoothSpeedAlpha <= 0.01f && !hasLeanGlow) return@Canvas

        val w = size.width
        val h = size.height

        if (smoothSpeedAlpha > 0.01f) {
            val glowColor = if (isOverspeed) Color(0xFFEF4444) else accentColor
            val alpha = if (isOverspeed) smoothSpeedAlpha * (pulseMulState?.value ?: 1f) else smoothSpeedAlpha
            val edgeW = w * 0.14f
            val edgeH = h * 0.14f

            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(glowColor.copy(alpha = alpha), Color.Transparent),
                    startX = 0f,
                    endX = edgeW
                )
            )
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, glowColor.copy(alpha = alpha)),
                    startX = w - edgeW,
                    endX = w
                )
            )
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(glowColor.copy(alpha = alpha * 0.7f), Color.Transparent),
                    startY = 0f,
                    endY = edgeH
                )
            )
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, glowColor.copy(alpha = alpha * 0.7f)),
                    startY = h - edgeH,
                    endY = h
                )
            )
        }

        if (hasLeanGlow) {
            val absLean = kotlin.math.abs(smoothLean)
            val intensity = ((absLean - 10f) / 35f).coerceIn(0f, 1f)
            val leanColor = if (absLean >= 30f) Color(0xFFEF4444) else Color(0xFFF59E0B)
            val leanAlpha = 0.14f + intensity * 0.34f
            val span = w * (0.08f + intensity * 0.12f)
            if (smoothLean < 0f) {
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(leanColor.copy(alpha = leanAlpha), Color.Transparent),
                        startX = 0f,
                        endX = span
                    )
                )
            } else {
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, leanColor.copy(alpha = leanAlpha)),
                        startX = w - span,
                        endX = w
                    )
                )
            }
        }

    }
}

/**
 * Finds the nearest upcoming significant bend (>22 deg bearing change) within 300m along active route
 * so the map can smoothly zoom in and display the sonar ripple on that exact vertex.
 */
internal fun findNextRouteTurnHint(route: RouteResult?, progressIndex: Int): Pair<Int, GeoPoint>? {
    if (route == null || route.coordinates.size < 3) return null
    val coords = route.coordinates
    val start = progressIndex.coerceIn(0, coords.lastIndex - 1)
    var accMeters = 0.0
    for (i in start until coords.lastIndex - 1) {
        val a = coords[i]
        val b = coords[i + 1]
        val c = coords[i + 2]
        val loc1 = FloatArray(2)
        val loc2 = FloatArray(2)
        android.location.Location.distanceBetween(a.lat, a.lng, b.lat, b.lng, loc1)
        android.location.Location.distanceBetween(b.lat, b.lng, c.lat, c.lng, loc2)
        accMeters += loc1[0]
        if (accMeters > 300.0) return null
        var delta = (loc2[1] - loc1[1]) % 360f
        if (delta > 180f) delta -= 360f
        if (delta < -180f) delta += 360f
        if (kotlin.math.abs(delta) >= 22f && accMeters >= 8.0) {
            return accMeters.toInt() to b
        }
    }
    return null
}

internal fun resolveCockpitTurnIcon(instruction: String, routeActive: Boolean): ImageVector {
    if (!routeActive) return Icons.Rounded.Navigation
    val t = instruction.lowercase(Locale.US)
    return when {
        "arrive" in t || "destination" in t -> Icons.Rounded.Flag
        "u-turn" in t || "uturn" in t -> Icons.Rounded.UTurnLeft
        "roundabout" in t || "rotary" in t -> Icons.Rounded.RoundaboutLeft
        "sharp left" in t -> Icons.Rounded.TurnSharpLeft
        "sharp right" in t -> Icons.Rounded.TurnSharpRight
        "slight left" in t || "keep left" in t -> Icons.Rounded.TurnSlightLeft
        "slight right" in t || "keep right" in t -> Icons.Rounded.TurnSlightRight
        "left" in t -> Icons.Rounded.TurnLeft
        "right" in t -> Icons.Rounded.TurnRight
        else -> Icons.Rounded.Straight
    }
}

private fun parseCockpitTurnMeters(distText: String): Float? {
    val t = distText.trim().lowercase(Locale.US)
    val num = Regex("""([\d.]+)""").find(t)?.groupValues?.get(1)?.toFloatOrNull() ?: return null
    return when {
        "km" in t -> num * 1000f
        "m" in t -> num
        else -> null
    }
}

@Composable
private fun LiveRouteMiniCard(
    route: RouteResult,
    telemetry: CockpitTelemetryState,
    progressFrac: Float,
    nextTurnDistMeters: Int?,
    elevationProfile: RouteElevationProfile?,
    onToggleElevation: () -> Unit,
) {
    val c = LocalRedLineColors.current
    val emerald = Color(0xFF34D399)
    val delayM = telemetry.trafficDelayMin
    val etaTone = when {
        delayM > 10 -> c.danger
        delayM >= 3 -> c.warning
        else -> c.success
    }
    val arrivalLabel = remember(telemetry.etaText, telemetry.distLeftKm, telemetry.speedKmh) {
        val remMin = telemetry.etaText.filter { it.isDigit() }.toIntOrNull()
        if (remMin != null && remMin > 0) {
            val cal = java.util.Calendar.getInstance().apply { add(java.util.Calendar.MINUTE, remMin) }
            SimpleDateFormat("h:mm a", Locale.US).format(cal.time)
        } else null
    }
    val pctDone = (progressFrac * 100f).toInt().coerceIn(0, 100)
    Column(
        modifier = Modifier
            .widthIn(min = 192.dp, max = 232.dp)
            .redLineHudPill(cornerOverride = 16.dp, borderAccent = etaTone.copy(alpha = 0.55f))
            .clickable(enabled = elevationProfile != null, onClick = onToggleElevation)
            .padding(horizontal = 11.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = route.destinationLabel.ifBlank { "Active Route" },
                color = c.textPrimary,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (nextTurnDistMeters != null && nextTurnDistMeters > 0) {
                val distChip = if (nextTurnDistMeters >= 1000) {
                    String.format(Locale.US, "%.1f km", nextTurnDistMeters / 1000f)
                } else "${nextTurnDistMeters}m"
                Box(
                    modifier = Modifier
                        .padding(start = 6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(c.accent.copy(alpha = 0.22f))
                        .border(0.8.dp, c.accent.copy(alpha = 0.72f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 6.dp, vertical = 1.5.dp),
                ) {
                    Text(distChip, color = Color.White, fontSize = 8.5.sp, fontWeight = FontWeight.Black, style = TextStyle(fontFeatureSettings = "tnum"))
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.Bottom) {
                Text(
                    telemetry.etaText.ifBlank { "--" },
                    color = etaTone,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
                Text(
                    String.format(Locale.US, "• %.1f km", telemetry.distLeftKm),
                    color = c.textSecondary,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
            }
            if (arrivalLabel != null) {
                Text(
                    arrivalLabel,
                    color = c.textPrimary.copy(alpha = 0.85f),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
            }
        }
        // Glowing route progress ribbon with bright rider position tip
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape)
                .background(c.textPrimary.copy(alpha = 0.14f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progressFrac.coerceIn(0.02f, 1f))
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            listOf(c.accent.copy(alpha = 0.70f), etaTone)
                        )
                    ),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "$pctDone% complete",
                color = c.textSecondary,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
            if (elevationProfile != null) {
                val sparkPath = remember { androidx.compose.ui.graphics.Path() }
                val span = (elevationProfile.peakM - elevationProfile.minM).coerceAtLeast(15f)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Canvas(modifier = Modifier.width(44.dp).height(11.dp)) {
                        val pts = elevationProfile.samplesM
                        val stepX = size.width / (pts.size - 1).coerceAtLeast(1)
                        sparkPath.reset()
                        pts.forEachIndexed { idx, alt ->
                            val x = idx * stepX
                            val norm = ((alt - elevationProfile.minM) / span).coerceIn(0f, 1f)
                            val y = size.height - (norm * size.height * 0.85f)
                            if (idx == 0) sparkPath.moveTo(x, y) else sparkPath.lineTo(x, y)
                        }
                        drawPath(sparkPath, color = emerald, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2.dp.toPx()))
                    }
                    Text(
                        String.format(Locale.US, "+%.0fm", elevationProfile.totalClimbM),
                        color = emerald,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Black,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                }
            }
        }
    }
}

@Composable
private fun UpcomingElevationStrip(
    profile: RouteElevationProfile,
    progressFrac: Float,
) {
    val c = LocalRedLineColors.current
    val linePath = remember { androidx.compose.ui.graphics.Path() }
    val fillPath = remember { androidx.compose.ui.graphics.Path() }
    val emerald = Color(0xFF34D399)
    val fillBrush = remember {
        Brush.verticalGradient(listOf(emerald.copy(alpha = 0.42f), Color.Transparent))
    }
    val span = (profile.peakM - profile.minM).coerceAtLeast(15f)
    Column(
        modifier = Modifier
            .width(196.dp)
            .redLineHudPill(cornerOverride = 16.dp)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("GHAT / ELEV", color = c.textSecondary, fontSize = 8.sp, fontWeight = FontWeight.Black, letterSpacing = 0.7.sp)
            Text(
                String.format(Locale.US, "+%.0fm • %.0fm", profile.totalClimbM, profile.peakM),
                color = emerald,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Black,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
        }
        Canvas(modifier = Modifier.fillMaxWidth().height(26.dp)) {
            val pts = profile.samplesM
            val stepX = size.width / (pts.size - 1).coerceAtLeast(1)
            linePath.reset()
            fillPath.reset()
            pts.forEachIndexed { idx, alt ->
                val x = idx * stepX
                val norm = ((alt - profile.minM) / span).coerceIn(0f, 1f)
                val y = size.height - (norm * size.height * 0.80f) - (size.height * 0.10f)
                if (idx == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, size.height)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(size.width, size.height)
            fillPath.close()
            drawPath(fillPath, brush = fillBrush)
            drawPath(linePath, color = emerald, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.6.dp.toPx()))
            val dotIdx = (progressFrac * pts.lastIndex).toInt().coerceIn(0, pts.lastIndex)
            val dotX = dotIdx * stepX
            val dotNorm = ((pts[dotIdx] - profile.minM) / span).coerceIn(0f, 1f)
            val dotY = size.height - (dotNorm * size.height * 0.80f) - (size.height * 0.10f)
            drawCircle(c.accent.copy(alpha = 0.55f), radius = 5.dp.toPx(), center = androidx.compose.ui.geometry.Offset(dotX, dotY))
            drawCircle(Color.White, radius = 2.6.dp.toPx(), center = androidx.compose.ui.geometry.Offset(dotX, dotY))
        }
    }
}

@Composable
private fun AppUpdatePopupOverlay(
    state: UpdateUiState,
    onDownloadAndInstall: (AppUpdateInfo) -> Unit,
    onInstallNow: (File) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalRedLineColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .redLineOverlayBackdrop()
            .clickable(
                enabled = state !is UpdateUiState.Downloading && state !is UpdateUiState.Checking,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(420.dp)
                .redLineGlassCard(cornerOverride = 26.dp, accentRim = c.accent)
                .clickable(enabled = false) {}
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassTopReflection()
            when (state) {
                is UpdateUiState.Checking -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            color = c.accent,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "CHECKING FOR UPDATES",
                                color = c.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.3.sp
                            )
                            Text(
                                "Querying latest GitHub Release...",
                                color = c.textSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
                is UpdateUiState.UpToDate -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Up to date",
                            tint = c.success,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            "YOU'RE UP TO DATE",
                            color = c.success,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.3.sp
                        )
                    }
                    Text(
                        "Installed build matches the latest GitHub release.",
                        color = c.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        state.currentLabel,
                        color = c.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = c.surfaceElevated),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Text("Close", color = c.textPrimary, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = onRetry,
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Text("Check Again", color = Color.White, fontWeight = FontWeight.Black)
                        }
                    }
                }
                is UpdateUiState.Available -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(modifier = Modifier.size(10.dp).background(c.accent, CircleShape))
                        Text("NEW UPDATE AVAILABLE", color = c.accent, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.4.sp)
                    }
                    Text(state.info.title, color = c.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        "Package size: ${state.info.sizeLabel} • From GitHub Releases",
                        color = c.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = c.surfaceElevated),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Text("Later", color = c.textPrimary, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { onDownloadAndInstall(state.info) },
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1.35f).height(44.dp)
                        ) {
                            Text("Update & Install", color = Color.White, fontWeight = FontWeight.Black)
                        }
                    }
                }
                is UpdateUiState.Downloading -> {
                    Text("DOWNLOADING UPDATE • ${state.progressPct}%", color = c.accent, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
                    Text(state.info.title, color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    LinearProgressIndicator(
                        progress = { (state.progressPct / 100f).coerceIn(0f, 1f) },
                        color = c.accent,
                        trackColor = c.surfaceElevated,
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                    )
                    Text("Installer will open automatically when finished...", color = c.textSecondary, fontSize = 10.sp)
                }
                is UpdateUiState.ReadyToInstall -> {
                    Text(
                        if (state.needsPermission) "ALLOW INSTALL PERMISSION" else "READY TO INSTALL",
                        color = if (state.needsPermission) c.warning else c.success,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.2.sp
                    )
                    Text(
                        if (state.needsPermission) "Enable 'Install unknown apps' for RedLine OS, then tap Install Now."
                        else "Update downloaded cleanly. Tap Install Now to apply.",
                        color = c.textPrimary,
                        fontSize = 12.sp
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = c.surfaceElevated),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Text("Close", color = c.textPrimary, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { onInstallNow(state.apkFile) },
                            colors = ButtonDefaults.buttonColors(containerColor = c.success),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1.35f).height(44.dp)
                        ) {
                            Text("Install Now", color = Color.Black, fontWeight = FontWeight.Black)
                        }
                    }
                }
                is UpdateUiState.SignatureMismatch -> {
                    val ctx = LocalContext.current
                    Text(
                        "PACKAGE SIGNATURE CONFLICT",
                        color = c.warning,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.2.sp
                    )
                    Text(
                        "Downloaded APK was signed with a different key than the installed app, so Android won't overwrite it directly.\n" +
                            "Installed: ${state.installedKeyShort} • Update: ${state.downloadedKeyShort}\n\n" +
                            "Uninstall the old build once, then install the new APK (to fix permanently, set DEBUG_KEYSTORE_BASE64 in GitHub Secrets).",
                        color = c.textPrimary,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = c.surfaceElevated),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Text("Close", color = c.textPrimary, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = {
                                val del = Intent(
                                    Intent.ACTION_DELETE,
                                    "package:${ctx.packageName}".toUri()
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                runCatching { ctx.startActivity(del) }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = c.warning),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1.35f).height(44.dp)
                        ) {
                            Text("Uninstall Old", color = Color.Black, fontWeight = FontWeight.Black)
                        }
                    }
                }
                is UpdateUiState.Error -> {
                    Text("UPDATE CHECK FAILED", color = c.danger, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
                    Text(state.message, color = c.textPrimary, fontSize = 12.sp)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = c.surfaceElevated),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Text("Close", color = c.textPrimary, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = onRetry,
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Text("Retry", color = Color.White, fontWeight = FontWeight.Black)
                        }
                    }
                }
                else -> Unit
            }
        }

    }
}
