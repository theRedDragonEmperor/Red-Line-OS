package com.redline.os

import android.Manifest
import android.content.ComponentName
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.redline.os.core.model.AlertSeverity
import com.redline.os.core.model.TaskbarShortcut
import com.redline.os.core.ui.theme.RedLineTheme
import com.redline.os.feature.cockpit.CockpitScreen
import com.redline.os.feature.cockpit.CockpitViewModel
import com.redline.os.feature.cockpit.MotoGpBootOverlay
import com.redline.os.feature.update.WhatsNewOverlay
import com.redline.os.feature.cockpit.PermissionWizardScreen
import com.redline.os.service.CockpitForegroundService
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: CockpitViewModel by viewModels()
    private var boundService: CockpitForegroundService? = null
    private var serviceBound = false
    private var telemetryCollectJob: Job? = null
    private var thermalCollectJob: Job? = null

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val svc = (service as CockpitForegroundService.LocalBinder).getService()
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
            val iceCard by viewModel.iceCard.collectAsState()
            val setupPrefs = remember { getSharedPreferences("redline_setup", MODE_PRIVATE) }
            var hasLocation by remember { mutableStateOf(checkLocationGranted()) }
            var hasSmsPermission by remember { mutableStateOf(checkSmsGranted()) }
            var wizardDismissed by remember {
                mutableStateOf(
                    setupPrefs.getBoolean("first_setup_done", false) &&
                        hasLocation &&
                        viewModel.mediaBridge.hasNotificationAccess(),
                )
            }
            var showBootOverlay by remember { mutableStateOf(true) }
            // Defer heavy MapLibre / Room / Service startup until after frame 0 so boot animation stays silky.
            var cockpitReady by remember { mutableStateOf(false) }

            val permLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions(),
            ) {
                hasLocation = checkLocationGranted()
                hasSmsPermission = checkSmsGranted()
            }

            val voiceLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.StartActivityForResult(),
            ) { res ->
                val spoken = res.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
                if (!spoken.isNullOrBlank()) {
                    viewModel.handleVoiceCommand(spoken, this@MainActivity)
                }
            }

            val launchVoiceCommand: () -> Unit = remember {
                {
                    val intent = Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "Say: Next song, Find fuel, Mark hazard, Share location...")
                    }
                    runCatching { voiceLauncher.launch(intent) }.onFailure {
                        viewModel.showAlert("VOICE", "Speech recognizer not available on device", AlertSeverity.WARNING)
                    }
                }
            }

            LaunchedEffect(Unit) {
                withFrameNanos { }
                withFrameNanos { }
                cockpitReady = true
            }

            LaunchedEffect(cockpitReady, hasLocation) {
                if (cockpitReady && hasLocation) startAndBindCockpitService()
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
                isHorizonStyle = prefs.horizonHudEnabled,
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (cockpitReady) {
                        if (!wizardDismissed) {
                            PermissionWizardScreen(
                                hasLocation = hasLocation,
                                hasSmsPermission = hasSmsPermission,
                                hasNotificationAccess = viewModel.mediaBridge.hasNotificationAccess(),
                                iceCard = iceCard,
                                onRequestPermissions = { permLauncher.launch(requiredRuntimePermissions()) },
                                onSaveIceCard = viewModel::saveIceCard,
                                onContinueToCockpit = {
                                    setupPrefs.edit { putBoolean("first_setup_done", true) }
                                    wizardDismissed = true
                                },
                            )
                        } else {
                            val extraActions = remember(viewModel, this@MainActivity) {
                                com.redline.os.feature.cockpit.CockpitExtraActions(
                                    onSetMapHeadingCone = viewModel::setMapHeadingConeEnabled,
                                    onSetMapRangeRings = viewModel::setMapRangeRingsEnabled,
                                    onSetMapLeanHorizon = viewModel::setMapLeanHorizonEnabled,
                                    onSetMapCompassRose = viewModel::setMapCompassRoseEnabled,
                                    onSelectHorizonLyricsFxMode = viewModel::setHorizonLyricsFxMode,
                                    onSetOverspeedRoastEnabled = viewModel::setOverspeedRoastEnabled,
                                    onSelectOverspeedRoastMode = viewModel::setOverspeedRoastMode,
                                    onExportRidePdf = { ride -> viewModel.exportRidePdfReport(this@MainActivity, ride) },
                                )
                            }
                            androidx.compose.runtime.CompositionLocalProvider(
                                com.redline.os.feature.cockpit.LocalCockpitExtraActions provides extraActions
                            ) {
                                CockpitScreenHost(
                                    viewModel = viewModel,
                                    activity = this@MainActivity,
                                    onTriggerVoiceCommand = launchVoiceCommand,
                                )
                            }
                        }
                    }

                    val whatsNewInfo by viewModel.whatsNewInfo.collectAsState()
                    if (!showBootOverlay && cockpitReady && wizardDismissed && whatsNewInfo != null) {
                        whatsNewInfo?.let { info ->
                            WhatsNewOverlay(
                                info = info,
                                onDismiss = viewModel::dismissWhatsNew,
                            )
                        }
                    }

                    if (showBootOverlay) {
                        val finishBoot = remember { { showBootOverlay = false } }
                        MotoGpBootOverlay(
                            accentColor = Color(prefs.brandAccent.hex),
                            isHorizonStyle = prefs.horizonHudEnabled,
                            isDaylight = prefs.isDaylight,
                            onBootSfx = { viewModel.playCinematicBootSound(prefs.horizonHudEnabled) },
                            onGantryLight = viewModel::playBootGantryBeep,
                            onLightsOut = viewModel::playLightsOutChime,
                            onFinished = finishBoot,
                        )
                    }
                }
            }
        }
    }

    private fun checkLocationGranted(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    private fun checkSmsGranted(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS) ==
            PackageManager.PERMISSION_GRANTED

    private fun requiredRuntimePermissions(): Array<String> = buildList {
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
        add(Manifest.permission.RECORD_AUDIO)
        add(Manifest.permission.ANSWER_PHONE_CALLS)
        add(Manifest.permission.SEND_SMS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Manifest.permission.BLUETOOTH_CONNECT)
            add(Manifest.permission.BLUETOOTH_SCAN)
            add(Manifest.permission.BLUETOOTH_ADVERTISE)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
            add(Manifest.permission.READ_MEDIA_AUDIO)
        } else {
            add(Manifest.permission.READ_EXTERNAL_STORAGE)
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
        bindService(intent, serviceConnection, BIND_AUTO_CREATE)
        serviceBound = true
    }

    private val bgAutoCloseHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val bgAutoCloseRunnable = Runnable {
        if (!isFinishing && !isDestroyed) {
            boundService?.onUiBackground()
            runCatching { finishAndRemoveTask() }
        }
    }

    override fun onStart() {
        super.onStart()
        bgAutoCloseHandler.removeCallbacks(bgAutoCloseRunnable)
        viewModel.onAppForegrounded()
        if (checkLocationGranted()) {
            startAndBindCockpitService()
        } else {
            boundService?.onUiForeground()
        }
    }

    internal fun requestFreshLocationFix() {
        boundService?.requestFreshLocationFix()
    }

    override fun onResume() {
        super.onResume()
        viewModel.mediaBridge.startObserving()
        if (viewModel.mediaBridge.hasNotificationAccess()) {
            runCatching {
                android.service.notification.NotificationListenerService.requestRebind(
                    ComponentName(this, com.redline.os.feature.media.RedLineNotificationListener::class.java),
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
        // Schedule clean 1-minute max auto-close & full shutdown for 50 Hz IMU + Foreground Service
        viewModel.onAppBackgrounded()
        boundService?.onUiBackground()
        bgAutoCloseHandler.removeCallbacks(bgAutoCloseRunnable)
        bgAutoCloseHandler.postDelayed(bgAutoCloseRunnable, 60_000L)
        super.onStop()
    }

    override fun onDestroy() {
        bgAutoCloseHandler.removeCallbacks(bgAutoCloseRunnable)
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

/**
 * Holds remembered plain Kotlin callback references so Compose doesn't emit 90 auto-remember
 * bytecode slots inside [CockpitScreenHost] (avoids the JVM 64 KB method bytecode limit).
 */
private class CockpitCallbacks(
    viewModel: CockpitViewModel,
    activity: MainActivity,
) {
    val onSelectTab: (com.redline.os.core.model.ActiveTab) -> Unit = { viewModel.selectTab(it) }
    val onToggleSettings: () -> Unit = { viewModel.toggleSettings() }
    val onToggleStylePicker: () -> Unit = { viewModel.toggleStylePicker() }
    val onOpenRouteLauncher: () -> Unit = { viewModel.openRouteLauncher() }
    val onCloseRouteLauncher: () -> Unit = { viewModel.closeRouteLauncher() }
    val onSearchQueryChange: (String) -> Unit = { viewModel.onSearchQueryChange(it) }
    val onClearSearchQuery: () -> Unit = { viewModel.clearSearchQuery() }
    val onFetchGps: () -> Unit = {
        activity.requestFreshLocationFix()
        viewModel.refreshOriginAndWeather()
    }
    val onSelectRouteProfile: (com.redline.os.feature.navigation.RouteProfile) -> Unit = { viewModel.selectRouteProfile(it) }
    val onSelectSuggestion: (com.redline.os.feature.navigation.PlaceSuggestion) -> Unit = { viewModel.selectSuggestion(it) }
    val onSelectHistory: (com.redline.os.core.database.RouteHistoryEntity) -> Unit = { viewModel.startRouteFromHistory(it) }
    val onDeleteHistory: (String) -> Unit = { viewModel.deleteRouteHistoryItem(it) }
    val onClearHistory: () -> Unit = { viewModel.clearAllRouteHistory() }
    val onSelectSavedPlace: (com.redline.os.feature.navigation.SavedPlace) -> Unit = { viewModel.navigateToSavedPlace(it) }
    val onSavePlaceSlot: (com.redline.os.feature.navigation.SavedPlaceSlot) -> Unit = { viewModel.savePlaceToSlot(it) }
    val onQuickFindNearby: (String) -> Unit = { viewModel.quickSearchNearby(it) }
    val onGenerateScenicLoop: (Int) -> Unit = { viewModel.generateScenicLoop(it) }
    val onReverseActiveRoute: () -> Unit = { viewModel.reverseActiveRoute() }
    val onToggleAvoidTolls: () -> Unit = { viewModel.toggleAvoidTolls() }
    val onToggleAvoidHighways: () -> Unit = { viewModel.toggleAvoidHighways() }
    val onToggleAvoidUnpaved: () -> Unit = { viewModel.toggleAvoidUnpaved() }
    val onCompareRoutes: () -> Unit = { viewModel.compareRoutes() }
    val onSelectComparedRoute: (com.redline.os.feature.navigation.RouteResult) -> Unit = { viewModel.selectComparedRoute(it) }
    val onClearRouteCandidates: () -> Unit = { viewModel.clearRouteCandidates() }
    val onStartRoute: () -> Unit = { viewModel.startRoute() }
    val onImportGpx: (com.redline.os.feature.navigation.RouteResult) -> Unit = { viewModel.loadGpxRoute(it) }
    val onGpxError: (String) -> Unit = { viewModel.reportRouteError(it) }
    val onEndRoute: () -> Unit = { viewModel.endRoute() }
    val onRecenter: () -> Unit = {
        activity.requestFreshLocationFix()
        viewModel.triggerRecenter()
    }
    val onDropHazardPin: () -> Unit = { viewModel.dropHazardPin() }
    val onDropVoiceMemoPin: () -> Unit = { viewModel.dropVoiceMemoPin() }
    val onDeleteHazardPin: (Long) -> Unit = { viewModel.deleteHazardPin(it) }
    val onDeleteVoiceMemoPin: (Long) -> Unit = { viewModel.deleteVoiceMemoPin(it) }
    val onClearParkingPin: () -> Unit = { viewModel.clearParkingPin() }
    val onClearAllPins: () -> Unit = { viewModel.clearAllPins() }
    val onToggleTrafficOverlay: () -> Unit = { viewModel.toggleTrafficOverlay() }
    val onToggleRoadAlerts: () -> Unit = { viewModel.toggleRoadAlerts() }
    val onToggleAutoSpeedLimit: () -> Unit = { viewModel.toggleAutoSpeedLimit() }
    val onFindFuelStops: () -> Unit = { viewModel.findNearbyFuelStops() }
    val onDismissRouteWeather: () -> Unit = { viewModel.dismissRouteWeatherAlert() }
    val onDismissHydration: () -> Unit = { viewModel.dismissHydrationReminder() }
    val onCalibrateLeanZero: () -> Unit = { viewModel.calibrateLeanZero() }
    val onResetPeakLean: () -> Unit = { viewModel.resetPeakLean() }
    val onLoadRidePoints: suspend (Long) -> List<com.redline.os.core.database.TrackPointEntity> = { viewModel.getTrackPointsForRide(it) }
    val onSelectMapStyle: (com.redline.os.core.model.MapStyleOption) -> Unit = { viewModel.setMapStyle(it) }
    val onSelectRiderMarker: (com.redline.os.core.model.RiderMarkerStyle) -> Unit = { viewModel.setRiderMarker(it) }
    val onToggleOrientation: () -> Unit = { viewModel.toggleOrientation() }
    val onToggleFlip: () -> Unit = { viewModel.toggleFlip() }
    val onToggleDaylight: () -> Unit = { viewModel.toggleDaylight() }
    val onToggleAutoDaylight: () -> Unit = { viewModel.toggleAutoDaylight() }
    val onToggleAutoPauseRide: () -> Unit = { viewModel.toggleAutoPauseRide() }
    val onToggleTaskbarShortcut: (TaskbarShortcut) -> Unit = { viewModel.toggleTaskbarShortcut(it) }
    val onShareRideBeacon: () -> Unit = { viewModel.shareRideBeacon(activity) }
    val onSelectAccent: (com.redline.os.core.model.BrandAccent) -> Unit = { viewModel.setAccent(it) }
    val onSelectSpeedLimit: (Int) -> Unit = { viewModel.setOverspeedLimit(it) }
    val onCycleSpeedLimit: () -> Unit = { viewModel.cycleOverspeedLimit() }
    val onApplyCityZoneLimit: (Int) -> Unit = { viewModel.applyCityZoneSpeedLimit(it) }
    val onDismissCityZone: () -> Unit = { viewModel.dismissCityZonePrompt() }
    val onShareCompletedRide: () -> Unit = { viewModel.shareCompletedRideCard(activity) }
    val onShareCompletedRideGpx: () -> Unit = { viewModel.shareCompletedRideGpx(activity) }
    val onSaveArrivalParkingPin: () -> Unit = { viewModel.saveArrivalParkingPin() }
    val onRenameCompletedRide: (String) -> Unit = { viewModel.renameCompletedRide(it) }
    val onDismissCompletedRide: () -> Unit = { viewModel.dismissCompletedRideBanner() }
    val onSelectHydrationMins: (Int) -> Unit = { viewModel.setHydrationMins(it) }
    val onToggleNavMute: () -> Unit = { viewModel.toggleNavMute() }
    val onToggleWatchVibe: () -> Unit = { viewModel.toggleWatchVibe() }
    val onToggleWatchBleAdvertise: () -> Unit = { viewModel.toggleWatchBleAdvertise() }
    val onToggleWatchShowSpeed: () -> Unit = { viewModel.toggleWatchShowSpeed() }
    val onToggleWatchShowTurn: () -> Unit = { viewModel.toggleWatchShowTurn() }
    val onToggleWatchShowEta: () -> Unit = { viewModel.toggleWatchShowEta() }
    val onToggleWatchShowMedia: () -> Unit = { viewModel.toggleWatchShowMedia() }
    val onToggleWatchShowSos: () -> Unit = { viewModel.toggleWatchShowSos() }
    val onTestWatchBuzz: () -> Unit = { viewModel.testWatchHapticBuzz() }
    val onTestWatchSosSync: () -> Unit = { viewModel.testWatchSosSync() }
    val onToggleMovingLockout: () -> Unit = { viewModel.toggleMovingLockout() }
    val onToggleObdSync: () -> Unit = { viewModel.toggleObdSync() }
    val onToggleSmartMood: () -> Unit = { viewModel.toggleSmartMood() }
    val onToggleSpeedAdaptiveVol: () -> Unit = { viewModel.toggleSpeedAdaptiveVol() }
    val onToggleBtAutoResume: () -> Unit = { viewModel.toggleBtAutoResume() }
    val onSelectDuckingMode: (com.redline.os.core.model.DuckingMode) -> Unit = { viewModel.setDuckingMode(it) }
    val onTtsVolumeChange: (Int) -> Unit = { viewModel.setTtsBalancePct(it) }
    val onMusicDuckChange: (Int) -> Unit = { viewModel.setMusicBalancePct(it) }
    val onTtsSpeechRateChange: (Float) -> Unit = { viewModel.setTtsSpeechRate(it) }
    val onToggleLyricsWipeFill: () -> Unit = { viewModel.toggleLyricsWipeFill() }
    val onToggleLyricsBlurDepth: () -> Unit = { viewModel.toggleLyricsBlurDepth() }
    val onToggleLyricsScaleGlow: () -> Unit = { viewModel.toggleLyricsScaleGlow() }
    val onToggleLyricsSpringSlide: () -> Unit = { viewModel.toggleLyricsSpringSlide() }
    val onToggleLyricsBeatGlow: () -> Unit = { viewModel.toggleLyricsBeatGlow() }
    val onToggleLyricsTypewriter: () -> Unit = { viewModel.toggleLyricsTypewriter() }
    val onToggleLyricsTiltFlip: () -> Unit = { viewModel.toggleLyricsTiltFlip() }
    val onSelectLyricsAnimationStyle: (com.redline.os.core.model.LyricsAnimationStyle) -> Unit = { viewModel.setLyricsAnimationStyle(it) }
    val onSelectLyricsFontSize: (com.redline.os.core.model.LyricsFontSize) -> Unit = { viewModel.setLyricsFontSize(it) }
    val onSetHorizonHudEnabled: (Boolean) -> Unit = { viewModel.setHorizonHudEnabled(it) }
    val onBrightnessChange: (Float) -> Unit = { viewModel.setScreenBrightness(it) }
    val onSelectThermalChime: (com.redline.os.core.model.ThermalChimeMode) -> Unit = { viewModel.setThermalChime(it) }
    val onResetSettings: () -> Unit = { viewModel.resetSettings() }
    val onDismissAlert: () -> Unit = { viewModel.dismissAlert() }
    val onTestNavChime: () -> Unit = { viewModel.testNavChime() }
    val onTestOverspeedAlert: () -> Unit = { viewModel.testOverspeedAlert() }
    val onTestCall: () -> Unit = { viewModel.triggerTestCall() }
    val onTestNotification: () -> Unit = { viewModel.triggerTestNotification() }
    val onOpenNotification: () -> Unit = { viewModel.openActiveNotification() }
    val onDismissNotification: () -> Unit = { viewModel.dismissActiveNotification() }
    val onAnswerCall: () -> Unit = { viewModel.answerIncomingCall() }
    val onDeclineCall: () -> Unit = { viewModel.declineIncomingCall() }
    val onCheckUpdates: () -> Unit = { viewModel.checkForUpdatesManual() }
    val onStartUpdateDownload: (com.redline.os.feature.update.AppUpdateInfo) -> Unit = { viewModel.startUpdateDownload(it) }
    val onInstallUpdate: (java.io.File) -> Unit = { viewModel.installDownloadedUpdate(it) }
    val onDismissUpdate: () -> Unit = { viewModel.dismissUpdatePopup() }
    val onOpenOledHud: () -> Unit = { viewModel.openOledHud() }
    val onCloseOledHud: () -> Unit = { viewModel.closeOledHud() }
    val onTriggerTestSos: () -> Unit = { viewModel.triggerCrashSos(4.8f) }
    val onSosBeep: () -> Unit = { viewModel.playSosBeep() }
    val onCancelSos: () -> Unit = { viewModel.cancelCrashSos() }
    val onSosDispatched: () -> Unit = { viewModel.onSosDispatched() }
    val onSelectBike: (Long) -> Unit = { viewModel.selectBike(it) }
    val onMarkServiceDone: (com.redline.os.core.database.ServiceItemEntity, Int) -> Unit = { s, o -> viewModel.markServiceDone(s, o) }
    val onLogFuel: (Float, Float) -> Unit = { l, c -> viewModel.logFuel(l, c) }
    val onToggleRideRecording: () -> Unit = { viewModel.toggleRideRecording() }
    val onExportRideGpx: (com.redline.os.core.database.RideEntity) -> Unit = { ride ->
        viewModel.exportRideGpx(activity, ride)
    }
    val onShareRideCard: (com.redline.os.core.database.RideEntity, com.redline.os.feature.garage.RideCardFormat) -> Unit = { ride, format ->
        viewModel.shareRideCard(activity, ride, format)
    }
    val onDeleteRide: (com.redline.os.core.database.RideEntity) -> Unit = { viewModel.deleteRide(it) }
    val onSaveIceCard: (com.redline.os.core.database.IceCardEntity) -> Unit = { viewModel.saveIceCard(it) }
    val onMediaPlayPause: () -> Unit = { viewModel.mediaBridge.playPause() }
    val onMediaNext: () -> Unit = { viewModel.mediaBridge.skipNext() }
    val onMediaPrev: () -> Unit = { viewModel.mediaBridge.skipPrev() }
    val onMediaSeekBy: (Long) -> Unit = { viewModel.mediaBridge.seekByMs(it) }
    val onMediaSeekTo: (Long) -> Unit = { ms ->
        if (viewModel.localPlayer.state.value.isPlaying) viewModel.localPlayer.seekToMs(ms)
        else viewModel.mediaBridge.seekToMs(ms)
    }
    val onMediaToggleShuffle: () -> Unit = { viewModel.mediaBridge.toggleShuffle() }
    val onMediaCycleRepeat: () -> Unit = { viewModel.mediaBridge.cycleRepeatMode() }
    val onMediaSkipQueueItem: (Long) -> Unit = { viewModel.mediaBridge.skipToQueueItem(it) }
    val onRequestLyrics: (Boolean) -> Unit = { viewModel.requestLyricsForCurrentTrack(it) }
    val onOpenActiveMediaApp: () -> Unit = { viewModel.mediaBridge.openActiveApp() }
    val onPlayLocalQueue: (List<com.redline.os.feature.media.LocalAudioTrack>, Int) -> Unit = { t, i ->
        viewModel.localPlayer.playQueue(t, i)
    }
    val onLocalTogglePlayPause: () -> Unit = { viewModel.localPlayer.togglePlayPause() }
    val onLocalNext: () -> Unit = { viewModel.localPlayer.skipNext() }
    val onLocalPrev: () -> Unit = { viewModel.localPlayer.skipPrev() }
    val onLocalSeekBy: (Long) -> Unit = { viewModel.localPlayer.seekByMs(it) }
    val onCycleLocalCrossfade: () -> Unit = { viewModel.localPlayer.cycleCrossfade() }
    val onCycleLocalSleepTimer: () -> Unit = { viewModel.localPlayer.cycleSleepTimer() }
    val onNotify: (String, String) -> Unit = { title, msg ->
        viewModel.showAlert(title, msg, AlertSeverity.INFO)
    }
    val onOpenFeedback: () -> Unit = { viewModel.openFeedback() }
    val onCloseFeedback: () -> Unit = { viewModel.closeFeedback() }
}

/** Extracted from MainActivity.onCreate to keep Compose bytecode compact and fast. */
@Composable
private fun CockpitScreenHost(
    viewModel: CockpitViewModel,
    activity: MainActivity,
    onTriggerVoiceCommand: () -> Unit,
) {
    val cb = remember(viewModel, activity) { CockpitCallbacks(viewModel, activity) }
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
    val routeCandidates by viewModel.routeCandidates.collectAsState()
    val activeAlert by viewModel.activeAlert.collectAsState()
    val activeSosImpactG by viewModel.activeSosImpactG.collectAsState()
    val sosDispatchStatus by viewModel.sosDispatchStatus.collectAsState()
    val showFeedbackDialog by viewModel.showFeedbackDialog.collectAsState()
    val localPlayerState by viewModel.localPlayer.state.collectAsStateWithLifecycle()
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
    val lastOverspeedRoastLine by viewModel.lastOverspeedRoastLine.collectAsState()
    val cityZonePrompt by viewModel.cityZonePrompt.collectAsState()
    val completedRideBanner by viewModel.completedRideBanner.collectAsState()
    val updateState by viewModel.updateState.collectAsState()
    val watchState by viewModel.watchState.collectAsState()

    androidx.compose.runtime.CompositionLocalProvider(
        com.redline.os.feature.cockpit.LocalOverspeedRoastLine provides lastOverspeedRoastLine,
    ) {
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
        routeCandidates = routeCandidates,
        activeAlert = activeAlert,
        activeSosImpactG = activeSosImpactG,
        sosDispatchStatus = sosDispatchStatus,
        localPlayerState = localPlayerState,
        feedbackRepository = viewModel.feedbackRepository,
        showFeedbackDialog = showFeedbackDialog,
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
        onSelectTab = cb.onSelectTab,
        onToggleSettings = cb.onToggleSettings,
        onToggleStylePicker = cb.onToggleStylePicker,
        onOpenRouteLauncher = cb.onOpenRouteLauncher,
        onCloseRouteLauncher = cb.onCloseRouteLauncher,
        onSearchQueryChange = cb.onSearchQueryChange,
        onClearSearchQuery = cb.onClearSearchQuery,
        onFetchGps = cb.onFetchGps,
        onSelectRouteProfile = cb.onSelectRouteProfile,
        onSelectSuggestion = cb.onSelectSuggestion,
        onSelectHistory = cb.onSelectHistory,
        onDeleteHistory = cb.onDeleteHistory,
        onClearHistory = cb.onClearHistory,
        onSelectSavedPlace = cb.onSelectSavedPlace,
        onSavePlaceSlot = cb.onSavePlaceSlot,
        onQuickFindNearby = cb.onQuickFindNearby,
        onGenerateScenicLoop = cb.onGenerateScenicLoop,
        onReverseActiveRoute = cb.onReverseActiveRoute,
        onToggleAvoidTolls = cb.onToggleAvoidTolls,
        onToggleAvoidHighways = cb.onToggleAvoidHighways,
        onToggleAvoidUnpaved = cb.onToggleAvoidUnpaved,
        onCompareRoutes = cb.onCompareRoutes,
        onSelectComparedRoute = cb.onSelectComparedRoute,
        onClearRouteCandidates = cb.onClearRouteCandidates,
        onStartRoute = cb.onStartRoute,
        onImportGpx = cb.onImportGpx,
        onGpxError = cb.onGpxError,
        onEndRoute = cb.onEndRoute,
        onRecenter = cb.onRecenter,
        onDropHazardPin = cb.onDropHazardPin,
        onDropVoiceMemoPin = cb.onDropVoiceMemoPin,
        onDeleteHazardPin = cb.onDeleteHazardPin,
        onDeleteVoiceMemoPin = cb.onDeleteVoiceMemoPin,
        onClearParkingPin = cb.onClearParkingPin,
        onClearAllPins = cb.onClearAllPins,
        onToggleTrafficOverlay = cb.onToggleTrafficOverlay,
        onToggleRoadAlerts = cb.onToggleRoadAlerts,
        onToggleAutoSpeedLimit = cb.onToggleAutoSpeedLimit,
        onFindFuelStops = cb.onFindFuelStops,
        onDismissRouteWeather = cb.onDismissRouteWeather,
        onDismissHydration = cb.onDismissHydration,
        onCalibrateLeanZero = cb.onCalibrateLeanZero,
        onResetPeakLean = cb.onResetPeakLean,
        onLoadRidePoints = cb.onLoadRidePoints,
        onSelectMapStyle = cb.onSelectMapStyle,
        onSelectRiderMarker = cb.onSelectRiderMarker,
        onToggleOrientation = cb.onToggleOrientation,
        onToggleFlip = cb.onToggleFlip,
        onToggleDaylight = cb.onToggleDaylight,
        onToggleAutoDaylight = cb.onToggleAutoDaylight,
        onToggleAutoPauseRide = cb.onToggleAutoPauseRide,
        onToggleTaskbarShortcut = cb.onToggleTaskbarShortcut,
        onTriggerVoiceCommand = onTriggerVoiceCommand,
        onShareRideBeacon = cb.onShareRideBeacon,
        onSelectAccent = cb.onSelectAccent,
        onSelectSpeedLimit = cb.onSelectSpeedLimit,
        onCycleSpeedLimit = cb.onCycleSpeedLimit,
        onApplyCityZoneLimit = cb.onApplyCityZoneLimit,
        onDismissCityZone = cb.onDismissCityZone,
        onShareCompletedRide = cb.onShareCompletedRide,
        onShareCompletedRideGpx = cb.onShareCompletedRideGpx,
        onSaveArrivalParkingPin = cb.onSaveArrivalParkingPin,
        onRenameCompletedRide = cb.onRenameCompletedRide,
        onDismissCompletedRide = cb.onDismissCompletedRide,
        onSelectHydrationMins = cb.onSelectHydrationMins,
        onToggleNavMute = cb.onToggleNavMute,
        onToggleWatchVibe = cb.onToggleWatchVibe,
        onToggleWatchBleAdvertise = cb.onToggleWatchBleAdvertise,
        onToggleWatchShowSpeed = cb.onToggleWatchShowSpeed,
        onToggleWatchShowTurn = cb.onToggleWatchShowTurn,
        onToggleWatchShowEta = cb.onToggleWatchShowEta,
        onToggleWatchShowMedia = cb.onToggleWatchShowMedia,
        onToggleWatchShowSos = cb.onToggleWatchShowSos,
        onTestWatchBuzz = cb.onTestWatchBuzz,
        onTestWatchSosSync = cb.onTestWatchSosSync,
        onToggleMovingLockout = cb.onToggleMovingLockout,
        onToggleObdSync = cb.onToggleObdSync,
        onToggleSmartMood = cb.onToggleSmartMood,
        onToggleSpeedAdaptiveVol = cb.onToggleSpeedAdaptiveVol,
        onToggleBtAutoResume = cb.onToggleBtAutoResume,
        onSelectDuckingMode = cb.onSelectDuckingMode,
        onTtsVolumeChange = cb.onTtsVolumeChange,
        onMusicDuckChange = cb.onMusicDuckChange,
        onTtsSpeechRateChange = cb.onTtsSpeechRateChange,
        onToggleLyricsWipeFill = cb.onToggleLyricsWipeFill,
        onToggleLyricsBlurDepth = cb.onToggleLyricsBlurDepth,
        onToggleLyricsScaleGlow = cb.onToggleLyricsScaleGlow,
        onToggleLyricsSpringSlide = cb.onToggleLyricsSpringSlide,
        onToggleLyricsBeatGlow = cb.onToggleLyricsBeatGlow,
        onToggleLyricsTypewriter = cb.onToggleLyricsTypewriter,
        onToggleLyricsTiltFlip = cb.onToggleLyricsTiltFlip,
        onSelectLyricsAnimationStyle = cb.onSelectLyricsAnimationStyle,
        onSelectLyricsFontSize = cb.onSelectLyricsFontSize,
        onSetHorizonHudEnabled = cb.onSetHorizonHudEnabled,
        onBrightnessChange = cb.onBrightnessChange,
        onSelectThermalChime = cb.onSelectThermalChime,
        onResetSettings = cb.onResetSettings,
        onDismissAlert = cb.onDismissAlert,
        onTestNavChime = cb.onTestNavChime,
        onTestOverspeedAlert = cb.onTestOverspeedAlert,
        onTestCall = cb.onTestCall,
        onTestNotification = cb.onTestNotification,
        onOpenNotification = cb.onOpenNotification,
        onDismissNotification = cb.onDismissNotification,
        onAnswerCall = cb.onAnswerCall,
        onDeclineCall = cb.onDeclineCall,
        onCheckUpdates = cb.onCheckUpdates,
        onStartUpdateDownload = cb.onStartUpdateDownload,
        onInstallUpdate = cb.onInstallUpdate,
        onDismissUpdate = cb.onDismissUpdate,
        onOpenOledHud = cb.onOpenOledHud,
        onCloseOledHud = cb.onCloseOledHud,
        onTriggerTestSos = cb.onTriggerTestSos,
        onSosBeep = cb.onSosBeep,
        onCancelSos = cb.onCancelSos,
        onSosDispatched = cb.onSosDispatched,
        onSelectBike = cb.onSelectBike,
        onMarkServiceDone = cb.onMarkServiceDone,
        onLogFuel = cb.onLogFuel,
        onToggleRideRecording = cb.onToggleRideRecording,
        onExportRideGpx = cb.onExportRideGpx,
        onShareRideCard = cb.onShareRideCard,
        onDeleteRide = cb.onDeleteRide,
        onSaveIceCard = cb.onSaveIceCard,
        onMediaPlayPause = cb.onMediaPlayPause,
        onMediaNext = cb.onMediaNext,
        onMediaPrev = cb.onMediaPrev,
        onMediaSeekBy = cb.onMediaSeekBy,
        onMediaSeekTo = cb.onMediaSeekTo,
        onMediaToggleShuffle = cb.onMediaToggleShuffle,
        onMediaCycleRepeat = cb.onMediaCycleRepeat,
        onMediaSkipQueueItem = cb.onMediaSkipQueueItem,
        onRequestLyrics = cb.onRequestLyrics,
        onOpenActiveMediaApp = cb.onOpenActiveMediaApp,
        onPlayLocalQueue = cb.onPlayLocalQueue,
        onLocalTogglePlayPause = cb.onLocalTogglePlayPause,
        onLocalNext = cb.onLocalNext,
        onLocalPrev = cb.onLocalPrev,
        onLocalSeekBy = cb.onLocalSeekBy,
        onCycleLocalCrossfade = cb.onCycleLocalCrossfade,
        onCycleLocalSleepTimer = cb.onCycleLocalSleepTimer,
        onNotify = cb.onNotify,
        onOpenFeedback = cb.onOpenFeedback,
        onCloseFeedback = cb.onCloseFeedback,
    )
    }
}
