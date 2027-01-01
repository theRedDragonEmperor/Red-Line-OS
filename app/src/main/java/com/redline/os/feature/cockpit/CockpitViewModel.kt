package com.redline.os.feature.cockpit

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.redline.os.core.audio.AudioFocusManager
import com.redline.os.core.audio.TtsEngine
import com.redline.os.core.database.BikeProfileEntity
import com.redline.os.core.database.DocumentVaultEntity
import com.redline.os.core.database.FuelLogEntity
import com.redline.os.core.database.HazardPinEntity
import com.redline.os.core.database.IceCardEntity
import com.redline.os.core.database.ParkingPinEntity
import com.redline.os.core.database.RedLineRepository
import com.redline.os.core.database.RideEntity
import com.redline.os.core.database.RiderBadgeEntity
import com.redline.os.core.database.RouteHistoryEntity
import com.redline.os.core.database.ServiceItemEntity
import com.redline.os.core.database.UserPreferencesRepository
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
import com.redline.os.core.model.MapOrientationMode
import com.redline.os.core.model.MapStyleOption
import com.redline.os.core.model.MediaUiState
import com.redline.os.core.model.RiderMarkerStyle
import com.redline.os.core.model.TaskbarShortcut
import com.redline.os.core.model.ThermalChimeMode
import com.redline.os.core.model.UserPrefs
import com.redline.os.core.util.SunCycleHelper
import com.redline.os.core.util.VoiceAction
import com.redline.os.core.util.VoiceCommandParser
import com.redline.os.feature.safety.RideBeaconFormatter
import com.redline.os.feature.calls.CallBridgeController
import com.redline.os.feature.calls.IncomingCallState
import com.redline.os.feature.calls.NotificationTickerController
import com.redline.os.feature.calls.PhoneNotificationToast
import com.redline.os.feature.garage.RideSummaryCardExporter
import com.redline.os.feature.media.LyricsRepository
import com.redline.os.feature.media.LyricsResult
import com.redline.os.feature.media.MediaBridgeController
import com.redline.os.feature.navigation.FuelFinderRepository
import com.redline.os.feature.navigation.FuelStop
import com.redline.os.feature.navigation.GeoPoint
import com.redline.os.feature.navigation.GeocodingRepository
import com.redline.os.feature.navigation.GpsSmoothingFilter
import com.redline.os.feature.navigation.OpenMeteoWeatherRepository
import com.redline.os.feature.navigation.OsrmRoutingRepository
import com.redline.os.feature.navigation.PlaceSuggestion
import com.redline.os.feature.navigation.RoadAlertKind
import com.redline.os.feature.navigation.RoadAlertNode
import com.redline.os.feature.navigation.RoadAlertRepository
import com.redline.os.feature.navigation.RoadSpeedLimitRepository
import com.redline.os.feature.navigation.RouteAvoidOptions
import com.redline.os.feature.navigation.RoutePlanningHelpers
import com.redline.os.feature.navigation.RouteProfile
import com.redline.os.feature.navigation.RouteResult
import com.redline.os.feature.navigation.RouteWeatherAlert
import com.redline.os.feature.navigation.SavedPlace
import com.redline.os.feature.navigation.SavedPlaceSlot
import com.redline.os.feature.navigation.findNearestRouteIndex
import com.redline.os.feature.telemetry.ImuTelemetryEngine
import com.redline.os.feature.telemetry.ObdElm327Manager
import com.redline.os.feature.telemetry.ObdSnapshot
import com.redline.os.feature.update.AppUpdateInfo
import com.redline.os.feature.update.AppUpdateManager
import com.redline.os.feature.update.UpdateUiState
import com.redline.os.feature.watch.WatchBridgeState
import com.redline.os.feature.watch.WatchCompanionBridge
import com.redline.os.feature.watch.WatchMediaCommand
import com.redline.os.feature.watch.WatchSosCommand
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

@HiltViewModel
class CockpitViewModel @Inject constructor(
    @param:dagger.hilt.android.qualifiers.ApplicationContext private val appContext: Context,
    private val prefsRepo: UserPreferencesRepository,
    private val repo: RedLineRepository,
    val mediaBridge: MediaBridgeController,
    val localPlayer: com.redline.os.feature.media.LocalLibraryPlayer,
    private val callBridge: CallBridgeController,
    private val notifTicker: NotificationTickerController,
    private val lyricsRepo: LyricsRepository,
    private val audioFocusManager: AudioFocusManager,
    private val osrmRepo: OsrmRoutingRepository,
    private val geocodingRepo: GeocodingRepository,
    private val weatherRepo: OpenMeteoWeatherRepository,
    private val roadAlertRepo: RoadAlertRepository,
    private val roadSpeedLimitRepo: RoadSpeedLimitRepository,
    private val fuelFinderRepo: FuelFinderRepository,
    private val ttsEngine: TtsEngine,
    private val imuEngine: ImuTelemetryEngine,
    private val obdManager: ObdElm327Manager,
    private val watchBridge: WatchCompanionBridge,
    private val updateManager: AppUpdateManager,
    val feedbackRepository: com.redline.os.feature.feedback.FeedbackRepository
) : ViewModel() {

    val prefs: StateFlow<UserPrefs> = prefsRepo.prefs.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPrefs()
    )

    val mediaState: StateFlow<MediaUiState> = mediaBridge.mediaState
    val watchState: StateFlow<WatchBridgeState> = watchBridge.state
    val incomingCall: StateFlow<IncomingCallState?> = callBridge.incomingCall
    val activeNotification: StateFlow<PhoneNotificationToast?> = notifTicker.activeNotification
    val updateState: StateFlow<UpdateUiState> = updateManager.state
    private val _whatsNewInfo = MutableStateFlow(
        updateManager.getPendingWhatsNewOrNull()
    )
    val whatsNewInfo: StateFlow<com.redline.os.feature.update.WhatsNewInfo?> = _whatsNewInfo.asStateFlow()
    val obdState: StateFlow<ObdSnapshot> = obdManager.state

    val bikes: StateFlow<List<BikeProfileEntity>> = repo.bikes.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val services: StateFlow<List<ServiceItemEntity>> = repo.services.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val fuelLogs: StateFlow<List<FuelLogEntity>> = repo.fuelLogs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val rides: StateFlow<List<RideEntity>> = repo.rides.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val badges: StateFlow<List<RiderBadgeEntity>> = repo.badges.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val documents: StateFlow<List<DocumentVaultEntity>> = repo.documents.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val hazards: StateFlow<List<HazardPinEntity>> = repo.hazards.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val memos: StateFlow<List<VoiceMemoEntity>> = repo.memos.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val parkingPin: StateFlow<ParkingPinEntity?> = repo.parkingPin.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val routeHistory: StateFlow<List<RouteHistoryEntity>> = repo.routeHistory.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val iceCard: StateFlow<IceCardEntity> = repo.iceCard.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), IceCardEntity())
        .let { flow ->
            val out = MutableStateFlow(IceCardEntity())
            viewModelScope.launch { flow.collect { if (it != null) out.value = it } }
            out.asStateFlow()
        }

    private val _activeTab = MutableStateFlow(ActiveTab.NAV)
    val activeTab: StateFlow<ActiveTab> = _activeTab.asStateFlow()

    private val _showSettings = MutableStateFlow(false)
    val showSettings: StateFlow<Boolean> = _showSettings.asStateFlow()

    private val _showStylePicker = MutableStateFlow(false)
    val showStylePicker: StateFlow<Boolean> = _showStylePicker.asStateFlow()

    private val _showRouteLauncher = MutableStateFlow(false)
    val showRouteLauncher: StateFlow<Boolean> = _showRouteLauncher.asStateFlow()

    private val _telemetry = MutableStateFlow(CockpitTelemetryState())
    val telemetry: StateFlow<CockpitTelemetryState> = _telemetry.asStateFlow()

    private val _originLabel = MutableStateFlow("Current GPS • 18.52°N, 73.86°E")
    val originLabel: StateFlow<String> = _originLabel.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _suggestions = MutableStateFlow<List<PlaceSuggestion>>(emptyList())
    val suggestions: StateFlow<List<PlaceSuggestion>> = _suggestions.asStateFlow()

    private val _routeProfile = MutableStateFlow(RouteProfile.TWISTY)
    val routeProfile: StateFlow<RouteProfile> = _routeProfile.asStateFlow()

    private val _activeRoute = MutableStateFlow<RouteResult?>(null)
    val activeRoute: StateFlow<RouteResult?> = _activeRoute.asStateFlow()

    private val _routeProgressIndex = MutableStateFlow(0)
    val routeProgressIndex: StateFlow<Int> = _routeProgressIndex.asStateFlow()

    private val _isRouting = MutableStateFlow(false)
    val isRouting: StateFlow<Boolean> = _isRouting.asStateFlow()

    private val _routeError = MutableStateFlow<String?>(null)
    val routeError: StateFlow<String?> = _routeError.asStateFlow()

    private val _routeCandidates = MutableStateFlow<List<RouteResult>>(emptyList())
    val routeCandidates: StateFlow<List<RouteResult>> = _routeCandidates.asStateFlow()

    private val _recenterNonce = MutableStateFlow(0)
    val recenterNonce: StateFlow<Int> = _recenterNonce.asStateFlow()

    private val _activeAlert = MutableStateFlow<CockpitAlert?>(null)
    val activeAlert: StateFlow<CockpitAlert?> = _activeAlert.asStateFlow()

    private val _activeSosImpactG = MutableStateFlow<Float?>(null)
    val activeSosImpactG: StateFlow<Float?> = _activeSosImpactG.asStateFlow()

    private val _showOledHud = MutableStateFlow(false)
    val showOledHud: StateFlow<Boolean> = _showOledHud.asStateFlow()

    private val _sosDispatchStatus = MutableStateFlow<String?>(null)
    val sosDispatchStatus: StateFlow<String?> = _sosDispatchStatus.asStateFlow()
    private var sosDispatchedForCurrentCrash = false

    private val _showFeedbackDialog = MutableStateFlow(false)
    val showFeedbackDialog: StateFlow<Boolean> = _showFeedbackDialog.asStateFlow()

    private val _isThermalAuto = MutableStateFlow(false)
    val isThermalAuto: StateFlow<Boolean> = _isThermalAuto.asStateFlow()

    private val _hydrationDue = MutableStateFlow(false)
    val hydrationDue: StateFlow<Boolean> = _hydrationDue.asStateFlow()

    private val _activeRideId = MutableStateFlow<Long?>(null)
    val activeRideId: StateFlow<Long?> = _activeRideId.asStateFlow()

    private var lastTrackPointMs: Long = 0L
    private var lastTrackBearingDeg: Float = -1f

    private val _lyricsState = MutableStateFlow(LyricsResult(trackKey = ""))
    val lyricsState: StateFlow<LyricsResult> = _lyricsState.asStateFlow()
    private var lyricsFetchJob: Job? = null

    private val _routeWeatherAlert = MutableStateFlow<RouteWeatherAlert?>(null)
    val routeWeatherAlert: StateFlow<RouteWeatherAlert?> = _routeWeatherAlert.asStateFlow()

    private val _roadAlertNodes = MutableStateFlow<List<RoadAlertNode>>(emptyList())
    val roadAlertNodes: StateFlow<List<RoadAlertNode>> = _roadAlertNodes.asStateFlow()

    private val _fuelStops = MutableStateFlow<List<FuelStop>>(emptyList())
    val fuelStops: StateFlow<List<FuelStop>> = _fuelStops.asStateFlow()

    private val _liveRideStats = MutableStateFlow(LiveRideStats())
    val liveRideStats: StateFlow<LiveRideStats> = _liveRideStats.asStateFlow()

    private val _testOverspeedActive = MutableStateFlow(false)
    val testOverspeedActive: StateFlow<Boolean> = _testOverspeedActive.asStateFlow()

    private val _lastOverspeedRoastLine = MutableStateFlow("")
    val lastOverspeedRoastLine: StateFlow<String> = _lastOverspeedRoastLine.asStateFlow()
    private var lastOverspeedRoastAtMs = 0L

    private val _cityZonePrompt = MutableStateFlow<CityZonePrompt?>(null)
    val cityZonePrompt: StateFlow<CityZonePrompt?> = _cityZonePrompt.asStateFlow()

    private val _completedRideBanner = MutableStateFlow<CompletedRideBanner?>(null)
    val completedRideBanner: StateFlow<CompletedRideBanner?> = _completedRideBanner.asStateFlow()

    private var speedSumKmh = 0.0
    private var speedSampleCount = 0L
    private var maxLeanDuringRide = 0f
    private var peakLeanLeftDeg = 0f
    private var peakLeanRightDeg = 0f
    private val rideSpeedSamples = mutableListOf<Float>()
    private val rideLeanSamples = mutableListOf<Float>()
    private var lastSampleGraphMs = 0L
    private var lastLeanCoachAlertMs = 0L
    private var lastKnownCity: String? = null
    private var lastCityCheckMs = 0L
    private var lastCityCheckPoint: GeoPoint? = null
    private var lastSpeedLimitCheckMs = 0L
    private var lastSpeedLimitPoint: GeoPoint? = null
    private var lastAutoThemeCheckMs = 0L
    private var lastEtaVoiceUpdateMs = 0L
    private var lastCurveWarnedIndex = -1
    private var lastCurveWarnedMs = 0L
    private var lastRouteWeatherCheckMs = 0L
    private var lastMilestoneKmBucket = 0
    private var lastRideAltitudeM = Float.NaN
    private var rideElevationGainM = 0f
    private val rideRoutePts = mutableListOf<Pair<Double, Double>>()
    private val gpsFilter = GpsSmoothingFilter()
    private var stoppedSinceMs = 0L
    private var rideAutoPaused = false
    private var pauseStartedAtMs = 0L
    private var totalPausedMs = 0L
    private var loopHeadingOffsetDeg = 35.0
    private var testOverspeedJob: Job? = null

    private var selectedDestinationPoint: GeoPoint? = null
    private var selectedDestinationAddress: String = ""
    private var searchDebounceJob: Job? = null
    private var alertDismissJob: Job? = null
    private var wasOverspeed = false
    private var lastCellularState = true
    private var preImpactSpeedKmh = 0f
    private var currentStepIndex = 0
    private var spoke350mForStep = -1
    private var spoke100mForStep = -1
    private var routeArrivalHandled = false
    private var routeStartedAtMs = 0L
    private var activeDestinationPoint: GeoPoint? = null
    private var activeDestinationLabel: String = ""
    private var isRerouting = false
    private var offRouteFixCount = 0
    private var lastRerouteAtMs = 0L
    private var rerouteJob: Job? = null
    private var lastMoodHighway = false
    private var lastWatchHudKey = ""
    private var sessionStartMs = System.currentTimeMillis()
    private var maxSpeedDuringRide = 0f
    private var rideStartCoveredKm = 0.0
    private var imuIdleStopJob: Job? = null

    init {
        watchBridge.onWatchSosCommand = { cmd ->
            when (cmd) {
                WatchSosCommand.CANCEL -> cancelCrashSos()
                WatchSosCommand.SEND_NOW -> onSosDispatched()
                WatchSosCommand.TRIGGER -> triggerCrashSos(4.9f)
            }
        }
        watchBridge.onWatchMediaCommand = { cmd ->
            when (cmd) {
                WatchMediaCommand.PLAY_PAUSE -> mediaBridge.playPause()
                WatchMediaCommand.NEXT -> mediaBridge.skipNext()
                WatchMediaCommand.PREV -> mediaBridge.skipPrev()
            }
        }
        imuEngine.onImpactDetected = { g ->
            val speedNow = _telemetry.value.speedKmh
            val speedDrop = preImpactSpeedKmh - speedNow
            // Crash gate: >4.5G AND (rapid speed drop >15 km/h OR bike stationary <5 km/h)
            if (_activeSosImpactG.value == null && (speedDrop > 15f || speedNow < 5f)) {
                triggerCrashSos(g)
            }
        }
        // Defer non-critical engine warmup slightly off synchronous constructor so frame 0 paints smoothly
        viewModelScope.launch {
            delay(80L)
            ttsEngine.initialize()
            imuEngine.start()
        }
        viewModelScope.launch {
            delay(220L)
            repo.ensureSeeded()
            val (id, resumed) = repo.getOrStartActiveRide("Ride ${java.text.SimpleDateFormat("dd MMM HH:mm", Locale.US).format(java.util.Date())}")
            if (resumed) {
                _activeRideId.value = id
                showAlert("RIDE RECOVERED", "Resumed active ride from Room DB", AlertSeverity.WARNING)
            }
        }
        viewModelScope.launch {
            var lastIntLean = Int.MIN_VALUE
            var lastEmitMs = 0L
            imuEngine.imu.collect { snap ->
                val l = snap.leanDeg
                val intLean = l.toInt()
                var peakChanged = false
                if (l < -peakLeanLeftDeg && l < 0f) {
                    peakLeanLeftDeg = -l
                    peakChanged = true
                } else if (l > peakLeanRightDeg && l > 0f) {
                    peakLeanRightDeg = l
                    peakChanged = true
                }
                val nowMs = System.currentTimeMillis()
                // Throttle UI telemetry emissions (~10 Hz max, 2° deadband) to stop root recomposition storms
                val leanMovedEnough = kotlin.math.abs(intLean - lastIntLean) >= 2
                if (peakChanged || (leanMovedEnough && nowMs - lastEmitMs >= 100L)) {
                    lastIntLean = intLean
                    lastEmitMs = nowMs
                    _telemetry.update {
                        it.copy(
                            leanDeg = l,
                            peakLeanLeftDeg = peakLeanLeftDeg,
                            peakLeanRightDeg = peakLeanRightDeg
                        )
                    }
                    // Dynamic Lean Coach warning when rider leans steeply (>=38° while moving >15 km/h)
                    val absL = kotlin.math.abs(l)
                    val nowMs = System.currentTimeMillis()
                    if (_activeSosImpactG.value == null && absL >= 38f && _telemetry.value.speedKmh > 15f && nowMs - lastLeanCoachAlertMs >= 10_000L) {
                        lastLeanCoachAlertMs = nowMs
                        val side = if (l < 0f) "LEFT" else "RIGHT"
                        showAlert(
                            "LEAN COACH • $side ${absL.toInt()}°",
                            "Steep lean angle — smooth throttle & watch grip",
                            AlertSeverity.WARNING
                        )
                        ttsEngine.playBootGantryBeep(4)
                    }
                }
            }
        }
        // Keep voice volume, speech rate, ducking & watch BLE advertise synced ONLY when prefs actually change
        viewModelScope.launch {
            var lastBleAdv: Boolean? = null
            prefs.collect { p ->
                audioFocusManager.configureDucking(p.duckingMode, p.musicBalancePct)
                ttsEngine.configureVoice(p.ttsBalancePct, p.ttsSpeechRate)
                if (lastBleAdv != p.watchBleAdvertise) {
                    lastBleAdv = p.watchBleAdvertise
                    if (p.watchBleAdvertise && !watchBridge.state.value.advertisingActive) {
                        watchBridge.startAdvertising()
                    } else if (!p.watchBleAdvertise && watchBridge.state.value.advertisingActive) {
                        watchBridge.stopAdvertising()
                    }
                }
            }
        }
        viewModelScope.launch {
            var tickCount = 0
            while (true) {
                delay(1000L)
                // Only tick media progress while a track is actively playing (saves CPU & battery)
                if (mediaState.value.isPlaying) {
                    mediaBridge.refreshPositionTick()
                }
                tickCount++
                if (tickCount % 15 == 0 && !_hydrationDue.value) {
                    val elapsedMins = (System.currentTimeMillis() - sessionStartMs) / 60_000L
                    val limit = prefs.value.hydrationMins.toLong().coerceAtLeast(15L)
                    if (elapsedMins >= limit) {
                        _hydrationDue.value = true
                    }
                }
            }
        }
        refreshWeather()
        // Silently check GitHub Releases + enrich pending multi-update What's New rollup
        viewModelScope.launch {
            _whatsNewInfo.value?.let { pending ->
                val enriched = updateManager.loadCombinedWhatsNew(pending)
                if (_whatsNewInfo.value != null) _whatsNewInfo.value = enriched
            }
            delay(3200L)
            updateManager.checkForUpdates(silent = true)
        }
    }

    fun checkForUpdatesManual() {
        viewModelScope.launch {
            updateManager.checkForUpdates(silent = false)
            when (val s = updateManager.state.value) {
                is UpdateUiState.UpToDate -> showAlert("UP TO DATE", "Running latest GitHub build", AlertSeverity.SUCCESS)
                is UpdateUiState.Error -> showAlert("UPDATE CHECK", s.message, AlertSeverity.WARNING)
                else -> Unit
            }
        }
    }

    fun startUpdateDownload(info: AppUpdateInfo) {
        viewModelScope.launch {
            updateManager.downloadAndInstall(info)
        }
    }

    fun installDownloadedUpdate(apkFile: java.io.File) {
        updateManager.installApk(apkFile)
    }

    fun dismissUpdatePopup() {
        updateManager.dismiss()
    }

    fun dismissWhatsNew() {
        updateManager.markWhatsNewSeen()
        _whatsNewInfo.value = null
    }

    fun dismissHydrationReminder() {
        _hydrationDue.value = false
        sessionStartMs = System.currentTimeMillis()
        showAlert("BREAK LOGGED", "Hydration timer reset (${prefs.value.hydrationMins} min)", AlertSeverity.SUCCESS)
    }

    fun showAlert(title: String, message: String, severity: AlertSeverity = AlertSeverity.INFO) {
        alertDismissJob?.cancel()
        _activeAlert.value = CockpitAlert(title = title, message = message, severity = severity)
        alertDismissJob = viewModelScope.launch {
            delay(3_400L)
            _activeAlert.value = null
        }
    }

    fun dismissAlert() {
        alertDismissJob?.cancel()
        _activeAlert.value = null
    }

    fun onThermalStatusChanged(severe: Boolean) {
        if (severe && !_showOledHud.value) {
            _isThermalAuto.value = true
            _showOledHud.value = true
            ttsEngine.playThermalChime(prefs.value.thermalChimeMode)
            showAlert("OVERHEAT PROTECTION", "Switched to OLED Minimal HUD", AlertSeverity.WARNING)
        } else if (!severe && _isThermalAuto.value) {
            _isThermalAuto.value = false
            _showOledHud.value = false
            showAlert("THERMAL NORMAL", "Returned to full 60/40 cockpit", AlertSeverity.SUCCESS)
        }
    }

    fun playBootGantryBeep(step: Int) = ttsEngine.playBootGantryBeep(step)
    fun playLightsOutChime() = ttsEngine.playLightsOutChime()
    fun playCinematicBootSound(isHorizon: Boolean) = ttsEngine.playCinematicBootSound(isHorizon)
    fun playSosBeep() = ttsEngine.playSosBeep()

    fun triggerCrashSos(impactG: Float) {
        _sosDispatchStatus.value = null
        sosDispatchedForCurrentCrash = false
        _activeSosImpactG.value = impactG
        watchBridge.sendSosState(active = true, secondsLeft = 18)
        showAlert("IMPACT DETECTED", "${String.format(Locale.US, "%.1f", impactG)}G spike — SOS in 18s", AlertSeverity.DANGER)
    }

    fun cancelCrashSos() {
        _activeSosImpactG.value = null
        _sosDispatchStatus.value = null
        sosDispatchedForCurrentCrash = false
        watchBridge.sendSosState(active = false, secondsLeft = 0)
        showAlert("SOS CANCELLED", "Marked safe — back to cockpit", AlertSeverity.SUCCESS)
    }

    fun onSosDispatched() {
        if (sosDispatchedForCurrentCrash) return
        sosDispatchedForCurrentCrash = true
        watchBridge.sendSosState(active = false, secondsLeft = 0)
        val t = _telemetry.value
        val activeBike = bikes.value.firstOrNull { it.id == prefs.value.activeBikeId } ?: bikes.value.firstOrNull()
        val res = com.redline.os.feature.safety.SosEmergencyDispatcher.dispatchSos(
            context = appContext,
            card = iceCard.value,
            bikePlate = activeBike?.plate ?: "--",
            impactG = _activeSosImpactG.value ?: 4.0f,
            lat = t.latitude,
            lng = t.longitude,
            gpsLocked = t.gpsLocked,
        )
        _sosDispatchStatus.value = res.summary
        showAlert(
            "SOS DISPATCHED",
            res.summary,
            if (res.sentDirectCount > 0 || res.openedComposer) AlertSeverity.SUCCESS else AlertSeverity.DANGER,
        )
    }

    fun openFeedback() {
        _showFeedbackDialog.value = true
    }

    fun closeFeedback() {
        _showFeedbackDialog.value = false
    }

    fun deleteRide(ride: RideEntity) = viewModelScope.launch {
        if (_activeRideId.value == ride.id) {
            _activeRideId.value = null
        }
        repo.deleteRide(ride)
        showAlert("RIDE DELETED", "Removed ${ride.title} & GPS track", AlertSeverity.INFO)
    }

    fun openOledHud() {
        _showSettings.value = false
        _isThermalAuto.value = false
        _showOledHud.value = true
        ttsEngine.playThermalChime(prefs.value.thermalChimeMode)
        showAlert("OLED HUD", "Minimal display active — tap to return", AlertSeverity.WARNING)
    }

    fun closeOledHud() {
        _showOledHud.value = false
        _isThermalAuto.value = false
    }

    fun testNavChime() {
        ttsEngine.playNavPreviewChime()
        showAlert("NAV CHIME", "In 200 m, turn right", AlertSeverity.INFO)
    }

    fun testOverspeedAlert() {
        val p = prefs.value
        val roastLine = com.redline.os.core.audio.OverspeedRoastHelper.nextLine(
            roastEnabled = p.overspeedRoastEnabled,
            modeRaw = p.overspeedRoastMode,
        )
        _lastOverspeedRoastLine.value = roastLine
        lastOverspeedRoastAtMs = System.currentTimeMillis()
        ttsEngine.playOverspeedShiftChime(force = true)
        ttsEngine.speakTurn(roastLine, p.navVoiceMuted, urgent = true)
        watchBridge.sendHudUpdate(p.overspeedLimitKmh + 12, _telemetry.value.nextTurnText, overspeed = true)
        showAlert("OVERSPEED ALERT", roastLine, AlertSeverity.DANGER)
        // Fire the redesigned dual-UI flash overlay so Settings test mirrors real riding
        testOverspeedJob?.cancel()
        _testOverspeedActive.value = true
        testOverspeedJob = viewModelScope.launch {
            delay(5_500L)
            _testOverspeedActive.value = false
        }
    }

    fun cycleOverspeedLimit() {
        val steps = listOf(40, 50, 60, 80, 100, 120)
        val cur = prefs.value.overspeedLimitKmh
        val nextIdx = (steps.indexOfFirst { it >= cur }.takeIf { it >= 0 } ?: 0) + 1
        val next = steps[nextIdx % steps.size]
        setOverspeedLimit(next)
        ttsEngine.playBootGantryBeep(2)
        showAlert("SPEED LIMIT", "Set to $next km/h", AlertSeverity.INFO)
    }

    fun dismissCityZonePrompt() {
        _cityZonePrompt.value = null
    }

    fun applyCityZoneSpeedLimit(limitKmh: Int) {
        setOverspeedLimit(limitKmh)
        _cityZonePrompt.value = null
        ttsEngine.playBootGantryBeep(3)
        showAlert("LIMIT UPDATED", "Speed limit set to $limitKmh km/h", AlertSeverity.SUCCESS)
    }

    fun dismissCompletedRideBanner() {
        _completedRideBanner.value = null
    }

    fun saveArrivalParkingPin() {
        val b = _completedRideBanner.value ?: return
        val lat = b.arrivalLat ?: _telemetry.value.latitude
        val lng = b.arrivalLng ?: _telemetry.value.longitude
        viewModelScope.launch {
            repo.saveParkingPin(lat, lng, b.routeLabel.ifBlank { "Parked Ride" })
            _completedRideBanner.value = _completedRideBanner.value?.copy(parkingSaved = true)
            ttsEngine.playPinDropChime()
            showAlert("PARKING SAVED", String.format(Locale.US, "Saved %.4f, %.4f", lat, lng), AlertSeverity.SUCCESS)
        }
    }

    fun renameCompletedRide(newTitle: String) {
        val clean = newTitle.trim().take(60)
        if (clean.isEmpty()) return
        val b = _completedRideBanner.value ?: return
        _completedRideBanner.value = b.copy(routeLabel = clean, title = clean)
        val rideId = b.rideId ?: return
        viewModelScope.launch {
            repo.renameRide(rideId, clean)
            showAlert("RIDE TAGGED", clean, AlertSeverity.SUCCESS)
        }
    }

    fun shareCompletedRideCard(context: Context) {
        val b = _completedRideBanner.value ?: return
        val fakeRide = RideEntity(
            id = b.rideId ?: 0L,
            title = b.routeLabel.ifBlank { b.title },
            startedAt = b.completedAtMs - (b.elapsedSec * 1000L),
            endedAt = b.completedAtMs,
            distanceMeters = b.distanceKm * 1000.0,
            durationMovingMs = b.elapsedSec * 1000L,
            maxSpeedKmh = b.maxSpeedKmh,
            maxLeanLeftDeg = b.peakLeanDeg
        )
        shareRideCard(context, fakeRide)
    }

    fun shareCompletedRideGpx(context: Context) {
        val b = _completedRideBanner.value ?: return
        val rId = b.rideId
        val ride = RideEntity(
            id = rId ?: 0L,
            title = b.routeLabel.ifBlank { b.title },
            startedAt = b.completedAtMs - (b.elapsedSec * 1000L),
            endedAt = b.completedAtMs,
            distanceMeters = b.distanceKm * 1000.0,
            durationMovingMs = b.elapsedSec * 1000L,
            maxSpeedKmh = b.maxSpeedKmh,
            maxLeanLeftDeg = b.peakLeanDeg
        )
        if (rId != null) {
            exportRideGpx(context, ride)
        } else {
            showAlert("NO GPS TRACK", "Start a recorded route to share GPX", AlertSeverity.WARNING)
        }
    }

    fun answerIncomingCall() = callBridge.answerCall()
    fun declineIncomingCall() = callBridge.declineOrEndCall()
    fun triggerTestCall() = callBridge.triggerTestCall()
    fun openActiveNotification() = notifTicker.openActive()
    fun dismissActiveNotification() = notifTicker.dismiss()
    fun triggerTestNotification() = notifTicker.triggerTestNotification()

    fun calibrateLeanZero() {
        imuEngine.calibrateZero()
        ttsEngine.playBootGantryBeep(3)
        showAlert("IMU CALIBRATED", "Lean angle zeroed to 0.0°", AlertSeverity.SUCCESS)
    }

    fun resetPeakLean() {
        peakLeanLeftDeg = 0f
        peakLeanRightDeg = 0f
        _telemetry.update { it.copy(peakLeanLeftDeg = 0f, peakLeanRightDeg = 0f) }
        showAlert("PEAK LEAN RESET", "Cleared Left / Right peak lean markers", AlertSeverity.INFO)
    }

    suspend fun getTrackPointsForRide(rideId: Long) = repo.getTrackPoints(rideId)

    fun dropHazardPin(label: String = "Road Hazard") {
        val t = _telemetry.value
        val cleanLabel = label.trim().ifBlank { "Road Hazard" }
        viewModelScope.launch {
            repo.saveHazardPin(cleanLabel, t.latitude, t.longitude)
            ttsEngine.playPinDropChime()
            showAlert("HAZARD: ${cleanLabel.uppercase(Locale.US)}", String.format(Locale.US, "Saved %.4f, %.4f", t.latitude, t.longitude), AlertSeverity.WARNING)
        }
    }

    fun dropVoiceMemoPin() {
        val t = _telemetry.value
        viewModelScope.launch {
            repo.saveVoiceMemo("Rider memo @ ${t.speedKmh.toInt()} km/h", t.latitude, t.longitude)
            ttsEngine.playPinDropChime()
            showAlert("MEMO PINNED", String.format(Locale.US, "Saved %.4f, %.4f", t.latitude, t.longitude), AlertSeverity.INFO)
        }
    }

    fun deleteHazardPin(id: Long) {
        viewModelScope.launch {
            repo.deleteHazardPin(id)
            ttsEngine.playPinClearChime()
            showAlert("PIN REMOVED", "Hazard pin deleted", AlertSeverity.INFO)
        }
    }

    fun deleteVoiceMemoPin(id: Long) {
        viewModelScope.launch {
            repo.deleteVoiceMemo(id)
            ttsEngine.playPinClearChime()
            showAlert("MEMO REMOVED", "Voice memo pin deleted", AlertSeverity.INFO)
        }
    }

    fun clearParkingPin() {
        viewModelScope.launch {
            repo.clearParkingPin()
            ttsEngine.playPinClearChime()
            showAlert("PIN REMOVED", "Parked pin cleared", AlertSeverity.INFO)
        }
    }

    fun clearAllPins() {
        viewModelScope.launch {
            repo.clearAllPins()
            ttsEngine.playPinClearChime()
            showAlert("PINS CLEARED", "All saved pins removed", AlertSeverity.INFO)
        }
    }

    fun requestLyricsForCurrentTrack(force: Boolean = false) {
        val m = mediaState.value
        val key = "${m.title.trim().lowercase()}|${m.artist.trim().lowercase()}"
        val current = _lyricsState.value
        if (!force && current.trackKey == key && !current.isLoading && !current.isEmpty) {
            if ((!current.hasTranslations || !current.hasHinglish) && !current.isTranslating) {
                lyricsFetchJob = viewModelScope.launch {
                    _lyricsState.value = current.copy(isTranslating = true)
                    var updated = if (!current.hasTranslations) lyricsRepo.translateToEnglish(current) else current
                    if (!updated.hasHinglish) updated = lyricsRepo.translateToHinglish(updated)
                    _lyricsState.value = updated.copy(isTranslating = false)
                }
            }
            return
        }
        lyricsFetchJob?.cancel()
        lyricsFetchJob = viewModelScope.launch {
            _lyricsState.value = LyricsResult(trackKey = key, isLoading = true)
            val fetched = lyricsRepo.fetchLyrics(m.title, m.artist, m.durationMs)
            if (fetched.isEmpty) {
                _lyricsState.value = fetched
                return@launch
            }
            // Show original synced lyrics immediately, then seamlessly attach English + Hinglish translations
            val needsWork = !fetched.hasTranslations || !fetched.hasHinglish
            _lyricsState.value = fetched.copy(isTranslating = needsWork)
            if (needsWork) {
                val withEn = if (!fetched.hasTranslations) lyricsRepo.translateToEnglish(fetched) else fetched
                _lyricsState.value = withEn.copy(isTranslating = !withEn.hasHinglish)
                val withHinglish = if (!withEn.hasHinglish) lyricsRepo.translateToHinglish(withEn) else withEn
                _lyricsState.value = withHinglish.copy(isTranslating = false)
            }
        }
    }

    fun toggleRideRecording() {
        val currentId = _activeRideId.value
        viewModelScope.launch {
            val t = _telemetry.value
            if (currentId == null) {
                val (newId, _) = repo.getOrStartActiveRide("Ride ${java.text.SimpleDateFormat("dd MMM HH:mm", Locale.US).format(java.util.Date())}")
                _activeRideId.value = newId
                rideStartCoveredKm = t.coveredKm
                maxSpeedDuringRide = t.speedKmh
                speedSumKmh = 0.0
                speedSampleCount = 0L
                maxLeanDuringRide = 0f
                sessionStartMs = System.currentTimeMillis()
                resetAutoPauseState()
                showAlert("RECORDING RIDE", "10s batched GPS tracking active", AlertSeverity.SUCCESS)
            } else {
                val distM = ((t.coveredKm - rideStartCoveredKm).coerceAtLeast(0.0)) * 1000.0
                val file = repo.finishRide(currentId, distM, maxSpeedDuringRide, t.latitude, t.longitude)
                _activeRideId.value = null
                resetAutoPauseState()
                showAlert(
                    "RIDE SAVED",
                    if (file != null) "Saved & exported ${file.name}" else "Saved to Room & parking pin set",
                    AlertSeverity.SUCCESS
                )
            }
        }
    }

    fun exportRideGpx(context: Context, ride: RideEntity) {
        viewModelScope.launch {
            val activeBike = bikes.value.firstOrNull { it.id == prefs.value.activeBikeId } ?: bikes.value.firstOrNull()
            val bikeLabel = activeBike?.let { "${it.name} (${it.plate})" }
            val file = repo.exportRideToGpx(ride, bikeLabel)
            if (file != null) {
                val shared = com.redline.os.feature.navigation.GpxExporter.shareGpxFile(context, file, ride.title)
                showAlert(
                    if (shared) "SHARING GPX" else "GPX EXPORTED",
                    file.name,
                    AlertSeverity.SUCCESS
                )
            } else {
                showAlert("NO GPS TRACK", "Need at least 2 TrackPoints to export GPX", AlertSeverity.WARNING)
            }
        }
    }

    fun shareRideCard(
        context: Context,
        ride: RideEntity,
        format: com.redline.os.feature.garage.RideCardFormat = com.redline.os.feature.garage.RideCardFormat.STORY_9_16,
    ) {
        viewModelScope.launch {
            val points = repo.getTrackPoints(ride.id)
            val activeBike = bikes.value.firstOrNull { it.id == prefs.value.activeBikeId } ?: bikes.value.firstOrNull()
            val bikeLabel = activeBike?.let { "${it.name} • ${it.plate}" } ?: "RedLine OS"
            val elapsedSec = when {
                ride.durationMovingMs > 0L -> ride.durationMovingMs / 1000L
                ride.endedAt != null -> ((ride.endedAt - ride.startedAt) / 1000L).coerceAtLeast(0L)
                points.size >= 2 -> ((points.last().timestamp - points.first().timestamp) / 1000L).coerceAtLeast(0L)
                else -> 0L
            }
            val avgSpeedKmh = when {
                points.isNotEmpty() -> (points.sumOf { it.speedKmh.toDouble() } / points.size).toFloat()
                elapsedSec > 0L -> ((ride.distanceMeters / 1000.0) / (elapsedSec / 3600.0)).toFloat()
                else -> 0f
            }
            var climbM = 0f
            var peakAltM = 0f
            for (i in points.indices) {
                val alt = points[i].altitudeM
                if (alt > peakAltM) peakAltM = alt
                if (i > 0) {
                    val d = alt - points[i - 1].altitudeM
                    if (d > 1.2f) climbM += d
                }
            }
            val ok = RideSummaryCardExporter.shareRideCard(
                context = context,
                summary = com.redline.os.feature.garage.RideShareSummary(
                    title = ride.title,
                    bikeName = bikeLabel,
                    distanceKm = ride.distanceMeters / 1000.0,
                    maxSpeedKmh = ride.maxSpeedKmh,
                    avgSpeedKmh = avgSpeedKmh,
                    elapsedSec = elapsedSec,
                    climbM = climbM,
                    peakAltM = peakAltM,
                    riderName = iceCard.value.riderName,
                    startedAtMs = ride.startedAt,
                    routePoints = points.map { it.lat to it.lng },
                    format = format,
                    accentHex = prefs.value.brandAccent.hex,
                    horizonBlueprintStyle = prefs.value.horizonHudEnabled,
                ),
            )
            if (ok) {
                showAlert("${format.label.uppercase()} READY", "Share to WhatsApp / Instagram", AlertSeverity.SUCCESS)
            } else {
                showAlert("SHARE FAILED", "Could not render ride summary card", AlertSeverity.DANGER)
            }
        }
    }

    fun exportRidePdfReport(context: Context, ride: RideEntity) {
        viewModelScope.launch {
            val points = repo.getTrackPoints(ride.id)
            val activeBike = bikes.value.firstOrNull { it.id == prefs.value.activeBikeId } ?: bikes.value.firstOrNull()
            val bikeLabel = activeBike?.let { "${it.name} • ${it.plate}" } ?: "RedLine OS"
            val elapsedSec = when {
                ride.durationMovingMs > 0L -> ride.durationMovingMs / 1000L
                ride.endedAt != null -> ((ride.endedAt - ride.startedAt) / 1000L).coerceAtLeast(0L)
                points.size >= 2 -> ((points.last().timestamp - points.first().timestamp) / 1000L).coerceAtLeast(0L)
                else -> 0L
            }
            val avgSpeedKmh = when {
                points.isNotEmpty() -> (points.sumOf { it.speedKmh.toDouble() } / points.size).toFloat()
                elapsedSec > 0L -> ((ride.distanceMeters / 1000.0) / (elapsedSec / 3600.0)).toFloat()
                else -> 0f
            }
            var climbM = 0f
            var peakAltM = 0f
            for (i in points.indices) {
                val alt = points[i].altitudeM
                if (alt > peakAltM) peakAltM = alt
                if (i > 0) {
                    val d = alt - points[i - 1].altitudeM
                    if (d > 1.2f) climbM += d
                }
            }
            val ok = RideSummaryCardExporter.shareRidePdfReport(
                context = context,
                summary = com.redline.os.feature.garage.RideShareSummary(
                    title = ride.title,
                    bikeName = bikeLabel,
                    distanceKm = ride.distanceMeters / 1000.0,
                    maxSpeedKmh = ride.maxSpeedKmh,
                    avgSpeedKmh = avgSpeedKmh,
                    elapsedSec = elapsedSec,
                    climbM = climbM,
                    peakAltM = peakAltM,
                    riderName = iceCard.value.riderName,
                    startedAtMs = ride.startedAt,
                    routePoints = points.map { it.lat to it.lng },
                    format = com.redline.os.feature.garage.RideCardFormat.LANDSCAPE_16_9,
                    accentHex = prefs.value.brandAccent.hex,
                    horizonBlueprintStyle = prefs.value.horizonHudEnabled,
                ),
            )
            if (ok) {
                showAlert("PDF REPORT READY", "Share or save ride debrief PDF", AlertSeverity.SUCCESS)
            } else {
                showAlert("PDF FAILED", "Could not generate ride PDF", AlertSeverity.DANGER)
            }
        }
    }

    fun selectBike(bikeId: Long) = viewModelScope.launch {
        prefsRepo.setActiveBikeId(bikeId)
        val bike = bikes.value.firstOrNull { it.id == bikeId }
        if (bike != null) {
            showAlert("ACTIVE BIKE", "${bike.name} • ${bike.plate}", AlertSeverity.INFO)
        }
    }

    fun markServiceDone(item: ServiceItemEntity, odoKm: Int) = viewModelScope.launch {
        repo.markServiceDone(item, odoKm)
        showAlert("SERVICE UPDATED", "${item.name} reset at $odoKm km", AlertSeverity.SUCCESS)
    }

    fun logFuel(liters: Float, cost: Float) = viewModelScope.launch {
        val activeBike = bikes.value.firstOrNull { it.id == prefs.value.activeBikeId } ?: bikes.value.firstOrNull()
        val prevOdo = fuelLogs.value.firstOrNull()?.odometerKm ?: (activeBike?.odometerKm ?: 0.0)
        val currentOdo = (activeBike?.odometerKm ?: 0.0) + _telemetry.value.coveredKm
        repo.logFuel(currentOdo, liters, cost, prevOdo)
        showAlert("FUEL LOGGED", String.format(Locale.US, "%.1fL • ₹%.0f saved to Room", liters, cost), AlertSeverity.SUCCESS)
    }

    fun saveIceCard(card: IceCardEntity) = viewModelScope.launch {
        repo.saveIceCard(card)
        showAlert("ICE UPDATED", "Crash SOS medical card saved", AlertSeverity.SUCCESS)
    }

    fun updateTelemetry(state: CockpitTelemetryState) {
        val p = prefs.value
        val isOver = p.overspeedLimitKmh > 0 && state.gpsLocked && state.speedKmh > p.overspeedLimitKmh
        if (isOver) {
            ttsEngine.playOverspeedShiftChime()
            val nowMs = System.currentTimeMillis()
            val shouldSpeakRoast = !wasOverspeed || (nowMs - lastOverspeedRoastAtMs >= 12_000L)
            if (shouldSpeakRoast) {
                val roastLine = com.redline.os.core.audio.OverspeedRoastHelper.nextLine(
                    roastEnabled = p.overspeedRoastEnabled,
                    modeRaw = p.overspeedRoastMode,
                )
                _lastOverspeedRoastLine.value = roastLine
                lastOverspeedRoastAtMs = nowMs
                ttsEngine.speakTurn(roastLine, p.navVoiceMuted, urgent = true)
                showAlert("OVERSPEED LIMIT", roastLine, AlertSeverity.DANGER)
            }
        } else if (wasOverspeed) {
            ttsEngine.resetOverspeedCooldown()
        }
        wasOverspeed = isOver

        // Check city boundary crossing every >=90s & >=1.5km move while GPS locked
        maybeCheckCityBoundary(state)
        maybeCheckRoadSpeedLimit(state, p)
        maybeSyncAutoDaylight(state, p)

        val nowTickMs = System.currentTimeMillis()
        // Auto-Pause Ride Recording at traffic lights / fuel stops (<3 km/h for 10s; auto-resume >=5 km/h)
        if (p.autoPauseRideEnabled && _activeRideId.value != null && state.gpsLocked) {
            if (state.speedKmh < 3f) {
                if (stoppedSinceMs == 0L) stoppedSinceMs = nowTickMs
                if (!rideAutoPaused && nowTickMs - stoppedSinceMs >= 10_000L) {
                    rideAutoPaused = true
                    pauseStartedAtMs = nowTickMs
                    showAlert("RIDE AUTO-PAUSED", "Stopped — resumes when you roll", AlertSeverity.INFO)
                }
            } else {
                stoppedSinceMs = 0L
                if (rideAutoPaused && state.speedKmh >= 5f) {
                    totalPausedMs += (nowTickMs - pauseStartedAtMs).coerceAtLeast(0L)
                    rideAutoPaused = false
                    pauseStartedAtMs = 0L
                    showAlert("RIDE RESUMED", "Rolling again — stats live", AlertSeverity.SUCCESS)
                }
            }
        } else if (rideAutoPaused) {
            totalPausedMs += (nowTickMs - pauseStartedAtMs).coerceAtLeast(0L)
            rideAutoPaused = false
            pauseStartedAtMs = 0L
            stoppedSinceMs = 0L
        }

        if (state.speedKmh > 12f) preImpactSpeedKmh = state.speedKmh
        if (state.speedKmh > maxSpeedDuringRide) maxSpeedDuringRide = state.speedKmh
        if (!rideAutoPaused && state.speedKmh > 2f) {
            speedSumKmh += state.speedKmh
            speedSampleCount++
        }
        val absLean = kotlin.math.abs(_telemetry.value.leanDeg)
        if (absLean > maxLeanDuringRide) maxLeanDuringRide = absLean
        val avgSpd = if (speedSampleCount > 0L) (speedSumKmh / speedSampleCount).toFloat() else 0f
        val pausedLiveMs = totalPausedMs + if (rideAutoPaused && pauseStartedAtMs > 0L) (nowTickMs - pauseStartedAtMs) else 0L
        _liveRideStats.value = LiveRideStats(
            elapsedSec = ((nowTickMs - sessionStartMs - pausedLiveMs) / 1000L).coerceAtLeast(0L),
            maxSpeedKmh = maxSpeedDuringRide,
            avgSpeedKmh = avgSpd,
            maxLeanDeg = maxLeanDuringRide,
            isAutoPaused = rideAutoPaused,
        )

        // Optional OBD-II telemetry simulation synced with speed when enabled
        obdManager.setSimulated(p.obdSyncEnabled, state.speedKmh)

        // Speed-adaptive media volume (>80 boost, <5 traffic-stop -30% dip)
        audioFocusManager.applySpeedAdaptiveVolume(p.speedAdaptiveVolEnabled, state.speedKmh)

        // Offline OSM Speed Camera, Toll Plaza & Speed Breaker proximity warnings
        if (p.roadAlertsEnabled && state.gpsLocked) {
            val nodes = _roadAlertNodes.value
            val hit = roadAlertRepo.checkProximity(state.latitude, state.longitude, nodes)
            if (hit != null) {
                val distRounded = ((hit.distanceMeters / 10.0).toInt() * 10).coerceAtLeast(20)
                val (title, severity, spoken) = when (hit.node.kind) {
                    RoadAlertKind.SPEED_CAMERA -> Triple(
                        "SPEED CAMERA",
                        AlertSeverity.DANGER,
                        "Speed camera in $distRounded meters",
                    )
                    RoadAlertKind.TOLL_PLAZA -> Triple(
                        "TOLL PLAZA",
                        AlertSeverity.WARNING,
                        "Toll plaza ahead in $distRounded meters",
                    )
                    RoadAlertKind.SPEED_BREAKER -> Triple(
                        "SPEED BREAKER",
                        AlertSeverity.WARNING,
                        "Speed breaker ahead in $distRounded meters",
                    )
                }
                showAlert(title, "${hit.node.name} in ~${distRounded}m", severity)
                ttsEngine.speakTurn(
                    spoken,
                    p.navVoiceMuted,
                    urgent = hit.isUrgent,
                    priority = if (hit.isUrgent) com.redline.os.core.audio.VoicePriority.CRITICAL else com.redline.os.core.audio.VoicePriority.HIGH,
                )
            }
        }

        // Geometric Sharp Curve & Hairpin Alerts along active route polyline
        val activeRte = _activeRoute.value
        if (activeRte != null && state.gpsLocked && state.speedKmh >= 18f) {
            val curve = com.redline.os.feature.navigation.CurveWarningHelper.detectAhead(
                coords = activeRte.coordinates,
                progressIndex = _routeProgressIndex.value,
            )
            if (curve != null) {
                val nowCurveMs = System.currentTimeMillis()
                val sameCurve = kotlin.math.abs(curve.routeIndex - lastCurveWarnedIndex) <= 3
                if (!sameCurve || nowCurveMs - lastCurveWarnedMs >= 45_000L) {
                    lastCurveWarnedIndex = curve.routeIndex
                    lastCurveWarnedMs = nowCurveMs
                    val isHairpin = curve.severity == com.redline.os.feature.navigation.CurveSeverity.HAIRPIN
                    val distRounded = ((curve.distanceMeters / 10.0).toInt() * 10).coerceAtLeast(30)
                    showAlert(
                        curve.badgeTitle(),
                        "In ~${distRounded}m • Slow down (${curve.deflectionDeg.toInt()}°)",
                        if (isHairpin) AlertSeverity.DANGER else AlertSeverity.WARNING,
                    )
                    ttsEngine.speakTurn(
                        curve.spokenMessage(),
                        p.navVoiceMuted,
                        urgent = isHairpin,
                        priority = if (isHairpin) com.redline.os.core.audio.VoicePriority.CRITICAL else com.redline.os.core.audio.VoicePriority.HIGH,
                    )
                }
            }
        }

        // Periodically refresh route weather corridor every 12 minutes on long active rides
        if (activeRte != null && state.gpsLocked) {
            val nowWxMs = System.currentTimeMillis()
            if (lastRouteWeatherCheckMs == 0L) lastRouteWeatherCheckMs = nowWxMs
            if (nowWxMs - lastRouteWeatherCheckMs >= 12 * 60_000L) {
                lastRouteWeatherCheckMs = nowWxMs
                viewModelScope.launch {
                    val wxAlert = weatherRepo.fetchRouteWeatherAlert(activeRte.coordinates)
                    if (wxAlert != null && wxAlert.title != _routeWeatherAlert.value?.title) {
                        _routeWeatherAlert.value = wxAlert
                        showAlert(wxAlert.title, wxAlert.detail, AlertSeverity.WARNING)
                        ttsEngine.speakTurn(
                            "Weather update: ${wxAlert.detail}",
                            prefs.value.navVoiceMuted,
                            urgent = false,
                            priority = com.redline.os.core.audio.VoicePriority.LOW,
                        )
                    }
                }
            }
        } else {
            lastRouteWeatherCheckMs = 0L
        }

        // Smart Mood transition (>70 km/h Highway cue)
        if (p.smartMoodEnabled) {
            val isHighway = state.speedKmh > 70f
            if (isHighway != lastMoodHighway) {
                lastMoodHighway = isHighway
                showAlert(
                    "SMART MOOD",
                    if (isHighway) "Highway mode (>70 km/h)" else "City Cruise mode (<70 km/h)",
                    AlertSeverity.INFO
                )
            }
        }

        // Sync rich configurable telemetry snapshot to Watch BLE GATT / WearOS bridge only when values change
        val hudSpeed = state.speedKmh.toInt()
        val hudTurn = _telemetry.value.nextTurnText
        val hudEta = _telemetry.value.etaText
        val hudLeft = _telemetry.value.distLeftKm
        val hudVibe = isOver && p.watchOverspeedVibe
        val mediaNow = mediaState.value
        val hudKey = "$hudSpeed|${p.overspeedLimitKmh}|$hudTurn|$hudEta|${hudLeft.toInt()}|$hudVibe|${mediaNow.title}|${mediaNow.isPlaying}|${p.watchShowSpeed}${p.watchShowTurn}${p.watchShowEta}${p.watchShowMedia}"
        if (hudKey != lastWatchHudKey) {
            lastWatchHudKey = hudKey
            watchBridge.sendHudSnapshot(
                speedKmh = hudSpeed,
                speedLimitKmh = p.overspeedLimitKmh,
                turnText = hudTurn,
                etaText = hudEta,
                distLeftKm = hudLeft,
                overspeedBuzz = hudVibe,
                mediaTitle = mediaNow.title,
                isPlaying = mediaNow.isPlaying,
                showSpeed = p.watchShowSpeed,
                showTurn = p.watchShowTurn,
                showEta = p.watchShowEta,
                showMedia = p.watchShowMedia
            )
        }

        // Adaptive high-precision TrackPoint recording:
        // every 2.5s while moving, or on >=12° corner turn (min 1s gap), or 10s heartbeat when parked
        val rideId = _activeRideId.value
        if (rideId != null && state.gpsLocked) {
            val nowMs = System.currentTimeMillis()
            // Highway Milestone Callouts every 25 km
            val rideKmNow = (state.coveredKm - rideStartCoveredKm).coerceAtLeast(0.0)
            val milestoneBucket = (rideKmNow / 25.0).toInt()
            if (milestoneBucket > lastMilestoneKmBucket && milestoneBucket >= 1) {
                lastMilestoneKmBucket = milestoneBucket
                val kmMark = milestoneBucket * 25
                showAlert("MILESTONE • $kmMark KM", "Smooth riding — stay sharp & hydrated!", AlertSeverity.SUCCESS)
                ttsEngine.speakTurn("$kmMark kilometer milestone reached. Ride safe.", p.navVoiceMuted, urgent = false)
            }
            if (nowMs - lastSampleGraphMs >= 2_000L) {
                lastSampleGraphMs = nowMs
                if (!lastRideAltitudeM.isNaN()) {
                    val altDelta = state.altitudeM - lastRideAltitudeM
                    if (altDelta > 1.5f) rideElevationGainM += altDelta
                }
                lastRideAltitudeM = state.altitudeM.toFloat()
                synchronized(rideRoutePts) {
                    if (rideRoutePts.size >= 120) {
                        val thinned = rideRoutePts.filterIndexed { idx, _ -> idx % 2 == 0 }
                        rideRoutePts.clear()
                        rideRoutePts.addAll(thinned)
                    }
                    rideRoutePts.add(state.latitude to state.longitude)
                }
                synchronized(rideSpeedSamples) {
                    if (rideSpeedSamples.size >= 96) {
                        // Compact down by half so graph always keeps the whole ride cleanly
                        val keepSpd = rideSpeedSamples.filterIndexed { idx, _ -> idx % 2 == 0 }
                        val keepLean = rideLeanSamples.filterIndexed { idx, _ -> idx % 2 == 0 }
                        rideSpeedSamples.clear(); rideSpeedSamples.addAll(keepSpd)
                        rideLeanSamples.clear(); rideLeanSamples.addAll(keepLean)
                    }
                    rideSpeedSamples.add(state.speedKmh)
                    rideLeanSamples.add(_telemetry.value.leanDeg)
                }
            }
            val elapsed = nowMs - lastTrackPointMs
            val bearingDelta = if (lastTrackBearingDeg >= 0f) {
                val raw = kotlin.math.abs(state.bearingDeg - lastTrackBearingDeg)
                if (raw > 180f) 360f - raw else raw
            } else 180f
            val shouldRecord = when {
                lastTrackPointMs == 0L -> true
                state.speedKmh > 2f && bearingDelta >= 12f && elapsed >= 1_000L -> true
                state.speedKmh > 2f && elapsed >= 2_500L -> true
                elapsed >= 10_000L -> true
                else -> false
            }
            if (shouldRecord) {
                lastTrackPointMs = nowMs
                lastTrackBearingDeg = state.bearingDeg
                viewModelScope.launch {
                    repo.bufferTrackPoint(rideId, state.latitude, state.longitude, state.altitudeM, state.speedKmh, _telemetry.value.leanDeg)
                }
            }
        }

        if (lastCellularState && !state.hasCellular) {
            showAlert("OFFLINE MODE", "No cellular signal — cached GPS active", AlertSeverity.WARNING)
        } else if (!lastCellularState && state.hasCellular) {
            showAlert("BACK ONLINE", "Cellular signal restored", AlertSeverity.SUCCESS)
        }
        lastCellularState = state.hasCellular

        // Real GPS-driven turn-by-turn progression using actual maneuver coordinates (accurate meter countdown!)
        val route = _activeRoute.value
        var turnDistText = _telemetry.value.nextTurnText
        var turnStreetText = _telemetry.value.nextTurnStreet
        var distLeftKm = _telemetry.value.distLeftKm
        if (route != null && route.coordinates.size >= 2) {
            val riderPt = GeoPoint(state.latitude, state.longitude)
            val nearIdx = findNearestRouteIndex(route.coordinates, riderPt)
            if (nearIdx > _routeProgressIndex.value) _routeProgressIndex.value = nearIdx
            val remainKm = computeRemainingKm(route.coordinates, _routeProgressIndex.value)
            distLeftKm = remainKm

            // Auto-end navigation once the rider arrives within 45m of the destination
            val destPt = activeDestinationPoint ?: route.coordinates.last()
            val distToDestM = haversineKm(riderPt, destPt) * 1000.0
            val startedProgress = _routeProgressIndex.value > 0 ||
                (System.currentTimeMillis() - routeStartedAtMs > 8_000L)
            if (!routeArrivalHandled && startedProgress && distToDestM <= 45.0) {
                routeArrivalHandled = true
                handleDestinationReached(route.destinationLabel)
                return
            }

            // Fast Automatic Off-Route Re-Routing:
            // Triggers in ~1-2 GPS ticks (>45m moving or >95m stationary), or instantly on >1.8x deviation.
            val nowMs = System.currentTimeMillis()
            val offRouteM = distanceToRouteMeters(route.coordinates, riderPt, nearIdx)
            val isOffThreshold = if (state.speedKmh > 6f) 45.0 else 95.0
            val cooldownOk = (nowMs - routeStartedAtMs > 4_000L) && (nowMs - lastRerouteAtMs > 5_000L)
            if (state.gpsLocked && !isRerouting && cooldownOk && distToDestM > 60.0 && offRouteM > isOffThreshold) {
                offRouteFixCount++
                val instantOff = offRouteM > isOffThreshold * 1.8
                if (instantOff || offRouteFixCount >= 2) {
                    offRouteFixCount = 0
                    triggerAutoReroute(riderPt, destPt, activeDestinationLabel.ifBlank { route.destinationLabel })
                }
            } else if (offRouteM <= isOffThreshold * 0.72) {
                offRouteFixCount = 0
            }

            if (route.steps.isNotEmpty()) {
                val hasCoords = route.steps.any { it.maneuverPoint != null }
                val stepIdx = if (hasCoords) {
                    var idx = currentStepIndex.coerceIn(0, route.steps.lastIndex)
                    // Advance past any step whose maneuver point we just crossed (< 35m)
                    while (idx < route.steps.lastIndex) {
                        val mp = route.steps[idx].maneuverPoint
                        if (mp != null && haversineKm(riderPt, mp) * 1000.0 <= 35.0) {
                            idx++
                        } else break
                    }
                    // Also pick the real upcoming step after index 0 ("depart")
                    if (idx == 0 && route.steps.size > 1 && route.steps[0].maneuverType == "depart") {
                        idx = 1
                    }
                    idx
                } else {
                    val frac = _routeProgressIndex.value.toFloat() / route.coordinates.lastIndex.coerceAtLeast(1)
                    (frac * route.steps.lastIndex).toInt().coerceIn(currentStepIndex, route.steps.lastIndex)
                }
                currentStepIndex = stepIdx
                val step = route.steps[stepIdx]
                val realDistM = step.maneuverPoint?.let { haversineKm(riderPt, it) * 1000.0 }
                    ?: (remainKm * 1000.0)
                val displayDistM = realDistM.coerceAtLeast(0.0)
                turnDistText = if (displayDistM >= 1000.0) {
                    String.format(Locale.US, "%.1f km", displayDistM / 1000.0)
                } else {
                    "${displayDistM.toInt().coerceAtLeast(10)} m"
                }
                turnStreetText = step.instruction
                if (displayDistM in 280.0..380.0 && spoke350mForStep != stepIdx) {
                    spoke350mForStep = stepIdx
                    ttsEngine.speakTurn("In 350 meters, ${step.instruction}", p.navVoiceMuted, urgent = false, priority = com.redline.os.core.audio.VoicePriority.NORMAL)
                } else if (displayDistM in 40.0..120.0 && spoke100mForStep != stepIdx) {
                    spoke100mForStep = stepIdx
                    ttsEngine.speakTurn("In 100 meters, ${step.instruction}", p.navVoiceMuted, urgent = true, priority = com.redline.os.core.audio.VoicePriority.CRITICAL)
                }
            }
        }

        val smoothed = gpsFilter.update(
            lat = state.latitude,
            lng = state.longitude,
            speedKmh = state.speedKmh,
            bearingDeg = state.bearingDeg,
            gpsLocked = state.gpsLocked,
        )
        // Periodic calm 15-min voice ETA reminder during active routes
        if (route != null && state.gpsLocked) {
            val nowMsEta = System.currentTimeMillis()
            if (lastEtaVoiceUpdateMs == 0L) lastEtaVoiceUpdateMs = nowMsEta
            if (nowMsEta - lastEtaVoiceUpdateMs >= 15 * 60_000L) {
                lastEtaVoiceUpdateMs = nowMsEta
                val delayBit = if (route.trafficDelayMinutes >= 3) ", plus ${route.trafficDelayMinutes} min traffic" else ""
                ttsEngine.speakTurn(
                    "ETA update: ${String.format(Locale.US, "%.1f", distLeftKm)} km left$delayBit.",
                    p.navVoiceMuted,
                    urgent = false,
                )
            }
        } else {
            lastEtaVoiceUpdateMs = 0L
        }

        _telemetry.update { prev ->
            state.copy(
                latitude = smoothed.lat,
                longitude = smoothed.lng,
                speedKmh = smoothed.speedKmh,
                bearingDeg = smoothed.bearingDeg,
                leanDeg = prev.leanDeg,
                peakLeanLeftDeg = prev.peakLeanLeftDeg,
                peakLeanRightDeg = prev.peakLeanRightDeg,
                weatherText = prev.weatherText,
                isRouteActive = route != null,
                nextTurnText = turnDistText,
                nextTurnStreet = turnStreetText,
                etaText = prev.etaText,
                trafficDelayMin = route?.trafficDelayMinutes ?: 0,
                distLeftKm = distLeftKm,
                nextFuelKm = if (route != null) (distLeftKm * 0.42).coerceAtMost(distLeftKm) else 0.0,
                nextHotelKm = if (route != null) (distLeftKm * 0.65).coerceAtMost(distLeftKm) else 0.0
            )
        }
    }

    private fun computeRemainingKm(coords: List<GeoPoint>, fromIdx: Int): Double {
        var total = 0.0
        for (i in (fromIdx + 1) until coords.size) {
            total += haversineKm(coords[i - 1], coords[i])
        }
        return total
    }

    /**
     * Computes true shortest perpendicular distance (in meters) from [point] to the
     * nearest route segment around [hintIdx], avoiding false vertex-only errors on long roads.
     */
    private fun distanceToRouteMeters(coords: List<GeoPoint>, point: GeoPoint, hintIdx: Int): Double {
        if (coords.size < 2) return Double.MAX_VALUE
        val start = (hintIdx - 12).coerceAtLeast(0)
        val end = (hintIdx + 12).coerceAtMost(coords.lastIndex - 1)
        var minDist = Double.MAX_VALUE
        for (i in start..end) {
            val d = pointToSegmentMeters(point, coords[i], coords[i + 1])
            if (d < minDist) minDist = d
        }
        return minDist
    }

    private fun pointToSegmentMeters(p: GeoPoint, a: GeoPoint, b: GeoPoint): Double {
        val latScale = 111_320.0
        val lngScale = 111_320.0 * cos(Math.toRadians(p.lat))
        val ax = (a.lng - p.lng) * lngScale
        val ay = (a.lat - p.lat) * latScale
        val bx = (b.lng - p.lng) * lngScale
        val by = (b.lat - p.lat) * latScale
        val abx = bx - ax
        val aby = by - ay
        val lenSq = abx * abx + aby * aby
        if (lenSq < 1e-6) return sqrt(ax * ax + ay * ay)
        val t = (-(ax * abx + ay * aby) / lenSq).coerceIn(0.0, 1.0)
        val cx = ax + t * abx
        val cy = ay + t * aby
        return sqrt(cx * cx + cy * cy)
    }

    private fun triggerAutoReroute(origin: GeoPoint, dest: GeoPoint, label: String) {
        isRerouting = true
        lastRerouteAtMs = System.currentTimeMillis()
        rerouteJob?.cancel()
        showAlert("REROUTING", "Off path — recalculating route...", AlertSeverity.WARNING)
        ttsEngine.speakTurn("Off route. Rerouting.", prefs.value.navVoiceMuted, urgent = false)
        rerouteJob = viewModelScope.launch {
            val newRoute = runCatching {
                osrmRepo.fetchRoute(origin, dest, label, _routeProfile.value, currentAvoidOptions())
            }.getOrNull()
            isRerouting = false
            if (newRoute != null && _activeRoute.value != null) {
                applyActiveRoute(newRoute, announcementPrefix = "New route ready.")
                showAlert(
                    "NEW ROUTE LOCKED",
                    String.format(Locale.US, "%.1f km • ETA %dh %02dm", newRoute.distanceKm, newRoute.durationMinutes / 60, newRoute.durationMinutes % 60),
                    AlertSeverity.SUCCESS
                )
            }
        }
    }

    private fun haversineKm(a: GeoPoint, b: GeoPoint): Double {
        val r = 6371.0
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLon = Math.toRadians(b.lng - a.lng)
        val h = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) *
            sin(dLon / 2) * sin(dLon / 2)
        return r * 2 * atan2(sqrt(h), sqrt(1 - h))
    }

    fun refreshOriginAndWeather() {
        gpsFilter.forceSnapNext()
        val pt = GeoPoint(_telemetry.value.latitude, _telemetry.value.longitude)
        viewModelScope.launch {
            val city = geocodingRepo.reverseGeocodeCity(pt)
            val latS = String.format(Locale.US, "%.4f°%s", kotlin.math.abs(pt.lat), if (pt.lat >= 0) "N" else "S")
            val lngS = String.format(Locale.US, "%.4f°%s", kotlin.math.abs(pt.lng), if (pt.lng >= 0) "E" else "W")
            _originLabel.value = if (!city.isNullOrBlank()) "$city • $latS, $lngS" else "GPS • $latS, $lngS"
        }
        refreshWeather()
    }

    private fun maybeCheckCityBoundary(state: CockpitTelemetryState) {
        if (!state.gpsLocked) return
        val now = System.currentTimeMillis()
        if (now - lastCityCheckMs < 90_000L) return
        val cur = GeoPoint(state.latitude, state.longitude)
        val prevPt = lastCityCheckPoint
        if (prevPt != null && haversineKm(prevPt, cur) < 1.5) return
        lastCityCheckMs = now
        lastCityCheckPoint = cur

        viewModelScope.launch {
            val detected = geocodingRepo.reverseGeocodeCity(cur)?.trim()
            val prevCity = lastKnownCity
            if (prevCity == null) {
                lastKnownCity = detected
                return@launch
            }
            if (detected.isNullOrBlank() && prevCity.isNotBlank()) {
                // Exited city limits into highway zone
                announceCityExit(prevCity)
                lastKnownCity = ""
            } else if (!detected.isNullOrBlank() && !detected.equals(prevCity, ignoreCase = true)) {
                announceCityEntry(detected)
                lastKnownCity = detected
            }
        }
    }

    private fun announceCityExit(cityName: String) {
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        val isNight = hour !in 6..17
        val safetyTip = if (isNight) {
            "Check visor, fuel, stay hydrated & use headlamp safely"
        } else {
            "Check visor, fuel & stay hydrated for highway ride"
        }
        val autoUpdate = prefs.value.autoSpeedLimitEnabled
        ttsEngine.playCityBorderChime()
        if (autoUpdate) {
            viewModelScope.launch { prefsRepo.setOverspeedLimit(80) }
            ttsEngine.speakTurn(
                "Leaving $cityName. Highway mode active. Speed limit automatically updated to 80 km per hour. $safetyTip.",
                prefs.value.navVoiceMuted,
                urgent = false
            )
            showAlert("SPEED LIMIT • 80 KM/H", "Leaving $cityName — highway mode auto-updated", AlertSeverity.WARNING)
            _cityZonePrompt.value = null
        } else {
            ttsEngine.speakTurn(
                "Leaving $cityName. Highway mode active. $safetyTip.",
                prefs.value.navVoiceMuted,
                urgent = false
            )
            _cityZonePrompt.value = CityZonePrompt(
                isExitingCity = true,
                cityName = cityName,
                suggestedLimitKmh = 80,
                safetyTip = safetyTip
            )
        }
    }

    private fun announceCityEntry(cityName: String) {
        val safetyTip = "Slow down to city limit, watch pedestrians & traffic"
        val autoUpdate = prefs.value.autoSpeedLimitEnabled
        ttsEngine.playCityBorderChime()
        if (autoUpdate) {
            viewModelScope.launch { prefsRepo.setOverspeedLimit(50) }
            ttsEngine.speakTurn(
                "Welcome to $cityName. Speed limit automatically updated to 50 km per hour. $safetyTip.",
                prefs.value.navVoiceMuted,
                urgent = false
            )
            showAlert("SPEED LIMIT • 50 KM/H", "$cityName city zone — auto-updated", AlertSeverity.INFO)
            _cityZonePrompt.value = null
        } else {
            ttsEngine.speakTurn(
                "Welcome to $cityName. $safetyTip.",
                prefs.value.navVoiceMuted,
                urgent = false
            )
            _cityZonePrompt.value = CityZonePrompt(
                isExitingCity = false,
                cityName = cityName,
                suggestedLimitKmh = 50,
                safetyTip = safetyTip
            )
        }
    }

    private fun maybeCheckRoadSpeedLimit(state: CockpitTelemetryState, p: UserPrefs) {
        if (!p.autoSpeedLimitEnabled || !state.gpsLocked) return
        val now = System.currentTimeMillis()
        if (now - lastSpeedLimitCheckMs < 35_000L) return
        val cur = GeoPoint(state.latitude, state.longitude)
        val prevPt = lastSpeedLimitPoint
        if (prevPt != null && haversineKm(prevPt, cur) < 0.3) return
        lastSpeedLimitCheckMs = now
        lastSpeedLimitPoint = cur

        viewModelScope.launch {
            val res = roadSpeedLimitRepo.fetchRoadSpeedLimit(cur) ?: return@launch
            if (!prefs.value.autoSpeedLimitEnabled) return@launch
            if (res.limitKmh != prefs.value.overspeedLimitKmh) {
                prefsRepo.setOverspeedLimit(res.limitKmh)
                ttsEngine.speakTurn(
                    "Speed limit updated to ${res.limitKmh} km per hour",
                    prefs.value.navVoiceMuted,
                    urgent = false
                )
                showAlert(
                    "SPEED LIMIT • ${res.limitKmh} KM/H",
                    "${res.roadName} (${res.sourceLabel})",
                    AlertSeverity.INFO
                )
            }
        }
    }

    private fun refreshWeather() {
        val pt = GeoPoint(_telemetry.value.latitude, _telemetry.value.longitude)
        viewModelScope.launch {
            val w = weatherRepo.fetchCurrent(pt) ?: return@launch
            _telemetry.update { it.copy(weatherText = w.toPillText()) }
        }
    }

    fun openRouteLauncher() {
        _routeError.value = null
        _showRouteLauncher.value = true
        refreshOriginAndWeather()
    }

    fun closeRouteLauncher() {
        _routeError.value = null
        _showRouteLauncher.value = false
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
        _routeError.value = null
        selectedDestinationPoint = null
        searchDebounceJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            _suggestions.value = emptyList()
            return
        }
        val low = trimmed.lowercase(Locale.US)
        val looksLikeLink = low.contains("maps.app.goo.gl") ||
            low.contains("goo.gl/maps") ||
            low.contains("g.co/maps") ||
            low.contains("google.com/maps") ||
            low.contains("google.co.in/maps") ||
            low.contains("maps.google.") ||
            low.contains("mappls.com") ||
            low.contains("mmi.in") ||
            low.startsWith("geo:")
        if (looksLikeLink) {
            searchDebounceJob = viewModelScope.launch {
                delay(120L)
                _isRouting.value = true
                val bias = GeoPoint(_telemetry.value.latitude, _telemetry.value.longitude)
                val resolved = geocodingRepo.resolveMapLinkPublic(trimmed, bias)
                _isRouting.value = false
                if (resolved != null) {
                    selectedDestinationPoint = resolved.point
                    selectedDestinationAddress = resolved.displayLabel
                    _suggestions.value = listOf(resolved)
                    _searchQuery.value = resolved.shortName
                    if (_telemetry.value.gpsLocked) {
                        startRoute()
                    } else {
                        showAlert("LINK READY", "Destination loaded: ${resolved.shortName}", AlertSeverity.SUCCESS)
                    }
                } else {
                    _routeError.value = "Could not extract coordinates from Maps link. Check internet or paste lat, lng."
                    _suggestions.value = emptyList()
                }
            }
            return
        }
        searchDebounceJob = viewModelScope.launch {
            delay(360L)
            val bias = GeoPoint(_telemetry.value.latitude, _telemetry.value.longitude)
            _suggestions.value = geocodingRepo.searchPlaces(query, bias)
        }
    }

    fun clearSearchQuery() {
        searchDebounceJob?.cancel()
        _searchQuery.value = ""
        _suggestions.value = emptyList()
        _routeError.value = null
        selectedDestinationPoint = null
        selectedDestinationAddress = ""
    }

    fun selectSuggestion(suggestion: PlaceSuggestion) {
        searchDebounceJob?.cancel()
        _searchQuery.value = suggestion.shortName
        selectedDestinationPoint = suggestion.point
        selectedDestinationAddress = suggestion.displayLabel
        _suggestions.value = emptyList()
        _routeError.value = null
        startRoute()
    }

    fun startRouteFromHistory(entry: RouteHistoryEntity) {
        searchDebounceJob?.cancel()
        _searchQuery.value = entry.label
        selectedDestinationPoint = GeoPoint(entry.destLat, entry.destLng)
        selectedDestinationAddress = entry.displayAddress
        _routeProfile.value = runCatching { RouteProfile.valueOf(entry.profileName) }.getOrDefault(RouteProfile.FASTEST)
        _suggestions.value = emptyList()
        _routeError.value = null
        startRoute()
    }

    fun deleteRouteHistoryItem(placeKey: String) {
        viewModelScope.launch {
            repo.deleteRouteHistory(placeKey)
            showAlert("REMOVED", "Deleted from frequent routes", AlertSeverity.INFO)
        }
    }

    fun clearAllRouteHistory() {
        viewModelScope.launch {
            repo.clearRouteHistory()
            showAlert("HISTORY CLEARED", "Removed saved route history", AlertSeverity.INFO)
        }
    }

    fun selectRouteProfile(profile: RouteProfile) {
        _routeProfile.value = profile
        if (_activeRoute.value != null) startRoute()
    }

    fun startRoute() {
        val query = _searchQuery.value.trim()
        if (query.isEmpty()) {
            _routeError.value = "Enter a destination or import a GPX file."
            return
        }
        searchDebounceJob?.cancel()
        _suggestions.value = emptyList()
        _routeError.value = null
        _isRouting.value = true

        viewModelScope.launch {
            val origin = GeoPoint(_telemetry.value.latitude, _telemetry.value.longitude)
            val resolved = if (selectedDestinationPoint != null) {
                selectedDestinationPoint!! to selectedDestinationAddress.ifBlank { query }
            } else {
                val hit = geocodingRepo.searchPlaces(query, origin).firstOrNull()
                if (hit != null) hit.point to hit.displayLabel else null
            }
            if (resolved == null) {
                _isRouting.value = false
                _routeError.value = "No matching place found for \"$query\". Check spelling or internet."
                return@launch
            }
            val (dest, destAddress) = resolved
            if (haversineKm(origin, dest) * 1000.0 < 25.0) {
                _isRouting.value = false
                _routeError.value = "Destination is right at your current location."
                return@launch
            }
            val result = osrmRepo.fetchRoute(origin, dest, query, _routeProfile.value, currentAvoidOptions())
            _isRouting.value = false
            if (result != null) {
                viewModelScope.launch {
                    repo.recordDestinationVisit(
                        label = query,
                        displayAddress = destAddress,
                        destLat = dest.lat,
                        destLng = dest.lng,
                        profileName = _routeProfile.value.name
                    )
                }
                applyActiveRoute(result, announcementPrefix = "Route ready.")
            } else {
                _routeError.value = "Could not calculate route (Valhalla / OSRM / BRouter). Try again."
            }
        }
    }

    fun loadGpxRoute(route: RouteResult) {
        _routeError.value = null
        _searchQuery.value = route.destinationLabel
        applyActiveRoute(route, announcementPrefix = "GPX route loaded.")
    }

    fun reportRouteError(message: String) {
        _routeError.value = message
    }

    /** Resolves an incoming Google Maps, Mappls, mmi.in, WhatsApp, or geo: link and starts navigation. */
    fun handleIncomingMapLink(rawText: String) {
        val text = rawText.trim().take(1024)
        if (text.isBlank()) return
        viewModelScope.launch {
            showAlert("OPENING LINK", "Resolving shared map location...", AlertSeverity.INFO)
            val origin = GeoPoint(_telemetry.value.latitude, _telemetry.value.longitude)
            val resolved = geocodingRepo.resolveMapLinkPublic(text, origin)
            if (resolved == null) {
                _searchQuery.value = text.take(120)
                _showRouteLauncher.value = true
                _routeError.value = "Could not extract location from link. Try searching by name."
                showAlert("LINK FAILED", "Could not read coordinates from link", AlertSeverity.WARNING)
                return@launch
            }
            _searchQuery.value = resolved.shortName
            selectedDestinationPoint = resolved.point
            selectedDestinationAddress = resolved.displayLabel
            _suggestions.value = emptyList()
            _routeError.value = null
            if (!_telemetry.value.gpsLocked) {
                _showRouteLauncher.value = true
                showAlert("WAIT FOR GPS", "Destination loaded: ${resolved.shortName}", AlertSeverity.WARNING)
                return@launch
            }
            startRoute()
        }
    }

    private fun applyActiveRoute(result: RouteResult, announcementPrefix: String) {
        _activeRoute.value = result
        _routeProgressIndex.value = 0
        activeDestinationPoint = result.coordinates.lastOrNull()
        activeDestinationLabel = result.destinationLabel
        offRouteFixCount = 0
        isRerouting = false
        val startStepIdx = if (result.steps.size > 1 && result.steps[0].maneuverType == "depart") 1 else 0
        currentStepIndex = startStepIdx
        spoke350mForStep = -1
        spoke100mForStep = -1
        routeArrivalHandled = false
        routeStartedAtMs = System.currentTimeMillis()
        _showRouteLauncher.value = false
        val firstStep = result.steps.getOrNull(startStepIdx) ?: result.steps.firstOrNull()
        val origin = GeoPoint(_telemetry.value.latitude, _telemetry.value.longitude)
        val firstDistM = firstStep?.maneuverPoint?.let { haversineKm(origin, it) * 1000.0 }
            ?: firstStep?.distanceMeters
            ?: (result.distanceKm * 1000.0)
        val turnDist = if (firstDistM >= 1000.0) {
            String.format(Locale.US, "%.1f km", firstDistM / 1000.0)
        } else {
            "${firstDistM.toInt().coerceAtLeast(20)} m"
        }
        val turnText = firstStep?.instruction ?: result.destinationLabel
        val etaStr = "${result.durationMinutes / 60}h ${result.durationMinutes % 60}m"
        _telemetry.update {
            it.copy(
                isRouteActive = true,
                distLeftKm = result.distanceKm,
                nextFuelKm = (result.distanceKm * 0.42).coerceAtMost(result.distanceKm),
                nextHotelKm = (result.distanceKm * 0.65).coerceAtMost(result.distanceKm),
                nextTurnText = turnDist,
                nextTurnStreet = turnText,
                etaText = etaStr,
                trafficDelayMin = result.trafficDelayMinutes,
            )
        }
        // Auto-start ride recording whenever a new navigation route begins
        val willAutoRecord = _activeRideId.value == null
        if (willAutoRecord) {
            val t = _telemetry.value
            val ts = java.text.SimpleDateFormat("dd MMM HH:mm", Locale.US).format(java.util.Date())
            val title = "To ${result.destinationLabel.ifBlank { "Destination" }} • $ts"
            rideStartCoveredKm = t.coveredKm
            maxSpeedDuringRide = t.speedKmh
            speedSumKmh = 0.0
            speedSampleCount = 0L
            maxLeanDuringRide = 0f
            sessionStartMs = System.currentTimeMillis()
            resetAutoPauseState()
            viewModelScope.launch {
                val (newId, _) = repo.getOrStartActiveRide(title)
                if (_activeRoute.value != null && _activeRideId.value == null) {
                    _activeRideId.value = newId
                }
            }
        }

        // Ride Start motorsport chime + MotoGP engineer brief (with weather-aware checklist)
        ttsEngine.playRideStartChime()
        val wxBrief = _telemetry.value.weatherText.takeIf { it.isNotBlank() && !it.startsWith("--") }
        val checklistTip = com.redline.os.feature.navigation.RideWeatherChecklist.buildTip(wxBrief.orEmpty())
        val startSpeech = buildString {
            append("Ride armed, ride safe. ")
            if (wxBrief != null) append("Weather $wxBrief. ")
            if (checklistTip != null) append("${checklistTip.tip}. ")
            append("$announcementPrefix $turnText")
        }
        ttsEngine.speakTurn(startSpeech, prefs.value.navVoiceMuted, urgent = false)
        showAlert(
            checklistTip?.badge ?: "ROUTE ACTIVE",
            checklistTip?.tip ?: "${String.format(Locale.US, "%.1f km", result.distanceKm)} • ETA $etaStr • REC",
            if (checklistTip != null) AlertSeverity.WARNING else AlertSeverity.SUCCESS
        )

        // Pre-cache map tiles along the active route corridor for offline highway/ghat rides
        if (_telemetry.value.hasCellular) {
            val curStyle = prefs.value.mapStyle
            // MapLibre OfflineManager requires main thread; native downloader runs asynchronously
            viewModelScope.launch {
                com.redline.os.feature.navigation.OfflineRouteTileCache.cacheRouteCorridor(
                    context = appContext,
                    coordinates = result.coordinates,
                    styleOption = curStyle,
                    routeLabel = result.destinationLabel
                ) { msg ->
                    showAlert("OFFLINE MAP", msg, AlertSeverity.INFO)
                }
            }
        }

        // Sample live weather hazards along the active route + cache OSM speed cameras & tolls
        viewModelScope.launch {
            val wxAlert = weatherRepo.fetchRouteWeatherAlert(result.coordinates)
            _routeWeatherAlert.value = wxAlert
            if (wxAlert != null) {
                ttsEngine.speakTurn("Weather warning: ${wxAlert.detail}", prefs.value.navVoiceMuted, urgent = false)
            }
        }
        viewModelScope.launch {
            _roadAlertNodes.value = roadAlertRepo.fetchAlertsAlongRoute(result.coordinates)
        }
    }

    fun dismissRouteWeatherAlert() {
        _routeWeatherAlert.value = null
    }

    fun endRoute() {
        finishAndClearRoute(arrived = false, destinationLabel = _activeRoute.value?.destinationLabel)
    }

    private fun handleDestinationReached(destinationLabel: String) {
        val label = destinationLabel.ifBlank { "your destination" }
        finishAndClearRoute(arrived = true, destinationLabel = label)
    }

    private fun finishAndClearRoute(arrived: Boolean, destinationLabel: String?) {
        val activeRecId = _activeRideId.value
        val prevLabel = destinationLabel?.takeIf { it.isNotBlank() } ?: "Ride"
        // Clear synchronously so starting a new route immediately never attaches to the finishing ride
        _activeRideId.value = null
        val t = _telemetry.value
        val distM = ((t.coveredKm - rideStartCoveredKm).coerceAtLeast(0.0)) * 1000.0
        val distKm = distM / 1000.0
        val peakSpeed = maxSpeedDuringRide
        val avgSpeed = if (speedSampleCount > 0L) (speedSumKmh / speedSampleCount).toFloat() else 0f
        val peakLean = maxLeanDuringRide
        val nowEndMs = System.currentTimeMillis()
        val pausedFinalMs = totalPausedMs + if (rideAutoPaused && pauseStartedAtMs > 0L) (nowEndMs - pauseStartedAtMs) else 0L
        val elapsedSec = ((nowEndMs - sessionStartMs - pausedFinalMs) / 1000L).coerceAtLeast(0L)
        resetAutoPauseState()
        if (activeRecId != null) {
            lastTrackPointMs = 0L
            lastTrackBearingDeg = -1f
            val activeBike = bikes.value.firstOrNull { it.id == prefs.value.activeBikeId } ?: bikes.value.firstOrNull()
            val bikeLabel = activeBike?.let { "${it.name} (${it.plate})" }
            viewModelScope.launch {
                val gpxFile = repo.finishRide(activeRecId, distM, peakSpeed, t.latitude, t.longitude, bikeLabel)
                if (arrived && gpxFile != null) {
                    showAlert("RIDE SAVED", "Exported ${gpxFile.name} & parking pin set", AlertSeverity.SUCCESS)
                }
            }
        }
        val activeBike = bikes.value.firstOrNull { it.id == prefs.value.activeBikeId } ?: bikes.value.firstOrNull()
        val activeBikeLabel = activeBike?.let { "${it.name} • ${it.plate}" }
        val (graphSpd, graphLean) = synchronized(rideSpeedSamples) {
            rideSpeedSamples.toList().also { rideSpeedSamples.clear() } to
                rideLeanSamples.toList().also { rideLeanSamples.clear() }
        }
        val silhouettePts = synchronized(rideRoutePts) {
            rideRoutePts.toList().also { rideRoutePts.clear() }
        }
        val totalClimbM = rideElevationGainM
        rideElevationGainM = 0f
        lastRideAltitudeM = Float.NaN
        lastMilestoneKmBucket = 0
        lastSampleGraphMs = 0L

        // Skip full celebration popup for tiny <200m test rides / accidental taps
        if (distKm >= 0.2) {
            val spokenSummary = buildString {
                if (arrived) append("You have arrived at $prevLabel. ")
                else append("Ride ended. ")
                append("Distance ${String.format(Locale.US, "%.1f", distKm)} kilometers, ")
                append("max speed ${peakSpeed.toInt()} km per hour, ")
                append("average ${avgSpeed.toInt()} km per hour.")
            }
            ttsEngine.speakTurn(spokenSummary, prefs.value.navVoiceMuted, urgent = true)
            _completedRideBanner.value = CompletedRideBanner(
                title = if (arrived) "Arrived • $prevLabel" else "Ride Complete • $prevLabel",
                distanceKm = distKm,
                maxSpeedKmh = peakSpeed,
                avgSpeedKmh = avgSpeed,
                peakLeanDeg = peakLean,
                elapsedSec = elapsedSec,
                rideId = activeRecId,
                routeLabel = if (arrived) "Arrived at $prevLabel" else prevLabel,
                bikeLabel = activeBikeLabel,
                completedAtMs = System.currentTimeMillis(),
                speedSamples = graphSpd,
                leanSamples = graphLean,
                routePoints = silhouettePts,
                elevationGainM = totalClimbM,
                arrivalLat = t.latitude,
                arrivalLng = t.longitude,
            )
        } else {
            showAlert("SHORT RIDE SAVED", "Skipped summary card (< 0.2 km)", AlertSeverity.INFO)
        }
        _activeRoute.value = null
        _routeProgressIndex.value = 0
        activeDestinationPoint = null
        activeDestinationLabel = ""
        offRouteFixCount = 0
        isRerouting = false
        rerouteJob?.cancel()
        currentStepIndex = 0
        spoke350mForStep = -1
        spoke100mForStep = -1
        routeArrivalHandled = false
        routeStartedAtMs = 0L
        selectedDestinationPoint = null
        _routeError.value = null
        _routeWeatherAlert.value = null
        _showRouteLauncher.value = false
        _telemetry.update {
            it.copy(
                isRouteActive = false,
                distLeftKm = 0.0,
                nextFuelKm = 0.0,
                nextHotelKm = 0.0,
                nextTurnText = "Free Ride",
                nextTurnStreet = "Tap Route / GPX to navigate",
                etaText = "--:--"
            )
        }
        if (arrived) {
            val destText = destinationLabel?.takeIf { it.isNotBlank() } ?: "destination"
            showAlert("ARRIVED", if (activeRecId != null) "Reached $destText • Ride saved!" else "Reached $destText • Navigation ended", AlertSeverity.SUCCESS)
        } else {
            showAlert("FREE RIDE", if (activeRecId != null) "Ride saved & navigation ended" else "Ride ended", AlertSeverity.INFO)
        }
    }

    fun triggerRecenter() {
        gpsFilter.forceSnapNext()
        _recenterNonce.value += 1
        refreshWeather()
        showAlert("RECENTERED", "Locking onto live GPS position", AlertSeverity.INFO)
    }

    fun selectTab(tab: ActiveTab) { _activeTab.value = tab }
    fun toggleSettings() { _showSettings.value = !_showSettings.value }
    fun toggleStylePicker() { _showStylePicker.value = !_showStylePicker.value }

    fun toggleFlip() = viewModelScope.launch { prefsRepo.setFlipped(!prefs.value.isMapRightFlipped) }
    fun toggleDaylight() = viewModelScope.launch {
        val next = !prefs.value.isDaylight
        if (prefs.value.autoDaylightEnabled) prefsRepo.setAutoDaylight(false)
        prefsRepo.setDaylight(next)
        syncMapStyleWithTheme(next)
        showAlert("DISPLAY MODE", if (next) "Liquid Glass Daylight" else "Liquid Glass Dark", AlertSeverity.INFO)
    }
    fun toggleAutoDaylight() = viewModelScope.launch {
        val next = !prefs.value.autoDaylightEnabled
        prefsRepo.setAutoDaylight(next)
        if (next) {
            lastAutoThemeCheckMs = 0L
            val t = _telemetry.value
            val isDay = SunCycleHelper.isDaytimeNow(t.latitude, t.longitude)
            prefsRepo.setDaylight(isDay)
            syncMapStyleWithTheme(isDay)
            showAlert("SUN-SYNC THEME", if (isDay) "Auto ON • Daylight active" else "Auto ON • Dark mode active", AlertSeverity.SUCCESS)
        } else {
            showAlert("SUN-SYNC THEME", "Auto sunrise/sunset switching OFF", AlertSeverity.INFO)
        }
    }
    fun toggleAutoPauseRide() = viewModelScope.launch {
        val next = !prefs.value.autoPauseRideEnabled
        prefsRepo.setAutoPauseRide(next)
        if (!next) resetAutoPauseState()
        showAlert("AUTO-PAUSE", if (next) "Pauses stats at traffic stops" else "Continuous timer active", AlertSeverity.INFO)
    }
    fun toggleTaskbarShortcut(shortcut: TaskbarShortcut) = viewModelScope.launch {
        val current = prefs.value.taskbarShortcuts.toMutableList()
        if (shortcut in current) {
            if (current.size <= 1) {
                showAlert("TASKBAR", "Keep at least 1 shortcut active", AlertSeverity.WARNING)
                return@launch
            }
            current.remove(shortcut)
        } else {
            if (current.size >= TaskbarShortcut.MAX_VISIBLE) {
                showAlert("TASKBAR FULL", "Max ${TaskbarShortcut.MAX_VISIBLE} shortcuts (Settings pinned)", AlertSeverity.WARNING)
                return@launch
            }
            current.add(shortcut)
        }
        prefsRepo.setTaskbarShortcuts(current)
    }
    private fun currentAvoidOptions(): RouteAvoidOptions {
        val p = prefs.value
        return RouteAvoidOptions(
            avoidTolls = p.avoidTolls,
            avoidHighways = p.avoidHighways,
            avoidUnpaved = p.avoidUnpaved,
        )
    }
    fun toggleAvoidTolls() = viewModelScope.launch {
        val next = !prefs.value.avoidTolls
        prefsRepo.setAvoidTolls(next)
        showAlert("ROUTING", if (next) "Avoiding toll roads" else "Toll roads allowed", AlertSeverity.INFO)
    }
    fun toggleAvoidHighways() = viewModelScope.launch {
        val next = !prefs.value.avoidHighways
        prefsRepo.setAvoidHighways(next)
        showAlert("ROUTING", if (next) "Avoiding highways" else "Highways allowed", AlertSeverity.INFO)
    }
    fun toggleAvoidUnpaved() = viewModelScope.launch {
        val next = !prefs.value.avoidUnpaved
        prefsRepo.setAvoidUnpaved(next)
        showAlert("ROUTING", if (next) "Avoiding unpaved roads" else "Unpaved roads allowed", AlertSeverity.INFO)
    }
    fun savePlaceToSlot(slot: SavedPlaceSlot) = viewModelScope.launch {
        val destPt = selectedDestinationPoint
        val t = _telemetry.value
        val point = destPt ?: GeoPoint(t.latitude, t.longitude)
        val rawLabel = if (destPt != null && _searchQuery.value.isNotBlank()) _searchQuery.value.trim()
        else String.format(Locale.US, "%s (%.3f, %.3f)", slot.label, point.lat, point.lng)
        val current = RoutePlanningHelpers.decodeSavedPlaces(prefs.value.savedPlacesCsv)
            .filterNot { it.slot == slot }
            .toMutableList()
        current.add(SavedPlace(slot, rawLabel, point.lat, point.lng))
        prefsRepo.setSavedPlacesCsv(RoutePlanningHelpers.encodeSavedPlaces(current))
        ttsEngine.playPinDropChime()
        showAlert("${slot.label.uppercase()} SAVED", rawLabel, AlertSeverity.SUCCESS)
    }
    fun clearSavedPlace(slot: SavedPlaceSlot) = viewModelScope.launch {
        val current = RoutePlanningHelpers.decodeSavedPlaces(prefs.value.savedPlacesCsv)
            .filterNot { it.slot == slot }
        prefsRepo.setSavedPlacesCsv(RoutePlanningHelpers.encodeSavedPlaces(current))
        showAlert("PLACE CLEARED", "${slot.label} slot cleared", AlertSeverity.INFO)
    }
    fun navigateToSavedPlace(place: SavedPlace) {
        selectedDestinationPoint = GeoPoint(place.lat, place.lng)
        selectedDestinationAddress = place.label
        _searchQuery.value = place.label
        startRoute()
    }
    fun quickSearchNearby(category: String) {
        if (category.equals("Fuel", ignoreCase = true)) {
            findNearbyFuelStops()
        }
        _searchQuery.value = category
        selectedDestinationPoint = null
        onSearchQueryChange(category)
    }
    fun generateScenicLoop(targetKm: Int) {
        if (_isRouting.value) return
        val t = _telemetry.value
        val origin = GeoPoint(t.latitude, t.longitude)
        val heading = loopHeadingOffsetDeg
        loopHeadingOffsetDeg = (loopHeadingOffsetDeg + 65.0) % 360.0
        _isRouting.value = true
        _routeError.value = null
        viewModelScope.launch {
            val res = osrmRepo.fetchLoopRoute(origin, targetKm, _routeProfile.value, currentAvoidOptions(), heading)
            _isRouting.value = false
            if (res != null) {
                applyActiveRoute(res, announcementPrefix = "$targetKm kilometer scenic loop ready.")
                showAlert("SCENIC LOOP", String.format(Locale.US, "%.1f km • %d min", res.distanceKm, res.durationMinutes), AlertSeverity.SUCCESS)
            } else {
                _routeError.value = "Could not generate loop route. Check internet & GPS."
            }
        }
    }
    fun reverseActiveRoute() {
        val cur = _activeRoute.value ?: return
        val reversed = RoutePlanningHelpers.reverseRoute(cur)
        applyActiveRoute(reversed, announcementPrefix = "Return trip ready.")
        showAlert("RETURN TRIP", reversed.destinationLabel, AlertSeverity.SUCCESS)
    }
    fun clearRouteCandidates() {
        _routeCandidates.value = emptyList()
    }
    fun selectComparedRoute(route: RouteResult) {
        _routeCandidates.value = emptyList()
        applyActiveRoute(route, announcementPrefix = "${route.profile.label} route ready.")
    }
    fun compareRoutes() {
        val query = _searchQuery.value.trim()
        if (query.isEmpty() || _isRouting.value) return
        _isRouting.value = true
        _routeError.value = null
        val t = _telemetry.value
        val origin = GeoPoint(t.latitude, t.longitude)
        val avoid = currentAvoidOptions()
        viewModelScope.launch {
            val dest = selectedDestinationPoint ?: geocodingRepo.searchPlaces(query, origin).firstOrNull()?.point
            if (dest == null) {
                _isRouting.value = false
                _routeError.value = "Couldn't find \"$query\" to compare routes."
                return@launch
            }
            val found = coroutineScope {
                RouteProfile.entries.map { prof ->
                    async { runCatching { osrmRepo.fetchRoute(origin, dest, query, prof, avoid) }.getOrNull() }
                }.mapNotNull { it.await() }
            }
            _isRouting.value = false
            if (found.isEmpty()) {
                _routeError.value = "Could not compare routes. Check internet."
            } else {
                _routeCandidates.value = found
            }
        }
    }
    fun shareRideBeacon(context: Context) {
        val msg = RideBeaconFormatter.buildMessage(_telemetry.value, activeDestinationLabel)
        val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(android.content.Intent.EXTRA_SUBJECT, "RedLine OS Live Ride Beacon")
            putExtra(android.content.Intent.EXTRA_TEXT, msg)
        }
        val chooser = android.content.Intent.createChooser(shareIntent, "Share Live Ride Beacon").apply {
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(chooser)
            showAlert("RIDE BEACON", "Share live GPS pin & ETA", AlertSeverity.SUCCESS)
        }.onFailure {
            showAlert("BEACON ERROR", "No app available to share location", AlertSeverity.WARNING)
        }
    }
    fun handleVoiceCommand(rawText: String, context: Context) {
        when (val action = VoiceCommandParser.parse(rawText)) {
            VoiceAction.NextTrack -> { mediaBridge.skipNext(); showAlert("VOICE • NEXT", "Skipping track", AlertSeverity.INFO) }
            VoiceAction.PrevTrack -> { mediaBridge.skipPrev(); showAlert("VOICE • PREV", "Previous track", AlertSeverity.INFO) }
            VoiceAction.PlayMedia -> { mediaBridge.playPause(); showAlert("VOICE • PLAY", "Playback toggled", AlertSeverity.INFO) }
            VoiceAction.PauseMedia -> { mediaBridge.playPause(); showAlert("VOICE • PAUSE", "Playback toggled", AlertSeverity.INFO) }
            VoiceAction.FindFuel -> findNearbyFuelStops()
            VoiceAction.MuteNav -> viewModelScope.launch {
                prefsRepo.setNavMuted(true)
                showAlert("VOICE • MUTE", "Nav voice alerts muted", AlertSeverity.INFO)
            }
            VoiceAction.UnmuteNav -> viewModelScope.launch {
                prefsRepo.setNavMuted(false)
                ttsEngine.playNavPreviewChime()
                showAlert("VOICE • UNMUTE", "Nav voice alerts enabled", AlertSeverity.SUCCESS)
            }
            is VoiceAction.MarkHazard -> dropHazardPin(action.tag)
            VoiceAction.EnableDaylight -> viewModelScope.launch {
                prefsRepo.setAutoDaylight(false)
                prefsRepo.setDaylight(true)
                syncMapStyleWithTheme(true)
                showAlert("VOICE • DAYLIGHT", "Switched to Liquid Glass Daylight", AlertSeverity.INFO)
            }
            VoiceAction.EnableDarkMode -> viewModelScope.launch {
                prefsRepo.setAutoDaylight(false)
                prefsRepo.setDaylight(false)
                syncMapStyleWithTheme(false)
                showAlert("VOICE • DARK", "Switched to Liquid Glass Dark", AlertSeverity.INFO)
            }
            VoiceAction.ShareBeacon -> shareRideBeacon(context)
            VoiceAction.ReadEta -> {
                val t = _telemetry.value
                val text = if (t.isRouteActive) "ETA ${t.etaText}, ${String.format(Locale.US, "%.1f", t.distLeftKm)} km remaining."
                else "No active route. Current speed ${t.speedKmh.toInt()} km/h."
                ttsEngine.speakTurn(text, muted = false, urgent = false)
                showAlert("VOICE • ETA", text, AlertSeverity.INFO)
            }
            VoiceAction.EndRide -> endRoute()
            VoiceAction.OpenOled -> openOledHud()
            is VoiceAction.NavigateTo -> {
                _searchQuery.value = action.query
                openRouteLauncher()
                onSearchQueryChange(action.query)
                showAlert("VOICE • ROUTE", "Searching ${action.query}...", AlertSeverity.INFO)
            }
            is VoiceAction.Unknown -> showAlert("VOICE COMMAND", "Didn't recognize: \"${action.raw}\"", AlertSeverity.WARNING)
        }
    }
    private fun resetAutoPauseState() {
        stoppedSinceMs = 0L
        rideAutoPaused = false
        pauseStartedAtMs = 0L
        totalPausedMs = 0L
    }
    private fun maybeSyncAutoDaylight(state: CockpitTelemetryState, p: UserPrefs) {
        if (!p.autoDaylightEnabled || !state.gpsLocked) return
        val now = System.currentTimeMillis()
        if (now - lastAutoThemeCheckMs < 60_000L) return
        lastAutoThemeCheckMs = now
        val shouldBeDaylight = SunCycleHelper.isDaytimeNow(state.latitude, state.longitude, now)
        if (shouldBeDaylight != p.isDaylight) {
            viewModelScope.launch {
                prefsRepo.setDaylight(shouldBeDaylight)
                syncMapStyleWithTheme(shouldBeDaylight)
            }
        }
    }
    /** Automatically switches Stealth ↔ Daylight map style with the app theme (preserves Satellite/Terrain). */
    private suspend fun syncMapStyleWithTheme(isDaylight: Boolean) {
        val currentStyle = prefs.value.mapStyle
        if (isDaylight && currentStyle == MapStyleOption.STEALTH) {
            prefsRepo.setMapStyle(MapStyleOption.DAYLIGHT)
        } else if (!isDaylight && currentStyle == MapStyleOption.DAYLIGHT) {
            prefsRepo.setMapStyle(MapStyleOption.STEALTH)
        }
    }
    fun setAccent(accent: BrandAccent) = viewModelScope.launch { prefsRepo.setAccent(accent) }
    fun setMapStyle(style: MapStyleOption) = viewModelScope.launch {
        prefsRepo.setMapStyle(style)
        _showStylePicker.value = false
        showAlert("MAP STYLE", "Switched to ${style.label}", AlertSeverity.INFO)
    }
    fun setRiderMarker(marker: RiderMarkerStyle) = viewModelScope.launch {
        prefsRepo.setRiderMarker(marker)
        showAlert("RIDER MARKER", "${marker.label} icon active", AlertSeverity.INFO)
    }
    fun toggleTrafficOverlay() = viewModelScope.launch {
        val next = !prefs.value.trafficOverlayEnabled
        prefsRepo.setTrafficOverlay(next)
        showAlert("TRAFFIC FLOW", if (next) "TomTom live traffic ON" else "Traffic overlay OFF", AlertSeverity.INFO)
    }
    fun toggleSmartMood() = viewModelScope.launch { prefsRepo.setSmartMood(!prefs.value.smartMoodEnabled) }
    fun toggleSpeedAdaptiveVol() = viewModelScope.launch { prefsRepo.setSpeedAdaptiveVol(!prefs.value.speedAdaptiveVolEnabled) }
    fun toggleBtAutoResume() = viewModelScope.launch { prefsRepo.setBtAutoResume(!prefs.value.btAutoResumeEnabled) }
    fun setScreenBrightness(value: Float) = viewModelScope.launch { prefsRepo.setScreenBrightness(value) }
    fun setHydrationMins(mins: Int) = viewModelScope.launch {
        prefsRepo.setHydrationMins(mins)
        sessionStartMs = System.currentTimeMillis()
        _hydrationDue.value = false
        showAlert("HYDRATION TIMER", "Break reminder set to $mins min", AlertSeverity.INFO)
    }
    fun toggleOrientation() = viewModelScope.launch {
        val next = if (prefs.value.mapOrientation == MapOrientationMode.AUTO) {
            MapOrientationMode.NORTH
        } else MapOrientationMode.AUTO
        prefsRepo.setMapOrientation(next)
        showAlert("COMPASS MODE", if (next == MapOrientationMode.AUTO) "Heading-Up (AUTO)" else "North-Up (N)", AlertSeverity.INFO)
    }
    fun setOverspeedLimit(kmh: Int) = viewModelScope.launch {
        prefsRepo.setOverspeedLimit(kmh)
        showAlert("SPEED LIMIT", "Overspeed alert set to $kmh km/h", AlertSeverity.WARNING)
    }
    fun toggleNavMute() = viewModelScope.launch {
        val nextMuted = !prefs.value.navVoiceMuted
        prefsRepo.setNavMuted(nextMuted)
        if (!nextMuted) ttsEngine.playNavPreviewChime()
        showAlert("NAV VOICE", if (nextMuted) "Voice alerts muted" else "Helmet voice alerts enabled", AlertSeverity.INFO)
    }
    fun toggleWatchVibe() = viewModelScope.launch { prefsRepo.setWatchOverspeedVibe(!prefs.value.watchOverspeedVibe) }
    fun toggleWatchBleAdvertise() = viewModelScope.launch {
        val next = !prefs.value.watchBleAdvertise
        prefsRepo.setWatchBleAdvertise(next)
        if (next) {
            val ok = watchBridge.startAdvertising()
            showAlert(
                if (ok) "BLE ADVERTISING" else "WATCH BLE",
                if (ok) "Discoverable as RedLine OS (Service AB00)" else (watchBridge.state.value.lastError ?: "Check Bluetooth permission"),
                if (ok) AlertSeverity.SUCCESS else AlertSeverity.WARNING
            )
        } else {
            watchBridge.stopAdvertising()
            showAlert("BLE ADVERTISING", "Watch pairing broadcast stopped", AlertSeverity.INFO)
        }
    }
    fun toggleWatchShowSpeed() = viewModelScope.launch { prefsRepo.setWatchShowSpeed(!prefs.value.watchShowSpeed) }
    fun toggleWatchShowTurn() = viewModelScope.launch { prefsRepo.setWatchShowTurn(!prefs.value.watchShowTurn) }
    fun toggleWatchShowEta() = viewModelScope.launch { prefsRepo.setWatchShowEta(!prefs.value.watchShowEta) }
    fun toggleWatchShowMedia() = viewModelScope.launch { prefsRepo.setWatchShowMedia(!prefs.value.watchShowMedia) }
    fun toggleWatchShowSos() = viewModelScope.launch { prefsRepo.setWatchShowSos(!prefs.value.watchShowSos) }
    fun testWatchHapticBuzz() {
        watchBridge.sendTestHapticBuzz()
        showAlert("WATCH TEST BUZZ", "Sent haptic buzz packet over BLE GATT", AlertSeverity.INFO)
    }
    fun testWatchSosSync() {
        watchBridge.sendSosState(active = true, secondsLeft = 15)
        showAlert("WATCH SOS SYNC", "Sent test SOS countdown to connected watch", AlertSeverity.WARNING)
    }
    fun toggleMovingLockout() = viewModelScope.launch { prefsRepo.setMovingLockout(!prefs.value.movingLockoutEnabled) }
    fun toggleObdSync() = viewModelScope.launch {
        val next = !prefs.value.obdSyncEnabled
        prefsRepo.setObdSync(next)
        obdManager.setSimulated(next, _telemetry.value.speedKmh)
        showAlert("OBD-II SYNC", if (next) "ELM327 telemetry enabled" else "OBD-II disabled", AlertSeverity.INFO)
    }
    fun setThermalChime(mode: ThermalChimeMode) = viewModelScope.launch {
        prefsRepo.setThermalChime(mode)
        ttsEngine.playThermalChime(mode)
        showAlert("THERMAL CHIME", "Sound set to ${mode.label}", AlertSeverity.WARNING)
    }
    fun setDuckingMode(mode: DuckingMode) = viewModelScope.launch {
        prefsRepo.setDuckingMode(mode)
        audioFocusManager.configureDucking(mode, prefs.value.musicBalancePct)
        showAlert("INTERCOM DUCKING", "Mode set to ${mode.label}", AlertSeverity.INFO)
    }
    fun setTtsBalancePct(pct: Int) = viewModelScope.launch {
        val clamped = pct.coerceIn(20, 100)
        prefsRepo.setTtsBalancePct(clamped)
        ttsEngine.configureVoice(clamped, prefs.value.ttsSpeechRate)
    }
    fun setMusicBalancePct(pct: Int) = viewModelScope.launch {
        val clamped = pct.coerceIn(10, 90)
        prefsRepo.setMusicBalancePct(clamped)
        audioFocusManager.configureDucking(prefs.value.duckingMode, clamped)
    }
    fun setTtsSpeechRate(rate: Float) = viewModelScope.launch {
        val clamped = rate.coerceIn(0.75f, 1.4f)
        prefsRepo.setTtsSpeechRate(clamped)
        ttsEngine.configureVoice(prefs.value.ttsBalancePct, clamped)
        showAlert("VOICE SPEED", String.format(Locale.US, "%.2fx speech rate", clamped), AlertSeverity.INFO)
    }
    fun toggleRoadAlerts() = viewModelScope.launch {
        val next = !prefs.value.roadAlertsEnabled
        prefsRepo.setRoadAlertsEnabled(next)
        if (next && _roadAlertNodes.value.isEmpty()) {
            _roadAlertNodes.value = roadAlertRepo.loadCachedNodes()
        }
        showAlert("ROAD ALERTS", if (next) "Cameras & Tolls ON" else "Cameras & Tolls OFF", AlertSeverity.INFO)
    }
    fun toggleAutoSpeedLimit() = viewModelScope.launch {
        val next = !prefs.value.autoSpeedLimitEnabled
        prefsRepo.setAutoSpeedLimit(next)
        if (next) {
            lastSpeedLimitCheckMs = 0L
            lastSpeedLimitPoint = null
        } else {
            _cityZonePrompt.value = null
        }
        showAlert(
            "AUTO SPEED LIMITS",
            if (next) "Live OSM & city-zone updates ON" else "Manual speed limit mode",
            AlertSeverity.INFO
        )
    }
    fun toggleLyricsWipeFill() = viewModelScope.launch {
        prefsRepo.setLyricsWipeFill(!prefs.value.lyricsWipeFill)
    }
    fun toggleLyricsBlurDepth() = viewModelScope.launch {
        prefsRepo.setLyricsBlurDepth(!prefs.value.lyricsBlurDepth)
    }
    fun toggleLyricsScaleGlow() = viewModelScope.launch {
        prefsRepo.setLyricsScaleGlow(!prefs.value.lyricsScaleGlow)
    }
    fun toggleLyricsSpringSlide() = viewModelScope.launch {
        prefsRepo.setLyricsSpringSlide(!prefs.value.lyricsSpringSlide)
    }
    fun toggleLyricsBeatGlow() = viewModelScope.launch {
        prefsRepo.setLyricsBeatGlow(!prefs.value.lyricsBeatGlow)
    }
    fun toggleLyricsTypewriter() = viewModelScope.launch {
        prefsRepo.setLyricsTypewriter(!prefs.value.lyricsTypewriter)
    }
    fun toggleLyricsTiltFlip() = viewModelScope.launch {
        prefsRepo.setLyricsTiltFlip(!prefs.value.lyricsTiltFlip)
    }
    fun findNearbyFuelStops() {
        if (_fuelStops.value.isNotEmpty()) {
            _fuelStops.value = emptyList()
            showAlert("FUEL PINS", "Cleared nearby petrol pump markers", AlertSeverity.INFO)
            return
        }
        viewModelScope.launch {
            val origin = GeoPoint(_telemetry.value.latitude, _telemetry.value.longitude)
            showAlert("FUEL FINDER", "Scanning nearby petrol pumps...", AlertSeverity.INFO)
            val stops = fuelFinderRepo.findNearbyFuel(origin, radiusMeters = 5000)
            _fuelStops.value = stops
            if (stops.isEmpty()) {
                showAlert("FUEL FINDER", "No petrol pumps found within 5 km", AlertSeverity.WARNING)
            } else {
                val nearest = stops.first()
                showAlert(
                    "NEAREST FUEL",
                    "${nearest.name} • ${String.format(Locale.US, "%.1f km", nearest.distanceKm)} (${stops.size} found)",
                    AlertSeverity.SUCCESS
                )
            }
        }
    }
    fun setLyricsAnimationStyle(style: LyricsAnimationStyle) = viewModelScope.launch {
        prefsRepo.setLyricsAnimationStyle(style)
        when (style) {
            LyricsAnimationStyle.KINETIC_POP -> {
                prefsRepo.setLyricsWipeFill(false)
                prefsRepo.setLyricsBlurDepth(true)
                prefsRepo.setLyricsScaleGlow(true)
                prefsRepo.setLyricsSpringSlide(true)
                prefsRepo.setLyricsBeatGlow(true)
                prefsRepo.setLyricsTypewriter(false)
                prefsRepo.setLyricsTiltFlip(false)
            }
            LyricsAnimationStyle.KARAOKE_WIPE -> {
                prefsRepo.setLyricsWipeFill(true)
                prefsRepo.setLyricsBlurDepth(true)
                prefsRepo.setLyricsScaleGlow(true)
                prefsRepo.setLyricsSpringSlide(false)
                prefsRepo.setLyricsBeatGlow(true)
                prefsRepo.setLyricsTypewriter(false)
                prefsRepo.setLyricsTiltFlip(false)
            }
            LyricsAnimationStyle.TILT_3D -> {
                prefsRepo.setLyricsWipeFill(false)
                prefsRepo.setLyricsBlurDepth(true)
                prefsRepo.setLyricsScaleGlow(true)
                prefsRepo.setLyricsSpringSlide(true)
                prefsRepo.setLyricsBeatGlow(true)
                prefsRepo.setLyricsTypewriter(false)
                prefsRepo.setLyricsTiltFlip(true)
            }
            LyricsAnimationStyle.TYPEWRITER -> {
                prefsRepo.setLyricsWipeFill(false)
                prefsRepo.setLyricsBlurDepth(false)
                prefsRepo.setLyricsScaleGlow(true)
                prefsRepo.setLyricsSpringSlide(false)
                prefsRepo.setLyricsBeatGlow(true)
                prefsRepo.setLyricsTypewriter(true)
                prefsRepo.setLyricsTiltFlip(false)
            }
            LyricsAnimationStyle.FLOAT_GLIDE -> {
                prefsRepo.setLyricsWipeFill(false)
                prefsRepo.setLyricsBlurDepth(true)
                prefsRepo.setLyricsScaleGlow(false)
                prefsRepo.setLyricsSpringSlide(true)
                prefsRepo.setLyricsBeatGlow(false)
                prefsRepo.setLyricsTypewriter(false)
                prefsRepo.setLyricsTiltFlip(false)
            }
            LyricsAnimationStyle.MINIMAL_FADE -> {
                prefsRepo.setLyricsWipeFill(false)
                prefsRepo.setLyricsBlurDepth(false)
                prefsRepo.setLyricsScaleGlow(false)
                prefsRepo.setLyricsSpringSlide(false)
                prefsRepo.setLyricsBeatGlow(false)
                prefsRepo.setLyricsTypewriter(false)
                prefsRepo.setLyricsTiltFlip(false)
            }
        }
    }
    fun setLyricsFontSize(size: LyricsFontSize) = viewModelScope.launch {
        prefsRepo.setLyricsFontSize(size)
    }
    fun setHorizonHudEnabled(enabled: Boolean) = viewModelScope.launch {
        if (prefs.value.horizonHudEnabled != enabled) {
            ttsEngine.playUiSwitchSfx(enabled)
        }
        prefsRepo.setHorizonHudEnabled(enabled)
    }
    fun resetSettings() = viewModelScope.launch {
        prefsRepo.resetDefaults()
        showAlert("SETTINGS RESET", "Restored RedLine OS defaults", AlertSeverity.INFO)
    }

    /** Cancels pending 2-min IMU shutdown and ensures 50 Hz sensor engine is running in foreground. */
    fun onAppForegrounded() {
        imuIdleStopJob?.cancel()
        imuIdleStopJob = null
        imuEngine.start()
    }

    /** Stops the 50 Hz IMU sensor engine after 1 minute in background to save battery. */
    fun onAppBackgrounded() {
        imuIdleStopJob?.cancel()
        imuIdleStopJob = viewModelScope.launch {
            delay(60_000L)
            imuEngine.stop()
        }
    }

    fun setMapHeadingConeEnabled(value: Boolean) = viewModelScope.launch { prefsRepo.setMapHeadingCone(value) }
    fun setMapRangeRingsEnabled(value: Boolean) = viewModelScope.launch { prefsRepo.setMapRangeRings(value) }
    fun setMapLeanHorizonEnabled(value: Boolean) = viewModelScope.launch { prefsRepo.setMapLeanHorizon(value) }
    fun setMapCompassRoseEnabled(value: Boolean) = viewModelScope.launch { prefsRepo.setMapCompassRose(value) }
    fun setHorizonLyricsFxMode(mode: String) = viewModelScope.launch { prefsRepo.setHorizonLyricsFxMode(mode) }
    fun setOverspeedRoastEnabled(value: Boolean) = viewModelScope.launch { prefsRepo.setOverspeedRoastEnabled(value) }
    fun setOverspeedRoastMode(mode: String) = viewModelScope.launch { prefsRepo.setOverspeedRoastMode(mode) }

    override fun onCleared() {
        imuIdleStopJob?.cancel()
        imuEngine.stop()
        localPlayer.release()
        ttsEngine.release()
        super.onCleared()
    }
}
