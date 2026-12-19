package com.redline.os.feature.cockpit

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.Traffic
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import com.redline.os.feature.garage.GarageScreen
import com.redline.os.feature.media.LibraryScreen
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
    memoCount: Int,
    parkingPin: ParkingPinEntity?,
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
                                    parkingPin = parkingPin,
                                    recenterNonce = recenterNonce,
                                    showStylePicker = showStylePicker,
                                    hydrationDue = hydrationDue,
                                    onToggleStylePicker = onToggleStylePicker,
                                    onOpenRouteLauncher = onOpenRouteLauncher,
                                    onSelectMapStyle = onSelectMapStyle,
                                    onToggleOrientation = onToggleOrientation,
                                    onToggleNavMute = onToggleNavMute,
                                    onToggleTraffic = onToggleTrafficOverlay,
                                    onDropHazardPin = onDropHazardPin,
                                    onDropVoiceMemoPin = onDropVoiceMemoPin,
                                    onDismissHydration = onDismissHydration,
                                    onRecenter = onRecenter
                                )
                            }
                            val mediaPanel: @Composable (Modifier) -> Unit = { mod ->
                                MediaDeckPanel(
                                    modifier = mod,
                                    media = media,
                                    onPlayPause = onMediaPlayPause,
                                    onNext = onMediaNext,
                                    onPrev = onMediaPrev,
                                    onSeekBy = onMediaSeekBy,
                                    onSeekTo = onMediaSeekTo,
                                    onToggleShuffle = onMediaToggleShuffle,
                                    onCycleRepeat = onMediaCycleRepeat,
                                    onSkipQueueItem = onMediaSkipQueueItem,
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
                            isOverspeed = isOverspeed,
                            activeTab = activeTab,
                            onSelectTab = onSelectTab,
                            onBrightnessChange = onBrightnessChange,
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

                    if (activeTab == ActiveTab.LIBRARY && !showSettings && !showRouteLauncher) {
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

                    if (activeTab == ActiveTab.RIDES && !showSettings && !showRouteLauncher) {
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
                            memoCount = memoCount,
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

                    if (showRouteLauncher) {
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

                    if (showSettings) {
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
                            onOpenOledHud = onOpenOledHud,
                            onTriggerTestSos = onTriggerTestSos,
                            onReset = onResetSettings
                        )
                    }
                }
            }
        }

        if (activeSosImpactG != null) {
            val gpsLabel = String.format(Locale.US, "%.4f, %.4f", telemetry.latitude, telemetry.longitude)
            CrashSosOverlay(
                impactG = activeSosImpactG,
                gpsLabel = gpsLabel,
                bloodGroup = iceCard.bloodGroup,
                allergies = iceCard.allergies,
                emergencyPhone = iceCard.emergencyPhone,
                bikePlate = activeBike?.plate ?: "MH-12-RL-2026",
                onSosBeep = onSosBeep,
                onCancel = onCancelSos,
                onDispatched = onSosDispatched
            )
        }

        // High-contrast floating Tactical Motorsport Alert Banner
        AnimatedVisibility(
            visible = activeAlert != null && activeSosImpactG == null,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp, start = 24.dp, end = 24.dp)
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
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.bgCockpit.copy(alpha = 0.96f))
                        .border(1.5.dp, tone, RoundedCornerShape(12.dp))
                        .clickable(onClick = onDismissAlert)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(modifier = Modifier.size(9.dp).background(tone, CircleShape))
                    Text(alert.title, color = tone, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                    Text(alert.message, color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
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
    parkingPin: ParkingPinEntity?,
    recenterNonce: Int,
    showStylePicker: Boolean,
    hydrationDue: Boolean,
    onToggleStylePicker: () -> Unit,
    onOpenRouteLauncher: () -> Unit,
    onSelectMapStyle: (MapStyleOption) -> Unit,
    onToggleOrientation: () -> Unit,
    onToggleNavMute: () -> Unit,
    onToggleTraffic: () -> Unit,
    onDropHazardPin: () -> Unit,
    onDropVoiceMemoPin: () -> Unit,
    onDismissHydration: () -> Unit,
    onRecenter: () -> Unit
) {
    val c = LocalRedLineColors.current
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
            if (hydrationDue) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(bottom = 48.dp)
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
            if (showStylePicker) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(bottom = 44.dp)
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

            // Bottom-left 1-tap offline pins: Hazard + Voice Memo + Traffic toggle (aligned baseline)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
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
            }

            // Bottom-right glass capsules: Style | TTS Mute | Recenter (matching 38dp height)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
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

@Composable
private fun MediaDeckPanel(
    modifier: Modifier,
    media: MediaUiState,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSkipQueueItem: (Long) -> Unit,
    onOpenApp: () -> Unit
) {
    val c = LocalRedLineColors.current
    var hasUriError by remember(media.artworkUri) { mutableStateOf(false) }
    var artGlow by remember { mutableStateOf(c.accent) }
    var showQueue by remember { mutableStateOf(false) }
    var draggingSeek by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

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

    val showArt = media.artworkBitmap != null || (!media.artworkUri.isNullOrBlank() && !hasUriError)
    val progress = if (media.durationMs > 0L) (media.positionMs.toFloat() / media.durationMs).coerceIn(0f, 1f) else 0f

    Column(
        modifier = modifier
            .background(
                if (showArt) {
                    Brush.verticalGradient(colors = listOf(artGlow.copy(alpha = 0.24f), c.bgPanel))
                } else {
                    Brush.verticalGradient(colors = listOf(c.bgPanel, c.bgPanel))
                }
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Source pill + Shuffle / Repeat / Queue + Open App
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .background(c.surfaceCard, RoundedCornerShape(8.dp))
                    .border(1.dp, c.borderHairline, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(modifier = Modifier.size(6.dp).background(if (media.isPlaying) c.success else c.textSecondary, CircleShape))
                Text(media.sourceLabel, color = c.textPrimary, fontSize = 9.sp, fontWeight = FontWeight.Black, maxLines = 1)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.Shuffle,
                    contentDescription = "Shuffle",
                    tint = if (media.shuffleEnabled) c.accent else c.textSecondary,
                    modifier = Modifier.size(16.dp).clickable(onClick = onToggleShuffle)
                )
                Icon(
                    if (media.repeatMode == 2) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    contentDescription = "Repeat",
                    tint = if (media.repeatMode > 0) c.accent else c.textSecondary,
                    modifier = Modifier.size(16.dp).clickable(onClick = onCycleRepeat)
                )
                Icon(
                    Icons.AutoMirrored.Rounded.QueueMusic,
                    contentDescription = "Queue",
                    tint = if (showQueue) c.accent else c.textSecondary,
                    modifier = Modifier.size(17.dp).clickable { showQueue = !showQueue }
                )
                Text(
                    "Open ↗",
                    color = c.accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable(onClick = onOpenApp)
                )
            }
        }

        // Album-Art Hero OR Up Next Queue view
        if (showQueue) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .background(c.surfaceCard, RoundedCornerShape(14.dp))
                    .border(1.dp, c.borderHairline, RoundedCornerShape(14.dp))
                    .padding(10.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("UP NEXT QUEUE", color = c.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Black)
                if (media.queue.isEmpty()) {
                    Text("Active player did not expose a queue.", color = c.textSecondary, fontSize = 11.sp)
                } else {
                    media.queue.forEach { q ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(c.surfaceElevated)
                                .clickable {
                                    onSkipQueueItem(q.id)
                                    showQueue = false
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
        } else {
            // Enlarged Centered Square Album Art + Title/Artist below
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(1f, matchHeightConstraintsFirst = true)
                        .clip(RoundedCornerShape(18.dp))
                        .background(c.surfaceElevated)
                        .border(
                            width = if (showArt) 2.dp else 1.dp,
                            color = if (showArt) artGlow.copy(alpha = 0.8f) else c.borderHairline,
                            shape = RoundedCornerShape(18.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        media.artworkBitmap != null -> {
                            Image(
                                bitmap = media.artworkBitmap.asImageBitmap(),
                                contentDescription = "${media.title} album art",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        !media.artworkUri.isNullOrBlank() && !hasUriError -> {
                            AsyncImage(
                                model = media.artworkUri,
                                contentDescription = "${media.title} album art",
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
                Spacer(Modifier.height(6.dp))
                Text(
                    media.title,
                    color = c.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    media.artist,
                    color = c.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Sleek Tactical Draggable Seek Bar + Timestamps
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
                    value = if (draggingSeek) dragFraction else progress,
                    accentColor = c.accent,
                    trackColor = c.surfaceElevated,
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

        // Oversized Glove-Friendly Transport Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TransportButton(
                modifier = Modifier.weight(1f).height(52.dp),
                icon = Icons.Rounded.SkipPrevious,
                label = if (media.isPodcast) "-15s" else null,
                bg = c.surfaceElevated,
                tint = c.textPrimary,
                onClick = { if (media.isPodcast) onSeekBy(-15_000L) else onPrev() }
            )
            TransportButton(
                modifier = Modifier.weight(1.3f).height(56.dp),
                icon = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                label = null,
                bg = c.accent,
                tint = Color.White,
                onClick = onPlayPause
            )
            TransportButton(
                modifier = Modifier.weight(1f).height(52.dp),
                icon = Icons.Rounded.SkipNext,
                label = if (media.isPodcast) "+15s" else null,
                bg = c.surfaceElevated,
                tint = c.textPrimary,
                onClick = { if (media.isPodcast) onSeekBy(15_000L) else onNext() }
            )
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
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (label != null) {
            Text(label, color = tint, fontWeight = FontWeight.Black, fontSize = 15.sp)
        } else {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(28.dp))
        }
    }
}

@Composable
private fun OsTaskbar(
    prefs: UserPrefs,
    telemetry: CockpitTelemetryState,
    obdSnapshot: ObdSnapshot,
    isOverspeed: Boolean,
    activeTab: ActiveTab,
    onSelectTab: (ActiveTab) -> Unit,
    onBrightnessChange: (Float) -> Unit,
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

            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp)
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
    Row(
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) c.accent else c.surfaceElevated)
            .border(1.dp, if (active) c.accent else c.borderHairline, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = label, tint = if (active) Color.White else c.textPrimary, modifier = Modifier.size(14.dp))
        Text(label, color = if (active) Color.White else c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(c.surfaceElevated)
            .border(1.dp, c.borderHairline, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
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
                        .fillMaxWidth(clamped)
                        .height(4.dp)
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
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) c.accent else c.surfaceElevated)
            .border(1.dp, if (active) c.accent else c.borderHairline, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        Text(label, color = if (active) Color.White else c.textPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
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
