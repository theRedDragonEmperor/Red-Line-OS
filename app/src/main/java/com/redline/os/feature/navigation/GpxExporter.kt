package com.redline.os.feature.navigation

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.redline.os.core.database.RideEntity
import com.redline.os.core.database.TrackPointEntity
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

/**
 * Exports finished Room rides + high-precision TrackPoints to rich, standards-compliant GPX 1.1 XML.
 * Includes:
 * - Full metadata summary (distance, duration, max/avg speed, peak L/R lean, bike name, bounding box)
 * - Start & Finish <wpt> markers
 * - Per-point elevation, timestamp, standard <speed> (m/s), and RedLine <extensions> (km/h, lean°)
 * - Safe XML escaping, canonical directory containment, and cross-app share sheet helper
 */
object GpxExporter {

    fun exportRide(
        context: Context,
        ride: RideEntity,
        points: List<TrackPointEntity>,
        bikeLabel: String? = null
    ): File? {
        return runCatching {
            val validPoints = points.filter { it.lat.isFinite() && it.lng.isFinite() && it.lat in -90.0..90.0 && it.lng in -180.0..180.0 }
            if (validPoints.size < 2) return@runCatching null

            val dir = File(context.getExternalFilesDir("gpx"), "").apply { mkdirs() }
            val safeName = ride.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(36).ifBlank { "ride_${ride.id}" }
            val file = File(dir, "${safeName}_${ride.id}.gpx")
            if (file.canonicalFile.parentFile != dir.canonicalFile) return@runCatching null

            val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }

            val startPt = validPoints.first()
            val endPt = validPoints.last()
            val startMs = startPt.timestamp.coerceAtMost(ride.startedAt.takeIf { it > 0L } ?: startPt.timestamp)
            val endMs = (ride.endedAt ?: endPt.timestamp).coerceAtLeast(startMs)
            val durationSec = ((endMs - startMs) / 1000L).coerceAtLeast(0L)
            val durationLabel = formatDuration(durationSec)

            val distKm = ride.distanceMeters / 1000.0
            val avgSpeedKmh = validPoints.map { it.speedKmh }.filter { it > 1f }.takeIf { it.isNotEmpty() }?.average()?.toFloat()
                ?: if (durationSec > 0L) ((distKm / (durationSec / 3600.0))).toFloat() else 0f
            val maxSpeedKmh = maxOf(ride.maxSpeedKmh, validPoints.maxOfOrNull { it.speedKmh } ?: 0f)
            val maxLeanLeft = maxOf(ride.maxLeanLeftDeg, validPoints.filter { it.leanDeg < 0f }.maxOfOrNull { abs(it.leanDeg) } ?: 0f)
            val maxLeanRight = maxOf(ride.maxLeanRightDeg, validPoints.filter { it.leanDeg > 0f }.maxOfOrNull { it.leanDeg } ?: 0f)

            val minLat = validPoints.minOf { it.lat }
            val maxLat = validPoints.maxOf { it.lat }
            val minLon = validPoints.minOf { it.lng }
            val maxLon = validPoints.maxOf { it.lng }

            val summaryDesc = buildString {
                append("RedLine OS Ride Summary | ")
                append(String.format(Locale.US, "Distance: %.2f km | ", distKm))
                append("Duration: $durationLabel | ")
                append(String.format(Locale.US, "Max: %.0f km/h | Avg: %.0f km/h | ", maxSpeedKmh, avgSpeedKmh))
                append(String.format(Locale.US, "Peak Lean L: %.0f° / R: %.0f°", maxLeanLeft, maxLeanRight))
                if (!bikeLabel.isNullOrBlank()) append(" | Bike: $bikeLabel")
                append(String.format(Locale.US, " | Start: %.5f,%.5f | End: %.5f,%.5f", startPt.lat, startPt.lng, endPt.lat, endPt.lng))
            }

            val xml = buildString(capacity = validPoints.size * 180 + 1024) {
                appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
                appendLine(
                    """<gpx version="1.1" creator="RedLine OS" """ +
                        """xmlns="http://www.topografix.com/GPX/1/1" """ +
                        """xmlns:rl="https://redlineos.app/gpx/1">"""
                )
                appendLine("  <metadata>")
                appendLine("    <name>${escapeXml(ride.title)}</name>")
                appendLine("    <desc>${escapeXml(summaryDesc)}</desc>")
                appendLine("    <author><name>RedLine OS</name></author>")
                appendLine("    <time>${iso.format(Date(startMs))}</time>")
                appendLine(
                    String.format(
                        Locale.US,
                        """    <bounds minlat="%.6f" minlon="%.6f" maxlat="%.6f" maxlon="%.6f" />""",
                        minLat, minLon, maxLat, maxLon
                    )
                )
                appendLine("  </metadata>")

                // Start & Finish waypoint markers
                appendLine(String.format(Locale.US, """  <wpt lat="%.6f" lon="%.6f">""", startPt.lat, startPt.lng))
                appendLine(String.format(Locale.US, "    <ele>%.1f</ele>", startPt.altitudeM))
                appendLine("    <time>${iso.format(Date(startPt.timestamp))}</time>")
                appendLine("    <name>Start</name>")
                appendLine("    <desc>${escapeXml("Start of ${ride.title}")}</desc>")
                appendLine("    <sym>Flag, Green</sym>")
                appendLine("  </wpt>")

                appendLine(String.format(Locale.US, """  <wpt lat="%.6f" lon="%.6f">""", endPt.lat, endPt.lng))
                appendLine(String.format(Locale.US, "    <ele>%.1f</ele>", endPt.altitudeM))
                appendLine("    <time>${iso.format(Date(endPt.timestamp))}</time>")
                appendLine("    <name>Finish</name>")
                appendLine(
                    "    <desc>${
                        escapeXml(
                            String.format(Locale.US, "Finish • %.2f km • %s • Max %.0f km/h", distKm, durationLabel, maxSpeedKmh)
                        )
                    }</desc>"
                )
                appendLine("    <sym>Flag, Red</sym>")
                appendLine("  </wpt>")

                appendLine("  <trk>")
                appendLine("    <name>${escapeXml(ride.title)}</name>")
                appendLine("    <desc>${escapeXml(summaryDesc)}</desc>")
                appendLine("    <type>Motorcycling</type>")
                appendLine("    <trkseg>")
                for (pt in validPoints) {
                    val speedMs = (pt.speedKmh / 3.6f).coerceAtLeast(0f)
                    appendLine(String.format(Locale.US, """      <trkpt lat="%.6f" lon="%.6f">""", pt.lat, pt.lng))
                    appendLine(String.format(Locale.US, "        <ele>%.1f</ele>", pt.altitudeM))
                    appendLine("        <time>${iso.format(Date(pt.timestamp))}</time>")
                    appendLine(String.format(Locale.US, "        <speed>%.2f</speed>", speedMs))
                    appendLine("        <extensions>")
                    appendLine(String.format(Locale.US, "          <rl:speed_kmh>%.1f</rl:speed_kmh>", pt.speedKmh))
                    appendLine(String.format(Locale.US, "          <rl:lean_deg>%.1f</rl:lean_deg>", pt.leanDeg))
                    appendLine("        </extensions>")
                    appendLine("      </trkpt>")
                }
                appendLine("    </trkseg>")
                appendLine("  </trk>")
                appendLine("</gpx>")
            }
            file.writeText(xml, Charsets.UTF_8)
            file
        }.getOrNull()
    }

    /** Opens Android's share sheet to send the .gpx file to WhatsApp, Strava, Relive, Komoot, Google Earth, Drive, Telegram, etc. */
    fun shareGpxFile(context: Context, gpxFile: File, rideTitle: String): Boolean {
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                gpxFile
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/gpx+xml"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "$rideTitle • RedLine OS GPX")
                putExtra(Intent.EXTRA_TEXT, "Ride track exported from RedLine OS: $rideTitle")
                clipData = ClipData.newUri(context.contentResolver, gpxFile.name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "Share Ride GPX").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    private fun formatDuration(totalSec: Long): String {
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        return if (h > 0L) String.format(Locale.US, "%dh %02dm %02ds", h, m, s)
        else String.format(Locale.US, "%dm %02ds", m, s)
    }

    private fun escapeXml(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
