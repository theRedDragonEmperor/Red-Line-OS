package com.redline.os

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.redline.os.core.model.AlertSeverity
import com.redline.os.core.ui.theme.RedLineTheme
import com.redline.os.feature.cockpit.CockpitScreen
import com.redline.os.feature.cockpit.CockpitViewModel
import com.redline.os.feature.cockpit.MotoGpBootOverlay
import com.redline.os.feature.cockpit.PermissionWizardScreen
import com.redline.os.service.CockpitForegroundService
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: CockpitViewModel by viewModels()
    private var serviceBound = false
    private var boundService: CockpitForegroundService? = null
    private var telemetryCollectJob: kotlinx.coroutines.Job? = null
    private var thermalCollectJob: kotlinx.coroutines.Job? = null

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val svc = (binder as? CockpitForegroundService.LocalBinder)?.getService() ?: return
            boundService = svc
            svc.onUiForeground()
            telemetryCollectJob?.cancel()
            thermalCollectJob?.cancel()
            telemetryCollectJob = lifecycleScope.launch {
                svc.telemetry.collect { state -> viewModel.updateTelemetry(state) }
            }
            thermalCollectJob = lifecycleScope.launch {
                svc.thermalSevere.collect { severe -> viewModel.onThermalStatusChanged(severe) }
            }
        }
        override fun onServiceDisconnected(name: ComponentName?) {
            boundService = null
            telemetryCollectJob?.cancel()
            thermalCollectJob?.cancel()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Always-On Screen while riding + True Immersive Fullscreen Landscape
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        handleIncomingIntent(intent)

        setContent {
            val prefs by viewModel.prefs.collectAsState()
            val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
            val obd by viewModel.obdState.collectAsStateWithLifecycle()
            val media by viewModel.mediaState.collectAsStateWithLifecycle()
            val activeTab by viewModel.activeTab.collectAsState()
            val showSettings by viewModel.showSettings.collectAsState()
            val showStylePicker by viewModel.showStylePicker.collectAsState()
            val showRouteLauncher by viewModel.showRouteLauncher.collectAsState()
            val originLabel by viewModel.originLabel.collectAsState()
            val searchQuery by viewModel.searchQuery.collectAsState()
            val suggestions by viewModel.suggestions.collectAsState()
            val routeProfile by viewModel.routeProfile.collectAsState()
            val activeRoute by viewModel.activeRoute.collectAsState()
            val routeProgressIndex by viewModel.routeProgressIndex.collectAsState()
            val isRouting by viewModel.isRouting.collectAsState()
            val routeError by viewModel.routeError.collectAsState()
            val activeAlert by viewModel.activeAlert.collectAsState()
            val activeSosImpactG by viewModel.activeSosImpactG.collectAsState()
            val showOledHud by viewModel.showOledHud.collectAsState()
            val isThermalAuto by viewModel.isThermalAuto.collectAsState()
            val hydrationDue by viewModel.hydrationDue.collectAsState()
            val recenterNonce by viewModel.recenterNonce.collectAsState()
            val bikes by viewModel.bikes.collectAsState()
            val services by viewModel.services.collectAsState()
            val fuelLogs by viewModel.fuelLogs.collectAsState()
            val rides by viewModel.rides.collectAsState()
            val badges by viewModel.badges.collectAsState()
            val documents by viewModel.documents.collectAsState()
            val hazards by viewModel.hazards.collectAsState()
            val memos by viewModel.memos.collectAsState()
            val parkingPin by viewModel.parkingPin.collectAsState()
            val routeHistory by viewModel.routeHistory.collectAsState()
            val iceCard by viewModel.iceCard.collectAsState()
            val activeRideId by viewModel.activeRideId.collectAsState()
            val lyrics by viewModel.lyricsState.collectAsStateWithLifecycle()
            val incomingCall by viewModel.incomingCall.collectAsStateWithLifecycle()
            val activeNotification by viewModel.activeNotification.collectAsStateWithLifecycle()
            val routeWeatherAlert by viewModel.routeWeatherAlert.collectAsState()
            val roadAlertNodes by viewModel.roadAlertNodes.collectAsState()
            val fuelStops by viewModel.fuelStops.collectAsState()
            val liveRideStats by viewModel.liveRideStats.collectAsStateWithLifecycle()
            val testOverspeedActive by viewModel.testOverspeedActive.collectAsState()
            val cityZonePrompt by viewModel.cityZonePrompt.collectAsState()
            val completedRideBanner by viewModel.completedRideBanner.collectAsState()
            val updateState by viewModel.updateState.collectAsState()
            val watchState by viewModel.watchState.collectAsState()

            var hasLocation by remember { mutableStateOf(checkLocationGranted()) }
            var wizardDismissed by remember { mutableStateOf(hasLocation && viewModel.mediaBridge.hasNotificationAccess()) }
            var showBootOverlay by remember { mutableStateOf(true) }

            val permLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions()
            ) {
                hasLocation = checkLocationGranted()
            }

            LaunchedEffect(hasLocation) {
                if (hasLocation) startAndBindCockpitService()
            }

            // Apply tactical brightness slider directly to window (zero WRITE_SETTINGS permission needed)
            LaunchedEffect(prefs.screenBrightness) {
                if (prefs.screenBrightness in 0.05f..1.0f) {
                    val lp = window.attributes
                    lp.screenBrightness = prefs.screenBrightness
                    window.attributes = lp
                }
            }

            RedLineTheme(
                isDaylight = prefs.isDaylight,
                brandAccent = prefs.brandAccent,
                uiStyle = prefs.uiStyle
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (!wizardDismissed) {
                        PermissionWizardScreen(
                            hasLocation = hasLocation,
                            hasNotificationAccess = viewModel.mediaBridge.hasNotificationAccess(),
                            onRequestPermissions = { permLauncher.launch(requiredRuntimePermissions()) },
                            onContinueToCockpit = { wizardDismissed = true }
                        )
                    } else {
                        CockpitScreen(
                            prefs = prefs,
                            telemetry = telemetry,
                            obdSnapshot = obd,
                            media = media,
                            activeTab = activeTab,
                            showSettings = showSettings,
                            showStylePicker = showStylePicker,
                            showRouteLauncher = showRouteLauncher,
                            originLabel = originLabel,
                            searchQuery = searchQuery,
                            suggestions = suggestions,
                            routeProfile = routeProfile,
                            activeRoute = activeRoute,
                            routeProgressIndex = routeProgressIndex,
                            isRouting = isRouting,
                            routeError = routeError,
                            activeAlert = activeAlert,
                            activeSosImpactG = activeSosImpactG,
                            showOledHud = showOledHud,
                            isThermalAuto = isThermalAuto,
                            hydrationDue = hydrationDue,
                            recenterNonce = recenterNonce,
                            bikes = bikes,
                            services = services,
                            fuelLogs = fuelLogs,
                            rides = rides,
                            badges = badges,
                            documents = documents,
                            hazards = hazards,
                            memos = memos,
                            parkingPin = parkingPin,
                            routeHistory = routeHistory,
                            lyrics = lyrics,
                            incomingCall = incomingCall,
                            activeNotification = activeNotification,
                            routeWeatherAlert = routeWeatherAlert,
                            roadAlertNodes = roadAlertNodes,
                            fuelStops = fuelStops,
                            liveRideStats = liveRideStats,
                            testOverspeedActive = testOverspeedActive,
                            cityZonePrompt = cityZonePrompt,
                            completedRideBanner = completedRideBanner,
                            updateState = updateState,
                            watchState = watchState,
                            iceCard = iceCard,
                            isRideRecording = activeRideId != null,
                            onSelectTab = viewModel::selectTab,
                            onToggleSettings = viewModel::toggleSettings,
                            onToggleStylePicker = viewModel::toggleStylePicker,
                            onOpenRouteLauncher = viewModel::openRouteLauncher,
                            onCloseRouteLauncher = viewModel::closeRouteLauncher,
                            onSearchQueryChange = viewModel::onSearchQueryChange,
                            onClearSearchQuery = viewModel::clearSearchQuery,
                            onFetchGps = viewModel::refreshOriginAndWeather,
                            onSelectRouteProfile = viewModel::selectRouteProfile,
                            onSelectSuggestion = viewModel::selectSuggestion,
                            onSelectHistory = viewModel::startRouteFromHistory,
                            onDeleteHistory = viewModel::deleteRouteHistoryItem,
                            onClearHistory = viewModel::clearAllRouteHistory,
                            onStartRoute = viewModel::startRoute,
                            onImportGpx = viewModel::loadGpxRoute,
                            onGpxError = viewModel::reportRouteError,
                            onEndRoute = viewModel::endRoute,
                            onRecenter = viewModel::triggerRecenter,
                            onDropHazardPin = viewModel::dropHazardPin,
                            onDropVoiceMemoPin = viewModel::dropVoiceMemoPin,
                            onDeleteHazardPin = viewModel::deleteHazardPin,
                            onDeleteVoiceMemoPin = viewModel::deleteVoiceMemoPin,
                            onClearParkingPin = viewModel::clearParkingPin,
                            onClearAllPins = viewModel::clearAllPins,
                            onToggleTrafficOverlay = viewModel::toggleTrafficOverlay,
                            onToggleRoadAlerts = viewModel::toggleRoadAlerts,
                            onFindFuelStops = viewModel::findNearbyFuelStops,
                            onDismissRouteWeather = viewModel::dismissRouteWeatherAlert,
                            onDismissHydration = viewModel::dismissHydrationReminder,
                            onCalibrateLeanZero = viewModel::calibrateLeanZero,
                            onResetPeakLean = viewModel::resetPeakLean,
                            onLoadRidePoints = viewModel::getTrackPointsForRide,
                            onSelectMapStyle = viewModel::setMapStyle,
                            onSelectRiderMarker = viewModel::setRiderMarker,
                            onToggleOrientation = viewModel::toggleOrientation,
                            onToggleFlip = viewModel::toggleFlip,
                            onToggleDaylight = viewModel::toggleDaylight,
                            onSelectAccent = viewModel::setAccent,
                            onSelectUiStyle = viewModel::setUiStyle,
                            onSelectSpeedLimit = viewModel::setOverspeedLimit,
                            onCycleSpeedLimit = viewModel::cycleOverspeedLimit,
                            onApplyCityZoneLimit = viewModel::applyCityZoneSpeedLimit,
                            onDismissCityZone = viewModel::dismissCityZonePrompt,
                            onShareCompletedRide = { viewModel.shareCompletedRideCard(this@MainActivity) },
                            onShareCompletedRideGpx = { viewModel.shareCompletedRideGpx(this@MainActivity) },
                            onDismissCompletedRide = viewModel::dismissCompletedRideBanner,
                            onSelectHydrationMins = viewModel::setHydrationMins,
                            onToggleNavMute = viewModel::toggleNavMute,
                            onToggleWatchVibe = viewModel::toggleWatchVibe,
                            onToggleWatchBleAdvertise = viewModel::toggleWatchBleAdvertise,
                            onToggleWatchShowSpeed = viewModel::toggleWatchShowSpeed,
                            onToggleWatchShowTurn = viewModel::toggleWatchShowTurn,
                            onToggleWatchShowEta = viewModel::toggleWatchShowEta,
                            onToggleWatchShowMedia = viewModel::toggleWatchShowMedia,
                            onToggleWatchShowSos = viewModel::toggleWatchShowSos,
                            onTestWatchBuzz = viewModel::testWatchHapticBuzz,
                            onTestWatchSosSync = viewModel::testWatchSosSync,
                            onToggleMovingLockout = viewModel::toggleMovingLockout,
                            onToggleObdSync = viewModel::toggleObdSync,
                            onToggleSmartMood = viewModel::toggleSmartMood,
                            onToggleSpeedAdaptiveVol = viewModel::toggleSpeedAdaptiveVol,
                            onToggleBtAutoResume = viewModel::toggleBtAutoResume,
                            onSelectDuckingMode = viewModel::setDuckingMode,
                            onTtsVolumeChange = viewModel::setTtsBalancePct,
                            onMusicDuckChange = viewModel::setMusicBalancePct,
                            onTtsSpeechRateChange = viewModel::setTtsSpeechRate,
                            onToggleLyricsWipeFill = viewModel::toggleLyricsWipeFill,
                            onToggleLyricsBlurDepth = viewModel::toggleLyricsBlurDepth,
                            onToggleLyricsScaleGlow = viewModel::toggleLyricsScaleGlow,
                            onToggleLyricsSpringSlide = viewModel::toggleLyricsSpringSlide,
                            onToggleLyricsBeatGlow = viewModel::toggleLyricsBeatGlow,
                            onToggleLyricsTypewriter = viewModel::toggleLyricsTypewriter,
                            onToggleLyricsTiltFlip = viewModel::toggleLyricsTiltFlip,
                            onSelectLyricsFontSize = viewModel::setLyricsFontSize,
                            onBrightnessChange = viewModel::setScreenBrightness,
                            onSelectThermalChime = viewModel::setThermalChime,
                            onResetSettings = viewModel::resetSettings,
                            onDismissAlert = viewModel::dismissAlert,
                            onTestNavChime = viewModel::testNavChime,
                            onTestOverspeedAlert = viewModel::testOverspeedAlert,
                            onTestCall = viewModel::triggerTestCall,
                            onTestNotification = viewModel::triggerTestNotification,
                            onOpenNotification = viewModel::openActiveNotification,
                            onDismissNotification = viewModel::dismissActiveNotification,
                            onAnswerCall = viewModel::answerIncomingCall,
                            onDeclineCall = viewModel::declineIncomingCall,
                            onCheckUpdates = viewModel::checkForUpdatesManual,
                            onStartUpdateDownload = viewModel::startUpdateDownload,
                            onInstallUpdate = viewModel::installDownloadedUpdate,
                            onDismissUpdate = viewModel::dismissUpdatePopup,
                            onOpenOledHud = viewModel::openOledHud,
                            onCloseOledHud = viewModel::closeOledHud,
                            onTriggerTestSos = { viewModel.triggerCrashSos(4.8f) },
                            onSosBeep = viewModel::playSosBeep,
                            onCancelSos = viewModel::cancelCrashSos,
                            onSosDispatched = viewModel::onSosDispatched,
                            onSelectBike = viewModel::selectBike,
                            onMarkServiceDone = viewModel::markServiceDone,
                            onLogFuel = viewModel::logFuel,
                            onToggleRideRecording = viewModel::toggleRideRecording,
                            onExportRideGpx = { ride -> viewModel.exportRideGpx(this@MainActivity, ride) },
                            onShareRideCard = { ride -> viewModel.shareRideCard(this@MainActivity, ride) },
                            onSaveIceCard = viewModel::saveIceCard,
                            onMediaPlayPause = viewModel.mediaBridge::playPause,
                            onMediaNext = viewModel.mediaBridge::skipNext,
                            onMediaPrev = viewModel.mediaBridge::skipPrev,
                            onMediaSeekBy = viewModel.mediaBridge::seekByMs,
                            onMediaSeekTo = viewModel.mediaBridge::seekToMs,
                            onMediaToggleShuffle = viewModel.mediaBridge::toggleShuffle,
                            onMediaCycleRepeat = viewModel.mediaBridge::cycleRepeatMode,
                            onMediaSkipQueueItem = viewModel.mediaBridge::skipToQueueItem,
                            onRequestLyrics = viewModel::requestLyricsForCurrentTrack,
                            onOpenActiveMediaApp = { viewModel.mediaBridge.openActiveApp() },
                            onSelectLibraryFolder = { folder ->
                                viewModel.showAlert("MEDIA3 FOLDER", "Queued local folder: $folder", AlertSeverity.INFO)
                            }
                        )
                    }

                    if (showBootOverlay) {
                        val finishBoot = remember { { showBootOverlay = false } }
                        MotoGpBootOverlay(
                            accentColor = Color(prefs.brandAccent.hex),
                            onGantryLight = viewModel::playBootGantryBeep,
                            onLightsOut = viewModel::playLightsOutChime,
                            onFinished = finishBoot
                        )
                    }
                }
            }
        }
    }

    private fun checkLocationGranted(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    private fun requiredRuntimePermissions(): Array<String> = buildList {
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
        add(Manifest.permission.RECORD_AUDIO)
        add(Manifest.permission.ANSWER_PHONE_CALLS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Manifest.permission.BLUETOOTH_CONNECT)
            add(Manifest.permission.BLUETOOTH_SCAN)
            add(Manifest.permission.BLUETOOTH_ADVERTISE)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
            add(Manifest.permission.READ_MEDIA_AUDIO)
        }
    }.toTypedArray()

    private fun startAndBindCockpitService() {
        val intent = Intent(this, CockpitForegroundService::class.java).apply {
            action = CockpitForegroundService.ACTION_UI_FOREGROUND
        }
        if (serviceBound && boundService != null) {
            boundService?.onUiForeground()
            return
        }
        if (serviceBound) {
            runCatching { unbindService(serviceConnection) }
            serviceBound = false
        }
        ContextCompat.startForegroundService(this, intent)
        bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
        serviceBound = true
    }

    override fun onStart() {
        super.onStart()
        viewModel.onAppForegrounded()
        if (checkLocationGranted()) {
            startAndBindCockpitService()
        } else {
            boundService?.onUiForeground()
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.mediaBridge.startObserving()
        if (viewModel.mediaBridge.hasNotificationAccess()) {
            runCatching {
                android.service.notification.NotificationListenerService.requestRebind(
                    ComponentName(this, com.redline.os.feature.media.RedLineNotificationListener::class.java)
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(incoming: Intent?) {
        incoming ?: return
        val raw = when (incoming.action) {
            Intent.ACTION_VIEW -> incoming.dataString
            Intent.ACTION_SEND -> if (incoming.type?.startsWith("text/") == true) {
                incoming.getStringExtra(Intent.EXTRA_TEXT)
            } else null
            else -> null
        }?.trim()?.take(1024)
        if (!raw.isNullOrBlank()) {
            viewModel.handleIncomingMapLink(raw)
        }
    }

    override fun onStop() {
        // Schedule clean 2-minute shutdown for both 50 Hz IMU & Foreground Service (GPS/BLE/notif)
        viewModel.onAppBackgrounded()
        boundService?.onUiBackground()
        super.onStop()
    }

    override fun onDestroy() {
        telemetryCollectJob?.cancel()
        thermalCollectJob?.cancel()
        if (isFinishing) {
            boundService?.onUiBackground()
        }
        if (serviceBound) {
            runCatching { unbindService(serviceConnection) }
            serviceBound = false
            boundService = null
        }
        super.onDestroy()
    }
}
