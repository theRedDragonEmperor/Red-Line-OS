package com.redline.os.feature.navigation

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * 100% free, open-source, keyless live weather via Open-Meteo.
 */
@Singleton
class OpenMeteoWeatherRepository @Inject constructor() {

    suspend fun fetchCurrent(point: GeoPoint): WeatherSnapshot? = withContext(Dispatchers.IO) {
        val url = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=${point.lat}&longitude=${point.lng}" +
            "&current=temperature_2m,weather_code,wind_speed_10m"
        runCatching {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 6000
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val cur = JSONObject(body).optJSONObject("current") ?: return@runCatching null
            WeatherSnapshot(
                tempC = cur.optDouble("temperature_2m", 0.0).roundToInt(),
                condition = wmoLabel(cur.optInt("weather_code", -1)),
                windKmh = cur.optDouble("wind_speed_10m", 0.0).roundToInt()
            )
        }.getOrNull()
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
