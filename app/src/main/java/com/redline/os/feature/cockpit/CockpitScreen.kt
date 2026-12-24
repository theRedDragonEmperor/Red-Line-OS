package com.redline.os.feature.cockpit

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.MediaStore
import android.text.format.DateFormat
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Earbuds
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.palette.graphics.Palette
import coil.compose.AsyncImage
import com.redline.os.BuildConfig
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
import com.redline.os.core.model.BtDeviceType
import com.redline.os.core.model.CityZonePrompt
import com.redline.os.core.model.CockpitAlert
import com.redline.os.core.model.CockpitTelemetryState
import com.redline.os.core.model.CompletedRideBanner
import com.redline.os.core.model.DuckingMode
import com.redline.os.core.model.LiveRideStats
import com.redline.os.core.model.LyricsFontSize
import com.redline.os.feature.navigation.FuelStop
import com.redline.os.core.model.MapOrientationMode
import com.redline.os.core.model.MapStyleOption
import com.redline.os.core.model.MediaUiState
import com.redline.os.core.model.RiderMarkerStyle
import com.redline.os.core.model.ThermalChimeMode
import com.redline.os.core.model.UserPrefs
import com.redline.os.core.util.DevicePerfProfile
import com.redline.os.core.ui.theme.LocalRedLineColors
import com.redline.os.feature.calls.IncomingCallState
import com.redline.os.feature.calls.PhoneNotificationToast
import com.redline.os.feature.garage.GarageScreen
import com.redline.os.feature.media.LibraryScreen
import com.redline.os.feature.media.LyricsResult
import com.redline.os.feature.navigation.GeoPoint
import com.redline.os.feature.navigation.MapLibreMapView
import com.redline.os.feature.navigation.PlaceSuggestion
import com.redline.os.feature.watch.WatchBridgeState
import com.redline.os.feature.watch.WatchSettingsTab
import com.redline.os.feature.navigation.RoadAlertNode
import com.redline.os.feature.navigation.RouteLauncherOverlay
import com.redline.os.feature.navigation.RouteProfile
import com.redline.os.feature.navigation.RouteResult
import com.redline.os.feature.navigation.RouteWeatherAlert
import com.redline.os.feature.navigation.WeatherHazardKind
import com.redline.os.feature.update.AppUpdateInfo
import com.redline.os.feature.update.UpdateUiState
import androidx.compose.material3.LinearProgressIndicator
import java.io.File
import com.redline.os.feature.safety.CrashSosOverlay
import com.redline.os.feature.telemetry.ObdSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
    activeAlert: CockpitAlert?,
    activeSosImpactG: Float?,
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
    onFindFuelStops: () -> Unit,
    onDismissRouteWeather: () -> Unit,
    onDismissHydration: () -> Unit,
    onCalibrateLeanZero: () -> Unit,
    onSelectMapStyle: (MapStyleOption) -> Unit,
    onSelectRiderMarker: (RiderMarkerStyle) -> Unit,
    onToggleOrientation: () -> Unit,
    onToggleFlip: () -> Unit,
    onToggleDaylight: () -> Unit,
    onSelectAccent: (BrandAccent) -> Unit,
    onSelectSpeedLimit: (Int) -> Unit,
    onCycleSpeedLimit: () -> Unit,
    onApplyCityZoneLimit: (Int) -> Unit,
    onDismissCityZone: () -> Unit,
    onShareCompletedRide: () -> Unit,
    onShareCompletedRideGpx: () -> Unit,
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
    onSelectLyricsFontSize: (LyricsFontSize) -> Unit,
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
    onShareRideCard: (RideEntity) -> Unit,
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
    onSelectLibraryFolder: (String) -> Unit
) {
    val c = LocalRedLineColors.current
    val context = LocalContext.current
    val isOverspeed = prefs.overspeedLimitKmh > 0 && telemetry.gpsLocked && telemetry.speedKmh > prefs.overspeedLimitKmh
    val showOverspeedFlash = (isOverspeed || testOverspeedActive) && activeSosImpactG == null
    val activeBike = bikes.firstOrNull { it.id == prefs.activeBikeId } ?: bikes.firstOrNull()
    var torchOn by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bgCockpit)
            .then(if (isOverspeed) Modifier.border(3.dp, c.danger) else Modifier)
    ) {
        // Smooth two-way 450ms Crossfade + Scale transition between Full 60/40 Cockpit and OLED Minimal HUD
        AnimatedContent(
            targetState = showOledHud,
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
                                    activeAlert = if (activeSosImpactG == null) activeAlert else null,
                                    onDismissAlert = onDismissAlert,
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
                                    onRecenter = onRecenter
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
                                    onOpenApp = onOpenActiveMediaApp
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
                                runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:"))) }
                            },
                            onToggleTorch = {
                                torchOn = toggleTorch(context, !torchOn)
                            },
                            onToggleSettings = onToggleSettings
                        )
                    }

                    AnimatedVisibility(
                        visible = activeTab == ActiveTab.LIBRARY && !showSettings && !showRouteLauncher,
                        enter = fadeIn(tween(220, easing = FastOutSlowInEasing)) + slideInVertically(tween(240, easing = FastOutSlowInEasing)) { it / 18 },
                        exit = fadeOut(tween(160)) + slideOutVertically(tween(180)) { it / 22 }
                    ) {
                        LibraryScreen(
                            media = media,
                            prefs = prefs,
                            speedKmh = telemetry.speedKmh,
                            onOpenActiveApp = onOpenActiveMediaApp,
                            onToggleSmartMood = onToggleSmartMood,
                            onToggleSpeedAdaptiveVol = onToggleSpeedAdaptiveVol,
                            onToggleBtAutoResume = onToggleBtAutoResume,
                            onSelectFolder = onSelectLibraryFolder,
                            onClose = { onSelectTab(ActiveTab.NAV) }
                        )
                    }

                    AnimatedVisibility(
                        visible = activeTab == ActiveTab.RIDES && !showSettings && !showRouteLauncher,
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
                            onSaveIceCard = onSaveIceCard,
                            onCalibrateLeanZero = onCalibrateLeanZero,
                            onClose = { onSelectTab(ActiveTab.NAV) }
                        )
                    }

                    AnimatedVisibility(
                        visible = showRouteLauncher,
                        enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.96f, animationSpec = tween(220, easing = FastOutSlowInEasing)),
                        exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.97f, animationSpec = tween(160))
                    ) {
                        RouteLauncherOverlay(
                            originLabel = originLabel,
                            searchQuery = searchQuery,
                            suggestions = suggestions,
                            routeHistory = routeHistory,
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
                            onToggleFlip = onToggleFlip,
                            onSelectAccent = onSelectAccent,
                            onSelectRiderMarker = onSelectRiderMarker,
                            onToggleTraffic = onToggleTrafficOverlay,
                            onToggleRoadAlerts = onToggleRoadAlerts,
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
                            onSelectLyricsFontSize = onSelectLyricsFontSize,
                            onTestNavChime = onTestNavChime,
                            onTestOverspeedAlert = onTestOverspeedAlert,
                            onTestCall = onTestCall,
                            onTestNotification = onTestNotification,
                            onCheckUpdates = onCheckUpdates,
                            onOpenOledHud = onOpenOledHud,
                            onTriggerTestSos = onTriggerTestSos,
                            onReset = onResetSettings
                        )
                    }

                    // GitHub Auto-Update Popup (Checking / UpToDate / Available / Downloading / ReadyToInstall / Manual Error)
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
                }
            }
        }

        // Full-screen flashing overspeed takeover (flashes every 5s with chime until speed <= limit, or during Test)
        if (showOverspeedFlash) {
            OverspeedFlashOverlay(
                speedKmh = if (isOverspeed) telemetry.speedKmh else (prefs.overspeedLimitKmh + 12f),
                limitKmh = prefs.overspeedLimitKmh
            )
        }

        // City Exit / Entry Announcement + Safety Reminder + 1-Tap Suggested Speed Limit
        AnimatedVisibility(
            visible = cityZonePrompt != null && !showOverspeedFlash && activeSosImpactG == null,
            enter = fadeIn(tween(240, easing = FastOutSlowInEasing)) + slideInVertically(tween(280, easing = FastOutSlowInEasing)) { -it },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 62.dp, start = 16.dp, end = 16.dp)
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

        // Full-screen Ride Complete Celebration Popup (checkered flag, confetti burst, count-up stats, 15s auto-dismiss)
        AnimatedVisibility(
            visible = completedRideBanner != null && activeSosImpactG == null,
            enter = fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                scaleIn(initialScale = 0.90f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)),
            exit = fadeOut(tween(190)) + scaleOut(targetScale = 0.94f)
        ) {
            completedRideBanner?.let { b ->
                RideCompleteOverlay(
                    banner = b,
                    onShareCard = onShareCompletedRide,
                    onShareGpx = onShareCompletedRideGpx,
                    onDismiss = onDismissCompletedRide
                )
            }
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
                    bloodGroup = iceCard.bloodGroup,
                    allergies = iceCard.allergies,
                    emergencyPhone = iceCard.emergencyPhone,
                    bikePlate = activeBike?.plate ?: "--",
                    onSosBeep = onSosBeep,
                    onCancel = onCancelSos,
                    onDispatched = onSosDispatched
                )
            }
        }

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
    activeAlert: CockpitAlert?,
    onDismissAlert: () -> Unit,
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
    onRecenter: () -> Unit
) {
    val c = LocalRedLineColors.current
    var showPinManager by remember { mutableStateOf(false) }
    val totalPinCount = hazardPins.size + memoPins.size + (if (parkingPin != null) 1 else 0)
    LaunchedEffect(totalPinCount) {
        if (totalPinCount == 0) showPinManager = false
    }
    val mapBg = when (prefs.mapStyle) {
        MapStyleOption.STEALTH -> Color(0xFF090B10)
        MapStyleOption.TERRAIN -> Color(0xFF0C1C14)
        MapStyleOption.SATELLITE -> Color(0xFF12231B)
        MapStyleOption.DAYLIGHT -> Color(0xFFEEF1F5)
    }
    val nextTurnHint = remember(activeRoute, routeProgressIndex) {
        findNextRouteTurnHint(activeRoute, routeProgressIndex)
    }

    Box(
        modifier = modifier
            .background(mapBg)
            .border(1.dp, c.borderHairline)
    ) {
        MapLibreMapView(
            modifier = Modifier.fillMaxSize(),
            styleOption = prefs.mapStyle,
            brandAccent = prefs.brandAccent,
            orientationMode = prefs.mapOrientation,
            riderMarkerStyle = prefs.riderMarker,
            trafficOverlayEnabled = prefs.trafficOverlayEnabled,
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

        // Zero-allocation edge effects: High-Speed Vignette + Overspeed Pulse + Live Lean Corner Glow
        MapSpeedAndLeanEdgeGlow(
            modifier = Modifier.fillMaxSize(),
            speedKmh = telemetry.speedKmh,
            overspeedLimitKmh = prefs.overspeedLimitKmh,
            leanDeg = telemetry.leanDeg,
            accentColor = c.accent
        )

        Box(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            // Top HUD Strip: Turn Banner + Route / GPX + Speed Sign + Compass (balanced center axis)
            Row(
                modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(end = 8.dp)
                        .background(c.surfaceCard.copy(alpha = 0.92f), RoundedCornerShape(12.dp))
                        .border(1.dp, c.borderHairline, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Box(
                        modifier = Modifier.size(36.dp).background(c.accent, RoundedCornerShape(9.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Navigation, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    Column {
                        Text(telemetry.nextTurnText, color = c.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Black, maxLines = 1)
                        Text(telemetry.nextTurnStreet, color = c.textSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.surfaceCard.copy(alpha = 0.92f))
                            .border(1.dp, c.borderHairline, RoundedCornerShape(10.dp))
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
                                .clip(RoundedCornerShape(10.dp))
                                .background(c.danger.copy(alpha = 0.18f))
                                .border(1.dp, c.danger.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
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
                            .background(c.surfaceCard.copy(alpha = 0.96f))
                            .border(1.dp, if (prefs.mapOrientation == MapOrientationMode.AUTO) c.accent else c.borderHairline, CircleShape)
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

            // Live Weather Hazard Banner along active route (Rain / Fog / Storm / High Wind)
            AnimatedVisibility(
                visible = routeWeatherAlert != null,
                enter = fadeIn(tween(220)) + slideInVertically(tween(240, easing = FastOutSlowInEasing)) { -it / 2 },
                exit = fadeOut(tween(160)) + slideOutVertically(tween(160)) { -it / 2 },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 58.dp)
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
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.bgCockpit.copy(alpha = 0.94f))
                            .border(1.5.dp, tone, RoundedCornerShape(10.dp))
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
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0C2434).copy(alpha = 0.96f))
                        .border(1.5.dp, Color(0xFF38BDF8), RoundedCornerShape(10.dp))
                        .clickable(onClick = onDismissHydration)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.WaterDrop, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(14.dp))
                    Text("Hydration Break (${prefs.hydrationMins}m) — Tap OK", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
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
                        .background(c.surfaceCard.copy(alpha = 0.96f), RoundedCornerShape(12.dp))
                        .border(1.dp, c.borderHairline, RoundedCornerShape(12.dp))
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
                        .background(c.bgCockpit.copy(alpha = 0.97f), RoundedCornerShape(14.dp))
                        .border(1.dp, c.borderHairline, RoundedCornerShape(14.dp))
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
                        .background(c.surfaceCard.copy(alpha = 0.92f), RoundedCornerShape(10.dp))
                        .border(1.dp, c.borderHairline, RoundedCornerShape(10.dp))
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
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (showPinManager) c.danger.copy(alpha = 0.22f) else c.surfaceElevated)
                                .border(
                                    1.dp,
                                    if (showPinManager) c.danger else c.borderHairline,
                                    RoundedCornerShape(7.dp)
                                )
                                .clickable { showPinManager = !showPinManager }
                                .padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                Icons.Rounded.PushPin,
                                contentDescription = "Manage pins",
                                tint = if (showPinManager) c.danger else c.textPrimary,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                "$totalPinCount",
                                color = if (showPinManager) c.danger else c.textPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }

                // Inline Center Alert Capsule positioned cleanly BETWEEN left & right controls
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = activeAlert != null,
                        enter = fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                            slideInVertically(tween(240, easing = FastOutSlowInEasing)) { -it / 2 } +
                            scaleIn(
                                initialScale = 0.92f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium
                                )
                            ),
                        exit = fadeOut(tween(160, easing = FastOutSlowInEasing)) +
                            slideOutVertically(tween(160, easing = FastOutSlowInEasing)) { -it / 3 } +
                            scaleOut(targetScale = 0.92f, animationSpec = tween(160))
                    ) {
                        activeAlert?.let { alert ->
                            val tone = when (alert.severity) {
                                AlertSeverity.SUCCESS -> c.success
                                AlertSeverity.WARNING -> c.warning
                                AlertSeverity.DANGER -> c.danger
                                AlertSeverity.INFO -> Color(0xFF38BDF8)
                            }
                            Row(
                                modifier = Modifier
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(c.bgCockpit.copy(alpha = 0.96f))
                                    .border(1.5.dp, tone, RoundedCornerShape(10.dp))
                                    .clickable(onClick = onDismissAlert)
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(modifier = Modifier.size(7.dp).background(tone, CircleShape))
                                Text(
                                    alert.title,
                                    color = tone,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 0.6.sp,
                                    maxLines = 1
                                )
                                Text(
                                    alert.message,
                                    color = c.textPrimary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Bottom-right glass capsules: Style | TTS Mute | Recenter
                Row(
                    modifier = Modifier
                        .height(38.dp)
                        .background(c.surfaceCard.copy(alpha = 0.92f), RoundedCornerShape(10.dp))
                        .border(1.dp, c.borderHairline, RoundedCornerShape(10.dp))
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
            .size(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(16.dp))
    }
}

private enum class MediaDeckView { ART, LYRICS, QUEUE }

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
            .clip(RoundedCornerShape(9.dp))
            .background(c.surfaceCard)
            .border(1.dp, c.borderHairline.copy(alpha = 0.7f), RoundedCornerShape(9.dp))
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
                .clip(RoundedCornerShape(7.dp))
                .background(c.danger.copy(alpha = 0.14f))
                .clickable(onClick = onDelete),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Delete, contentDescription = "Delete pin", tint = c.danger, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
private fun MediaDeckPanel(
    modifier: Modifier,
    media: MediaUiState,
    lyrics: LyricsResult,
    prefs: UserPrefs,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSkipQueueItem: (Long) -> Unit,
    onRequestLyrics: (Boolean) -> Unit,
    onOpenApp: () -> Unit
) {
    val c = LocalRedLineColors.current
    val context = LocalContext.current
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    fun readVolumePercent(): Int {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        return ((cur * 100f) / max).toInt().coerceIn(0, 100)
    }
    var volumePercent by remember { mutableIntStateOf(readVolumePercent()) }

    DisposableEffect(context, audioManager) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                volumePercent = readVolumePercent()
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter("android.media.VOLUME_CHANGED_ACTION"),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    var hasUriError by remember(media.artworkUri) { mutableStateOf(false) }
    var artGlow by remember { mutableStateOf(c.accent) }
    var deckView by remember { mutableStateOf(MediaDeckView.ART) }
    var draggingSeek by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    // Fetch live mirrored lyrics whenever Lyrics view is active or track changes
    LaunchedEffect(deckView, media.title, media.artist) {
        if (deckView == MediaDeckView.LYRICS) {
            onRequestLyrics(false)
        }
    }

    LaunchedEffect(media.artworkBitmap, c.accent) {
        val bmp = media.artworkBitmap
        if (bmp == null) {
            artGlow = c.accent
            return@LaunchedEffect
        }
        artGlow = withContext(Dispatchers.Default) {
            runCatching {
                val safeBmp = if (bmp.config == Bitmap.Config.HARDWARE) {
                    bmp.copy(Bitmap.Config.ARGB_8888, false)
                } else bmp
                // Downscale to 48x48 first -> 10x faster Palette extraction & minimal RAM churn
                val tiny = Bitmap.createScaledBitmap(safeBmp, 48, 48, true)
                val palette = Palette.from(tiny).maximumColorCount(8).generate()
                val rgb = palette.getLightVibrantColor(
                    palette.getVibrantColor(palette.getDominantColor(c.accent.toArgb()))
                )
                if (tiny !== safeBmp && tiny !== bmp) tiny.recycle()
                if (safeBmp !== bmp) safeBmp.recycle()
                ensureNeonContrast(Color(rgb), c.accent)
            }.getOrDefault(c.accent)
        }
    }

    val smoothGlow by animateColorAsState(
        targetValue = artGlow,
        animationSpec = tween(550, easing = FastOutSlowInEasing),
        label = "paletteGlow"
    )
    val smoothVolFrac by animateFloatAsState(
        targetValue = volumePercent / 100f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium),
        label = "volFill"
    )
    val showArt = media.artworkBitmap != null || (!media.artworkUri.isNullOrBlank() && !hasUriError)
    val rawProgress = if (media.durationMs > 0L) (media.positionMs.toFloat() / media.durationMs).coerceIn(0f, 1f) else 0f
    val smoothProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "seekSmooth"
    )
    val deckBackdrop = remember(showArt, smoothGlow) {
        Brush.verticalGradient(
            colors = if (showArt) {
                listOf(smoothGlow.copy(alpha = 0.24f), Color(0xFF0A0C10), Color(0xFF050608))
            } else {
                listOf(Color(0xFF0C0E13), Color(0xFF07080B))
            }
        )
    }

    var gestureBadge by remember { mutableStateOf<String?>(null) }
    var gestureNonce by remember { mutableIntStateOf(0) }
    LaunchedEffect(gestureNonce) {
        if (gestureBadge != null) {
            kotlinx.coroutines.delay(900L)
            gestureBadge = null
        }
    }
    fun showGestureHint(text: String) {
        gestureBadge = text
        gestureNonce++
    }

    Box(
        modifier = modifier
            .background(deckBackdrop)
            .border(1.dp, smoothGlow.copy(alpha = 0.35f))
            .pointerInput(media.isPlaying) {
                var accumY = 0f
                detectDragGestures(
                    onDragStart = { accumY = 0f },
                    onDrag = { _, dragAmount ->
                        if (kotlin.math.abs(dragAmount.y) > kotlin.math.abs(dragAmount.x) * 1.4f) {
                            accumY += dragAmount.y
                            if (accumY <= -42f) {
                                audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, 0)
                                volumePercent = readVolumePercent()
                                showGestureHint("VOL $volumePercent%")
                                accumY = 0f
                            } else if (accumY >= 42f) {
                                audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, 0)
                                volumePercent = readVolumePercent()
                                showGestureHint("VOL $volumePercent%")
                                accumY = 0f
                            }
                        }
                    }
                )
            }
    ) {
        // Subtle cyber telemetry corner accents
        Canvas(modifier = Modifier.matchParentSize()) {
            val l = 18.dp.toPx()
            val sw = 2.dp.toPx()
            val col = smoothGlow.copy(alpha = 0.72f)
            // Top-left bracket
            drawLine(col, androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Offset(l, 0f), sw)
            drawLine(col, androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Offset(0f, l), sw)
            // Top-right bracket
            drawLine(col, androidx.compose.ui.geometry.Offset(size.width, 0f), androidx.compose.ui.geometry.Offset(size.width - l, 0f), sw)
            drawLine(col, androidx.compose.ui.geometry.Offset(size.width, 0f), androidx.compose.ui.geometry.Offset(size.width, l), sw)
            // Bottom-left bracket
            drawLine(col, androidx.compose.ui.geometry.Offset(0f, size.height), androidx.compose.ui.geometry.Offset(l, size.height), sw)
            drawLine(col, androidx.compose.ui.geometry.Offset(0f, size.height), androidx.compose.ui.geometry.Offset(0f, size.height - l), sw)
            // Bottom-right bracket
            drawLine(col, androidx.compose.ui.geometry.Offset(size.width, size.height), androidx.compose.ui.geometry.Offset(size.width - l, size.height), sw)
            drawLine(col, androidx.compose.ui.geometry.Offset(size.width, size.height), androidx.compose.ui.geometry.Offset(size.width, size.height - l), sw)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Cyber MotoGP Top Telemetry Bar: Source | EQ Badge | Mode Icons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .height(26.dp)
                        .background(Color(0xFF10131A), CutCornerShape(6.dp))
                        .border(1.dp, smoothGlow.copy(alpha = 0.55f), CutCornerShape(6.dp))
                        .padding(horizontal = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(if (media.isPlaying) Color(0xFF22C55E) else Color(0xFFF59E0B))
                    )
                    Text(
                        media.sourceLabel,
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp,
                        maxLines = 1
                    )
                }

            Row(
                modifier = Modifier
                    .height(28.dp)
                    .background(c.bgCockpit.copy(alpha = 0.55f), RoundedCornerShape(9.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(9.dp))
                    .padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DeckModeIcon(
                    icon = Icons.Rounded.Subtitles,
                    desc = "Lyrics",
                    active = deckView == MediaDeckView.LYRICS,
                    accent = c.accent,
                    onClick = {
                        deckView = if (deckView == MediaDeckView.LYRICS) MediaDeckView.ART else MediaDeckView.LYRICS
                    }
                )
                DeckModeIcon(
                    icon = Icons.Rounded.Shuffle,
                    desc = "Shuffle",
                    active = media.shuffleEnabled,
                    accent = c.accent,
                    onClick = onToggleShuffle
                )
                DeckModeIcon(
                    icon = if (media.repeatMode == 2) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    desc = "Repeat",
                    active = media.repeatMode > 0,
                    accent = c.accent,
                    onClick = onCycleRepeat
                )
                DeckModeIcon(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    desc = "Queue",
                    active = deckView == MediaDeckView.QUEUE,
                    accent = c.accent,
                    onClick = {
                        deckView = if (deckView == MediaDeckView.QUEUE) MediaDeckView.ART else MediaDeckView.QUEUE
                    }
                )
                Text(
                    "↗",
                    color = c.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onOpenApp)
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
        }

        // Smooth 3-Mode Hero Stage: ART | SYNCED LYRICS | QUEUE
        AnimatedContent(
            targetState = deckView,
            transitionSpec = {
                (fadeIn(tween(260, easing = FastOutSlowInEasing)) + scaleIn(initialScale = 0.94f, animationSpec = tween(260))) togetherWith
                    (fadeOut(tween(170)) + scaleOut(targetScale = 0.96f, animationSpec = tween(170)))
            },
            modifier = Modifier.weight(1f).fillMaxWidth(),
            label = "mediaDeckStage"
        ) { mode ->
            when (mode) {
                MediaDeckView.LYRICS -> {
                    SyncedLyricsStage(
                        media = media,
                        lyrics = lyrics,
                        prefs = prefs,
                        accent = smoothGlow,
                        onSeekTo = onSeekTo,
                        onRetry = { onRequestLyrics(true) }
                    )
                }
                MediaDeckView.QUEUE -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = 6.dp)
                            .background(c.bgCockpit.copy(alpha = 0.52f), RoundedCornerShape(16.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                            .padding(10.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("UP NEXT", color = c.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                        if (media.queue.isEmpty()) {
                            Text("Active player did not expose a queue.", color = c.textSecondary, fontSize = 11.sp)
                        } else {
                            media.queue.forEach { q ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(c.surfaceElevated.copy(alpha = 0.72f))
                                        .clickable {
                                            onSkipQueueItem(q.id)
                                            deckView = MediaDeckView.ART
                                        }
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(q.title, color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(q.subtitle, color = c.textSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
                MediaDeckView.ART -> {
                    // Cyber MotoGP Telemetry Stage: Chamfered Art + Live VU Equalizer + Angular Volume
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = 6.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Chamfered Hero Album Art with full Gesture Controls
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .aspectRatio(1f, matchHeightConstraintsFirst = true)
                                    .clip(CutCornerShape(14.dp))
                                    .background(Color(0xFF10131A))
                                    .border(
                                        width = 2.dp,
                                        brush = Brush.linearGradient(listOf(smoothGlow, Color.White.copy(alpha = 0.45f), smoothGlow)),
                                        shape = CutCornerShape(14.dp)
                                    )
                                    .pointerInput(Unit) {
                                        detectTapGestures(
                                            onTap = { deckView = MediaDeckView.LYRICS },
                                            onDoubleTap = {
                                                onPlayPause()
                                                showGestureHint(if (media.isPlaying) "PAUSED" else "PLAYING")
                                            },
                                            onLongPress = {
                                                deckView = MediaDeckView.LYRICS
                                                showGestureHint("LYRICS")
                                            }
                                        )
                                    }
                                    .pointerInput(Unit) {
                                        var totalDx = 0f
                                        detectDragGestures(
                                            onDragStart = { totalDx = 0f },
                                            onDragEnd = {
                                                if (totalDx <= -70f) {
                                                    onNext()
                                                    showGestureHint("NEXT ⏭")
                                                } else if (totalDx >= 70f) {
                                                    onPrev()
                                                    showGestureHint("⏮ PREV")
                                                }
                                            },
                                            onDrag = { _, dragAmount ->
                                                if (kotlin.math.abs(dragAmount.x) > kotlin.math.abs(dragAmount.y)) {
                                                    totalDx += dragAmount.x
                                                }
                                            }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                AnimatedContent(
                                    targetState = media,
                                    contentKey = { it.title + it.artist },
                                    transitionSpec = {
                                        (fadeIn(tween(240)) + scaleIn(initialScale = 0.94f, animationSpec = tween(240))) togetherWith
                                            fadeOut(tween(150))
                                    },
                                    label = "cyberArtCrossfade"
                                ) { targetMedia ->
                                    when {
                                        targetMedia.artworkBitmap != null -> {
                                            Image(
                                                bitmap = targetMedia.artworkBitmap.asImageBitmap(),
                                                contentDescription = "${targetMedia.title} album art",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        !targetMedia.artworkUri.isNullOrBlank() && !hasUriError -> {
                                            AsyncImage(
                                                model = targetMedia.artworkUri,
                                                contentDescription = "${targetMedia.title} album art",
                                                contentScale = ContentScale.Crop,
                                                onError = { hasUriError = true },
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        else -> {
                                            Icon(Icons.Rounded.LibraryMusic, contentDescription = null, tint = smoothGlow, modifier = Modifier.size(44.dp))
                                        }
                                    }
                                }
                            }

                            // Right Telemetry Column: Live VU Equalizer + Track Title + Artist + Vol Control
                            Column(
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        if (media.isPlaying) "LIVE TELEMETRY" else "PAUSED",
                                        color = if (media.isPlaying) smoothGlow else c.textSecondary,
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 1.4.sp
                                    )
                                    CyberEqualizerBars(isPlaying = media.isPlaying, accent = smoothGlow)
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        media.title,
                                        color = Color.White,
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        lineHeight = 19.sp
                                    )
                                    Text(
                                        media.artist,
                                        color = Color(0xFF9CA3AF),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                // Angular Volume Telemetry Bar
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(32.dp)
                                        .background(Color(0xFF0E1117), CutCornerShape(6.dp))
                                        .border(1.dp, Color.White.copy(alpha = 0.12f), CutCornerShape(6.dp))
                                        .padding(horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CutCornerShape(4.dp))
                                            .background(Color(0xFF1A1F2A))
                                            .clickable {
                                                audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, 0)
                                                volumePercent = readVolumePercent()
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("−", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Black)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(6.dp)
                                            .background(Color.White.copy(alpha = 0.12f))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .fillMaxWidth(smoothVolFrac.coerceIn(0f, 1f))
                                                .background(smoothGlow)
                                        )
                                    }
                                    Text(
                                        "$volumePercent%",
                                        color = Color.White,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CutCornerShape(4.dp))
                                            .background(smoothGlow.copy(alpha = 0.25f))
                                            .border(1.dp, smoothGlow.copy(alpha = 0.6f), CutCornerShape(4.dp))
                                            .clickable {
                                                audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, 0)
                                                volumePercent = readVolumePercent()
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("+", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sleek Tactical Draggable Seek Bar + Tabular Timestamps
        if (media.durationMs > 0L) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    formatMs(if (draggingSeek) (dragFraction * media.durationMs).toLong() else media.positionMs),
                    color = c.textSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
                TacticalSlider(
                    value = if (draggingSeek) dragFraction else smoothProgress,
                    accentColor = if (showArt) smoothGlow else c.accent,
                    trackColor = Color.White.copy(alpha = 0.12f),
                    onValueChange = {
                        draggingSeek = true
                        dragFraction = it
                    },
                    onValueChangeFinished = {
                        onSeekTo((dragFraction * media.durationMs).toLong())
                        draggingSeek = false
                    },
                    modifier = Modifier.weight(1f)
                )
                Text(
                    formatMs(media.durationMs),
                    color = c.textSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Angular Cyber MotoGP Transport Dock
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CutCornerShape(10.dp))
                .background(Color(0xFF0E1117))
                .border(1.dp, smoothGlow.copy(alpha = 0.45f), CutCornerShape(10.dp))
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TransportButton(
                modifier = Modifier.weight(1f).height(46.dp),
                icon = Icons.Rounded.SkipPrevious,
                label = if (media.isPodcast) "-15s" else null,
                bg = Color(0xFF171B24),
                tint = Color.White,
                onClick = { if (media.isPodcast) onSeekBy(-15_000L) else onPrev() }
            )
            TransportButton(
                modifier = Modifier.weight(1.35f).height(50.dp),
                icon = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                label = null,
                bg = if (showArt) smoothGlow else c.accent,
                tint = Color.White,
                onClick = onPlayPause
            )
            TransportButton(
                modifier = Modifier.weight(1f).height(46.dp),
                icon = Icons.Rounded.SkipNext,
                label = if (media.isPodcast) "+15s" else null,
                bg = Color(0xFF171B24),
                tint = Color.White,
                onClick = { if (media.isPodcast) onSeekBy(15_000L) else onNext() }
            )
        }
        }

        // Transient floating gesture feedback badge (NEXT / PREV / PLAY / VOL %)
        AnimatedVisibility(
            visible = gestureBadge != null,
            enter = fadeIn(tween(150, easing = FastOutSlowInEasing)) + scaleIn(
                initialScale = 0.82f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh)
            ),
            exit = fadeOut(tween(200, easing = FastOutSlowInEasing)) + scaleOut(targetScale = 0.90f, animationSpec = tween(200)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Text(
                text = gestureBadge.orEmpty(),
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.4.sp,
                modifier = Modifier
                    .clip(CutCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.84f))
                    .border(1.5.dp, smoothGlow, CutCornerShape(8.dp))
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            )
        }
    }
}

/** Animated 7-bar MotoGP VU Equalizer — allocates zero infinite frame animations while paused! */
@Composable
private fun CyberEqualizerBars(isPlaying: Boolean, accent: Color) {
    Row(
        modifier = Modifier.height(14.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        if (!isPlaying) {
            repeat(7) { idx ->
                Box(
                    modifier = Modifier
                        .width(2.5.dp)
                        .fillMaxHeight(0.22f)
                        .background(if (idx % 2 == 0) accent.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.45f))
                )
            }
        } else {
            val inf = rememberInfiniteTransition(label = "cyberEq")
            val freqs = listOf(420, 560, 380, 620, 490, 540, 410)
            freqs.forEachIndexed { idx, dur ->
                val anim by inf.animateFloat(
                    initialValue = 0.22f,
                    targetValue = 1.0f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = dur, delayMillis = idx * 45, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "eqBar$idx"
                )
                Box(
                    modifier = Modifier
                        .width(2.5.dp)
                        .fillMaxHeight(anim)
                        .background(if (idx % 2 == 0) accent else Color.White.copy(alpha = 0.78f))
                )
            }
        }
    }
}

@Composable
private fun DeckModeIcon(
    icon: ImageVector,
    desc: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val c = LocalRedLineColors.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.84f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "deckIconScale"
    )
    val tint by animateColorAsState(
        targetValue = if (active) accent else c.textSecondary,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "deckIconTint"
    )
    Box(
        modifier = Modifier
            .size(22.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(6.dp))
            .background(if (active) accent.copy(alpha = 0.18f) else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(15.dp))
    }
}

@Composable
private fun SyncedLyricsStage(
    media: MediaUiState,
    lyrics: LyricsResult,
    prefs: UserPrefs,
    accent: Color,
    onSeekTo: (Long) -> Unit,
    onRetry: () -> Unit
) {
    val c = LocalRedLineColors.current
    val listState = rememberLazyListState()

    val activeIdx = remember(lyrics.syncedLines, media.positionMs) {
        if (!lyrics.hasSynced) -1
        else {
            val pos = media.positionMs + 250L
            lyrics.syncedLines.indexOfLast { it.timestampMs <= pos }.coerceAtLeast(0)
        }
    }

    LaunchedEffect(activeIdx) {
        if (activeIdx >= 0 && lyrics.hasSynced) {
            listState.animateScrollToItem((activeIdx - 1).coerceAtLeast(0))
        }
    }

    var translationMode by remember { mutableIntStateOf(1) } // 0 = OFF, 1 = EN, 2 = HINGLISH

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 6.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color.Black.copy(alpha = 0.42f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Slim Lyrics Header: Detected Language Badge + OFF / EN / HINGLISH Cycle Chip
        if (!lyrics.isLoading && !lyrics.isEmpty) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val modeLabel = when (translationMode) {
                    1 -> "EN"
                    2 -> "HINGLISH"
                    else -> "OFF"
                }
                val badgeText = when {
                    lyrics.isTranslating -> "TRANSLATING..."
                    translationMode == 2 && lyrics.hasHinglish -> "HINGLISH"
                    translationMode == 1 && lyrics.hasTranslations && !lyrics.detectedLang.isNullOrBlank() ->
                        "${lyrics.detectedLang.uppercase(Locale.US)} → EN"
                    lyrics.hasSynced -> "SYNCED LYRICS"
                    else -> "LYRICS"
                }
                Text(
                    text = badgeText,
                    color = if (lyrics.isTranslating || translationMode > 0) accent else c.textSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.2.sp
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (translationMode > 0) accent.copy(alpha = 0.22f) else c.surfaceElevated.copy(alpha = 0.7f))
                        .border(
                            1.dp,
                            if (translationMode > 0) accent.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.12f),
                            RoundedCornerShape(8.dp)
                        )
                        .clickable { translationMode = (translationMode + 1) % 3 }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Rounded.Translate,
                        contentDescription = "Cycle translation mode",
                        tint = if (translationMode > 0) accent else c.textSecondary,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        modeLabel,
                        color = if (translationMode > 0) Color.White else c.textSecondary,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                lyrics.isLoading -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("SYNCING LYRICS", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                        Spacer(Modifier.height(6.dp))
                        Text(media.title, color = c.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                lyrics.hasSynced -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(11.dp),
                        horizontalAlignment = Alignment.Start
                    ) {
                        itemsIndexed(
                            items = lyrics.syncedLines,
                            key = { idx, line -> "${idx}_${line.timestampMs}" }
                        ) { idx, line ->
                            val isActive = idx == activeIdx
                            val distance = kotlin.math.abs(idx - activeIdx)
                            val targetAlpha = when {
                                isActive -> 1f
                                !prefs.lyricsBlurDepth -> 0.62f
                                distance == 1 -> 0.58f
                                distance == 2 -> 0.30f
                                else -> 0.16f
                            }
                            val perf = LocalContext.current.let { remember(it) { DevicePerfProfile.of(it) } }
                            val blurDp = when {
                                isActive || !prefs.lyricsBlurDepth || !perf.allowLyricsBlur -> 0.dp
                                distance == 1 -> 0.6.dp
                                distance == 2 -> 1.8.dp
                                else -> 3.dp
                            }
                            val animAlpha by animateFloatAsState(
                                targetValue = targetAlpha,
                                animationSpec = tween(320, easing = FastOutSlowInEasing),
                                label = "lyricAlpha"
                            )
                            val targetScale = when {
                                !prefs.lyricsScaleGlow -> 1f
                                isActive -> 1.06f
                                else -> 0.96f
                            }
                            val animScale by animateFloatAsState(
                                targetValue = targetScale,
                                animationSpec = spring(
                                    dampingRatio = 0.65f,
                                    stiffness = 340f
                                ),
                                label = "lyricScale"
                            )
                            val targetOffsetY = when {
                                !prefs.lyricsSpringSlide -> 0f
                                isActive -> 0f
                                idx > activeIdx -> 6f
                                else -> -4f
                            }
                            val animOffsetY by animateFloatAsState(
                                targetValue = targetOffsetY,
                                animationSpec = spring(
                                    dampingRatio = 0.68f,
                                    stiffness = 360f
                                ),
                                label = "lyricSlide"
                            )

                            val activeFontSp = prefs.lyricsFontSize.activeSp.sp
                            val inactiveFontSp = prefs.lyricsFontSize.inactiveSp.sp
                            val trActiveSp = prefs.lyricsFontSize.translationSp.sp
                            val trInactiveSp = (prefs.lyricsFontSize.translationSp - 1f).coerceAtLeast(9.5f).sp
                            val activeLineH = (prefs.lyricsFontSize.activeSp + 4.5f).sp
                            val inactiveLineH = (prefs.lyricsFontSize.inactiveSp + 4f).sp

                            val animTiltX by animateFloatAsState(
                                targetValue = when {
                                    !prefs.lyricsTiltFlip -> 0f
                                    isActive -> 0f
                                    idx > activeIdx -> -18f
                                    else -> 14f
                                },
                                animationSpec = spring(dampingRatio = 0.72f, stiffness = 300f),
                                label = "lyricTiltX"
                            )
                            val beatAlpha = if (isActive && prefs.lyricsBeatGlow && media.isPlaying) {
                                val beatInf = rememberInfiniteTransition(label = "lyricBeatGlow")
                                val bp by beatInf.animateFloat(
                                    initialValue = 0.08f,
                                    targetValue = 0.28f,
                                    animationSpec = infiniteRepeatable(
                                        animation = tween(durationMillis = 620, easing = FastOutSlowInEasing),
                                        repeatMode = RepeatMode.Reverse
                                    ),
                                    label = "lyricBeatAlpha"
                                )
                                bp
                            } else if (isActive && prefs.lyricsScaleGlow) 0.14f else 0f

                            // Compute smooth word-by-word wipe & typewriter reveal progress for active line
                            val nextTs = lyrics.syncedLines.getOrNull(idx + 1)?.timestampMs ?: (line.timestampMs + 3500L)
                            val lineSpan = (nextTs - line.timestampMs).coerceAtLeast(800L)
                            val activeProgress = if (isActive) {
                                ((media.positionMs - line.timestampMs).toFloat() / lineSpan).coerceIn(0f, 1f)
                            } else 1f
                            val lineWipe = if (isActive && prefs.lyricsWipeFill) activeProgress else 1f
                            val shownLineText = if (isActive && prefs.lyricsTypewriter && line.text.isNotEmpty()) {
                                val chars = (line.text.length * (activeProgress * 1.18f).coerceIn(0.08f, 1f))
                                    .toInt().coerceIn(1, line.text.length)
                                line.text.substring(0, chars)
                            } else line.text

                            val translated = when (translationMode) {
                                1 -> line.translatedText
                                2 -> line.hinglishText ?: line.translatedText
                                else -> null
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer {
                                        alpha = animAlpha
                                        scaleX = animScale
                                        scaleY = animScale
                                        translationY = animOffsetY
                                        rotationX = animTiltX
                                        cameraDistance = 12f * density
                                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                                    }
                                    .then(if (blurDp > 0.dp) Modifier.blur(blurDp) else Modifier)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (beatAlpha > 0f) accent.copy(alpha = beatAlpha) else Color.Transparent)
                                    .clickable { onSeekTo(line.timestampMs) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.5.dp)
                                        .height(if (isActive) { if (!translated.isNullOrBlank()) 38.dp else 24.dp } else 0.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(accent)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Box {
                                        Text(
                                            text = shownLineText,
                                            color = if (isActive) {
                                                if (prefs.lyricsWipeFill) Color.White.copy(alpha = 0.45f) else Color.White
                                            } else c.textPrimary,
                                            fontSize = if (isActive) activeFontSp else inactiveFontSp,
                                            fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.SemiBold,
                                            lineHeight = if (isActive) activeLineH else inactiveLineH
                                        )
                                        if (isActive && prefs.lyricsWipeFill) {
                                            Text(
                                                text = shownLineText,
                                                color = Color.White,
                                                fontSize = activeFontSp,
                                                fontWeight = FontWeight.ExtraBold,
                                                lineHeight = activeLineH,
                                                modifier = Modifier.drawWithContent {
                                                    clipRect(right = size.width * lineWipe) {
                                                        this@drawWithContent.drawContent()
                                                    }
                                                }
                                            )
                                        }
                                    }
                                    if (!translated.isNullOrBlank()) {
                                        Text(
                                            text = translated,
                                            color = if (isActive) Color(0xFFBAE6FD) else c.textSecondary,
                                            fontSize = if (isActive) trActiveSp else trInactiveSp,
                                            fontStyle = FontStyle.Italic,
                                            fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
                                            lineHeight = (prefs.lyricsFontSize.translationSp + 3.5f).sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                lyrics.hasPlain -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        itemsIndexed(
                            items = lyrics.plainLines,
                            key = { idx, _ -> "p_$idx" }
                        ) { idx, line ->
                            val tr = when (translationMode) {
                                1 -> lyrics.plainTranslations.getOrNull(idx)
                                2 -> lyrics.plainHinglish.getOrNull(idx)?.takeIf { it.isNotBlank() }
                                    ?: lyrics.plainTranslations.getOrNull(idx)
                                else -> null
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(line, color = Color.White.copy(alpha = 0.92f), fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
                                if (!tr.isNullOrBlank()) {
                                    Text(tr, color = Color(0xFFBAE6FD).copy(alpha = 0.80f), fontSize = 12.sp, fontStyle = FontStyle.Italic, lineHeight = 16.sp)
                                }
                            }
                        }
                    }
                }
                else -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            lyrics.error ?: "No synced lyrics available",
                            color = c.textSecondary,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Retry",
                            color = accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(accent.copy(alpha = 0.14f))
                                .clickable(onClick = onRetry)
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val m = totalSec / 60L
    val s = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", m, s)
}

@Composable
private fun TransportButton(
    modifier: Modifier,
    icon: ImageVector,
    label: String?,
    bg: Color,
    tint: Color,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "transportPress"
    )
    Box(
        modifier = modifier
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            }
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (label != null) {
            Text(label, color = tint, fontWeight = FontWeight.Black, fontSize = 15.sp)
        } else {
            AnimatedContent(
                targetState = icon,
                transitionSpec = {
                    (fadeIn(tween(160, easing = FastOutSlowInEasing)) + scaleIn(
                        initialScale = 0.72f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                    )) togetherWith (fadeOut(tween(110, easing = FastOutSlowInEasing)) + scaleOut(
                        targetScale = 0.76f,
                        animationSpec = tween(110)
                    ))
                },
                label = "transportIcon"
            ) { ic ->
                Icon(ic, contentDescription = null, tint = tint, modifier = Modifier.size(28.dp))
            }
        }

    }
}

@Composable
private fun OsTaskbar(
    prefs: UserPrefs,
    telemetry: CockpitTelemetryState,
    obdSnapshot: ObdSnapshot,
    incomingCall: IncomingCallState?,
    activeNotification: PhoneNotificationToast?,
    isOverspeed: Boolean,
    activeTab: ActiveTab,
    onSelectTab: (ActiveTab) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onAnswerCall: () -> Unit,
    onDeclineCall: () -> Unit,
    onOpenNotification: () -> Unit,
    onDismissNotification: () -> Unit,
    onOpenCamera: () -> Unit,
    onOpenDialer: () -> Unit,
    onToggleTorch: () -> Unit,
    onToggleSettings: () -> Unit
) {
    val c = LocalRedLineColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.surfaceCard)
            .border(1.dp, c.borderHairline)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // Layer 1: Telemetry & Status Pill Chips (+ optional OBD-II chip) + Live Clock & Date
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TelemetryChip(
                    label = if (isOverspeed) "LIMIT" else "SPD",
                    value = "${telemetry.speedKmh.toInt()} km/h",
                    valueColor = if (isOverspeed) c.danger else c.textPrimary
                )
                if (telemetry.isRouteActive) {
                    TelemetryChip("ETA", telemetry.etaText, c.success)
                    TelemetryChip("LEFT", String.format(Locale.US, "%.1f km", telemetry.distLeftKm), c.textPrimary)
                } else {
                    val absLean = kotlin.math.abs(telemetry.leanDeg)
                    val leanChipColor = when {
                        absLean >= 30f -> c.danger
                        absLean >= 10f -> c.warning
                        else -> c.textPrimary
                    }
                    TelemetryChip("LEAN", "${telemetry.leanDeg.toInt()}°", leanChipColor)
                }
                TelemetryChip("COV", String.format(Locale.US, "%.1f km", telemetry.coveredKm), c.textPrimary)
                TelemetryChip("ALT", "${telemetry.altitudeM} m", c.textPrimary)
                TelemetryChip("WTH", telemetry.weatherText, Color(0xFF38BDF8))
                if (prefs.obdSyncEnabled && obdSnapshot.connected) {
                    TelemetryChip("OBD", "G${obdSnapshot.gear} • ${obdSnapshot.rpm} • ${obdSnapshot.coolantTempC}°C", c.warning)
                }
            }
            Spacer(Modifier.width(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!telemetry.hasCellular) {
                    Text("OFFLINE", color = c.warning, fontSize = 10.sp, fontWeight = FontWeight.Black)
                }
                Text(
                    if (telemetry.gpsLocked) "● GPS" else "● SEARCH",
                    color = if (telemetry.gpsLocked) c.success else c.warning,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    "${telemetry.batteryPct}%",
                    color = c.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
                TaskbarClockChip()
            }
        }

        // Layer 2: Left-edge Brightness slider + Dock + Along-Route Stops + Quick Shortcuts
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                // Tactical zero-permission Brightness slider
                Row(
                    modifier = Modifier
                        .width(120.dp)
                        .height(34.dp)
                        .background(c.surfaceElevated, RoundedCornerShape(10.dp))
                        .border(1.dp, c.borderHairline, RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.BrightnessMedium, contentDescription = "Brightness", tint = c.warning, modifier = Modifier.size(14.dp))
                    TacticalSlider(
                        value = if (prefs.screenBrightness < 0f) 0.75f else prefs.screenBrightness,
                        accentColor = c.warning,
                        trackColor = c.bgPanel,
                        onValueChange = { onBrightnessChange(it.coerceIn(0.1f, 1.0f)) },
                        modifier = Modifier.weight(1f)
                    )
                }
                DockTab("Nav", Icons.Rounded.Navigation, activeTab == ActiveTab.NAV) { onSelectTab(ActiveTab.NAV) }
                DockTab("Library", Icons.Rounded.LibraryMusic, activeTab == ActiveTab.LIBRARY) { onSelectTab(ActiveTab.LIBRARY) }
                DockTab("Rides", Icons.Rounded.Timeline, activeTab == ActiveTab.RIDES) { onSelectTab(ActiveTab.RIDES) }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                val slotModeKey = when {
                    incomingCall != null -> "call_${incomingCall.key}"
                    activeNotification != null -> "notif_${activeNotification.key}"
                    else -> "chips"
                }
                AnimatedContent(
                    targetState = Triple(slotModeKey, incomingCall, activeNotification),
                    contentKey = { it.first },
                    transitionSpec = {
                        (fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                            slideInVertically(tween(240, easing = FastOutSlowInEasing)) { it / 2 } +
                            scaleIn(initialScale = 0.96f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))) togetherWith
                            (fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it / 3 })
                    },
                    label = "taskbarCenterSlot"
                ) { (_, call, notif) ->
                    when {
                        call != null -> {
                            TaskbarCallPopup(
                                call = call,
                                onAnswer = onAnswerCall,
                                onDecline = onDeclineCall
                            )
                        }
                        notif != null -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Keep live device temp chip visible beside the inline 3.4s notification toast
                                if (telemetry.deviceTempC > 0f) {
                                    DeviceTempMiniChip(telemetry.deviceTempC)
                                }
                                TaskbarNotificationToast(
                                    toast = notif,
                                    accent = c.accent,
                                    modifier = Modifier.weight(1f),
                                    onOpen = onOpenNotification,
                                    onDismiss = onDismissNotification
                                )
                            }
                        }
                        else -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (telemetry.deviceTempC > 0f) {
                                    DeviceTempMiniChip(telemetry.deviceTempC)
                                }

                                // Connected Bluetooth devices battery levels
                                telemetry.btDevices.forEach { dev ->
                                    key(dev.address) {
                                    val batColor = when {
                                        dev.batteryPct < 0 -> c.textSecondary
                                        dev.batteryPct <= 20 -> c.danger
                                        dev.batteryPct <= 40 -> c.warning
                                        else -> c.success
                                    }
                                    Row(
                                        modifier = Modifier
                                            .height(34.dp)
                                            .background(c.surfaceElevated, RoundedCornerShape(10.dp))
                                            .border(1.dp, c.borderHairline, RoundedCornerShape(10.dp))
                                            .padding(horizontal = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        val btIcon = when (dev.deviceType) {
                                            BtDeviceType.EARBUDS -> Icons.Rounded.Earbuds
                                            BtDeviceType.HEADPHONES -> Icons.Rounded.Headphones
                                            BtDeviceType.INTERCOM -> Icons.Rounded.TwoWheeler
                                            BtDeviceType.WATCH -> Icons.Rounded.Watch
                                            BtDeviceType.SPEAKER -> Icons.Rounded.Speaker
                                            BtDeviceType.CAR -> Icons.Rounded.DirectionsCar
                                            BtDeviceType.GENERIC -> Icons.Rounded.BluetoothConnected
                                        }
                                        Icon(btIcon, contentDescription = dev.name, tint = batColor, modifier = Modifier.size(13.dp))
                                        Text(
                                            dev.name.take(12),
                                            color = c.textPrimary,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            if (dev.batteryPct >= 0) "${dev.batteryPct}%" else "--%",
                                            color = batColor,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Black,
                                            style = TextStyle(fontFeatureSettings = "tnum")
                                        )
                                    }
                                    }
                                }

                                if (telemetry.isRouteActive) {
                                    TelemetryChip("FUEL", String.format(Locale.US, "%.1f km", telemetry.nextFuelKm), c.success)
                                    TelemetryChip("FOOD", String.format(Locale.US, "%.1f km", telemetry.nextHotelKm), c.warning)
                                }
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MiniIconButton(Icons.Rounded.CameraAlt, onOpenCamera)
                MiniIconButton(Icons.Rounded.Phone, onOpenDialer)
                MiniIconButton(Icons.Rounded.FlashlightOn, onToggleTorch)
                MiniIconButton(Icons.Rounded.Settings, onToggleSettings)
            }
        }

    }
}

@Composable
private fun TaskbarClockChip() {
    val c = LocalRedLineColors.current
    val context = LocalContext.current
    var nowMs by remember { androidx.compose.runtime.mutableLongStateOf(System.currentTimeMillis()) }

    // Align wakeups strictly to the next second boundary for smooth, zero-drift seconds
    LaunchedEffect(Unit) {
        while (true) {
            val current = System.currentTimeMillis()
            nowMs = current
            val msToNextSecond = (1_000L - (current % 1_000L)).coerceAtLeast(100L)
            kotlinx.coroutines.delay(msToNextSecond + 16L)
        }
    }

    // Immediately refresh on manual time, timezone, or date changes
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                nowMs = System.currentTimeMillis()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    val is24Hour = DateFormat.is24HourFormat(context)
    val timeFormatter = remember(is24Hour) {
        SimpleDateFormat(if (is24Hour) "HH:mm:ss" else "h:mm:ss a", Locale.US)
    }
    val dateFormatter = remember {
        SimpleDateFormat("EEE, dd MMM", Locale.US)
    }
    val secondBucket = nowMs / 1_000L
    val minuteBucket = nowMs / 60_000L
    val timeText = remember(secondBucket, timeFormatter) {
        timeFormatter.format(Date(nowMs))
    }
    val dateText = remember(minuteBucket, dateFormatter) {
        dateFormatter.format(Date(nowMs))
    }

    Row(
        modifier = Modifier
            .background(c.surfaceElevated, RoundedCornerShape(7.dp))
            .border(1.dp, c.borderHairline, RoundedCornerShape(7.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = timeText,
            color = c.textPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = "•",
            color = c.accent,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = dateText,
            color = c.textSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun DeviceTempMiniChip(tempC: Float) {
    val c = LocalRedLineColors.current
    val tempColor = when {
        tempC >= 42f -> c.danger
        tempC >= 38f -> c.warning
        else -> Color(0xFF38BDF8)
    }
    Row(
        modifier = Modifier
            .height(34.dp)
            .background(c.surfaceElevated, RoundedCornerShape(10.dp))
            .border(1.dp, tempColor.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(Icons.Rounded.DeviceThermostat, contentDescription = "Device Temp", tint = tempColor, modifier = Modifier.size(14.dp))
        Text(
            String.format(Locale.US, "%.0f°C", tempC),
            color = tempColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
private fun TaskbarNotificationToast(
    toast: PhoneNotificationToast,
    accent: Color,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalRedLineColors.current
    Row(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(c.bgCockpit.copy(alpha = 0.96f))
            .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.7f), RoundedCornerShape(10.dp))
            .clickable(onClick = onOpen)
            .padding(start = 8.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            Icons.Rounded.NotificationsActive,
            contentDescription = null,
            tint = Color(0xFF38BDF8),
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = toast.appLabel.uppercase(Locale.US),
            color = accent,
            fontSize = 8.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1
        )
        Text(
            text = toast.title,
            color = c.textPrimary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (toast.text.isNotBlank()) {
            Text(
                text = "• ${toast.text}",
                color = c.textSecondary,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
        Icon(
            Icons.Rounded.Close,
            contentDescription = "Dismiss notification",
            tint = c.textSecondary,
            modifier = Modifier
                .size(14.dp)
                .clickable(onClick = onDismiss)
        )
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
    val smoothSpeedAlpha by animateFloatAsState(
        targetValue = targetSpeedAlpha,
        animationSpec = tween(durationMillis = 360),
        label = "mapSpeedGlow"
    )
    val smoothLean by animateFloatAsState(
        targetValue = leanDeg.coerceIn(-55f, 55f),
        animationSpec = tween(durationMillis = 160),
        label = "mapLeanGlow"
    )

    val pulseInf = rememberInfiniteTransition(label = "overspeedEdgePulse")
    val pulseMul by pulseInf.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "overspeedEdgeMul"
    )

    val hasLeanGlow = kotlin.math.abs(smoothLean) > 10f
    if (smoothSpeedAlpha <= 0.01f && !hasLeanGlow) return

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        if (smoothSpeedAlpha > 0.01f) {
            val glowColor = if (isOverspeed) Color(0xFFEF4444) else accentColor
            val alpha = if (isOverspeed) smoothSpeedAlpha * pulseMul else smoothSpeedAlpha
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
private fun findNextRouteTurnHint(route: RouteResult?, progressIndex: Int): Pair<Int, GeoPoint>? {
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

@Composable
private fun TaskbarCallPopup(
    call: IncomingCallState,
    onAnswer: () -> Unit,
    onDecline: () -> Unit
) {
    val c = LocalRedLineColors.current
    val accentTone = if (call.isOngoing) Color(0xFF38BDF8) else c.success
    val pulseTransition = rememberInfiniteTransition(label = "callPulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(650, easing = LinearEasing), RepeatMode.Reverse),
        label = "callDotPulse"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(c.bgCockpit.copy(alpha = 0.96f))
            .border(1.5.dp, accentTone.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
            .padding(start = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f).padding(end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Phase-deferred pulse dot (Draw phase only — zero recomposition!)
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .graphicsLayer { alpha = pulseAlpha }
                    .background(accentTone, CircleShape)
            )
            Text(
                text = call.callerName,
                color = c.textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (call.isOngoing) "ACTIVE" else call.sourceApp.uppercase(Locale.US),
                color = accentTone,
                fontSize = 8.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!call.isOngoing) {
                Row(
                    modifier = Modifier
                        .height(26.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(c.success)
                        .clickable(onClick = onAnswer)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(Icons.Rounded.Call, contentDescription = "Pick up", tint = Color.Black, modifier = Modifier.size(13.dp))
                    Text("Pick", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Black)
                }
            }
            Row(
                modifier = Modifier
                    .height(26.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(c.danger)
                    .clickable(onClick = onDecline)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(Icons.Rounded.CallEnd, contentDescription = if (call.isOngoing) "End call" else "Decline", tint = Color.White, modifier = Modifier.size(13.dp))
                Text(if (call.isOngoing) "End" else "Decline", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Black)
            }
        }

    }
}

@Composable
private fun TelemetryChip(label: String, value: String, valueColor: Color) {
    val c = LocalRedLineColors.current
    Row(
        modifier = Modifier
            .background(c.surfaceElevated, RoundedCornerShape(8.dp))
            .border(1.dp, c.borderHairline, RoundedCornerShape(8.dp))
            .padding(horizontal = 7.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = c.textSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Text(value, color = valueColor, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun DockTab(label: String, icon: ImageVector, active: Boolean, onClick: () -> Unit) {
    val c = LocalRedLineColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "dockPress"
    )
    val bgColor by animateColorAsState(
        targetValue = if (active) c.accent else c.surfaceElevated,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "dockBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (active) c.accent else c.borderHairline,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "dockBorder"
    )
    val fgColor by animateColorAsState(
        targetValue = if (active) Color.White else c.textPrimary,
        animationSpec = tween(180),
        label = "dockFg"
    )
    Row(
        modifier = Modifier
            .height(34.dp)
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            }
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = label, tint = fgColor, modifier = Modifier.size(14.dp))
        Text(label, color = fgColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun MiniPillButton(label: String, onClick: () -> Unit) {
    val c = LocalRedLineColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Text(label, color = c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun MiniIconButton(icon: ImageVector, onClick: () -> Unit) {
    val c = LocalRedLineColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (pressed) 0.9f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "miniPress"
    )
    Box(
        modifier = Modifier
            .size(34.dp)
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            }
            .clip(RoundedCornerShape(10.dp))
            .background(c.surfaceElevated)
            .border(1.dp, c.borderHairline, RoundedCornerShape(10.dp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = c.textPrimary, modifier = Modifier.size(15.dp))
    }
}

private enum class SettingsTab(val label: String, val subtitle: String, val icon: ImageVector) {
    DISPLAY("Display", "Theme, layout & accent colors", Icons.Rounded.BrightnessMedium),
    MAP_NAV("Map & Nav", "Rider marker, traffic & speed limit", Icons.Rounded.Navigation),
    AUDIO_LYRICS("Audio & Lyrics", "Voice ducking, lyrics animations & font", Icons.Rounded.Subtitles),
    ALERTS("Alerts", "Chimes, hydration, OBD-II & safety", Icons.Rounded.NotificationsActive),
    WATCH("Watch", "WearOS & Apple Watch sync, preview & pairing", Icons.Rounded.Watch),
    SYSTEM("System", "Test bench, updates & diagnostics", Icons.Rounded.Settings)
}

@Composable
private fun SettingsOverlay(
    prefs: UserPrefs,
    telemetry: CockpitTelemetryState,
    media: MediaUiState,
    watchState: WatchBridgeState,
    onClose: () -> Unit,
    onToggleDaylight: () -> Unit,
    onToggleFlip: () -> Unit,
    onSelectAccent: (BrandAccent) -> Unit,
    onSelectRiderMarker: (RiderMarkerStyle) -> Unit,
    onToggleTraffic: () -> Unit,
    onToggleRoadAlerts: () -> Unit,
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
    onSelectLyricsFontSize: (LyricsFontSize) -> Unit,
    onTestNavChime: () -> Unit,
    onTestOverspeedAlert: () -> Unit,
    onTestCall: () -> Unit,
    onTestNotification: () -> Unit,
    onCheckUpdates: () -> Unit,
    onOpenOledHud: () -> Unit,
    onTriggerTestSos: () -> Unit,
    onReset: () -> Unit
) {
    val c = LocalRedLineColors.current
    var activeTab by remember { mutableStateOf(SettingsTab.DISPLAY) }

    Surface(
        modifier = Modifier.fillMaxSize().padding(bottom = 86.dp),
        color = c.bgCockpit.copy(alpha = 0.98f)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Clean Top Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.bgPanel)
                    .border(1.dp, c.borderHairline)
                    .padding(horizontal = 20.dp, vertical = 11.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text("RedLine OS Settings", color = c.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.Black)
                    Text(activeTab.subtitle, color = c.textSecondary, fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    MiniPillButton("Reset Defaults", onReset)
                    MiniPillButton("✕ Close", onClose)
                }
            }

            // Main Split Body: Left Sidebar Category Tabs | Right Uniform Card Grid
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                // Left Sidebar Tabs
                Column(
                    modifier = Modifier
                        .width(178.dp)
                        .fillMaxHeight()
                        .background(c.bgPanel.copy(alpha = 0.82f))
                        .border(1.dp, c.borderHairline)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SettingsTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) c.accent.copy(alpha = 0.18f) else Color.Transparent)
                                .border(
                                    1.dp,
                                    if (selected) c.accent.copy(alpha = 0.72f) else Color.Transparent,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { activeTab = tab }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = if (selected) c.accent else c.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = tab.label,
                                color = if (selected) Color.White else c.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    Button(
                        onClick = onClose,
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(40.dp)
                    ) {
                        Text("Done", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                }

                // Right Content Pane: Smooth Crossfade between uniform cards per category
                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = {
                        (fadeIn(tween(210, easing = FastOutSlowInEasing)) +
                            slideInVertically(tween(220, easing = FastOutSlowInEasing)) { it / 20 }) togetherWith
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
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        ToggleRow("Sun Daylight Mode", prefs.isDaylight, onToggleDaylight)
                                    }
                                    Box(modifier = Modifier.weight(1f)) {
                                        ToggleRow("Flip Cockpit (40/60)", prefs.isMapRightFlipped, onToggleFlip)
                                    }
                                }
                                SettingsSectionCard(title = "BRAND ACCENT THEME") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        BrandAccent.entries.forEach { acc ->
                                            val isSelected = prefs.brandAccent == acc
                                            Row(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(if (isSelected) Color(acc.hex).copy(alpha = 0.22f) else c.surfaceElevated)
                                                    .border(
                                                        if (isSelected) 1.5.dp else 1.dp,
                                                        if (isSelected) Color(acc.hex) else c.borderHairline,
                                                        RoundedCornerShape(10.dp)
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
                                                        .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                                                )
                                                Text(
                                                    acc.label,
                                                    color = if (isSelected) Color.White else c.textPrimary,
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
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        ToggleRow("TomTom Live Traffic Layer", prefs.trafficOverlayEnabled, onToggleTraffic)
                                    }
                                    Box(modifier = Modifier.weight(1f)) {
                                        ToggleRow("Speed Camera & Toll Alerts", prefs.roadAlertsEnabled, onToggleRoadAlerts)
                                    }
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        OptionCardRow("Rider Marker") {
                                            RiderMarkerStyle.entries.forEach { mk ->
                                                ChipChoice(mk.label, prefs.riderMarker == mk) { onSelectRiderMarker(mk) }
                                            }
                                        }
                                    }
                                    Box(modifier = Modifier.weight(1f)) {
                                        OptionCardRow("Speed Limit") {
                                            listOf(60, 80, 100, 120).forEach { lim ->
                                                ChipChoice("$lim", prefs.overspeedLimitKmh == lim) { onSelectSpeedLimit(lim) }
                                            }
                                        }
                                    }
                                }
                            }

                            SettingsTab.AUDIO_LYRICS -> {
                                // Card 1: Lyrics Animations & Font Size
                                SettingsSectionCard(title = "LYRICS ANIMATIONS & FONT SIZE") {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Box(modifier = Modifier.weight(1f)) {
                                            ToggleRow("Karaoke Wipe Fill", prefs.lyricsWipeFill, onToggleLyricsWipeFill)
                                        }
                                        Box(modifier = Modifier.weight(1f)) {
                                            ToggleRow("Blur / Depth Fade", prefs.lyricsBlurDepth, onToggleLyricsBlurDepth)
                                        }
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Box(modifier = Modifier.weight(1f)) {
                                            ToggleRow("Scale & Glow Highlight", prefs.lyricsScaleGlow, onToggleLyricsScaleGlow)
                                        }
                                        Box(modifier = Modifier.weight(1f)) {
                                            ToggleRow("Spring Bounce Slide", prefs.lyricsSpringSlide, onToggleLyricsSpringSlide)
                                        }
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Box(modifier = Modifier.weight(1f)) {
                                            ToggleRow("Neon Pulse Beat Glow", prefs.lyricsBeatGlow, onToggleLyricsBeatGlow)
                                        }
                                        Box(modifier = Modifier.weight(1f)) {
                                            ToggleRow("Typewriter Reveal", prefs.lyricsTypewriter, onToggleLyricsTypewriter)
                                        }
                                    }
                                    ToggleRow("3D Tilt Flip-In", prefs.lyricsTiltFlip, onToggleLyricsTiltFlip)
                                    OptionCardRow("Font Size") {
                                        LyricsFontSize.entries.forEach { fs ->
                                            ChipChoice(fs.label, prefs.lyricsFontSize == fs) { onSelectLyricsFontSize(fs) }
                                        }
                                    }
                                }

                                // Card 2: Voice & Helmet Intercom Ducking
                                SettingsSectionCard(title = "VOICE & HELMET INTERCOM DUCKING") {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Ducking Mode", color = c.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            DuckingMode.entries.forEach { mode ->
                                                ChipChoice(mode.label, prefs.duckingMode == mode) { onSelectDuckingMode(mode) }
                                            }
                                        }
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text("Voice ${prefs.ttsBalancePct}%", color = c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(72.dp))
                                            TacticalSlider(
                                                value = ((prefs.ttsBalancePct - 20) / 80f).coerceIn(0f, 1f),
                                                accentColor = c.accent,
                                                trackColor = c.surfaceElevated,
                                                onValueChange = { onTtsVolumeChange((20 + it * 80).toInt()) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text("Duck ${prefs.musicBalancePct}%", color = c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(68.dp))
                                            TacticalSlider(
                                                value = ((prefs.musicBalancePct - 10) / 80f).coerceIn(0f, 1f),
                                                accentColor = Color(0xFF38BDF8),
                                                trackColor = c.surfaceElevated,
                                                onValueChange = { onMusicDuckChange((10 + it * 80).toInt()) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Voice Speed", color = c.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            listOf(0.85f to "0.85x", 1.0f to "1.0x", 1.15f to "1.15x", 1.3f to "1.3x").forEach { (rate, label) ->
                                                ChipChoice(label, kotlin.math.abs(prefs.ttsSpeechRate - rate) < 0.05f) { onTtsSpeechRateChange(rate) }
                                            }
                                        }
                                    }
                                }
                            }

                            SettingsTab.ALERTS -> {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        ToggleRow("Watch Overspeed Vibration", prefs.watchOverspeedVibe, onToggleWatchVibe)
                                    }
                                    Box(modifier = Modifier.weight(1f)) {
                                        ToggleRow("OBD-II Bike Sync (ELM327)", prefs.obdSyncEnabled, onToggleObdSync)
                                    }
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        ToggleRow("Moving Typing Lockout (>10)", prefs.movingLockoutEnabled, onToggleMovingLockout)
                                    }
                                    Box(modifier = Modifier.weight(1f)) {
                                        OptionCardRow("Thermal Chime") {
                                            ThermalChimeMode.entries.forEach { mode ->
                                                ChipChoice(mode.label, prefs.thermalChimeMode == mode) { onSelectThermalChime(mode) }
                                            }
                                        }
                                    }
                                }
                                OptionCardRow("Hydration Reminder") {
                                    listOf(30, 60, 90, 120).forEach { mins ->
                                        ChipChoice("${mins}m", prefs.hydrationMins == mins) { onSelectHydrationMins(mins) }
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
                                SettingsSectionCard(title = "DIAGNOSTICS, UPDATES & TEST BENCH") {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        SettingsActionTile("Nav Chime", "Test turn alert SFX", c.accent, Modifier.weight(1f), onTestNavChime)
                                        SettingsActionTile("Overspeed Alert", "Test shift beep", Color(0xFFF59E0B), Modifier.weight(1f), onTestOverspeedAlert)
                                        SettingsActionTile("Test Call", "Preview incoming popup", Color(0xFF22C55E), Modifier.weight(1f), onTestCall)
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        SettingsActionTile("Test Notification", "Preview taskbar toast", Color(0xFF38BDF8), Modifier.weight(1f), onTestNotification)
                                        SettingsActionTile("Check Updates", "Query GitHub Releases", c.accent, Modifier.weight(1f), onCheckUpdates)
                                        SettingsActionTile("OLED Minimal HUD", "Open night saver mode", Color(0xFFE4E4E7), Modifier.weight(1f), onOpenOledHud)
                                    }
                                    SettingsActionTile("Trigger Test Crash SOS", "Opens countdown overlay safely", Color(0xFFEF4444), Modifier.fillMaxWidth(), onTriggerTestSos)
                                }

                                // Minimal About Section: App Version + Developer Credentials only
                                val aboutCtx = LocalContext.current
                                val shortSha = remember { BuildConfig.BUILD_GIT_SHA.take(7) }
                                val versionLabel = remember {
                                    buildString {
                                        append("v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                                        if (shortSha.isNotBlank()) append(" • $shortSha")
                                    }
                                }
                                SettingsSectionCard(title = "ABOUT") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    "RedLine OS",
                                                    color = c.textPrimary,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Black
                                                )
                                                Text(
                                                    versionLabel,
                                                    color = c.accent,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    style = TextStyle(fontFeatureSettings = "tnum")
                                                )
                                            }
                                            Text(
                                                "Built by @theRedDragonEmperor",
                                                color = c.textSecondary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(c.surfaceElevated)
                                                .border(1.dp, c.borderHairline, RoundedCornerShape(9.dp))
                                                .clickable {
                                                    runCatching {
                                                        val intent = Intent(
                                                            Intent.ACTION_VIEW,
                                                            Uri.parse("https://github.com/theRedDragonEmperor/Red-Line-OS")
                                                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                        aboutCtx.startActivity(intent)
                                                    }
                                                }
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                "GitHub",
                                                color = Color.White,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                            Text(
                                                "↗",
                                                color = c.accent,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Black
                                            )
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
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    val c = LocalRedLineColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.surfaceCard, RoundedCornerShape(12.dp))
            .border(1.dp, c.borderHairline, RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(title, color = c.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.1.sp)
        content()
    }
}

@Composable
private fun SettingsActionTile(
    title: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val c = LocalRedLineColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(c.surfaceElevated)
            .border(1.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, color = c.textSecondary, fontSize = 9.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
            .background(Color.Black.copy(alpha = 0.68f))
            .clickable(
                enabled = state !is UpdateUiState.Downloading && state !is UpdateUiState.Checking,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(420.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(c.bgCockpit)
                .border(1.5.dp, c.accent.copy(alpha = 0.85f), RoundedCornerShape(18.dp))
                .clickable(enabled = false) {}
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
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
                                    Uri.parse("package:${ctx.packageName}")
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TacticalSlider(
    value: Float,
    accentColor: Color,
    trackColor: Color,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onValueChangeFinished: (() -> Unit)? = null
) {
    val clamped = value.coerceIn(0f, 1f)
    Slider(
        value = clamped,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        modifier = modifier.height(22.dp),
        colors = SliderDefaults.colors(
            thumbColor = accentColor,
            activeTrackColor = accentColor,
            inactiveTrackColor = trackColor
        ),
        thumb = {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .background(Color.White, CircleShape)
                    .border(2.5.dp, accentColor, CircleShape)
            )
        },
        track = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(trackColor)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .graphicsLayer {
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                            scaleX = clamped
                        }
                        .clip(RoundedCornerShape(2.dp))
                        .background(accentColor)
                )
            }
        }
    )
}

@Composable
private fun OptionCardRow(label: String, content: @Composable () -> Unit) {
    val c = LocalRedLineColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .background(c.surfaceCard, RoundedCornerShape(10.dp))
            .border(1.dp, c.borderHairline, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            content()
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onToggle: () -> Unit) {
    val c = LocalRedLineColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .background(c.surfaceCard, RoundedCornerShape(10.dp))
            .border(1.dp, c.borderHairline, RoundedCornerShape(10.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Switch(checked = checked, onCheckedChange = { onToggle() })
    }
}

@Composable
private fun ChipChoice(label: String, active: Boolean, onClick: () -> Unit) {
    val c = LocalRedLineColors.current
    val bgColor by animateColorAsState(
        targetValue = if (active) c.accent else c.surfaceElevated,
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "chipBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (active) c.accent else c.borderHairline,
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "chipBorder"
    )
    val fgColor by animateColorAsState(
        targetValue = if (active) Color.White else c.textPrimary,
        animationSpec = tween(160),
        label = "chipFg"
    )
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        Text(label, color = fgColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

private fun toggleTorch(context: Context, enable: Boolean): Boolean {
    return runCatching {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val camId = cm.cameraIdList.firstOrNull() ?: return false
        cm.setTorchMode(camId, enable)
        enable
    }.getOrDefault(false)
}


/** Lifts dark Palette colors so text, volume bar & Play button always glow clearly on stealth #07080B decks. */
private fun ensureNeonContrast(raw: Color, fallback: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(raw.toArgb(), hsv)
    if (hsv[1] < 0.12f && hsv[2] < 0.45f) return fallback
    if (hsv[2] < 0.72f) hsv[2] = 0.86f
    if (hsv[1] < 0.35f) hsv[1] = 0.58f
    return Color(android.graphics.Color.HSVToColor(hsv))
}

/**
 * Full-screen racing overspeed flash overlay:
 * - Fires a dramatic high-visibility crimson flash (~950ms) immediately when exceeding limit
 * - Repeats every 5 seconds until speed drops back <= limitKmh (matches 5s chime cadence in TtsEngine)
 * - Keeps a subtle pulsing red perimeter frame between flashes so map/road stays readable
 * - Never intercepts touch input so cockpit buttons remain responsive
 */
@Composable
private fun OverspeedFlashOverlay(
    speedKmh: Float,
    limitKmh: Int
) {
    val flashAlpha = remember { androidx.compose.animation.core.Animatable(0f) }

    LaunchedEffect(limitKmh) {
        while (true) {
            flashAlpha.snapTo(0.92f)
            flashAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 950, easing = FastOutSlowInEasing)
            )
            kotlinx.coroutines.delay(4_050L) // Total exact cycle: 950ms + 4050ms = 5000ms
        }
    }

    val perimeterPulse = rememberInfiniteTransition(label = "overspeedBorderPulse")
        .animateFloat(
            initialValue = 0.42f,
            targetValue = 0.92f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 480, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "overspeedBorderAlpha"
        )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .border(6.dp, Color(0xFFEF4444).copy(alpha = perimeterPulse.value))
    ) {
        // Dramatic full-screen flash layer
        val f = flashAlpha.value
        if (f > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFDC2626).copy(alpha = f * 0.56f),
                                Color(0xFF991B1B).copy(alpha = f * 0.80f),
                                Color(0xFF450A0A).copy(alpha = f * 0.90f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .graphicsLayer {
                            alpha = (f * 1.25f).coerceIn(0f, 1f)
                            val s = 0.94f + f * 0.08f
                            scaleX = s
                            scaleY = s
                        }
                        .clip(CutCornerShape(18.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .border(2.5.dp, Color(0xFFEF4444), CutCornerShape(18.dp))
                        .padding(horizontal = 36.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Warning,
                            contentDescription = "Overspeed Warning",
                            tint = Color(0xFFEF4444),
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = "OVERSPEED • SLOW DOWN",
                            color = Color(0xFFFCA5A5),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 2.6.sp
                        )
                    }
                    Text(
                        text = "${speedKmh.toInt()} KM/H",
                        color = Color.White,
                        fontSize = 68.sp,
                        fontWeight = FontWeight.Black,
                        lineHeight = 68.sp
                    )
                    Text(
                        text = "LIMIT $limitKmh KM/H  •  +${(speedKmh - limitKmh).toInt().coerceAtLeast(1)} OVER",
                        color = Color(0xFFEF4444),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.6.sp
                    )
                }
            }
        }
    }
}
