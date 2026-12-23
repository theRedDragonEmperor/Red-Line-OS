package com.redline.os.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.redline.os.R
import com.redline.os.core.database.RedLineRepository
import com.redline.os.core.database.UserPreferencesRepository
import com.redline.os.core.model.BtDeviceBattery
import com.redline.os.core.model.CockpitTelemetryState
import com.redline.os.feature.media.MediaBridgeController
import com.redline.os.feature.watch.WatchCompanionBridge
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

/**
 * Unified Foreground Service (location | mediaPlayback | connectedDevice).
 * Hosts GPS tracking (+ bearing), battery % & temperature, connected BT device battery levels,
 * cellular watchdogs, thermal severe listener with 10s hysteresis, BT disconnect safety pause
 * + parking pin, BT reconnect auto-resume, Watch BLE GATT peripheral, and MediaSession bridge.
 */
@AndroidEntryPoint
class CockpitForegroundService : Service() {

    @Inject lateinit var mediaBridge: MediaBridgeController
    @Inject lateinit var watchBridge: WatchCompanionBridge
    @Inject lateinit var prefsRepo: UserPreferencesRepository
    @Inject lateinit var repo: RedLineRepository

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val binder = LocalBinder()
    private lateinit var fusedClient: FusedLocationProviderClient
    private lateinit var connectivityManager: ConnectivityManager
    private lateinit var powerManager: PowerManager
    private var bluetoothManager: BluetoothManager? = null
    private var a2dpProxy: BluetoothA2dp? = null
    private var headsetProxy: BluetoothHeadset? = null
    private var lastLocation: Location? = null
    private var thermalListener: PowerManager.OnThermalStatusChangedListener? = null
    private var lastThermalTransitionMs = 0L

    private val btBatteryCache = ConcurrentHashMap<String, Int>()

    private val _telemetry = MutableStateFlow(CockpitTelemetryState())
    val telemetry: StateFlow<CockpitTelemetryState> = _telemetry.asStateFlow()

    private val _thermalSevere = MutableStateFlow(false)
    val thermalSevere: StateFlow<Boolean> = _thermalSevere.asStateFlow()

    inner class LocalBinder : Binder() {
        fun getService(): CockpitForegroundService = this@CockpitForegroundService
    }

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            when (profile) {
                BluetoothProfile.A2DP -> a2dpProxy = proxy as? BluetoothA2dp
                BluetoothProfile.HEADSET -> headsetProxy = proxy as? BluetoothHeadset
            }
            refreshConnectedBtDevices()
        }

        override fun onServiceDisconnected(profile: Int) {
            when (profile) {
                BluetoothProfile.A2DP -> a2dpProxy = null
                BluetoothProfile.HEADSET -> headsetProxy = null
            }
            refreshConnectedBtDevices()
        }
    }

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val loc = result.lastLocation ?: return
            val prev = lastLocation
            // Reject wildly inaccurate cell-tower / multipath jumps once we already have a crisp fix
            if (prev != null && prev.accuracy in 1f..35f && loc.hasAccuracy() && loc.accuracy > 65f) {
                return
            }
            val distM = if (prev != null) prev.distanceTo(loc) else 0f
            val speedMs = if (loc.hasSpeed() && loc.speed >= 0.55f) loc.speed else 0f
            val accurateForOdo = !loc.hasAccuracy() || loc.accuracy <= 35f
            val addedKm = if (prev != null && accurateForOdo && speedMs > 0.6f && distM in 2.5f..250f) {
                distM.toDouble() / 1000.0
            } else 0.0
            val heading = when {
                loc.hasBearing() && speedMs > 0.8f -> loc.bearing
                prev != null && accurateForOdo && distM > 4f -> prev.bearingTo(loc)
                else -> _telemetry.value.bearingDeg
            }
            lastLocation = loc
            val speedKmh = (speedMs * 3.6f).coerceAtLeast(0f)
            _telemetry.update { state ->
                state.copy(
                    speedKmh = speedKmh,
                    bearingDeg = heading,
                    altitudeM = if (loc.hasAltitude()) loc.altitude.toInt() else state.altitudeM,
                    coveredKm = state.coveredKm + addedKm,
                    gpsLocked = !loc.hasAccuracy() || loc.accuracy <= 80f,
                    latitude = loc.latitude,
                    longitude = loc.longitude
                )
            }
        }
    }

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                mediaBridge.pauseForBtDrop()
                _telemetry.update { it.copy(btHelmetConnected = false) }
                refreshConnectedBtDevices()
                val loc = lastLocation
                if (loc != null) {
                    serviceScope.launch {
                        repo.saveParkingPin(loc.latitude, loc.longitude, "Parked (BT Disconnected)")
                    }
                }
            }
        }
    }

    private val btReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    _telemetry.update { it.copy(btHelmetConnected = true) }
                    refreshConnectedBtDevices()
                    serviceScope.launch {
                        if (prefsRepo.prefs.first().btAutoResumeEnabled) {
                            mediaBridge.resumeForBtReconnect()
                        }
                    }
                }
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    refreshConnectedBtDevices()
                }
                ACTION_BT_BATTERY_LEVEL_CHANGED -> {
                    val device = extractBtDevice(intent)
                    val level = intent.getIntExtra(EXTRA_BT_BATTERY_LEVEL, -1)
                    if (device != null && level in 0..100) {
                        btBatteryCache[device.address] = level
                    }
                    refreshConnectedBtDevices()
                }
            }
        }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            applyBatteryIntent(intent)
        }
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = _telemetry.update { it.copy(hasCellular = true) }
        override fun onLost(network: Network) = _telemetry.update { it.copy(hasCellular = hasActiveInternet()) }
    }

    override fun onCreate() {
        super.onCreate()
        fusedClient = LocationServices.getFusedLocationProviderClient(this)
        connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        bluetoothManager = getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager

        createNotificationChannel()
        startForegroundCompat()

        ContextCompat.registerReceiver(
            this,
            noisyReceiver,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        ContextCompat.registerReceiver(
            this,
            btReceiver,
            IntentFilter().apply {
                addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
                addAction(ACTION_BT_BATTERY_LEVEL_CHANGED)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        val stickyBat = ContextCompat.registerReceiver(
            this,
            batteryReceiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        applyBatteryIntent(stickyBat)

        runCatching {
            val adapter = bluetoothManager?.adapter
            if (adapter != null && hasBtConnectPermission()) {
                adapter.getProfileProxy(this, profileListener, BluetoothProfile.A2DP)
                adapter.getProfileProxy(this, profileListener, BluetoothProfile.HEADSET)
            }
        }

        runCatching { connectivityManager.registerDefaultNetworkCallback(networkCallback) }
        registerThermalListener()
        _telemetry.update { it.copy(hasCellular = hasActiveInternet()) }

        mediaBridge.startObserving()
        watchBridge.startBleGattServer()
        refreshConnectedBtDevices()
        startLocationUpdates()
    }

    private fun applyBatteryIntent(intent: Intent?) {
        if (intent == null) return
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
        val newPct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        val newTemp = if (tempTenths > 0) tempTenths / 10f else -1f
        _telemetry.update { cur ->
            val pct = if (newPct >= 0) newPct else cur.batteryPct
            val temp = if (newTemp > 0f) newTemp else cur.deviceTempC
            if (pct == cur.batteryPct && temp == cur.deviceTempC) cur
            else cur.copy(batteryPct = pct, deviceTempC = temp)
        }
    }

    private fun hasBtConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @SuppressLint("MissingPermission")
    private fun refreshConnectedBtDevices() {
        if (!hasBtConnectPermission()) return
        runCatching {
            val devicesByAddr = linkedMapOf<String, BluetoothDevice>()
            a2dpProxy?.connectedDevices?.forEach { devicesByAddr[it.address] = it }
            headsetProxy?.connectedDevices?.forEach { devicesByAddr[it.address] = it }
            bluetoothManager?.getConnectedDevices(BluetoothProfile.GATT)?.forEach {
                devicesByAddr[it.address] = it
            }

            // Fallback: check bonded devices that report isConnected() via reflection
            val bonded = bluetoothManager?.adapter?.bondedDevices.orEmpty()
            for (d in bonded) {
                if (devicesByAddr.containsKey(d.address)) continue
                val connected = runCatching {
                    val m = d.javaClass.getMethod("isConnected")
                    m.invoke(d) as? Boolean == true
                }.getOrDefault(false)
                if (connected) devicesByAddr[d.address] = d
            }

            val list = devicesByAddr.values.map { d ->
                val reflectedBat = runCatching {
                    val m = d.javaClass.getMethod("getBatteryLevel")
                    (m.invoke(d) as? Int)?.takeIf { it in 0..100 }
                }.getOrNull()
                val bat = reflectedBat ?: btBatteryCache[d.address] ?: -1
                if (reflectedBat != null) btBatteryCache[d.address] = reflectedBat
                BtDeviceBattery(
                    address = d.address,
                    name = (d.name ?: "BT Device").trim(),
                    batteryPct = bat
                )
            }.sortedByDescending { it.batteryPct >= 0 }

            _telemetry.update {
                it.copy(
                    btDevices = list,
                    btHelmetConnected = list.isNotEmpty()
                )
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun extractBtDevice(intent: Intent): BluetoothDevice? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
    }

    private fun registerThermalListener() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val listener = PowerManager.OnThermalStatusChangedListener { status ->
                val severe = status >= PowerManager.THERMAL_STATUS_SEVERE
                val now = System.currentTimeMillis()
                if (severe != _thermalSevere.value && now - lastThermalTransitionMs >= 10_000L) {
                    lastThermalTransitionMs = now
                    _thermalSevere.value = severe
                }
            }
            thermalListener = listener
            runCatching { powerManager.addThermalStatusListener(mainExecutor, listener) }
        }
    }

    private fun hasActiveInternet(): Boolean {
        val net = connectivityManager.activeNetwork ?: return false
        val caps = connectivityManager.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        runCatching {
            // Seed ONLY if cached fix is fresh (< 5 min) and reasonably accurate (<= 120m)
            fusedClient.lastLocation.addOnSuccessListener { loc ->
                if (loc != null && lastLocation == null) {
                    val ageMs = (System.currentTimeMillis() - loc.time).coerceAtLeast(0L)
                    val accurateEnough = !loc.hasAccuracy() || loc.accuracy <= 120f
                    if (ageMs <= 5 * 60_000L && accurateEnough) {
                        lastLocation = loc
                        _telemetry.update {
                            it.copy(
                                gpsLocked = true,
                                latitude = loc.latitude,
                                longitude = loc.longitude,
                                altitudeM = if (loc.hasAltitude()) loc.altitude.toInt() else it.altitudeM,
                                bearingDeg = if (loc.hasBearing() && loc.bearing > 0f) loc.bearing else it.bearingDeg
                            )
                        }
                    }
                }
            }
            // Immediately request one fresh high-accuracy fix for pinpoint startup calibration
            fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener { loc ->
                    if (loc != null) {
                        lastLocation = loc
                        _telemetry.update {
                            it.copy(
                                gpsLocked = true,
                                latitude = loc.latitude,
                                longitude = loc.longitude,
                                altitudeM = if (loc.hasAltitude()) loc.altitude.toInt() else it.altitudeM,
                                bearingDeg = if (loc.hasBearing() && loc.bearing > 0f) loc.bearing else it.bearingDeg
                            )
                        }
                    }
                }
        }
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L)
            .setMinUpdateIntervalMillis(750L)
            .setMinUpdateDistanceMeters(1.5f)
            .setWaitForAccurateLocation(true)
            .build()
        runCatching {
            fusedClient.requestLocationUpdates(request, locationCallback, Looper.getMainLooper())
        }
    }

    private fun createNotificationChannel() {
        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.service_channel_name),
            NotificationManager.IMPORTANCE_LOW
        )
        mgr.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle(getString(R.string.service_notif_title))
            .setContentText(getString(R.string.service_notif_text))
            .setOngoing(true)
            .build()

    private fun startForegroundCompat() {
        val notif = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIF_ID,
                notif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
            )
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onDestroy() {
        runCatching { fusedClient.removeLocationUpdates(locationCallback) }
        runCatching { unregisterReceiver(noisyReceiver) }
        runCatching { unregisterReceiver(btReceiver) }
        runCatching { unregisterReceiver(batteryReceiver) }
        runCatching {
            val adapter = bluetoothManager?.adapter
            a2dpProxy?.let { adapter?.closeProfileProxy(BluetoothProfile.A2DP, it) }
            headsetProxy?.let { adapter?.closeProfileProxy(BluetoothProfile.HEADSET, it) }
        }
        runCatching { connectivityManager.unregisterNetworkCallback(networkCallback) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            thermalListener?.let { runCatching { powerManager.removeThermalStatusListener(it) } }
        }
        watchBridge.stop()
        mediaBridge.stopObserving()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "redline_cockpit_channel"
        const val NOTIF_ID = 1001
        private const val ACTION_BT_BATTERY_LEVEL_CHANGED = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
        private const val EXTRA_BT_BATTERY_LEVEL = "android.bluetooth.device.extra.BATTERY_LEVEL"
    }
}
