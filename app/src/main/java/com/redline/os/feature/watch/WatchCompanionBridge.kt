package com.redline.os.feature.watch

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
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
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
 * Android BluetoothGattServer peripheral for Apple Watch Ultra (CoreBluetooth)
 * + WearOsMessageBridge implementation hook.
 * Broadcasts speed, turn distance, overspeed haptic buzz flag, and handles bidirectional SOS commands.
 */
@Singleton
class WatchCompanionBridge @Inject constructor(
    @ApplicationContext private val context: Context
) : WearOsMessageBridge {

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private var gattServer: BluetoothGattServer? = null
    private var hudChar: BluetoothGattCharacteristic? = null
    private var sosChar: BluetoothGattCharacteristic? = null
    private val connectedDevices = mutableSetOf<BluetoothDevice>()

    private val _state = MutableStateFlow(WatchBridgeState())
    val state: StateFlow<WatchBridgeState> = _state.asStateFlow()

    override var onWatchSosCommand: ((WatchSosCommand) -> Unit)? = null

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
            if (characteristic.uuid == SOS_CHAR_UUID && value != null) {
                val cmd = value.toString(Charsets.UTF_8).trim().uppercase()
                when (cmd) {
                    "CANCEL" -> onWatchSosCommand?.invoke(WatchSosCommand.CANCEL)
                    "SEND" -> onWatchSosCommand?.invoke(WatchSosCommand.SEND_NOW)
                    "TRIGGER" -> onWatchSosCommand?.invoke(WatchSosCommand.TRIGGER)
                }
            }
            if (responseNeeded) {
                @SuppressLint("MissingPermission")
                gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, value)
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun startBleGattServer(): Boolean {
        if (gattServer != null) return true
        return runCatching {
            val server = bluetoothManager?.openGattServer(context, gattCallback) ?: return false
            val service = BluetoothGattService(REDLINE_SERVICE_UUID, BluetoothGattService.SERVICE_TYPE_PRIMARY)

            val hChar = BluetoothGattCharacteristic(
                HUD_CHAR_UUID,
                BluetoothGattCharacteristic.PROPERTY_READ or BluetoothGattCharacteristic.PROPERTY_NOTIFY,
                BluetoothGattCharacteristic.PERMISSION_READ
            ).apply {
                addDescriptor(
                    BluetoothGattDescriptor(
                        CCCD_UUID,
                        BluetoothGattDescriptor.PERMISSION_READ or BluetoothGattDescriptor.PERMISSION_WRITE
                    )
                )
            }

            val sChar = BluetoothGattCharacteristic(
                SOS_CHAR_UUID,
                BluetoothGattCharacteristic.PROPERTY_READ or
                    BluetoothGattCharacteristic.PROPERTY_WRITE or
                    BluetoothGattCharacteristic.PROPERTY_NOTIFY,
                BluetoothGattCharacteristic.PERMISSION_READ or BluetoothGattCharacteristic.PERMISSION_WRITE
            )

            service.addCharacteristic(hChar)
            service.addCharacteristic(sChar)
            server.addService(service)

            hudChar = hChar
            sosChar = sChar
            gattServer = server
            _state.value = _state.value.copy(gattServerActive = true)
            true
        }.onFailure {
            Log.w(TAG, "BLE GATT server unavailable: ${it.message}")
        }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    override fun sendHudUpdate(speedKmh: Int, turnText: String, overspeed: Boolean) {
        val ch = hudChar ?: return
        val payload = "SPD=$speedKmh|TURN=${turnText.take(24)}|BUZZ=${if (overspeed) 1 else 0}"
        val bytes = payload.toByteArray(Charsets.UTF_8)
        @Suppress("DEPRECATION")
        ch.value = bytes
        val srv = gattServer ?: return
        for (dev in connectedDevices.toList()) {
            runCatching {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                    srv.notifyCharacteristicChanged(dev, ch, false, bytes)
                } else {
                    @Suppress("DEPRECATION")
                    srv.notifyCharacteristicChanged(dev, ch, false)
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    override fun sendSosState(active: Boolean, secondsLeft: Int) {
        val ch = sosChar ?: return
        val bytes = "SOS=${if (active) 1 else 0}|SEC=$secondsLeft".toByteArray(Charsets.UTF_8)
        @Suppress("DEPRECATION")
        ch.value = bytes
        val srv = gattServer ?: return
        for (dev in connectedDevices.toList()) {
            runCatching {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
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
        connectedDevices.clear()
        _state.value = WatchBridgeState()
    }

    companion object {
        private const val TAG = "RedLineWatch"
        val REDLINE_SERVICE_UUID: UUID = UUID.fromString("0000AB00-0000-1000-8000-00805F9B34FB")
        val HUD_CHAR_UUID: UUID = UUID.fromString("0000AB01-0000-1000-8000-00805F9B34FB")
        val SOS_CHAR_UUID: UUID = UUID.fromString("0000AB02-0000-1000-8000-00805F9B34FB")
        val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805F9B34FB")
    }
}
