package com.redline.os.feature.navigation

import android.content.Context
import com.redline.os.core.database.RideEntity
import com.redline.os.core.database.TrackPointEntity
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Exports finished Room rides + batched TrackPoints to standard GPX 1.1 XML files.
 */
object GpxExporter {

    fun exportRide(context: Context, ride: RideEntity, points: List<TrackPointEntity>): File? {
        return runCatching {
            val dir = File(context.getExternalFilesDir("gpx"), "").apply { mkdirs() }
            val safeName = ride.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(36).ifBlank { "ride_${ride.id}" }
            val file = File(dir, "${safeName}_${ride.id}.gpx")
            val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }

            val xml = buildString {
                appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
                appendLine("""<gpx version="1.1" creator="RedLine OS" xmlns="http://www.topografix.com/GPX/1/1">""")
                appendLine("  <metadata><name>${escapeXml(ride.title)}</name><time>${iso.format(Date(ride.startedAt))}</time></metadata>")
                appendLine("  <trk>")
                appendLine("    <name>${escapeXml(ride.title)}</name>")
                appendLine("    <trkseg>")
                for (pt in points) {
                    appendLine("""      <trkpt lat="${pt.lat}" lon="${pt.lng}"><ele>${pt.altitudeM}</ele><time>${iso.format(Date(pt.timestamp))}</time></trkpt>""")
                }
                appendLine("    </trkseg>")
                appendLine("  </trk>")
                appendLine("</gpx>")
            }
            file.writeText(xml, Charsets.UTF_8)
            file
        }.getOrNull()
    }

    private fun escapeXml(s: String): String =
        s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
}
