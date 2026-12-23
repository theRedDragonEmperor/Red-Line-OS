package com.redline.os.feature.navigation

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 100% open-source, keyless OSRM routing repository with real turn-by-turn steps.
 * Twisty requests alternate scenic routes when available.
 */
@Singleton
class OsrmRoutingRepository @Inject constructor() {

    suspend fun fetchRoute(
        origin: GeoPoint,
        destination: GeoPoint,
        destLabel: String,
        profile: RouteProfile
    ): RouteResult? = withContext(Dispatchers.IO) {
        val altFlag = if (profile != RouteProfile.FASTEST) "&alternatives=3" else ""
        val urlStr = "https://router.project-osrm.org/route/v1/driving/" +
            "${origin.lng},${origin.lat};${destination.lng},${destination.lat}" +
            "?overview=full&geometries=geojson&steps=true$altFlag"

        // Single clean retry handles transient 429/503/timeout on public OSRM demo server
        val body = fetchBody(urlStr) ?: fetchBody(urlStr) ?: return@withContext null

        runCatching {
            val root = JSONObject(body)
            if (root.optString("code") != "Ok") return@runCatching null
            val routes = root.optJSONArray("routes") ?: return@runCatching null
            if (routes.length() == 0) return@runCatching null

            val idx = when (profile) {
                RouteProfile.TWISTY -> if (routes.length() > 1) 1 else 0
                RouteProfile.GRAVEL -> when {
                    routes.length() > 2 -> 2
                    routes.length() > 1 -> 1
                    else -> 0
                }
                RouteProfile.FASTEST -> 0
            }
            val rt = routes.getJSONObject(idx)

            val coordsArr = rt.getJSONObject("geometry").getJSONArray("coordinates")
            val pts = buildList {
                for (i in 0 until coordsArr.length()) {
                    val pair = coordsArr.getJSONArray(i)
                    add(GeoPoint(lat = pair.getDouble(1), lng = pair.getDouble(0)))
                }
            }

            val parsedSteps = buildList {
                val legs = rt.optJSONArray("legs")
                if (legs != null && legs.length() > 0) {
                    val stepsArr = legs.getJSONObject(0).optJSONArray("steps")
                    if (stepsArr != null) {
                        for (i in 0 until stepsArr.length()) {
                            val s = stepsArr.getJSONObject(i)
                            val m = s.optJSONObject("maneuver") ?: continue
                            val locArr = m.optJSONArray("location")
                            val pt = if (locArr != null && locArr.length() >= 2) {
                                GeoPoint(lat = locArr.getDouble(1), lng = locArr.getDouble(0))
                            } else null
                            add(
                                TurnStep(
                                    instruction = formatInstruction(
                                        type = m.optString("type", "continue"),
                                        modifier = m.optString("modifier", ""),
                                        road = s.optString("name", "")
                                    ),
                                    distanceMeters = s.optDouble("distance", 0.0),
                                    maneuverType = m.optString("type", "continue"),
                                    modifier = m.optString("modifier", ""),
                                    maneuverPoint = pt
                                )
                            )
                        }
                    }
                }
            }

            val distKm = (rt.optDouble("distance", 0.0) / 1000.0)
                .takeIf { it > 0.0 } ?: (haversineKm(origin, destination) * 1.22)
            val durMins = (rt.optDouble("duration", 0.0) / 60.0).toInt().coerceAtLeast(1)

            RouteResult(
                destinationLabel = destLabel,
                coordinates = pts,
                distanceKm = distKm,
                durationMinutes = durMins,
                steps = parsedSteps,
                profile = profile
            )
        }.getOrNull()
    }

    private fun fetchBody(urlStr: String): String? = runCatching {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 9000
            readTimeout = 12000
            setRequestProperty("User-Agent", "RedLineOS-Android/0.1")
        }
        try {
            if (conn.responseCode !in 200..299) null
            else conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun formatInstruction(type: String, modifier: String, road: String): String {
        val mod = modifier.replace('-', ' ').trim()
        val r = road.trim()
        val via = if (r.isNotEmpty()) " onto $r" else ""
        return when (type) {
            "arrive" -> if (r.isNotEmpty()) "Arrive at $r" else "Arrive at destination"
            "depart" -> if (r.isNotEmpty()) "Head ${mod.ifEmpty { "forward" }} on $r" else "Head ${mod.ifEmpty { "forward" }}"
            "roundabout", "rotary" -> "Roundabout$via"
            "fork", "merge" -> "Keep ${mod.ifEmpty { "right" }}$via"
            "turn" -> "Turn ${mod.ifEmpty { "ahead" }}$via"
            else -> if (r.isNotEmpty()) "Continue on $r" else "Continue ${mod.ifEmpty { "straight" }}"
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
}
