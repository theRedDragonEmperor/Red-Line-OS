package com.redline.os.feature.navigation

import com.redline.os.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Multi-tier autocomplete & reverse-geocoding repository:
 * 1. TomTom Fuzzy Search (when BuildConfig.TOMTOM_API_KEY is supplied) — excels at Indian POIs & typos
 * 2. Geoapify Autocomplete (when BuildConfig.GEOAPIFY_API_KEY is supplied) — proximity-biased
 * 3. Photon by Komoot (keyless OSM fuzzy search)
 * 4. OpenStreetMap Nominatim (keyless final fallback)
 * Zero hardcoded secrets — all optional keys come from git-ignored local.properties.
 */
@Singleton
class GeocodingRepository @Inject constructor() {

    suspend fun searchPlaces(query: String, bias: GeoPoint): List<PlaceSuggestion> =
        withContext(Dispatchers.IO) {
            val q = query.trim()
            if (q.length < 2) return@withContext emptyList()

            val tomtomKey = BuildConfig.TOMTOM_API_KEY
            if (tomtomKey.isNotBlank()) {
                val ttRes = searchTomTom(q, bias, tomtomKey)
                if (ttRes.isNotEmpty()) return@withContext ttRes
            }

            val geoKey = BuildConfig.GEOAPIFY_API_KEY
            if (geoKey.isNotBlank()) {
                val geoRes = searchGeoapify(q, bias, geoKey)
                if (geoRes.isNotEmpty()) return@withContext geoRes
            }

            val photonRes = searchPhoton(q, bias)
            if (photonRes.isNotEmpty()) return@withContext photonRes

            val nomRes = searchNominatim(q)
            if (nomRes.isNotEmpty()) return@withContext nomRes

            // Fallback: retry fuzzy Photon on the first significant keyword for multi-word POI typos
            val firstToken = q.split(Regex("\\s+")).firstOrNull { it.length >= 4 }
            if (firstToken != null && !firstToken.equals(q, ignoreCase = true)) {
                return@withContext searchPhoton(firstToken, bias)
            }
            emptyList()
        }

    suspend fun reverseGeocodeCity(point: GeoPoint): String? = withContext(Dispatchers.IO) {
        val geoKey = BuildConfig.GEOAPIFY_API_KEY
        if (geoKey.isNotBlank()) {
            val city = runCatching {
                val url = "https://api.geoapify.com/v1/geocode/reverse?lat=${point.lat}&lon=${point.lng}&limit=1&apiKey=$geoKey"
                val obj = JSONObject(httpGet(url))
                val p = obj.optJSONArray("features")?.optJSONObject(0)?.optJSONObject("properties")
                listOf("city", "town", "suburb", "village", "county", "state_district")
                    .firstNotNullOfOrNull { key -> p?.optString(key)?.takeIf { it.isNotBlank() } }
            }.getOrNull()
            if (!city.isNullOrBlank()) return@withContext city
        }
        runCatching {
            val url = "https://nominatim.openstreetmap.org/reverse?format=json&lat=${point.lat}&lon=${point.lng}"
            val addr = JSONObject(httpGet(url)).optJSONObject("address") ?: return@runCatching null
            listOf("city", "town", "suburb", "village", "county", "state_district")
                .firstNotNullOfOrNull { key -> addr.optString(key).takeIf { it.isNotBlank() } }
        }.getOrNull()
    }

    private fun searchTomTom(q: String, bias: GeoPoint, key: String): List<PlaceSuggestion> =
        runCatching {
            val enc = URLEncoder.encode(q, "UTF-8")
            val url = "https://api.tomtom.com/search/2/search/$enc.json" +
                "?key=$key&limit=5&lat=${bias.lat}&lon=${bias.lng}&typeahead=true"
            val results = JSONObject(httpGet(url)).optJSONArray("results") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until results.length()) {
                    val r = results.getJSONObject(i)
                    val pos = r.optJSONObject("position") ?: continue
                    val lat = pos.optDouble("lat", Double.NaN)
                    val lng = pos.optDouble("lon", Double.NaN)
                    if (lat.isNaN() || lng.isNaN()) continue
                    val poiName = r.optJSONObject("poi")?.optString("name").orEmpty()
                    val addr = r.optJSONObject("address")?.optString("freeformAddress").orEmpty()
                    val short = poiName.ifBlank {
                        r.optJSONObject("address")?.optString("municipality").orEmpty()
                    }.ifBlank { addr.substringBefore(',').trim() }.ifBlank { q }
                    val display = when {
                        poiName.isNotBlank() && addr.isNotBlank() -> "$poiName — $addr"
                        addr.isNotBlank() -> addr
                        else -> short
                    }
                    add(PlaceSuggestion(display, short, GeoPoint(lat, lng)))
                }
            }
        }.getOrDefault(emptyList())

    private fun searchGeoapify(q: String, bias: GeoPoint, key: String): List<PlaceSuggestion> =
        runCatching {
            val enc = URLEncoder.encode(q, "UTF-8")
            val url = "https://api.geoapify.com/v1/geocode/autocomplete?text=$enc&limit=5&bias=proximity:${bias.lng},${bias.lat}&apiKey=$key"
            val features = JSONObject(httpGet(url)).optJSONArray("features") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until features.length()) {
                    val f = features.getJSONObject(i)
                    val coords = f.getJSONObject("geometry").getJSONArray("coordinates")
                    val p = f.optJSONObject("properties") ?: continue
                    val full = p.optString("formatted", q)
                    val short = p.optString("name").ifBlank { p.optString("city") }.ifBlank { full.substringBefore(',') }
                    add(PlaceSuggestion(full, short, GeoPoint(coords.getDouble(1), coords.getDouble(0))))
                }
            }
        }.getOrDefault(emptyList())

    private fun searchPhoton(q: String, bias: GeoPoint): List<PlaceSuggestion> =
        runCatching {
            val enc = URLEncoder.encode(q, "UTF-8")
            val url = "https://photon.komoot.io/api/?q=$enc&limit=5&lat=${bias.lat}&lon=${bias.lng}"
            val features = JSONObject(httpGet(url)).optJSONArray("features") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until features.length()) {
                    val f = features.getJSONObject(i)
                    val coords = f.getJSONObject("geometry").getJSONArray("coordinates")
                    val p = f.optJSONObject("properties") ?: continue
                    val name = p.optString("name").ifBlank { q }
                    val parts = listOfNotNull(
                        name.takeIf { it.isNotBlank() },
                        p.optString("city").takeIf { it.isNotBlank() && !it.equals(name, true) },
                        p.optString("state").takeIf { it.isNotBlank() },
                        p.optString("country").takeIf { it.isNotBlank() }
                    )
                    add(PlaceSuggestion(parts.joinToString(", "), name, GeoPoint(coords.getDouble(1), coords.getDouble(0))))
                }
            }
        }.getOrDefault(emptyList())

    private fun searchNominatim(q: String): List<PlaceSuggestion> =
        runCatching {
            val enc = URLEncoder.encode(q, "UTF-8")
            val url = "https://nominatim.openstreetmap.org/search?format=json&limit=5&q=$enc"
            val arr = JSONArray(httpGet(url))
            buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    val display = item.optString("display_name", q)
                    val lat = item.optString("lat").toDoubleOrNull() ?: continue
                    val lng = item.optString("lon").toDoubleOrNull() ?: continue
                    add(PlaceSuggestion(display, display.substringBefore(',').trim(), GeoPoint(lat, lng)))
                }
            }
        }.getOrDefault(emptyList())

    private fun httpGet(urlStr: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6000
            readTimeout = 8000
            setRequestProperty("User-Agent", "RedLineOS-Android/0.1")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
