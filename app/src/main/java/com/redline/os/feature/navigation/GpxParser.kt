package com.redline.os.feature.navigation

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Lightweight zero-dependency GPX track/route parser using Android's XmlPullParser.
 * Hardened against XXE/DTD expansion, coordinate NaN/overflow, and huge-file DoS.
 * Supports <trkpt>, <rtept>, and fallback <wpt> coordinates.
 */
object GpxParser {

    private const val MAX_POINTS = 50_000
    private const val MAX_LABEL_LEN = 100

    fun parse(inputStream: InputStream, fallbackLabel: String): RouteResult? {
        return runCatching {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            runCatching {
                parser.setFeature("http://xmlpull.org/v1/doc/features.html#process-docdecl", false)
            }
            parser.setInput(inputStream, null)

            var routeName: String? = null
            val trackPts = mutableListOf<GeoPoint>()
            val routePts = mutableListOf<GeoPoint>()
            val wayPts = mutableListOf<GeoPoint>()
            var currentTag: String? = null
            var totalParsed = 0

            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        val name = parser.name?.lowercase().orEmpty()
                        currentTag = name
                        if ((name == "trkpt" || name == "rtept" || name == "wpt") && totalParsed < MAX_POINTS) {
                            val lat = parser.getAttributeValue(null, "lat")?.toDoubleOrNull()
                            val lon = parser.getAttributeValue(null, "lon")?.toDoubleOrNull()
                            if (lat != null && lon != null &&
                                lat.isFinite() && lon.isFinite() &&
                                lat in -90.0..90.0 && lon in -180.0..180.0
                            ) {
                                val pt = GeoPoint(lat, lon)
                                when (name) {
                                    "trkpt" -> trackPts.add(pt)
                                    "rtept" -> routePts.add(pt)
                                    "wpt" -> wayPts.add(pt)
                                }
                                totalParsed++
                            }
                        }
                    }
                    XmlPullParser.TEXT -> {
                        if (currentTag == "name" && routeName.isNullOrBlank()) {
                            val text = parser.text?.trim()?.take(MAX_LABEL_LEN)
                            if (!text.isNullOrEmpty()) routeName = text
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        currentTag = null
                    }
                }
                eventType = parser.next()
            }

            val coords = when {
                trackPts.size >= 2 -> trackPts
                routePts.size >= 2 -> routePts
                wayPts.size >= 2 -> wayPts
                else -> return@runCatching null
            }

            val distKm = totalDistanceKm(coords)
            // Estimate ~55 km/h average touring speed for GPX ETA
            val durMins = ((distKm / 55.0) * 60.0).toInt().coerceAtLeast(1)
            val label = (routeName?.ifBlank { null } ?: fallbackLabel).take(MAX_LABEL_LEN)

            RouteResult(
                destinationLabel = label,
                coordinates = coords,
                distanceKm = distKm,
                durationMinutes = durMins,
                steps = listOf(
                    TurnStep(
                        instruction = "Follow GPX: $label",
                        distanceMeters = distKm * 1000.0,
                        maneuverType = "depart",
                        modifier = ""
                    )
                ),
                profile = RouteProfile.TWISTY
            )
        }.getOrNull()
    }

    private fun totalDistanceKm(points: List<GeoPoint>): Double {
        var total = 0.0
        for (i in 1 until points.size) {
            total += haversineKm(points[i - 1], points[i])
        }
        return total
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
}
