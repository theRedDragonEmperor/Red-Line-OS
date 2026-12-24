package com.redline.os.feature.watch

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothGattServer
import android.bluetooth.BluetoothGattServerCallback
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.BluetoothLeAdvertiser
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelUuid
import android.util.Log
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Clean WearOS Data Layer / MessageClient contract (v2 companion ready).
 */
interface WearOsMessageBridge {
    fun sendHudUpdate(speedKmh: Int, turnText: String, overspeed: Boolean)
    fun sendSosState(active: Boolean, secondsLeft: Int)
    var onWatchSosCommand: ((WatchSosCommand) -> Unit)?
    var onWatchMediaCommand: ((WatchMediaCommand) -> Unit)?
}

enum class WatchSosCommand { CANCEL, SEND_NOW, TRIGGER }
enum class WatchMediaCommand { PLAY_PAUSE, NEXT, PREV }

data class WatchBridgeState(
    val appleWatchConnected: Boolean = false,
    val wearOsConnected: Boolean = false,
    val gattServerActive: Boolean = false,
    val advertisingActive: Boolean = false,
    val connectedDeviceName: String = "",
    val lastSyncedSummary: String = "",
    val lastError: String? = null
)

/**
 * Hardened Android BluetoothGattServer + BLE Advertiser peripheral for Apple Watch Ultra
 * (CoreBluetooth) and WearOS companion bridge.
 *
 * Security protocols:
 * - Encrypted (bonded) BLE link required for HUD/Media reads and SOS/Media command writes
 * - Strict payload length bound & cooldown rate limiting on incoming watch commands
 * - Thread-safe connected device tracking & explicit Android 12+ permission checks
 */
@Singleton
class WatchCompanionBridge @Inject constructor(
    @ApplicationContext private val context: Context
) : WearOsMessageBridge {

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private var gattServer: BluetoothGattServer? = null
    private var advertiser: BluetoothLeAdvertiser? = null
    private var hudChar: BluetoothGattCharacteristic? = null
    private var sosChar: BluetoothGattCharacteristic? = null
    private var mediaChar: BluetoothGattCharacteristic? = null
    private val connectedDevices = ConcurrentHashMap.newKeySet<BluetoothDevice>()
    private val lastSosCmdMs = AtomicLong(0L)
    private val lastMediaCmdMs = AtomicLong(0L)

    private val _state = MutableStateFlow(WatchBridgeState())
    val state: StateFlow<WatchBridgeState> = _state.asStateFlow()

    override var onWatchSosCommand: ((WatchSosCommand) -> Unit)? = null
    override var onWatchMediaCommand: ((WatchMediaCommand) -> Unit)? = null

    private fun hasBtConnectPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else true

    private fun hasBtAdvertisePermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_ADVERTISE) ==
                PackageManager.PERMISSION_GRANTED
        } else true

    private val advertiseCallback = object : AdvertiseCallback() {
        override fun onStartSuccess(settingsInEffect: AdvertiseSettings?) {
            _state.update { it.copy(advertisingActive = true, lastError = null) }
        }

        override fun onStartFailure(errorCode: Int) {
            val msg = when (errorCode) {
                ADVERTISE_FAILED_FEATURE_UNSUPPORTED -> "BLE advertising not supported on this device"
                ADVERTISE_FAILED_DATA_TOO_LARGE -> "BLE advertise payload too large"
                ADVERTISE_FAILED_TOO_MANY_ADVERTISERS -> "Too many BLE advertisers active"
                else -> "BLE advertise failed (code $errorCode)"
            }
            _state.update { it.copy(advertisingActive = false, lastError = msg) }
        }
    }

    private val gattCallback = object : BluetoothGattServerCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(device: BluetoothDevice, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                connectedDevices.add(device)
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                connectedDevices.remove(device)
            }
            val firstName = if (hasBtConnectPermission()) {
                connectedDevices.firstOrNull()?.name?.trim().orEmpty()
            } else ""
            _state.update {
                it.copy(
                    appleWatchConnected = connectedDevices.isNotEmpty(),
                    connectedDeviceName = firstName
                )
            }
        }

        override fun onCharacteristicWriteRequest(
            device: BluetoothDevice,
            requestId: Int,
            characteristic: BluetoothGattCharacteristic,
            preparedWrite: Boolean,
            responseNeeded: Boolean,
            offset: Int,
            value: ByteArray?
        ) {
            val isAllowedChar = characteristic.uuid == SOS_CHAR_UUID || characteristic.uuid == MEDIA_CHAR_UUID
            if (!isAllowedChar || preparedWrite || offset != 0 || value == null || value.size > MAX_CMD_BYTES) {
                if (responseNeeded && hasBtConnectPermission()) {
                    @SuppressLint("MissingPermission")
                    runCatching {
                        gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_INVALID_ATTRIBUTE_LENGTH, offset, null)
                    }
                }
                return
            }

            val now = System.currentTimeMillis()
            val cmd = value.toString(Charsets.UTF_8).trim().uppercase(Locale.US)
            if (characteristic.uuid == SOS_CHAR_UUID) {
                val prev = lastSosCmdMs.get()
                if (now - prev >= SOS_CMD_COOLDOWN_MS && lastSosCmdMs.compareAndSet(prev, now)) {
                    when (cmd) {
                        "CANCEL" -> onWatchSosCommand?.invoke(WatchSosCommand.CANCEL)
                        "SEND" -> onWatchSosCommand?.invoke(WatchSosCommand.SEND_NOW)
                        "TRIGGER" -> onWatchSosCommand?.invoke(WatchSosCommand.TRIGGER)
                    }
                }
            } else if (characteristic.uuid == MEDIA_CHAR_UUID) {
                val prev = lastMediaCmdMs.get()
                if (now - prev >= MEDIA_CMD_COOLDOWN_MS && lastMediaCmdMs.compareAndSet(prev, now)) {
                    when (cmd) {
                        "PLAY_PAUSE", "TOGGLE" -> onWatchMediaCommand?.invoke(WatchMediaCommand.PLAY_PAUSE)
                        "NEXT" -> onWatchMediaCommand?.invoke(WatchMediaCommand.NEXT)
                        "PREV" -> onWatchMediaCommand?.invoke(WatchMediaCommand.PREV)
                    }
                }
            }

            if (responseNeeded && hasBtConnectPermission()) {
                @SuppressLint("MissingPermission")
                runCatching {
                    gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, null)
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun startBleGattServer(): Boolean {
        if (gattServer != null) return true
        if (!hasBtConnectPermission()) {
            _state.update { it.copy(gattServerActive = false, lastError = "Grant Nearby Devices permission") }
            return false
        }
        val adapter = bluetoothManager?.adapter
        if (adapter == null || !adapter.isEnabled) {
            _state.update { it.copy(gattServerActive = false, lastError = "Turn on Bluetooth to pair watch") }
            return false
        }
        return try {
            val server = bluetoothManager.openGattServer(context, gattCallback) ?: return false
            val service = BluetoothGattService(REDLINE_SERVICE_UUID, BluetoothGattService.SERVICE_TYPE_PRIMARY)

            val hChar = BluetoothGattCharacteristic(
                HUD_CHAR_UUID,
                BluetoothGattCharacteristic.PROPERTY_READ or BluetoothGattCharacteristic.PROPERTY_NOTIFY,
                BluetoothGattCharacteristic.PERMISSION_READ_ENCRYPTED
            ).apply { addEncryptedCccd() }

            val sChar = BluetoothGattCharacteristic(
                SOS_CHAR_UUID,
                BluetoothGattCharacteristic.PROPERTY_READ or
                    BluetoothGattCharacteristic.PROPERTY_WRITE or
                    BluetoothGattCharacteristic.PROPERTY_NOTIFY,
                BluetoothGattCharacteristic.PERMISSION_READ_ENCRYPTED or
                    BluetoothGattCharacteristic.PERMISSION_WRITE_ENCRYPTED
            ).apply { addEncryptedCccd() }

            val mChar = BluetoothGattCharacteristic(
                MEDIA_CHAR_UUID,
                BluetoothGattCharacteristic.PROPERTY_READ or
                    BluetoothGattCharacteristic.PROPERTY_WRITE or
                    BluetoothGattCharacteristic.PROPERTY_NOTIFY,
                BluetoothGattCharacteristic.PERMISSION_READ_ENCRYPTED or
                    BluetoothGattCharacteristic.PERMISSION_WRITE_ENCRYPTED
            ).apply { addEncryptedCccd() }

            service.addCharacteristic(hChar)
            service.addCharacteristic(sChar)
            service.addCharacteristic(mChar)
            server.addService(service)

            hudChar = hChar
            sosChar = sChar
            mediaChar = mChar
            gattServer = server
            _state.update { it.copy(gattServerActive = true, lastError = null) }
            true
        } catch (se: SecurityException) {
            Log.w(TAG, "BLE GATT permission denied: ${se.message}")
            _state.update { it.copy(gattServerActive = false, lastError = "Bluetooth permission denied") }
            false
        } catch (t: Throwable) {
            Log.w(TAG, "BLE GATT server unavailable: ${t.message}")
            _state.update { it.copy(gattServerActive = false, lastError = "BLE GATT unavailable") }
            false
        }
    }

    /** Starts BLE peripheral advertising so Apple Watch Ultra / WearOS scanners can discover RedLine OS. */
    @SuppressLint("MissingPermission")
    fun startAdvertising(): Boolean {
        if (!hasBtAdvertisePermission()) {
            _state.update { it.copy(advertisingActive = false, lastError = "Grant Bluetooth Advertise permission") }
            return false
        }
        val adapter = bluetoothManager?.adapter
        if (adapter == null || !adapter.isEnabled) {
            _state.update { it.copy(advertisingActive = false, lastError = "Enable Bluetooth first") }
            return false
        }
        if (gattServer == null) startBleGattServer()
        val adv = adapter.bluetoothLeAdvertiser
        if (adv == null) {
            _state.update { it.copy(advertisingActive = false, lastError = "BLE peripheral mode unsupported") }
            return false
        }
        stopAdvertising()
        return try {
            val settings = AdvertiseSettings.Builder()
                .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_BALANCED)
                .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
                .setConnectable(true)
                .build()
            val data = AdvertiseData.Builder()
                .setIncludeDeviceName(false)
                .addServiceUuid(ParcelUuid(REDLINE_SERVICE_UUID))
                .build()
            val scanResp = AdvertiseData.Builder()
                .setIncludeDeviceName(true)
                .build()
            advertiser = adv
            adv.startAdvertising(settings, data, scanResp, advertiseCallback)
            true
        } catch (t: Throwable) {
            Log.w(TAG, "startAdvertising failed: ${t.message}")
            _state.update { it.copy(advertisingActive = false, lastError = "Unable to start BLE broadcast") }
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun stopAdvertising() {
        val adv = advertiser
        advertiser = null
        if (adv != null && hasBtAdvertisePermission()) {
            runCatching { adv.stopAdvertising(advertiseCallback) }
        }
        _state.update { it.copy(advertisingActive = false) }
    }

    private fun BluetoothGattCharacteristic.addEncryptedCccd() {
        addDescriptor(
            BluetoothGattDescriptor(
                CCCD_UUID,
                BluetoothGattDescriptor.PERMISSION_READ_ENCRYPTED or
                    BluetoothGattDescriptor.PERMISSION_WRITE_ENCRYPTED
            )
        )
    }

    /** Rich configurable HUD snapshot honoring rider's selected watch display options. */
    fun sendHudSnapshot(
        speedKmh: Int,
        speedLimitKmh: Int,
        turnText: String,
        etaText: String,
        distLeftKm: Double,
        overspeedBuzz: Boolean,
        mediaTitle: String,
        isPlaying: Boolean,
        showSpeed: Boolean,
        showTurn: Boolean,
        showEta: Boolean,
        showMedia: Boolean
    ) {
        val hudParts = mutableListOf<String>()
        if (showSpeed) hudParts.add("SPD=$speedKmh|LIM=$speedLimitKmh")
        if (showTurn) hudParts.add("TURN=${turnText.replace("|", " ").take(24)}")
        if (showEta) hudParts.add(String.format(Locale.US, "ETA=%s|LEFT=%.1f", etaText.take(12), distLeftKm))
        hudParts.add("BUZZ=${if (overspeedBuzz) 1 else 0}")
        val hudPayload = hudParts.joinToString("|")

        if (connectedDevices.isNotEmpty()) {
            hudChar?.let { ch -> notifyAllDevices(ch, hudPayload.toByteArray(Charsets.UTF_8)) }
            if (showMedia) {
                val safeTrack = mediaTitle.replace("|", " ").take(28)
                val mPayload = "PLAY=${if (isPlaying) 1 else 0}|TRK=$safeTrack"
                mediaChar?.let { ch -> notifyAllDevices(ch, mPayload.toByteArray(Charsets.UTF_8)) }
            }
        }
        val summary = hudPayload.take(60)
        _state.update { if (it.lastSyncedSummary == summary) it else it.copy(lastSyncedSummary = summary) }
    }

    override fun sendHudUpdate(speedKmh: Int, turnText: String, overspeed: Boolean) {
        val ch = hudChar ?: return
        val safeTurn = turnText.replace("|", " ").take(24)
        val payload = "SPD=$speedKmh|TURN=$safeTurn|BUZZ=${if (overspeed) 1 else 0}"
        notifyAllDevices(ch, payload.toByteArray(Charsets.UTF_8))
        _state.update { it.copy(lastSyncedSummary = payload) }
    }

    override fun sendSosState(active: Boolean, secondsLeft: Int) {
        val ch = sosChar ?: return
        val bytes = "SOS=${if (active) 1 else 0}|SEC=$secondsLeft".toByteArray(Charsets.UTF_8)
        notifyAllDevices(ch, bytes)
    }

    fun sendTestHapticBuzz() {
        val payload = "SPD=0|BUZZ=1|TEST=1"
        hudChar?.let { notifyAllDevices(it, payload.toByteArray(Charsets.UTF_8)) }
        _state.update { it.copy(lastSyncedSummary = "Test haptic buzz sent") }
    }

    @SuppressLint("MissingPermission")
    private fun notifyAllDevices(ch: BluetoothGattCharacteristic, bytes: ByteArray) {
        if (!hasBtConnectPermission()) return
        val srv = gattServer ?: return
        @Suppress("DEPRECATION")
        ch.value = bytes
        for (dev in connectedDevices) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    srv.notifyCharacteristicChanged(dev, ch, false, bytes)
                } else {
                    @Suppress("DEPRECATION")
                    srv.notifyCharacteristicChanged(dev, ch, false)
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun stop() {
        stopAdvertising()
        runCatching { gattServer?.close() }
        gattServer = null
        hudChar = null
        sosChar = null
        mediaChar = null
        connectedDevices.clear()
        _state.value = WatchBridgeState()
    }

    companion object {
        private const val TAG = "RedLineWatch"
        private const val MAX_CMD_BYTES = 32
        private const val SOS_CMD_COOLDOWN_MS = 1_500L
        private const val MEDIA_CMD_COOLDOWN_MS = 400L
        val REDLINE_SERVICE_UUID: UUID = UUID.fromString("0000AB00-0000-1000-8000-00805F9B34FB")
        val HUD_CHAR_UUID: UUID = UUID.fromString("0000AB01-0000-1000-8000-00805F9B34FB")
        val SOS_CHAR_UUID: UUID = UUID.fromString("0000AB02-0000-1000-8000-00805F9B34FB")
        val MEDIA_CHAR_UUID: UUID = UUID.fromString("0000AB03-0000-1000-8000-00805F9B34FB")
        val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805F9B34FB")
    }
}
