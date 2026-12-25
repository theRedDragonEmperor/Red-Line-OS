package com.redline.os.feature.safety

import com.redline.os.core.model.CockpitTelemetryState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Formats a concise, WhatsApp/SMS-ready live ride beacon message with a pinpoint map URL.
 */
object RideBeaconFormatter {

    fun buildMessage(
        telemetry: CockpitTelemetryState,
        destinationLabel: String = "",
        nowMillis: Long = System.currentTimeMillis(),
    ): String {
        val lat = String.format(Locale.US, "%.6f", telemetry.latitude)
        val lng = String.format(Locale.US, "%.6f", telemetry.longitude)
        val timeStr = SimpleDateFormat("hh:mm a", Locale.US).format(Date(nowMillis))
        val mapUrl = "https://maps.google.com/?q=$lat,$lng"

        return buildString {
            appendLine("RedLine OS Live Ride Beacon ($timeStr)")
            if (telemetry.isRouteActive && destinationLabel.isNotBlank()) {
                appendLine("Heading to: $destinationLabel")
                appendLine("ETA: ${telemetry.etaText} (${String.format(Locale.US, "%.1f", telemetry.distLeftKm)} km left)")
            }
            appendLine("Speed: ${telemetry.speedKmh.toInt()} km/h | Battery: ${telemetry.batteryPct}%")
            append("Pin: $mapUrl")
        }
    }
}
