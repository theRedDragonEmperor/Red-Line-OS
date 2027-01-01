package com.redline.os.feature.media

import android.content.Context
import android.content.Intent
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.provider.Settings

data class AudioOutputSummary(
    val label: String,
    val isBluetooth: Boolean,
    val connectedCount: Int,
)

/**
 * Resolves the active audio output route (Helmet BT / Earbuds / Speaker / Wired)
 * and opens Android's native Media Output Switcher / Volume Panel cleanly.
 */
object AudioOutputHelper {

    fun currentRoute(context: Context): AudioOutputSummary {
        val am = (context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)
            ?: return AudioOutputSummary("Speaker", isBluetooth = false, connectedCount = 0)
        val outputs = runCatching {
            am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        }.getOrDefault(emptyArray())

        val btDevice = outputs.firstOrNull { d ->
            d.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                d.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && d.type == AudioDeviceInfo.TYPE_BLE_HEADSET) ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && d.type == AudioDeviceInfo.TYPE_BLE_SPEAKER)
        }
        if (btDevice != null) {
            val name = btDevice.productName?.toString()?.trim().takeUnless { it.isNullOrBlank() } ?: "Bluetooth"
            return AudioOutputSummary(
                label = name,
                isBluetooth = true,
                connectedCount = outputs.size,
            )
        }
        val wired = outputs.firstOrNull { d ->
            d.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                d.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                d.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
        if (wired != null) {
            return AudioOutputSummary("Wired", isBluetooth = false, connectedCount = outputs.size)
        }
        return AudioOutputSummary("Speaker", isBluetooth = false, connectedCount = outputs.size)
    }

    /**
     * Opens the best available native Android output switcher:
     * 1) SystemUI Media Output Switcher dialog (Android 11+ / Pixel / Samsung / OnePlus)
     * 2) Settings.Panel.ACTION_VOLUME (Android 10+)
     * 3) Bluetooth Settings fallback
     */
    fun openOutputSwitcher(context: Context): Boolean {
        val intents = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(
                    Intent("com.android.settings.panel.action.MEDIA_OUTPUT")
                        .putExtra("com.android.settings.panel.extra.PACKAGE_NAME", context.packageName)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(
                    Intent(Settings.Panel.ACTION_VOLUME)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            add(
                Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
        for (intent in intents) {
            val launched = runCatching { context.startActivity(intent) }.isSuccess
            if (launched) return true
        }
        return false
    }
}
