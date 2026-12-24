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
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
}

enum class WatchSosCommand { CANCEL, SEND_NOW, TRIGGER }

data class WatchBridgeState(
    val appleWatchConnected: Boolean = false,
    val wearOsConnected: Boolean = false,
    val gattServerActive: Boolean = false
)

/**
 * Hardened Android BluetoothGattServer peripheral for Apple Watch Ultra (CoreBluetooth)
 * + WearOsMessageBridge implementation hook.
 * Security protocols:
 * - Encrypted (bonded) BLE link required for HUD reads and SOS command writes
 * - Strict payload length bound & 1.5s rate limit on incoming SOS commands
 * - Thread-safe connected device tracking & explicit BLUETOOTH_CONNECT permission checks
 */
@Singleton
class WatchCompanionBridge @Inject constructor(
    @ApplicationContext private val context: Context
) : WearOsMessageBridge {

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private var gattServer: BluetoothGattServer? = null
    private var hudChar: BluetoothGattCharacteristic? = null
    private var sosChar: BluetoothGattCharacteristic? = null
    private val connectedDevices = ConcurrentHashMap.newKeySet<BluetoothDevice>()
    private val lastSosCmdMs = AtomicLong(0L)

    private val _state = MutableStateFlow(WatchBridgeState())
    val state: StateFlow<WatchBridgeState> = _state.asStateFlow()

    override var onWatchSosCommand: ((WatchSosCommand) -> Unit)? = null

    private fun hasBtConnectPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    private val gattCallback = object : BluetoothGattServerCallback() {
        override fun onConnectionStateChange(device: BluetoothDevice, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                connectedDevices.add(device)
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                connectedDevices.remove(device)
            }
            _state.value = _state.value.copy(appleWatchConnected = connectedDevices.isNotEmpty())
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
            if (characteristic.uuid != SOS_CHAR_UUID || preparedWrite || offset != 0 || value == null || value.size > MAX_CMD_BYTES) {
                if (responseNeeded && hasBtConnectPermission()) {
                    @SuppressLint("MissingPermission")
                    runCatching {
                        gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_INVALID_ATTRIBUTE_LENGTH, offset, null)
                    }
                }
                return
            }

            // Rate-limit SOS commands to block rapid flooding from rogue or malfunctioning clients
            val now = System.currentTimeMillis()
            val prev = lastSosCmdMs.get()
            if (now - prev >= SOS_CMD_COOLDOWN_MS && lastSosCmdMs.compareAndSet(prev, now)) {
                val cmd = value.toString(Charsets.UTF_8).trim().uppercase()
                when (cmd) {
                    "CANCEL" -> onWatchSosCommand?.invoke(WatchSosCommand.CANCEL)
                    "SEND" -> onWatchSosCommand?.invoke(WatchSosCommand.SEND_NOW)
                    "TRIGGER" -> onWatchSosCommand?.invoke(WatchSosCommand.TRIGGER)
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
        if (!hasBtConnectPermission()) return false
        return try {
            val server = bluetoothManager?.openGattServer(context, gattCallback) ?: return false
            val service = BluetoothGattService(REDLINE_SERVICE_UUID, BluetoothGattService.SERVICE_TYPE_PRIMARY)

            val hChar = BluetoothGattCharacteristic(
                HUD_CHAR_UUID,
                BluetoothGattCharacteristic.PROPERTY_READ or BluetoothGattCharacteristic.PROPERTY_NOTIFY,
                BluetoothGattCharacteristic.PERMISSION_READ_ENCRYPTED
            ).apply {
                addDescriptor(
                    BluetoothGattDescriptor(
                        CCCD_UUID,
                        BluetoothGattDescriptor.PERMISSION_READ_ENCRYPTED or
                            BluetoothGattDescriptor.PERMISSION_WRITE_ENCRYPTED
                    )
                )
            }

            val sChar = BluetoothGattCharacteristic(
                SOS_CHAR_UUID,
                BluetoothGattCharacteristic.PROPERTY_READ or
                    BluetoothGattCharacteristic.PROPERTY_WRITE or
                    BluetoothGattCharacteristic.PROPERTY_NOTIFY,
                BluetoothGattCharacteristic.PERMISSION_READ_ENCRYPTED or
                    BluetoothGattCharacteristic.PERMISSION_WRITE_ENCRYPTED
            ).apply {
                addDescriptor(
                    BluetoothGattDescriptor(
                        CCCD_UUID,
                        BluetoothGattDescriptor.PERMISSION_READ_ENCRYPTED or
                            BluetoothGattDescriptor.PERMISSION_WRITE_ENCRYPTED
                    )
                )
            }

            service.addCharacteristic(hChar)
            service.addCharacteristic(sChar)
            server.addService(service)

            hudChar = hChar
            sosChar = sChar
            gattServer = server
            _state.value = _state.value.copy(gattServerActive = true)
            true
        } catch (se: SecurityException) {
            Log.w(TAG, "BLE GATT permission denied: ${se.message}")
            false
        } catch (t: Throwable) {
            Log.w(TAG, "BLE GATT server unavailable: ${t.message}")
            false
        }
    }

    @SuppressLint("MissingPermission")
    override fun sendHudUpdate(speedKmh: Int, turnText: String, overspeed: Boolean) {
        if (!hasBtConnectPermission()) return
        val ch = hudChar ?: return
        val safeTurn = turnText.replace("|", " ").take(24)
        val payload = "SPD=$speedKmh|TURN=$safeTurn|BUZZ=${if (overspeed) 1 else 0}"
        notifyAllDevices(ch, payload.toByteArray(Charsets.UTF_8))
    }

    @SuppressLint("MissingPermission")
    override fun sendSosState(active: Boolean, secondsLeft: Int) {
        if (!hasBtConnectPermission()) return
        val ch = sosChar ?: return
        val bytes = "SOS=${if (active) 1 else 0}|SEC=$secondsLeft".toByteArray(Charsets.UTF_8)
        notifyAllDevices(ch, bytes)
    }

    @SuppressLint("MissingPermission")
    private fun notifyAllDevices(ch: BluetoothGattCharacteristic, bytes: ByteArray) {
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
        runCatching { gattServer?.close() }
        gattServer = null
        hudChar = null
        sosChar = null
        connectedDevices.clear()
        _state.value = WatchBridgeState()
    }

    companion object {
        private const val TAG = "RedLineWatch"
        private const val MAX_CMD_BYTES = 32
        private const val SOS_CMD_COOLDOWN_MS = 1_500L
        val REDLINE_SERVICE_UUID: UUID = UUID.fromString("0000AB00-0000-1000-8000-00805F9B34FB")
        val HUD_CHAR_UUID: UUID = UUID.fromString("0000AB01-0000-1000-8000-00805F9B34FB")
        val SOS_CHAR_UUID: UUID = UUID.fromString("0000AB02-0000-1000-8000-00805F9B34FB")
        val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805F9B34FB")
    }
}
