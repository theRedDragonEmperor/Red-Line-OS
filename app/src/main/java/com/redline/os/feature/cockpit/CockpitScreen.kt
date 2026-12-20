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
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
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
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.palette.graphics.Palette
import coil.compose.AsyncImage
import com.redline.os.core.database.BikeProfileEntity
import com.redline.os.core.database.DocumentVaultEntity
import com.redline.os.core.database.FuelLogEntity
import com.redline.os.core.database.HazardPinEntity
import com.redline.os.core.database.IceCardEntity
import com.redline.os.core.database.ParkingPinEntity
import com.redline.os.core.database.RideEntity
import com.redline.os.core.database.RiderBadgeEntity
import com.redline.os.core.database.ServiceItemEntity
import com.redline.os.core.database.VoiceMemoEntity
import com.redline.os.core.model.ActiveTab
import com.redline.os.core.model.AlertSeverity
import com.redline.os.core.model.BrandAccent
import com.redline.os.core.model.CockpitAlert
import com.redline.os.core.model.CockpitTelemetryState
import com.redline.os.core.model.MapOrientationMode
import com.redline.os.core.model.MapStyleOption
import com.redline.os.core.model.MediaUiState
import com.redline.os.core.model.RiderMarkerStyle
import com.redline.os.core.model.ThermalChimeMode
import com.redline.os.core.model.UserPrefs
import com.redline.os.core.ui.theme.LocalRedLineColors
import com.redline.os.feature.calls.IncomingCallState
import com.redline.os.feature.garage.GarageScreen
import com.redline.os.feature.media.LibraryScreen
import com.redline.os.feature.media.LyricsResult
import com.redline.os.feature.navigation.GeoPoint
import com.redline.os.feature.navigation.MapLibreMapView
import com.redline.os.feature.navigation.PlaceSuggestion
import com.redline.os.feature.navigation.RouteLauncherOverlay
import com.redline.os.feature.navigation.RouteProfile
import com.redline.os.feature.navigation.RouteResult
import com.redline.os.feature.safety.CrashSosOverlay
import com.redline.os.feature.telemetry.ObdSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
    lyrics: LyricsResult,
    incomingCall: IncomingCallState?,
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
    onDismissHydration: () -> Unit,
    onCalibrateLeanZero: () -> Unit,
    onSelectMapStyle: (MapStyleOption) -> Unit,
    onSelectRiderMarker: (RiderMarkerStyle) -> Unit,
    onToggleOrientation: () -> Unit,
    onToggleFlip: () -> Unit,
    onToggleDaylight: () -> Unit,
    onSelectAccent: (BrandAccent) -> Unit,
    onSelectSpeedLimit: (Int) -> Unit,
    onSelectHydrationMins: (Int) -> Unit,
    onToggleNavMute: () -> Unit,
    onToggleWatchVibe: () -> Unit,
    onToggleMovingLockout: () -> Unit,
    onToggleObdSync: () -> Unit,
    onToggleSmartMood: () -> Unit,
    onToggleSpeedAdaptiveVol: () -> Unit,
    onToggleBtAutoResume: () -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onSelectThermalChime: (ThermalChimeMode) -> Unit,
    onResetSettings: () -> Unit,
    onDismissAlert: () -> Unit,
    onTestNavChime: () -> Unit,
    onTestOverspeedAlert: () -> Unit,
    onTestCall: () -> Unit,
    onAnswerCall: () -> Unit,
    onDeclineCall: () -> Unit,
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
    val isOverspeed = telemetry.speedKmh > prefs.overspeedLimitKmh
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
                (fadeIn(tween(450)) + scaleIn(initialScale = 0.94f, animationSpec = tween(450))) togetherWith
                    (fadeOut(tween(450)) + scaleOut(targetScale = 1.04f, animationSpec = tween(450)))
            },
            label = "oledTransition"
        ) { inOled ->
            if (inOled) {
                OledMinimalHud(
                    telemetry = telemetry,
                    accentColor = c.accent,
                    isThermalAuto = isThermalAuto,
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
                                    recenterNonce = recenterNonce,
                                    showStylePicker = showStylePicker,
                                    hydrationDue = hydrationDue,
                                    activeAlert = if (activeSosImpactG == null) activeAlert else null,
                                    onDismissAlert = onDismissAlert,
                                    onToggleStylePicker = onToggleStylePicker,
                                    onOpenRouteLauncher = onOpenRouteLauncher,
                                    onSelectMapStyle = onSelectMapStyle,
                                    onToggleOrientation = onToggleOrientation,
                                    onToggleNavMute = onToggleNavMute,
                                    onToggleTraffic = onToggleTrafficOverlay,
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
                            isOverspeed = isOverspeed,
                            activeTab = activeTab,
                            onSelectTab = onSelectTab,
                            onBrightnessChange = onBrightnessChange,
                            onAnswerCall = onAnswerCall,
                            onDeclineCall = onDeclineCall,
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
                            isRideRecording = isRideRecording,
                            onSelectBike = onSelectBike,
                            onMarkServiceDone = onMarkServiceDone,
                            onLogFuel = onLogFuel,
                            onToggleRideRecording = onToggleRideRecording,
                            onExportRideGpx = onExportRideGpx,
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
                            selectedProfile = routeProfile,
                            typingLocked = prefs.movingLockoutEnabled && telemetry.speedKmh > 10f,
                            isRouting = isRouting,
                            routeError = routeError,
                            onQueryChange = onSearchQueryChange,
                            onClearQuery = onClearSearchQuery,
                            onFetchGps = onFetchGps,
                            onSelectProfile = onSelectRouteProfile,
                            onSelectSuggestion = onSelectSuggestion,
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
                            onClose = onToggleSettings,
                            onToggleDaylight = onToggleDaylight,
                            onToggleFlip = onToggleFlip,
                            onSelectAccent = onSelectAccent,
                            onSelectRiderMarker = onSelectRiderMarker,
                            onToggleTraffic = onToggleTrafficOverlay,
                            onSelectSpeedLimit = onSelectSpeedLimit,
                            onSelectHydrationMins = onSelectHydrationMins,
                            onToggleWatchVibe = onToggleWatchVibe,
                            onToggleMovingLockout = onToggleMovingLockout,
                            onToggleObdSync = onToggleObdSync,
                            onSelectThermalChime = onSelectThermalChime,
                            onTestNavChime = onTestNavChime,
                            onTestOverspeedAlert = onTestOverspeedAlert,
                            onTestCall = onTestCall,
                            onOpenOledHud = onOpenOledHud,
                            onTriggerTestSos = onTriggerTestSos,
                            onReset = onResetSettings
                        )
                    }
                }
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
    recenterNonce: Int,
    showStylePicker: Boolean,
    hydrationDue: Boolean,
    activeAlert: CockpitAlert?,
    onDismissAlert: () -> Unit,
    onToggleStylePicker: () -> Unit,
    onOpenRouteLauncher: () -> Unit,
    onSelectMapStyle: (MapStyleOption) -> Unit,
    onToggleOrientation: () -> Unit,
    onToggleNavMute: () -> Unit,
    onToggleTraffic: () -> Unit,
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
            activeRoute = activeRoute,
            routeProgressIndex = routeProgressIndex,
            hazardPins = hazardPins,
            parkingPin = parkingPin,
            recenterNonce = recenterNonce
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
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .border(3.dp, c.accent, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("${prefs.overspeedLimitKmh}", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(c.surfaceCard.copy(alpha = 0.92f))
                            .border(1.dp, if (prefs.mapOrientation == MapOrientationMode.AUTO) c.accent else c.borderHairline, CircleShape)
                            .clickable(onClick = onToggleOrientation),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Rounded.Explore, contentDescription = "Compass", tint = c.accent, modifier = Modifier.size(14.dp))
                            Text(
                                if (prefs.mapOrientation == MapOrientationMode.AUTO) "AUTO" else "N",
                                color = c.textPrimary,
                                fontSize = 7.sp,
                                fontWeight = FontWeight.Black
                            )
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
                        Icons.Rounded.Traffic,
                        if (prefs.trafficOverlayEnabled) c.success else c.textSecondary,
                        "Traffic",
                        onToggleTraffic
                    )
                    AnimatedVisibility(visible = totalPinCount > 0) {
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
                        enter = fadeIn(tween(200)) + scaleIn(
                            initialScale = 0.92f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            )
                        ),
                        exit = fadeOut(tween(160)) + scaleOut(targetScale = 0.92f, animationSpec = tween(160))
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
                val palette = Palette.from(safeBmp).generate()
                val rgb = palette.getVibrantColor(palette.getDominantColor(c.accent.toArgb()))
                if (safeBmp !== bmp) safeBmp.recycle()
                Color(rgb)
            }.getOrDefault(c.accent)
        }
    }

    val smoothGlow by animateColorAsState(
        targetValue = artGlow,
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "paletteGlow"
    )
    val smoothVolFrac by animateFloatAsState(
        targetValue = volumePercent / 100f,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "volFill"
    )
    val showArt = media.artworkBitmap != null || (!media.artworkUri.isNullOrBlank() && !hasUriError)
    val rawProgress = if (media.durationMs > 0L) (media.positionMs.toFloat() / media.durationMs).coerceIn(0f, 1f) else 0f
    val smoothProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "seekSmooth"
    )

    Column(
        modifier = modifier
            .background(
                Brush.verticalGradient(
                    colors = if (showArt) {
                        listOf(smoothGlow.copy(alpha = 0.30f), smoothGlow.copy(alpha = 0.10f), c.bgPanel)
                    } else {
                        listOf(c.bgPanel, c.bgPanel)
                    }
                )
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Modern Top Glass Bar: Live Source Pill | Lyrics / Shuffle / Repeat / Queue / Open
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .height(28.dp)
                    .background(c.bgCockpit.copy(alpha = 0.55f), RoundedCornerShape(9.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(9.dp))
                    .padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(if (media.isPlaying) c.success else c.textSecondary, CircleShape)
                )
                Text(
                    media.sourceLabel,
                    color = c.textPrimary,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.6.sp,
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
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            MediaVolumeButton(
                                icon = Icons.AutoMirrored.Rounded.VolumeDown,
                                label = "−",
                                fillFraction = null,
                                accent = smoothGlow,
                                contentDescription = "Volume Down",
                                onClick = {
                                    audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, 0)
                                    volumePercent = readVolumePercent()
                                }
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .aspectRatio(1f, matchHeightConstraintsFirst = true)
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(c.surfaceElevated)
                                    .border(
                                        width = if (showArt) 2.dp else 1.dp,
                                        brush = Brush.linearGradient(
                                            if (showArt) listOf(Color.White.copy(alpha = 0.45f), smoothGlow.copy(alpha = 0.85f))
                                            else listOf(c.borderHairline, c.borderHairline)
                                        ),
                                        shape = RoundedCornerShape(22.dp)
                                    )
                                    .clickable { deckView = MediaDeckView.LYRICS },
                                contentAlignment = Alignment.Center
                            ) {
                                AnimatedContent(
                                    targetState = media,
                                    contentKey = { it.title + it.artist },
                                    transitionSpec = {
                                        (fadeIn(tween(280, easing = FastOutSlowInEasing)) + scaleIn(initialScale = 0.94f, animationSpec = tween(280))) togetherWith
                                            fadeOut(tween(160))
                                    },
                                    label = "artCrossfade"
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
                                            Icon(Icons.Rounded.LibraryMusic, contentDescription = null, tint = c.accent, modifier = Modifier.size(48.dp))
                                        }
                                    }
                                }
                            }

                            MediaVolumeButton(
                                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                                label = "$volumePercent%",
                                fillFraction = smoothVolFrac,
                                accent = smoothGlow,
                                contentDescription = "Volume Up",
                                onClick = {
                                    audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, 0)
                                    volumePercent = readVolumePercent()
                                }
                            )
                        }
                        Spacer(Modifier.height(7.dp))
                        Text(
                            media.title,
                            color = c.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            media.artist,
                            color = c.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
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

        // Reworked Modern Pill Transport Dock
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(c.bgCockpit.copy(alpha = 0.55f))
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TransportButton(
                modifier = Modifier.weight(1f).height(46.dp),
                icon = Icons.Rounded.SkipPrevious,
                label = if (media.isPodcast) "-15s" else null,
                bg = c.surfaceElevated.copy(alpha = 0.85f),
                tint = c.textPrimary,
                onClick = { if (media.isPodcast) onSeekBy(-15_000L) else onPrev() }
            )
            TransportButton(
                modifier = Modifier.weight(1.35f).height(50.dp),
                icon = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                label = null,
                bg = c.accent,
                tint = Color.White,
                onClick = onPlayPause
            )
            TransportButton(
                modifier = Modifier.weight(1f).height(46.dp),
                icon = Icons.Rounded.SkipNext,
                label = if (media.isPodcast) "+15s" else null,
                bg = c.surfaceElevated.copy(alpha = 0.85f),
                tint = c.textPrimary,
                onClick = { if (media.isPodcast) onSeekBy(15_000L) else onNext() }
            )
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
    val tint by animateColorAsState(
        targetValue = if (active) accent else c.textSecondary,
        animationSpec = tween(200),
        label = "deckIconTint"
    )
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (active) accent.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(15.dp))
    }
}

@Composable
private fun SyncedLyricsStage(
    media: MediaUiState,
    lyrics: LyricsResult,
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

    var showTranslations by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 6.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(c.bgCockpit.copy(alpha = 0.56f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Slim Lyrics Header: Detected Language Badge + EN Translation Toggle
        if (!lyrics.isLoading && !lyrics.isEmpty) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val badgeText = when {
                    lyrics.isTranslating -> "TRANSLATING..."
                    lyrics.hasTranslations && !lyrics.detectedLang.isNullOrBlank() ->
                        "${lyrics.detectedLang.uppercase(Locale.US)} → EN"
                    lyrics.hasSynced -> "SYNCED LYRICS"
                    else -> "LYRICS"
                }
                Text(
                    text = badgeText,
                    color = if (lyrics.isTranslating || lyrics.hasTranslations) accent else c.textSecondary,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.2.sp
                )
                if (lyrics.hasTranslations || lyrics.isTranslating) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (showTranslations) accent.copy(alpha = 0.18f) else c.surfaceElevated.copy(alpha = 0.7f))
                            .border(
                                1.dp,
                                if (showTranslations) accent.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.10f),
                                RoundedCornerShape(7.dp)
                            )
                            .clickable { showTranslations = !showTranslations }
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Translate,
                            contentDescription = "Toggle translation",
                            tint = if (showTranslations) accent else c.textSecondary,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            "EN",
                            color = if (showTranslations) Color.White else c.textSecondary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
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
                        Text("SYNCING LYRICS", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                        Spacer(Modifier.height(6.dp))
                        Text(media.title, color = c.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                lyrics.hasSynced -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.Start
                    ) {
                        itemsIndexed(lyrics.syncedLines) { idx, line ->
                            val isActive = idx == activeIdx
                            val distance = kotlin.math.abs(idx - activeIdx)
                            val targetAlpha = when {
                                isActive -> 1f
                                distance == 1 -> 0.52f
                                else -> 0.25f
                            }
                            val animAlpha by animateFloatAsState(
                                targetValue = targetAlpha,
                                animationSpec = tween(320, easing = FastOutSlowInEasing),
                                label = "lyricAlpha"
                            )
                            val animScale by animateFloatAsState(
                                targetValue = if (isActive) 1.04f else 0.96f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                ),
                                label = "lyricScale"
                            )
                            val translated = if (showTranslations) line.translatedText else null
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer {
                                        alpha = animAlpha
                                        scaleX = animScale
                                        scaleY = animScale
                                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                                    }
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onSeekTo(line.timestampMs) }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(if (isActive) { if (!translated.isNullOrBlank()) 32.dp else 20.dp } else 0.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(accent)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        text = line.text,
                                        color = if (isActive) Color.White else c.textPrimary,
                                        fontSize = if (isActive) 14.sp else 12.sp,
                                        fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        lineHeight = 17.sp
                                    )
                                    if (!translated.isNullOrBlank()) {
                                        Text(
                                            text = translated,
                                            color = if (isActive) Color(0xFFBAE6FD) else c.textSecondary,
                                            fontSize = if (isActive) 11.sp else 10.sp,
                                            fontStyle = FontStyle.Italic,
                                            fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
                                            lineHeight = 14.sp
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
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        itemsIndexed(lyrics.plainLines) { idx, line ->
                            val tr = if (showTranslations) lyrics.plainTranslations.getOrNull(idx) else null
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(line, color = c.textPrimary.copy(alpha = 0.88f), fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold)
                                if (!tr.isNullOrBlank()) {
                                    Text(tr, color = Color(0xFFBAE6FD).copy(alpha = 0.72f), fontSize = 10.sp, fontStyle = FontStyle.Italic, lineHeight = 14.sp)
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
private fun MediaVolumeButton(
    icon: ImageVector,
    label: String,
    fillFraction: Float?,
    accent: Color,
    contentDescription: String,
    onClick: () -> Unit
) {
    val c = LocalRedLineColors.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "volBtnScale"
    )
    Box(
        modifier = Modifier
            .width(44.dp)
            .height(66.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(14.dp))
            .background(c.bgCockpit.copy(alpha = 0.55f))
            .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (fillFraction != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .graphicsLayer {
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                        scaleY = fillFraction.coerceIn(0f, 1f)
                    }
                    .background(accent.copy(alpha = 0.24f))
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = c.textPrimary,
                modifier = Modifier.size(19.dp)
            )
            Text(
                text = label,
                color = c.textSecondary,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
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
                    (fadeIn(tween(140)) + scaleIn(initialScale = 0.78f, animationSpec = tween(140))) togetherWith
                        (fadeOut(tween(100)) + scaleOut(targetScale = 0.78f, animationSpec = tween(100)))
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
    isOverspeed: Boolean,
    activeTab: ActiveTab,
    onSelectTab: (ActiveTab) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onAnswerCall: () -> Unit,
    onDeclineCall: () -> Unit,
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
        // Layer 1: Telemetry & Status Pill Chips (+ optional OBD-II chip)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                TelemetryChip(
                    label = if (isOverspeed) "LIMIT" else "SPD",
                    value = "${telemetry.speedKmh.toInt()} km/h",
                    valueColor = if (isOverspeed) c.danger else c.textPrimary
                )
                if (telemetry.isRouteActive) {
                    TelemetryChip("ETA", telemetry.etaText, c.success)
                    TelemetryChip("LEFT", String.format(Locale.US, "%.1f km", telemetry.distLeftKm), c.textPrimary)
                } else {
                    TelemetryChip("LEAN", "${telemetry.leanDeg.toInt()}°", c.textPrimary)
                }
                TelemetryChip("COV", String.format(Locale.US, "%.1f km", telemetry.coveredKm), c.textPrimary)
                TelemetryChip("ALT", "${telemetry.altitudeM} m", c.textPrimary)
                TelemetryChip("WTH", telemetry.weatherText, Color(0xFF38BDF8))
                if (prefs.obdSyncEnabled && obdSnapshot.connected) {
                    TelemetryChip("OBD", "G${obdSnapshot.gear} • ${obdSnapshot.rpm} • ${obdSnapshot.coolantTempC}°C", c.warning)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!telemetry.hasCellular) {
                    Text("OFFLINE", color = c.warning, fontSize = 10.sp, fontWeight = FontWeight.Black)
                }
                Text(
                    if (telemetry.gpsLocked) "● GPS" else "● SEARCH",
                    color = if (telemetry.gpsLocked) c.success else c.warning,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Text("${telemetry.batteryPct}%", color = c.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
                AnimatedContent(
                    targetState = incomingCall,
                    contentKey = { it?.key },
                    transitionSpec = {
                        (fadeIn(tween(200)) + scaleIn(initialScale = 0.94f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))) togetherWith
                            (fadeOut(tween(150)) + scaleOut(targetScale = 0.94f, animationSpec = tween(150)))
                    },
                    label = "taskbarCallSlot"
                ) { call ->
                    if (call != null) {
                        TaskbarCallPopup(
                            call = call,
                            onAnswer = onAnswerCall,
                            onDecline = onDeclineCall
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Main device battery temperature chip
                            if (telemetry.deviceTempC > 0f) {
                                val tempColor = when {
                                    telemetry.deviceTempC >= 42f -> c.danger
                                    telemetry.deviceTempC >= 38f -> c.warning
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
                                        String.format(Locale.US, "%.0f°C", telemetry.deviceTempC),
                                        color = tempColor,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }

                            // Connected Bluetooth devices (Headphones, TWS, Helmet Intercom, Watch, etc.) battery levels
                            telemetry.btDevices.forEach { dev ->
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
                                    Icon(Icons.Rounded.BluetoothConnected, contentDescription = dev.name, tint = batColor, modifier = Modifier.size(13.dp))
                                    Text(
                                        dev.name.take(12),
                                        color = c.textPrimary,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (dev.batteryPct >= 0) {
                                        Text(
                                            "${dev.batteryPct}%",
                                            color = batColor,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Black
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
private fun TaskbarCallPopup(
    call: IncomingCallState,
    onAnswer: () -> Unit,
    onDecline: () -> Unit
) {
    val c = LocalRedLineColors.current
    val accentTone = if (call.isOngoing) Color(0xFF38BDF8) else c.success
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
            Box(
                modifier = Modifier
                    .size(7.dp)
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

@Composable
private fun SettingsOverlay(
    prefs: UserPrefs,
    onClose: () -> Unit,
    onToggleDaylight: () -> Unit,
    onToggleFlip: () -> Unit,
    onSelectAccent: (BrandAccent) -> Unit,
    onSelectRiderMarker: (RiderMarkerStyle) -> Unit,
    onToggleTraffic: () -> Unit,
    onSelectSpeedLimit: (Int) -> Unit,
    onSelectHydrationMins: (Int) -> Unit,
    onToggleWatchVibe: () -> Unit,
    onToggleMovingLockout: () -> Unit,
    onToggleObdSync: () -> Unit,
    onSelectThermalChime: (ThermalChimeMode) -> Unit,
    onTestNavChime: () -> Unit,
    onTestOverspeedAlert: () -> Unit,
    onTestCall: () -> Unit,
    onOpenOledHud: () -> Unit,
    onTriggerTestSos: () -> Unit,
    onReset: () -> Unit
) {
    val c = LocalRedLineColors.current
    Surface(
        modifier = Modifier.fillMaxSize().padding(bottom = 86.dp),
        color = c.bgCockpit.copy(alpha = 0.96f)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("RedLine OS Settings", color = c.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Black)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniPillButton("Reset Defaults", onReset)
                    MiniPillButton("✕ Close", onClose)
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ToggleRow("Sun Daylight Mode", prefs.isDaylight, onToggleDaylight)
                        ToggleRow("Flip Cockpit (40/60)", prefs.isMapRightFlipped, onToggleFlip)
                        ToggleRow("Moving Typing Lockout (>10)", prefs.movingLockoutEnabled, onToggleMovingLockout)
                        ToggleRow("TomTom Live Traffic Layer", prefs.trafficOverlayEnabled, onToggleTraffic)
                        OptionCardRow("Rider Marker") {
                            RiderMarkerStyle.entries.forEach { mk ->
                                ChipChoice(mk.label, prefs.riderMarker == mk) { onSelectRiderMarker(mk) }
                            }
                        }
                        OptionCardRow("Accent") {
                            BrandAccent.entries.forEach { acc ->
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(Color(acc.hex))
                                        .border(if (prefs.brandAccent == acc) 2.dp else 1.dp, if (prefs.brandAccent == acc) Color.White else c.borderHairline, CircleShape)
                                        .clickable { onSelectAccent(acc) }
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ToggleRow("Watch Overspeed Vibration", prefs.watchOverspeedVibe, onToggleWatchVibe)
                        ToggleRow("OBD-II Bike Sync (ELM327)", prefs.obdSyncEnabled, onToggleObdSync)
                        OptionCardRow("Speed Limit") {
                            listOf(60, 80, 100, 120).forEach { lim ->
                                ChipChoice("$lim", prefs.overspeedLimitKmh == lim) { onSelectSpeedLimit(lim) }
                            }
                        }
                        OptionCardRow("Thermal Chime") {
                            ThermalChimeMode.entries.forEach { mode ->
                                ChipChoice(mode.label, prefs.thermalChimeMode == mode) { onSelectThermalChime(mode) }
                            }
                        }
                        OptionCardRow("Hydration") {
                            listOf(30, 60, 90, 120).forEach { mins ->
                                ChipChoice("${mins}m", prefs.hydrationMins == mins) { onSelectHydrationMins(mins) }
                            }
                        }
                    }
                }

                // Alerts & Sound Effects Test Bench
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.surfaceCard, RoundedCornerShape(12.dp))
                        .border(1.dp, c.borderHairline, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("TEST ALERTS & SFX", color = c.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    Spacer(Modifier.weight(1f))
                    ChipChoice("Nav Chime", active = false, onClick = onTestNavChime)
                    ChipChoice("Overspeed", active = false, onClick = onTestOverspeedAlert)
                    ChipChoice("Test Call", active = false, onClick = onTestCall)
                    ChipChoice("OLED HUD", active = false, onClick = onOpenOledHud)
                    ChipChoice("Crash SOS", active = true, onClick = onTriggerTestSos)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Button(
                    onClick = onClose,
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Done", color = Color.White, fontWeight = FontWeight.Bold)
                }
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
