package com.redline.os.feature.navigation

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

enum class RoadAlertKind(val label: String) {
    SPEED_CAMERA("Speed Camera"),
    TOLL_PLAZA("Toll Plaza"),
    SPEED_BREAKER("Speed Breaker"),
}

data class RoadAlertNode(
    val id: Long,
    val kind: RoadAlertKind,
    val lat: Double,
    val lng: Double,
    val name: String
)

data class RoadAlertHit(
    val node: RoadAlertNode,
    val distanceMeters: Double,
    val isUrgent: Boolean
)

/**
 * Speed Camera & Toll Plaza proximity repository powered by OpenStreetMap Overpass API
 * with persistent offline JSON caching so previously fetched zones continue alerting
 * even in zero-signal mountain/highway stretches.
 */
@Singleton
class RoadAlertRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val cacheFile: File by lazy { File(context.filesDir, "osm_road_alerts_cache.json") }
    private val cachedNodes = mutableMapOf<Long, RoadAlertNode>()
    private val lastAlertedMs = mutableMapOf<Long, Long>()
    private var loadedFromDisk = false

    suspend fun loadCachedNodes(): List<RoadAlertNode> = withContext(Dispatchers.IO) {
        ensureLoadedFromDisk()
        cachedNodes.values.toList()
    }

    /**
     * Queries Overpass API once per active route bounding box for speed cameras & toll booths,
     * merges into the offline cache on disk, and returns all nodes relevant to the route.
     */
    suspend fun fetchAlertsAlongRoute(coords: List<GeoPoint>): List<RoadAlertNode> = withContext(Dispatchers.IO) {
        ensureLoadedFromDisk()
        if (coords.size < 2) return@withContext cachedNodes.values.toList()

        var minLat = Double.MAX_VALUE
        var maxLat = -Double.MAX_VALUE
        var minLng = Double.MAX_VALUE
        var maxLng = -Double.MAX_VALUE
        for (pt in coords) {
            minLat = min(minLat, pt.lat)
            maxLat = max(maxLat, pt.lat)
            minLng = min(minLng, pt.lng)
            maxLng = max(maxLng, pt.lng)
        }
        // Small padding (~2 km) so cameras right beside the route aren't clipped
        val pad = 0.02
        val bbox = String.format(Locale.US, "%.4f,%.4f,%.4f,%.4f", minLat - pad, minLng - pad, maxLat + pad, maxLng + pad)
        val query = "[out:json][timeout:12];(" +
            "node[\"highway\"=\"speed_camera\"]($bbox);" +
            "node[\"barrier\"=\"toll_booth\"]($bbox);" +
            "node[\"traffic_calming\"~\"bump|hump|table|rumble_strip\"]($bbox);" +
            ");out body 180;"
        val url = "https://overpass-api.de/api/interpreter?data=" + URLEncoder.encode(query, "UTF-8")

        val body = runCatching { httpGet(url) }.getOrNull()
        if (body != null) {
            runCatching {
                val elements = JSONObject(body).optJSONArray("elements") ?: JSONArray()
                var changed = false
                for (i in 0 until elements.length()) {
                    val el = elements.optJSONObject(i) ?: continue
                    val id = el.optLong("id", 0L)
                    val lat = el.optDouble("lat", Double.NaN)
                    val lng = el.optDouble("lon", Double.NaN)
                    if (id == 0L || lat.isNaN() || lng.isNaN()) continue
                    val tags = el.optJSONObject("tags")
                    val kind = when {
                        tags?.optString("highway") == "speed_camera" -> RoadAlertKind.SPEED_CAMERA
                        tags?.optString("barrier") == "toll_booth" -> RoadAlertKind.TOLL_PLAZA
                        tags?.optString("traffic_calming")?.isNotBlank() == true -> RoadAlertKind.SPEED_BREAKER
                        else -> continue
                    }
                    val name = tags.optString("name", "").takeIf { it.isNotBlank() } ?: kind.label
                    cachedNodes[id] = RoadAlertNode(id = id, kind = kind, lat = lat, lng = lng, name = name)
                    changed = true
                }
                if (changed) persistToDisk()
            }
        }
        cachedNodes.values.filter { n ->
            n.lat in (minLat - pad)..(maxLat + pad) && n.lng in (minLng - pad)..(maxLng + pad)
        }
    }

    /**
     * Checks live rider position against cached cameras/tolls with per-node 90s cooldown.
     * Triggers standard alert within 500m and urgent alert within 180m.
     */
    fun checkProximity(lat: Double, lng: Double, nodes: List<RoadAlertNode>): RoadAlertHit? {
        if (nodes.isEmpty()) return null
        val now = System.currentTimeMillis()
        var closest: RoadAlertHit? = null

        for (node in nodes) {
            val dMeters = haversineMeters(lat, lng, node.lat, node.lng)
            val maxDist = if (node.kind == RoadAlertKind.SPEED_BREAKER) 260.0 else 500.0
            val urgentDist = if (node.kind == RoadAlertKind.SPEED_BREAKER) 95.0 else 180.0
            if (dMeters > maxDist) continue
            val urgent = dMeters <= urgentDist
            val cooldownMs = if (urgent) 45_000L else 90_000L
            val prev = lastAlertedMs[node.id] ?: 0L
            if (now - prev < cooldownMs) continue

            if (closest == null || dMeters < closest.distanceMeters) {
                closest = RoadAlertHit(node = node, distanceMeters = dMeters, isUrgent = urgent)
            }
        }

        closest?.let { lastAlertedMs[it.node.id] = now }
        return closest
    }

    private fun ensureLoadedFromDisk() {
        if (loadedFromDisk) return
        loadedFromDisk = true
        if (!cacheFile.exists()) return
        runCatching {
            val arr = JSONArray(cacheFile.readText())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optLong("id", 0L)
                val kind = runCatching { RoadAlertKind.valueOf(obj.optString("kind")) }.getOrNull() ?: continue
                cachedNodes[id] = RoadAlertNode(
                    id = id,
                    kind = kind,
                    lat = obj.optDouble("lat"),
                    lng = obj.optDouble("lng"),
                    name = obj.optString("name", kind.label)
                )
            }
        }
    }

    private fun persistToDisk() {
        runCatching {
            val arr = JSONArray()
            cachedNodes.values.take(400).forEach { n ->
                arr.put(
                    JSONObject()
                        .put("id", n.id)
                        .put("kind", n.kind.name)
                        .put("lat", n.lat)
                        .put("lng", n.lng)
                        .put("name", n.name)
                )
            }
            cacheFile.writeText(arr.toString())
        }
    }

    private fun httpGet(urlStr: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 10000
                setRequestProperty("User-Agent", "RedLineOS/0.1 (Motorcycle Cockpit)")
            }
            if (conn.responseCode != 200) return null
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn?.disconnect()
        }
    }

    private fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        return r * 2.0 * atan2(sqrt(a), sqrt(1.0 - a))
    }
}
