package com.redline.os.feature.navigation

import com.redline.os.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * Parallel multi-tier autocomplete & reverse-geocoding repository:
 * Queries TomTom Fuzzy Search + Geoapify + Photon (Komoot) + OSM Nominatim IN PARALLEL,
 * merges & deduplicates results by coordinate grid (~150m) + name so Indian POIs, shops,
 * ghats, cafes, petrol pumps, temples & small towns are rarely missing!
 */
@Singleton
class GeocodingRepository @Inject constructor() {

    suspend fun searchPlaces(query: String, bias: GeoPoint): List<PlaceSuggestion> =
        withContext(Dispatchers.IO) {
            val q = query.trim()
            if (q.length < 2) return@withContext emptyList()

            val tomtomKey = BuildConfig.TOMTOM_API_KEY
            val geoKey = BuildConfig.GEOAPIFY_API_KEY

            val merged = coroutineScope {
                val ttDef = async { if (tomtomKey.isNotBlank()) searchTomTom(q, bias, tomtomKey) else emptyList() }
                val geoDef = async { if (geoKey.isNotBlank()) searchGeoapify(q, bias, geoKey) else emptyList() }
                val phoDef = async { searchPhoton(q, bias) }
                val nomDef = async { searchNominatim(q, bias) }
                buildList {
                    addAll(ttDef.await())
                    addAll(geoDef.await())
                    addAll(phoDef.await())
                    addAll(nomDef.await())
                }
            }

            val deduped = dedupeSuggestions(merged)
            if (deduped.isNotEmpty()) return@withContext deduped.take(10)

            // Last-chance fuzzy retry using first significant token for multi-word typos
            val firstToken = q.split(Regex("\\s+")).firstOrNull { it.length >= 4 }
            if (firstToken != null && !firstToken.equals(q, ignoreCase = true)) {
                return@withContext dedupeSuggestions(
                    searchPhoton(firstToken, bias) + searchNominatim(firstToken, bias)
                ).take(8)
            }
            emptyList()
        }

    private fun dedupeSuggestions(items: List<PlaceSuggestion>): List<PlaceSuggestion> {
        val seen = HashSet<String>()
        val out = mutableListOf<PlaceSuggestion>()
        for (item in items) {
            val latBucket = (item.point.lat * 650.0).roundToInt() // ~170m bucket
            val lngBucket = (item.point.lng * 650.0).roundToInt()
            val nameKey = item.shortName.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "").take(12)
            val key = "$latBucket:$lngBucket:$nameKey"
            if (seen.add(key)) out.add(item)
        }
        return out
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
                "?key=$key&limit=8&lat=${bias.lat}&lon=${bias.lng}&typeahead=true&countrySet=IN"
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
            val url = "https://api.geoapify.com/v1/geocode/autocomplete?text=$enc&limit=8&bias=proximity:${bias.lng},${bias.lat}&apiKey=$key"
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
            val url = "https://photon.komoot.io/api/?q=$enc&limit=8&lat=${bias.lat}&lon=${bias.lng}"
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

    private fun searchNominatim(q: String, bias: GeoPoint): List<PlaceSuggestion> =
        runCatching {
            val enc = URLEncoder.encode(q, "UTF-8")
            // Viewbox biases nearby POIs while still allowing nationwide Indian & global search
            val delta = 1.5
            val viewbox = "${bias.lng - delta},${bias.lat + delta},${bias.lng + delta},${bias.lat - delta}"
            val url = "https://nominatim.openstreetmap.org/search?format=json&limit=8&countrycodes=in&viewbox=$viewbox&q=$enc"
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
