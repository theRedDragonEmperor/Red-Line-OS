package com.redline.os.feature.navigation

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

data class RoadSpeedLimitResult(
    val limitKmh: Int,
    val roadName: String,
    val sourceLabel: String,
)

/**
 * Live keyless OSM Overpass speed-limit resolver tailored for Indian & global roads.
 * - Reads real OSM `maxspeed` tags (km/h or mph) first.
 * - Falls back cleanly to Indian road class rules (NE Expressway=100, NH=80, SH=60, urban=40–50).
 * - Uses a 15-minute TTL grid cache (~250m cells) so data stays fresh as OSM updates continuously.
 */
@Singleton
class RoadSpeedLimitRepository @Inject constructor() {

    private data class CacheEntry(val result: RoadSpeedLimitResult?, val fetchedAtMs: Long)
    private val cache = LinkedHashMap<String, CacheEntry>(32, 0.75f, true)

    suspend fun fetchRoadSpeedLimit(point: GeoPoint): RoadSpeedLimitResult? = withContext(Dispatchers.IO) {
        val gridKey = "${(point.lat * 400).roundToInt()}_${(point.lng * 400).roundToInt()}"
        val now = System.currentTimeMillis()
        synchronized(cache) {
            val hit = cache[gridKey]
            if (hit != null && now - hit.fetchedAtMs < CACHE_TTL_MS) {
                return@withContext hit.result
            }
        }

        val ql = "[out:json][timeout:4];way(around:45,${point.lat},${point.lng})[\"highway\"];out tags 6;"
        val url = "https://overpass-api.de/api/interpreter?data=${URLEncoder.encode(ql, "UTF-8")}"
        val body = httpGet(url)
        val parsed = if (body != null) parseOverpassSpeedLimit(body) else null

        synchronized(cache) {
            if (cache.size >= 40) {
                val eldest = cache.entries.firstOrNull()?.key
                if (eldest != null) cache.remove(eldest)
            }
            cache[gridKey] = CacheEntry(parsed, now)
        }
        parsed
    }

    private fun parseOverpassSpeedLimit(jsonBody: String): RoadSpeedLimitResult? = runCatching {
        val elements = JSONObject(jsonBody).optJSONArray("elements") ?: return@runCatching null
        var bestFallback: RoadSpeedLimitResult? = null
        for (i in 0 until elements.length()) {
            val tags = elements.optJSONObject(i)?.optJSONObject("tags") ?: continue
            val roadName = tags.optString("name").ifBlank { tags.optString("ref") }.ifBlank { "Road" }
            val explicit = parseMaxspeedKmh(tags.optString("maxspeed"))
            if (explicit != null) {
                return@runCatching RoadSpeedLimitResult(explicit, roadName, "OSM sign")
            }
            val inferred = inferLimitFromHighwayTags(
                highwayType = tags.optString("highway"),
                ref = tags.optString("ref"),
            )
            if (inferred != null && bestFallback == null) {
                bestFallback = RoadSpeedLimitResult(inferred, roadName, "Road class")
            }
        }
        bestFallback
    }.getOrNull()

    private fun httpGet(urlStr: String): String? = runCatching {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 6500
            setRequestProperty("User-Agent", "RedLineOS-Android/1.0")
        }
        try {
            if (conn.responseCode !in 200..299) null
            else conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    companion object {
        private const val CACHE_TTL_MS = 15 * 60_000L

        /** Parses OSM `maxspeed` strings ("60", "80 km/h", "50 mph", "IN:urban") into sensible km/h. */
        fun parseMaxspeedKmh(raw: String): Int? {
            val s = raw.trim().lowercase(Locale.US)
            if (s.isEmpty()) return null
            if ("urban" in s) return 50
            if ("rural" in s) return 80
            if ("motorway" in s) return 100
            val num = Regex("""(\d+)""").find(s)?.groupValues?.get(1)?.toIntOrNull() ?: return null
            val kmh = if ("mph" in s) (num * 1.60934f).roundToInt() else num
            return kmh.takeIf { it in 20..140 }
        }

        /** Infers realistic motorcycle speed limits from Indian NH/SH/NE refs & OSM highway classes. */
        fun inferLimitFromHighwayTags(highwayType: String, ref: String): Int? {
            val r = ref.trim().uppercase(Locale.US)
            val h = highwayType.trim().lowercase(Locale.US)
            return when {
                r.startsWith("NE") || h == "motorway" -> 100
                r.startsWith("NH") || h == "trunk" -> 80
                r.startsWith("SH") || h == "primary" -> 60
                h == "secondary" || h == "tertiary" -> 50
                h == "residential" || h == "living_street" -> 40
                else -> null
            }
        }
    }
}
