package com.redline.os.feature.navigation

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

enum class WeatherHazardKind { RAIN, STORM, FOG, HIGH_WIND }

data class RouteWeatherAlert(
    val kind: WeatherHazardKind,
    val title: String,
    val detail: String,
    val checkpointLabel: String,
    val windKmh: Int = 0
)

data class RouteElevationProfile(
    val samplesM: List<Float>,
    val minM: Float,
    val peakM: Float,
    val totalClimbM: Float,
    val totalDescentM: Float,
) {
    companion object {
        fun fromSamples(raw: List<Float>): RouteElevationProfile? {
            if (raw.size < 3) return null
            var minM = Float.MAX_VALUE
            var peakM = -Float.MAX_VALUE
            var climb = 0f
            var descent = 0f
            for (i in raw.indices) {
                val e = raw[i]
                if (e < minM) minM = e
                if (e > peakM) peakM = e
                if (i > 0) {
                    val d = e - raw[i - 1]
                    if (d > 2f) climb += d else if (d < -2f) descent += -d
                }
            }
            return RouteElevationProfile(
                samplesM = raw,
                minM = minM,
                peakM = peakM,
                totalClimbM = climb,
                totalDescentM = descent,
            )
        }
    }
}

/**
 * 100% free, open-source, keyless live weather via Open-Meteo.
 * Includes batch route checkpoint sampling for Rain / Fog / Storm / High Wind rider warnings.
 */
@Singleton
class OpenMeteoWeatherRepository @Inject constructor() {

    suspend fun fetchCurrent(point: GeoPoint): WeatherSnapshot? = withContext(Dispatchers.IO) {
        val url = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=${point.lat}&longitude=${point.lng}" +
            "&current=temperature_2m,weather_code,wind_speed_10m"
        runCatching {
            val body = httpGet(url) ?: return@runCatching null
            val cur = JSONObject(body).optJSONObject("current") ?: return@runCatching null
            WeatherSnapshot(
                tempC = cur.optDouble("temperature_2m", 0.0).roundToInt(),
                condition = wmoLabel(cur.optInt("weather_code", -1)),
                windKmh = cur.optDouble("wind_speed_10m", 0.0).roundToInt()
            )
        }.getOrNull()
    }

    /**
     * Fetches up to 36 evenly spaced elevation samples along an active route in a single
     * free, keyless Open-Meteo Elevation API request for the upcoming ghat/climb preview strip.
     */
    suspend fun fetchRouteElevationProfile(coords: List<GeoPoint>): RouteElevationProfile? = withContext(Dispatchers.IO) {
        if (coords.size < 3) return@withContext null
        val targetCount = coords.size.coerceAtMost(36)
        val stride = (coords.size - 1).toDouble() / (targetCount - 1).coerceAtLeast(1)
        val sampled = List(targetCount) { i -> coords[(i * stride).toInt().coerceIn(0, coords.lastIndex)] }
        val lats = sampled.joinToString(",") { String.format(Locale.US, "%.4f", it.lat) }
        val lngs = sampled.joinToString(",") { String.format(Locale.US, "%.4f", it.lng) }
        val url = "https://api.open-meteo.com/v1/elevation?latitude=$lats&longitude=$lngs"
        runCatching {
            val body = httpGet(url) ?: return@runCatching null
            val arr = JSONObject(body).optJSONArray("elevation") ?: return@runCatching null
            val values = ArrayList<Float>(arr.length())
            for (i in 0 until arr.length()) {
                val v = arr.optDouble(i, Double.NaN)
                if (!v.isNaN()) values.add(v.toFloat())
            }
            RouteElevationProfile.fromSamples(values)
        }.getOrNull()
    }

    /**
     * Samples up to 4 evenly spaced checkpoints along the active route in a single
     * batched Open-Meteo request and returns the highest-severity rider weather hazard.
     */
    suspend fun fetchRouteWeatherAlert(coords: List<GeoPoint>): RouteWeatherAlert? = withContext(Dispatchers.IO) {
        if (coords.size < 2) return@withContext null
        val samples = sampleCheckpoints(coords, maxCount = 5)
        val lats = samples.joinToString(",") { String.format(Locale.US, "%.4f", it.second.lat) }
        val lngs = samples.joinToString(",") { String.format(Locale.US, "%.4f", it.second.lng) }
        val url = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=$lats&longitude=$lngs" +
            "&current=temperature_2m,weather_code,precipitation,wind_speed_10m,visibility" +
            "&hourly=precipitation_probability&forecast_hours=2"

        val body = runCatching { httpGet(url) }.getOrNull() ?: return@withContext null
        val entries: List<JSONObject> = runCatching {
            val trimmed = body.trim()
            if (trimmed.startsWith("[")) {
                val arr = JSONArray(trimmed)
                (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
            } else {
                listOf(JSONObject(trimmed))
            }
        }.getOrNull().orEmpty()

        var best: Pair<Int, RouteWeatherAlert>? = null
        entries.forEachIndexed { idx, obj ->
            val cur = obj.optJSONObject("current") ?: return@forEachIndexed
            val label = samples.getOrNull(idx)?.first ?: "Route"
            val code = cur.optInt("weather_code", -1)
            val precip = cur.optDouble("precipitation", 0.0)
            val wind = cur.optDouble("wind_speed_10m", 0.0).roundToInt()
            val visibilityM = cur.optDouble("visibility", 10_000.0)
            val rainProbArr = obj.optJSONObject("hourly")?.optJSONArray("precipitation_probability")
            val maxRainProb = (0 until (rainProbArr?.length() ?: 0))
                .maxOfOrNull { rainProbArr?.optInt(it, 0) ?: 0 } ?: 0

            val candidate: Pair<Int, RouteWeatherAlert>? = when {
                code >= 95 -> 4 to RouteWeatherAlert(
                    kind = WeatherHazardKind.STORM,
                    title = "STORM AHEAD",
                    detail = "Thunderstorm near $label • Wind $wind km/h",
                    checkpointLabel = label,
                    windKmh = wind
                )
                code in 51..67 || code in 80..82 || precip >= 0.3 -> 3 to RouteWeatherAlert(
                    kind = WeatherHazardKind.RAIN,
                    title = "RAIN ON ROUTE",
                    detail = String.format(Locale.US, "Wet roads near %s (%.1f mm)", label, precip),
                    checkpointLabel = label,
                    windKmh = wind
                )
                maxRainProb >= 60 -> 2 to RouteWeatherAlert(
                    kind = WeatherHazardKind.RAIN,
                    title = "RAIN LIKELY AHEAD",
                    detail = "$maxRainProb% rain chance near $label (next 2h)",
                    checkpointLabel = label,
                    windKmh = wind
                )
                code == 45 || code == 48 || visibilityM in 1.0..1000.0 -> 2 to RouteWeatherAlert(
                    kind = WeatherHazardKind.FOG,
                    title = "LOW VISIBILITY",
                    detail = "Fog / haze near $label (${(visibilityM / 1000.0).coerceAtLeast(0.1).let { String.format(Locale.US, "%.1f km", it) }})",
                    checkpointLabel = label,
                    windKmh = wind
                )
                wind >= 32 -> 1 to RouteWeatherAlert(
                    kind = WeatherHazardKind.HIGH_WIND,
                    title = "HIGH CROSSWIND",
                    detail = "Gusts up to $wind km/h near $label",
                    checkpointLabel = label,
                    windKmh = wind
                )
                else -> null
            }

            val prevBest = best
            if (candidate != null && (prevBest == null || candidate.first > prevBest.first)) {
                best = candidate
            }
        }
        best?.second
    }

    private fun sampleCheckpoints(coords: List<GeoPoint>, maxCount: Int): List<Pair<String, GeoPoint>> {
        if (coords.size <= 2) {
            return listOf("Start" to coords.first(), "Dest" to coords.last())
        }
        val labels = listOf("Start", "25% mark", "Midway", "75% mark", "Dest")
        val indices = (0 until maxCount).map { i ->
            ((i.toDouble() / (maxCount - 1)) * coords.lastIndex).roundToInt().coerceIn(0, coords.lastIndex)
        }.distinct()
        return indices.mapIndexed { idx, ci ->
            (labels.getOrNull(idx) ?: "Checkpoint") to coords[ci]
        }
    }

    private fun httpGet(urlStr: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 6500
            }
            if (conn.responseCode != 200) return null
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn?.disconnect()
        }
    }

    private fun wmoLabel(code: Int): String = when {
        code == 0 -> "Clear"
        code in 1..3 -> "Cloudy"
        code == 45 || code == 48 -> "Fog"
        code in 51..67 -> "Rain"
        code in 71..77 -> "Snow"
        code in 80..82 -> "Showers"
        code >= 95 -> "Storm"
        else -> "Live"
    }
}
