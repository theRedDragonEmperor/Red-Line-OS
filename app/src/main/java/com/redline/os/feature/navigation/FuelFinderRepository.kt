package com.redline.os.feature.navigation

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class FuelStop(
    val name: String,
    val point: GeoPoint,
    val distanceKm: Double
)

/**
 * 100% keyless OpenStreetMap Overpass petrol-pump finder for nearby fuel stops.
 */
@Singleton
class FuelFinderRepository @Inject constructor() {

    suspend fun findNearbyFuel(origin: GeoPoint, radiusMeters: Int = 5000): List<FuelStop> =
        withContext(Dispatchers.IO) {
            val query = "[out:json][timeout:10];node[\"amenity\"=\"fuel\"](around:$radiusMeters,${origin.lat},${origin.lng});out body 25;"
            val enc = URLEncoder.encode(query, "UTF-8")
            val urlStr = "https://overpass-api.de/api/interpreter?data=$enc"
            runCatching {
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 10000
                    setRequestProperty("User-Agent", "RedLineOS-Android/0.1")
                }
                val body = try {
                    if (conn.responseCode !in 200..299) return@runCatching emptyList()
                    conn.inputStream.bufferedReader().use { it.readText() }
                } finally {
                    conn.disconnect()
                }
                val elements = JSONObject(body).optJSONArray("elements") ?: return@runCatching emptyList()
                buildList {
                    for (i in 0 until elements.length()) {
                        val el = elements.optJSONObject(i) ?: continue
                        val lat = el.optDouble("lat", Double.NaN)
                        val lng = el.optDouble("lon", Double.NaN)
                        if (lat.isNaN() || lng.isNaN()) continue
                        val tags = el.optJSONObject("tags")
                        val brand = tags?.optString("brand").orEmpty()
                        val rawName = tags?.optString("name").orEmpty()
                        val label = rawName.ifBlank { brand }.ifBlank { "Fuel Station" }
                        val pt = GeoPoint(lat, lng)
                        add(FuelStop(name = label, point = pt, distanceKm = haversineKm(origin, pt)))
                    }
                }.sortedBy { it.distanceKm }.take(15)
            }.getOrDefault(emptyList())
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
