package com.redline.os.feature.navigation

import com.redline.os.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 9-Engine Parallel Geocoding & Autocomplete Repository (+ Direct GPS Coordinate Parser):
 * 1. Google Places API (New) — optional via BuildConfig.GOOGLE_PLACES_API_KEY (best POI depth)
 * 2. Mappls / MapmyIndia Autosuggest — optional via BuildConfig.MAPPLS_API_KEY (best Indian POIs)
 * 3. ArcGIS World Geocoding (keyless — massive Indian/global commercial POI & address DB)
 * 4. TomTom Fuzzy Search (when BuildConfig.TOMTOM_API_KEY is supplied)
 * 5. Geoapify Autocomplete (when BuildConfig.GEOAPIFY_API_KEY is supplied)
 * 6. Photon by Komoot (keyless OSM fuzzy search with lang=en)
 * 7. OpenStreetMap Nominatim (keyless global search with proximity viewbox bias)
 * 8. Open-Meteo Geocoding (keyless, ultra-fast cities, towns, villages & airports)
 * 9. OSM Overpass Local Name Search (keyless, 15 km radius for small local shops/temples/ghats)
 *
 * All enabled engines run in parallel, then deduplicate (~170m grid + name) and rank by
 * exact/prefix match + distance from the rider's live GPS position.
 */
@Singleton
class GeocodingRepository @Inject constructor() {

    private data class SearchCacheEntry(val results: List<PlaceSuggestion>, val fetchedAtMs: Long)
    private val searchCache = LinkedHashMap<String, SearchCacheEntry>(40, 0.75f, true)

    suspend fun searchPlaces(query: String, bias: GeoPoint): List<PlaceSuggestion> =
        withContext(Dispatchers.IO) {
            val q = query.trim()
            if (q.length < 2) return@withContext emptyList()

            // Instant offline support for pasted GPS coordinates (e.g. "17.3297, 76.8343")
            parseCoordinates(q)?.let { return@withContext listOf(it) }

            // Direct support for pasted Google Maps, Mappls / MapmyIndia, WhatsApp, or geo: links
            extractUrlOrGeo(q)?.let { candidate ->
                resolveMapLink(candidate, bias)?.let { return@withContext listOf(it) }
            }

            val googleKey = BuildConfig.GOOGLE_PLACES_API_KEY
            val mapplsKey = BuildConfig.MAPPLS_API_KEY
            val tomtomKey = BuildConfig.TOMTOM_API_KEY
            val geoKey = BuildConfig.GEOAPIFY_API_KEY

            // 15-minute TTL cache keeps results snappy while staying fresh with live OSM updates
            val cacheKey = "${q.lowercase(Locale.US)}|${(bias.lat * 20).toInt()}_${(bias.lng * 20).toInt()}"
            val nowMs = System.currentTimeMillis()
            synchronized(searchCache) {
                val cached = searchCache[cacheKey]
                if (cached != null && nowMs - cached.fetchedAtMs < SEARCH_CACHE_TTL_MS && cached.results.isNotEmpty()) {
                    return@withContext cached.results
                }
            }

            val isInsideIndia = bias.lat in 6.0..37.5 && bias.lng in 68.0..98.0

            val merged = coroutineScope {
                val googleDef = async {
                    if (googleKey.isNotBlank()) withTimeoutOrNull(6000L) { searchGooglePlaces(q, bias, googleKey) }.orEmpty()
                    else emptyList()
                }
                val mapplsDef = async {
                    if (mapplsKey.isNotBlank()) withTimeoutOrNull(6000L) { searchMappls(q, bias, mapplsKey) }.orEmpty()
                    else emptyList()
                }
                val arcDef = async { withTimeoutOrNull(6500L) { searchArcGis(q, bias) }.orEmpty() }
                val ttDef = async {
                    if (tomtomKey.isNotBlank()) withTimeoutOrNull(6000L) { searchTomTom(q, bias, tomtomKey) }.orEmpty()
                    else emptyList()
                }
                val geoDef = async {
                    if (geoKey.isNotBlank()) withTimeoutOrNull(6000L) { searchGeoapify(q, bias, geoKey) }.orEmpty()
                    else emptyList()
                }
                val phoDef = async { withTimeoutOrNull(6000L) { searchPhoton(q, bias, isInsideIndia) }.orEmpty() }
                val nomDef = async { withTimeoutOrNull(6500L) { searchNominatim(q, bias, isInsideIndia) }.orEmpty() }
                val omDef = async { withTimeoutOrNull(4500L) { searchOpenMeteo(q) }.orEmpty() }
                val wikiDef = async {
                    if (q.length >= 3) withTimeoutOrNull(4500L) { searchWikipediaGeo(q, isInsideIndia) }.orEmpty()
                    else emptyList()
                }
                val ovpDef = async {
                    if (q.length >= 3) withTimeoutOrNull(5000L) { searchOverpassNearby(q, bias) }.orEmpty()
                    else emptyList()
                }

                buildList {
                    addAll(googleDef.await())
                    addAll(mapplsDef.await())
                    addAll(arcDef.await())
                    addAll(ttDef.await())
                    addAll(geoDef.await())
                    addAll(phoDef.await())
                    addAll(nomDef.await())
                    addAll(omDef.await())
                    addAll(wikiDef.await())
                    addAll(ovpDef.await())
                }
            }

            val ranked = dedupeAndRank(merged, q, bias).take(MAX_RESULTS)
            if (ranked.isNotEmpty()) {
                synchronized(searchCache) {
                    if (searchCache.size >= 40) {
                        val eldest = searchCache.entries.firstOrNull()?.key
                        if (eldest != null) searchCache.remove(eldest)
                    }
                    searchCache[cacheKey] = SearchCacheEntry(ranked, nowMs)
                }
                return@withContext ranked
            }

            // Last-chance fuzzy retry using first significant token for multi-word typos
            val firstToken = q.split(Regex("\\s+")).firstOrNull { it.length >= 4 }
            if (firstToken != null && !firstToken.equals(q, ignoreCase = true)) {
                val fallback = coroutineScope {
                    val a = async { withTimeoutOrNull(5000L) { searchArcGis(firstToken, bias) }.orEmpty() }
                    val p = async { withTimeoutOrNull(5000L) { searchPhoton(firstToken, bias) }.orEmpty() }
                    val n = async { withTimeoutOrNull(5000L) { searchNominatim(firstToken, bias) }.orEmpty() }
                    a.await() + p.await() + n.await()
                }
                return@withContext dedupeAndRank(fallback, q, bias).take(10)
            }
            emptyList()
        }

    private fun parseCoordinates(raw: String): PlaceSuggestion? {
        val m = COORD_REGEX.matchEntire(raw) ?: return null
        val lat = m.groupValues[1].toDoubleOrNull() ?: return null
        val lng = m.groupValues[2].toDoubleOrNull() ?: return null
        if (lat !in -90.0..90.0 || lng !in -180.0..180.0) return null
        val label = String.format(Locale.US, "Pin (%.5f, %.5f)", lat, lng)
        return PlaceSuggestion(displayLabel = label, shortName = label, point = GeoPoint(lat, lng))
    }

    /** Public helper for incoming Android VIEW/SEND intents (Google Maps, Mappls, WhatsApp, geo:). */
    suspend fun resolveMapLinkPublic(raw: String, bias: GeoPoint): PlaceSuggestion? =
        withContext(Dispatchers.IO) {
            val trimmed = raw.trim().take(1024)
            if (trimmed.isBlank()) return@withContext null
            parseCoordinates(trimmed)?.let { return@withContext it }
            val candidate = extractUrlOrGeo(trimmed) ?: return@withContext null
            resolveMapLink(candidate, bias)
        }

    private fun extractUrlOrGeo(raw: String): String? {
        val trimmed = raw.trim()
        GEO_URI_REGEX.find(trimmed)?.let { return trimmed.substring(it.range.first) }
        URL_IN_TEXT_REGEX.find(trimmed)?.let { match ->
            val u = match.value.trimEnd('.', ',', ';', ')', ']', '"', '\'', '>')
            if (looksLikeMapsUrl(u)) return u
        }
        BARE_MAPS_URL_REGEX.find(trimmed)?.let { match ->
            val bare = match.value.trimEnd('.', ',', ';', ')', ']', '"', '\'')
            return "https://$bare"
        }
        return if (looksLikeMapsUrl(trimmed)) {
            if (trimmed.startsWith("http", true) || trimmed.startsWith("geo:", true)) trimmed else "https://$trimmed"
        } else null
    }

    private fun looksLikeMapsUrl(raw: String): Boolean {
        val low = raw.lowercase(Locale.US)
        return low.contains("maps.app.goo.gl") ||
            low.contains("goo.gl/maps") ||
            low.contains("g.co/maps") ||
            low.contains("google.com/maps") ||
            low.contains("google.co.in/maps") ||
            low.contains("maps.google.") ||
            low.contains("mappls.com") ||
            low.contains("mmi.in") ||
            low.contains("mapmyindia.com") ||
            low.startsWith("geo:")
    }

    private fun upgradeToHttps(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        return when {
            trimmed.startsWith("http://", ignoreCase = true) -> "https://" + trimmed.substring(7)
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            else -> "https://$trimmed"
        }
    }

    private fun unwrapConsentUrl(url: String): String {
        if (!url.contains("consent.google.", ignoreCase = true)) return url
        val m = CONSENT_CONTINUE_REGEX.find(url) ?: return url
        val rawCont = m.groupValues[1]
        return runCatching { java.net.URLDecoder.decode(rawCont, "UTF-8") }.getOrDefault(url)
    }

    private fun resolveMapLink(raw: String, bias: GeoPoint): PlaceSuggestion? {
        val normalizedRaw = unwrapConsentUrl(raw)
        // 1. Direct coordinates already present in link / geo: URI
        extractCoordsFromUrl(normalizedRaw)?.let { return it }

        // 2. Mappls eLoc short-link direct check (e.g. https://mappls.com/mmi000 or mmi.in/ABC123)
        if (normalizedRaw.contains("mappls", ignoreCase = true) || normalizedRaw.contains("mmi.in", ignoreCase = true) || normalizedRaw.contains("mapmyindia", ignoreCase = true)) {
            resolveMapplsLink(normalizedRaw)?.let { return it }
        }

        // 3. Follow up to 8 HTTP redirects safely (HTTPS-upgraded, consent-unwrapped) and inspect HTML fallback
        var currentUrl = if (normalizedRaw.startsWith("geo:", ignoreCase = true)) return null else upgradeToHttps(normalizedRaw)
        var lastHtmlBody: String? = null
        var lastLocationHeader: String? = null

        var hops = 0
        while (hops++ < 8) {
            val res = fetchRedirectOrBody(currentUrl) ?: break
            if (res.location != null) {
                val next = unwrapConsentUrl(resolveRelativeUrl(currentUrl, res.location))
                lastLocationHeader = next
                extractCoordsFromUrl(next)?.let { return it }
                if (next.contains("mappls", ignoreCase = true) || next.contains("mmi.in", ignoreCase = true) || next.contains("mapmyindia", ignoreCase = true)) {
                    resolveMapplsLink(next)?.let { return it }
                }
                if (next.startsWith("geo:", ignoreCase = true)) {
                    extractCoordsFromUrl(next)?.let { return it }
                    break
                }
                currentUrl = upgradeToHttps(next)
            } else {
                lastHtmlBody = res.body
                break
            }
        }

        // 4. Inspect HTML body (meta refresh, canonical/og:url, staticmap, escaped !3d!4d or lat/lng JSON)
        if (!lastHtmlBody.isNullOrBlank()) {
            val unescaped = lastHtmlBody
                .replace("&amp;", "&")
                .replace("\\u0026", "&")
                .replace("\\u003d", "=")
                .replace("\\u002f", "/")
                .replace("\\/", "/")
            extractCoordsFromUrl(unescaped)?.let { return it }
            val metaUrl = META_REFRESH_URL_REGEX.find(unescaped)?.groupValues?.get(1)
                ?: CANONICAL_URL_REGEX.find(unescaped)?.groupValues?.get(1)
                ?: OG_URL_REGEX.find(unescaped)?.groupValues?.get(1)
            if (!metaUrl.isNullOrBlank()) {
                val decoded = unwrapConsentUrl(metaUrl)
                extractCoordsFromUrl(decoded)?.let { return it }
                extractPlaceQueryFromUrl(decoded)?.let { placeName ->
                    val hit = searchArcGis(placeName, bias).firstOrNull()
                        ?: searchPhoton(placeName, bias).firstOrNull()
                        ?: searchNominatim(placeName, bias).firstOrNull()
                    if (hit != null) return hit
                }
            }
            MAPPLS_JSON_LAT_LNG_REGEX.find(unescaped)?.let { m ->
                val lat = m.groupValues[1].toDoubleOrNull()
                val lng = m.groupValues[2].toDoubleOrNull()
                if (lat != null && lng != null && lat in -90.0..90.0 && lng in -180.0..180.0) {
                    val label = String.format(Locale.US, "Mappls Pin (%.5f, %.5f)", lat, lng)
                    return PlaceSuggestion(label, "Mappls Pin", GeoPoint(lat, lng))
                }
            }
        }

        // 5. Fallback: extract place name from final URL (e.g. /maps/place/Charminar+Hyderabad) & geocode it
        val finalUrl = lastLocationHeader ?: currentUrl
        extractPlaceQueryFromUrl(finalUrl)?.let { placeName ->
            val hit = searchArcGis(placeName, bias).firstOrNull()
                ?: searchPhoton(placeName, bias).firstOrNull()
                ?: searchNominatim(placeName, bias).firstOrNull()
            if (hit != null) return hit
        }
        return null
    }

    private fun resolveMapplsLink(rawUrl: String): PlaceSuggestion? {
        extractCoordsFromUrl(rawUrl)?.let { return it }
        val elocMatch = MAPPLS_ELOC_REGEX.find(rawUrl)?.groupValues?.get(1)
        val mapplsKey = BuildConfig.MAPPLS_API_KEY
        if (!elocMatch.isNullOrBlank() && mapplsKey.isNotBlank()) {
            resolveMapplsEloc(elocMatch, mapplsKey)?.let { pt ->
                val label = "Mappls ($elocMatch)"
                return PlaceSuggestion(label, label, pt)
            }
        }
        return null
    }

    private data class HopResult(val location: String? = null, val body: String? = null)

    private fun fetchRedirectOrBody(urlStr: String): HopResult? = runCatching {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            connectTimeout = 4500
            readTimeout = 4500
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36")
            setRequestProperty("Accept", "text/html,application/xhtml+xml,*/*;q=0.8")
            setRequestProperty("Accept-Language", "en-US,en;q=0.9")
            setRequestProperty("Cookie", "CONSENT=YES+cb; SOCS=CAI")
        }
        try {
            val code = conn.responseCode
            if (code in 300..399) {
                val loc = conn.getHeaderField("Location")
                if (!loc.isNullOrBlank()) HopResult(location = loc) else null
            } else if (code in 200..299) {
                // Read capped body (<= 256 KB) to scan for meta refresh / canonical / embedded coordinates safely
                val buf = CharArray(8192)
                val sb = StringBuilder()
                conn.inputStream.bufferedReader().use { reader ->
                    while (sb.length < 256 * 1024) {
                        val n = reader.read(buf)
                        if (n <= 0) break
                        sb.appendRange(buf, 0, n)
                    }
                }
                HopResult(body = sb.toString())
            } else null
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun resolveRelativeUrl(baseUrl: String, location: String): String {
        if (location.startsWith("http://", true) || location.startsWith("https://", true) || location.startsWith("geo:", true)) {
            return location
        }
        return runCatching { URL(URL(baseUrl), location).toString() }.getOrDefault(location)
    }

    private fun extractPlaceQueryFromUrl(url: String): String? {
        val raw = GMAPS_PLACE_REGEX.find(url)?.groupValues?.get(1)
            ?: GMAPS_Q_TEXT_REGEX.find(url)?.groupValues?.get(1)
            ?: MAPPLS_PLACE_NAME_REGEX.find(url)?.groupValues?.get(1)
            ?: return null
        val decoded = runCatching { java.net.URLDecoder.decode(raw.replace('+', ' '), "UTF-8") }
            .getOrNull()
            ?.trim()
            ?.removePrefix("loc:")
            ?.trim()
        return decoded?.takeIf { it.length in 3..80 && !it.startsWith("0x") && !it.equals("api=1", true) }
    }

    internal fun extractCoordsFromUrl(url: String): PlaceSuggestion? {
        val patterns = listOf(
            GMAPS_3D_4D_REGEX to false,
            GMAPS_2D_3D_REGEX to true,
            GMAPS_Q_REGEX to false,
            GMAPS_DIR_DEST_REGEX to false,
            GMAPS_CENTER_REGEX to false,
            GMAPS_AT_REGEX to false,
            GEO_URI_REGEX to false
        )
        for ((re, swapped) in patterns) {
            val m = re.find(url) ?: continue
            val g1 = m.groupValues[1].toDoubleOrNull() ?: continue
            val g2 = m.groupValues[2].toDoubleOrNull() ?: continue
            val lat = if (swapped) g2 else g1
            val lng = if (swapped) g1 else g2
            if (lat in -90.0..90.0 && lng in -180.0..180.0) {
                val placeName = GMAPS_PLACE_REGEX.find(url)?.groupValues?.get(1)
                    ?.let { runCatching { java.net.URLDecoder.decode(it.replace('+', ' '), "UTF-8") }.getOrNull() }
                    ?.trim()
                    ?.takeIf { it.isNotBlank() && it.length <= 60 }
                    ?: if (url.contains("mappls", true) || url.contains("mapmyindia", true)) {
                        String.format(Locale.US, "Mappls Pin (%.5f, %.5f)", lat, lng)
                    } else {
                        String.format(Locale.US, "Maps Pin (%.5f, %.5f)", lat, lng)
                    }
                val label = String.format(Locale.US, "%s • %.5f, %.5f", placeName, lat, lng)
                return PlaceSuggestion(displayLabel = label, shortName = placeName, point = GeoPoint(lat, lng))
            }
        }
        return null
    }

    private fun dedupeAndRank(
        items: List<PlaceSuggestion>,
        query: String,
        bias: GeoPoint
    ): List<PlaceSuggestion> {
        val qLower = query.lowercase(Locale.US)
        val seen = HashSet<String>()
        val unique = mutableListOf<PlaceSuggestion>()
        for (item in items) {
            val latBucket = (item.point.lat * 650.0).roundToInt() // ~170m grid
            val lngBucket = (item.point.lng * 650.0).roundToInt()
            val nameKey = item.shortName.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "").take(14)
            val key = "$latBucket:$lngBucket:$nameKey"
            if (seen.add(key)) unique.add(item)
        }
        return unique.sortedByDescending { item ->
            val shortL = item.shortName.lowercase(Locale.US)
            val dispL = item.displayLabel.lowercase(Locale.US)
            val nameScore = when {
                shortL == qLower -> 120.0
                shortL.startsWith(qLower) -> 90.0
                shortL.contains(qLower) -> 65.0
                dispL.contains(qLower) -> 40.0
                else -> 15.0
            }
            val distKm = haversineKm(bias, item.point)
            val proximityScore = when {
                distKm <= 5.0 -> 95.0
                distKm <= 20.0 -> 78.0
                distKm <= 60.0 -> 58.0
                distKm <= 250.0 -> 36.0
                distKm <= 1000.0 -> 18.0
                else -> 0.0
            }
            nameScore + proximityScore
        }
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
        // Keyless ArcGIS reverse-geocode fallback
        val arcCity = runCatching {
            val url = "https://geocode.arcgis.com/arcgis/rest/services/World/GeocodeServer/reverseGeocode" +
                "?location=${point.lng},${point.lat}&f=json"
            val addr = JSONObject(httpGet(url)).optJSONObject("address") ?: return@runCatching null
            listOf("City", "Subregion", "District", "Neighborhood", "Region")
                .firstNotNullOfOrNull { key -> addr.optString(key).takeIf { it.isNotBlank() } }
        }.getOrNull()
        if (!arcCity.isNullOrBlank()) return@withContext arcCity

        runCatching {
            val url = "https://nominatim.openstreetmap.org/reverse?format=json&lat=${point.lat}&lon=${point.lng}"
            val addr = JSONObject(httpGet(url)).optJSONObject("address") ?: return@runCatching null
            listOf("city", "town", "suburb", "village", "county", "state_district")
                .firstNotNullOfOrNull { key -> addr.optString(key).takeIf { it.isNotBlank() } }
        }.getOrNull()
    }

    private fun searchGooglePlaces(q: String, bias: GeoPoint, key: String): List<PlaceSuggestion> =
        runCatching {
            val payload = JSONObject().apply {
                put("textQuery", q)
                put("maxResultCount", 10)
                put(
                    "locationBias",
                    JSONObject().put(
                        "circle",
                        JSONObject()
                            .put(
                                "center",
                                JSONObject()
                                    .put("latitude", bias.lat)
                                    .put("longitude", bias.lng)
                            )
                            .put("radius", 50000.0)
                    )
                )
            }
            val body = httpPostJson(
                urlStr = "https://places.googleapis.com/v1/places:searchText",
                jsonBody = payload.toString(),
                headers = mapOf(
                    "X-Goog-Api-Key" to key,
                    "X-Goog-FieldMask" to "places.displayName,places.formattedAddress,places.location"
                )
            )
            val places = JSONObject(body).optJSONArray("places") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until places.length()) {
                    val p = places.optJSONObject(i) ?: continue
                    val loc = p.optJSONObject("location") ?: continue
                    val lat = loc.optDouble("latitude", Double.NaN)
                    val lng = loc.optDouble("longitude", Double.NaN)
                    if (lat.isNaN() || lng.isNaN()) continue
                    val name = p.optJSONObject("displayName")?.optString("text").orEmpty()
                    val addr = p.optString("formattedAddress")
                    val short = name.ifBlank { addr.substringBefore(',').trim() }.ifBlank { q }
                    val display = when {
                        name.isNotBlank() && addr.isNotBlank() && !addr.startsWith(name, ignoreCase = true) -> "$name — $addr"
                        addr.isNotBlank() -> addr
                        else -> short
                    }
                    add(PlaceSuggestion(display, short, GeoPoint(lat, lng)))
                }
            }
        }.getOrDefault(emptyList())

    private fun searchMappls(q: String, bias: GeoPoint, key: String): List<PlaceSuggestion> =
        runCatching {
            val enc = URLEncoder.encode(q.take(45), "UTF-8")
            val url = "https://search.mappls.com/search/places/autosuggest/json" +
                "?query=$enc&location=${bias.lat},${bias.lng}&zoom=14&access_token=$key"
            val arr = JSONObject(httpGet(url)).optJSONArray("suggestedLocations") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val name = item.optString("placeName")
                    val addr = item.optString("placeAddress")
                    var lat = item.optDouble("latitude", Double.NaN)
                    var lng = item.optDouble("longitude", Double.NaN)
                    if (lat.isNaN() || lng.isNaN()) {
                        val eloc = item.optString("eLoc")
                        if (eloc.isNotBlank()) {
                            val resolved = resolveMapplsEloc(eloc, key)
                            if (resolved != null) {
                                lat = resolved.lat
                                lng = resolved.lng
                            }
                        }
                    }
                    if (lat.isNaN() || lng.isNaN()) continue
                    val short = name.ifBlank { addr.substringBefore(',').trim() }.ifBlank { q }
                    val display = when {
                        name.isNotBlank() && addr.isNotBlank() -> "$name — $addr"
                        addr.isNotBlank() -> addr
                        else -> short
                    }
                    add(PlaceSuggestion(display, short, GeoPoint(lat, lng)))
                }
            }
        }.getOrDefault(emptyList())

    private fun resolveMapplsEloc(eloc: String, key: String): GeoPoint? =
        runCatching {
            val url = "https://search.mappls.com/search/places/geocode?itemCount=1&eloc=$eloc&access_token=$key"
            val cop = JSONObject(httpGet(url)).optJSONObject("copResults") ?: return@runCatching null
            val lat = cop.optDouble("latitude", cop.optString("latitude").toDoubleOrNull() ?: Double.NaN)
            val lng = cop.optDouble("longitude", cop.optString("longitude").toDoubleOrNull() ?: Double.NaN)
            if (lat.isNaN() || lng.isNaN()) null else GeoPoint(lat, lng)
        }.getOrNull()

    private fun searchArcGis(q: String, bias: GeoPoint): List<PlaceSuggestion> =
        runCatching {
            val enc = URLEncoder.encode(q, "UTF-8")
            val url = "https://geocode.arcgis.com/arcgis/rest/services/World/GeocodeServer/findAddressCandidates" +
                "?SingleLine=$enc&location=${bias.lng},${bias.lat}&maxLocations=10&f=json" +
                "&outFields=PlaceName,LongLabel,City,Region"
            val candidates = JSONObject(httpGet(url)).optJSONArray("candidates") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until candidates.length()) {
                    val c = candidates.optJSONObject(i) ?: continue
                    val score = c.optDouble("score", 0.0)
                    if (score < 60.0) continue
                    val loc = c.optJSONObject("location") ?: continue
                    val lat = loc.optDouble("y", Double.NaN)
                    val lng = loc.optDouble("x", Double.NaN)
                    if (lat.isNaN() || lng.isNaN()) continue
                    val attrs = c.optJSONObject("attributes")
                    val short = attrs?.optString("PlaceName").orEmpty()
                        .ifBlank { c.optString("address").substringBefore(',').trim() }
                        .ifBlank { q }
                    val display = attrs?.optString("LongLabel").orEmpty()
                        .ifBlank { c.optString("address").ifBlank { short } }
                    add(PlaceSuggestion(display, short, GeoPoint(lat, lng)))
                }
            }
        }.getOrDefault(emptyList())

    private fun searchTomTom(q: String, bias: GeoPoint, key: String): List<PlaceSuggestion> =
        runCatching {
            val enc = URLEncoder.encode(q, "UTF-8")
            val url = "https://api.tomtom.com/search/2/search/$enc.json" +
                "?key=$key&limit=10&lat=${bias.lat}&lon=${bias.lng}&typeahead=true" +
                "&idxSet=POI,PAD,Addr,Str,Geo&countrySet=IN"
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
            val url = "https://api.geoapify.com/v1/geocode/autocomplete" +
                "?text=$enc&limit=10&bias=proximity:${bias.lng},${bias.lat}&apiKey=$key"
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

    private fun searchPhoton(q: String, bias: GeoPoint, indiaBias: Boolean = true): List<PlaceSuggestion> =
        runCatching {
            val enc = URLEncoder.encode(q, "UTF-8")
            val bbox = if (indiaBias) "&bbox=68.0,6.5,97.5,37.2" else ""
            val url = "https://photon.komoot.io/api/?q=$enc&limit=12&lat=${bias.lat}&lon=${bias.lng}&lang=en&location_bias_scale=0.8$bbox"
            val features = JSONObject(httpGet(url)).optJSONArray("features") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until features.length()) {
                    val f = features.getJSONObject(i)
                    val coords = f.getJSONObject("geometry").getJSONArray("coordinates")
                    val p = f.optJSONObject("properties") ?: continue
                    val name = p.optString("name").ifBlank { q }
                    val parts = listOfNotNull(
                        name.takeIf { it.isNotBlank() },
                        p.optString("street").takeIf { it.isNotBlank() && !it.equals(name, ignoreCase = true) },
                        p.optString("district").takeIf { it.isNotBlank() && !it.equals(name, ignoreCase = true) },
                        p.optString("city").takeIf { it.isNotBlank() && !it.equals(name, ignoreCase = true) },
                        p.optString("state").takeIf { it.isNotBlank() },
                        p.optString("country").takeIf { it.isNotBlank() }
                    )
                    add(PlaceSuggestion(parts.joinToString(", "), name, GeoPoint(coords.getDouble(1), coords.getDouble(0))))
                }
            }
        }.getOrDefault(emptyList())

    private fun searchNominatim(q: String, bias: GeoPoint, indiaPriority: Boolean = true): List<PlaceSuggestion> =
        runCatching {
            val enc = URLEncoder.encode(q, "UTF-8")
            val delta = 2.4
            val viewbox = "${bias.lng - delta},${bias.lat + delta},${bias.lng + delta},${bias.lat - delta}"
            val countryParam = if (indiaPriority) "&countrycodes=in" else ""
            val url = "https://nominatim.openstreetmap.org/search?format=json&addressdetails=1&limit=12&viewbox=$viewbox$countryParam&q=$enc"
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

    /** Free keyless Wikipedia Geo API — catches Indian ghats, forts, shrines, hills, beaches & towns. */
    private fun searchWikipediaGeo(q: String, indiaBias: Boolean): List<PlaceSuggestion> =
        runCatching {
            val queryStr = if (indiaBias && !q.contains("india", ignoreCase = true)) "$q India" else q
            val enc = URLEncoder.encode(queryStr, "UTF-8")
            val url = "https://en.wikipedia.org/w/api.php?action=query&generator=search&gsrsearch=$enc" +
                "&gsrlimit=6&prop=coordinates|description&format=json"
            val pages = JSONObject(httpGet(url)).optJSONObject("query")?.optJSONObject("pages") ?: return@runCatching emptyList()
            val keys = pages.keys()
            buildList {
                while (keys.hasNext()) {
                    val p = pages.optJSONObject(keys.next()) ?: continue
                    val coord = p.optJSONArray("coordinates")?.optJSONObject(0) ?: continue
                    val lat = coord.optDouble("lat", Double.NaN)
                    val lng = coord.optDouble("lon", Double.NaN)
                    if (lat.isNaN() || lng.isNaN()) continue
                    val title = p.optString("title").takeIf { it.isNotBlank() } ?: continue
                    val desc = p.optString("description").takeIf { it.isNotBlank() }
                    val display = if (desc != null) "$title • $desc" else title
                    add(PlaceSuggestion(display, title, GeoPoint(lat, lng)))
                }
            }
        }.getOrDefault(emptyList())

    private fun searchOpenMeteo(q: String): List<PlaceSuggestion> =
        runCatching {
            val enc = URLEncoder.encode(q, "UTF-8")
            val url = "https://geocoding-api.open-meteo.com/v1/search?name=$enc&count=8&language=en&format=json"
            val results = JSONObject(httpGet(url)).optJSONArray("results") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until results.length()) {
                    val r = results.optJSONObject(i) ?: continue
                    val name = r.optString("name")
                    if (name.isBlank()) continue
                    val lat = r.optDouble("latitude", Double.NaN)
                    val lng = r.optDouble("longitude", Double.NaN)
                    if (lat.isNaN() || lng.isNaN()) continue
                    val display = listOfNotNull(
                        name,
                        r.optString("admin2").takeIf { it.isNotBlank() && !it.equals(name, ignoreCase = true) },
                        r.optString("admin1").takeIf { it.isNotBlank() },
                        r.optString("country").takeIf { it.isNotBlank() }
                    ).joinToString(", ")
                    add(PlaceSuggestion(display, name, GeoPoint(lat, lng)))
                }
            }
        }.getOrDefault(emptyList())

    private fun searchOverpassNearby(q: String, bias: GeoPoint): List<PlaceSuggestion> =
        runCatching {
            // Strip regex special chars so user text never breaks the Overpass QL filter
            val safe = q.replace(Regex("[^A-Za-z0-9\\s\\-]"), "").trim()
            if (safe.length < 3) return@runCatching emptyList()
            val ql = "[out:json][timeout:5];nwr[\"name\"~\"$safe\",i](around:30000,${bias.lat},${bias.lng});out center 14;"
            val enc = URLEncoder.encode(ql, "UTF-8")
            val url = "https://overpass-api.de/api/interpreter?data=$enc"
            val elements = JSONObject(httpGet(url)).optJSONArray("elements") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until elements.length()) {
                    val el = elements.optJSONObject(i) ?: continue
                    val center = el.optJSONObject("center")
                    val lat = el.optDouble("lat", center?.optDouble("lat", Double.NaN) ?: Double.NaN)
                    val lng = el.optDouble("lon", center?.optDouble("lon", Double.NaN) ?: Double.NaN)
                    if (lat.isNaN() || lng.isNaN()) continue
                    val tags = el.optJSONObject("tags") ?: continue
                    val name = tags.optString("name")
                    if (name.isBlank()) continue
                    val category = listOf("amenity", "shop", "tourism", "leisure", "healthcare", "highway")
                        .firstNotNullOfOrNull { k -> tags.optString(k).takeIf { it.isNotBlank() } }
                        ?.replace('_', ' ')
                    val suburb = tags.optString("addr:suburb").ifBlank { tags.optString("addr:city") }
                    val display = listOfNotNull(
                        name,
                        category?.replaceFirstChar { it.uppercaseChar() },
                        suburb.takeIf { it.isNotBlank() }
                    ).joinToString(" • ")
                    add(PlaceSuggestion(display, name, GeoPoint(lat, lng)))
                }
            }
        }.getOrDefault(emptyList())

    private fun haversineKm(a: GeoPoint, b: GeoPoint): Double {
        val r = 6371.0
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLon = Math.toRadians(b.lng - a.lng)
        val h = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) *
            sin(dLon / 2) * sin(dLon / 2)
        return r * 2 * atan2(sqrt(h), sqrt(1 - h))
    }

    private fun httpGet(urlStr: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 6500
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

    private fun httpPostJson(urlStr: String, jsonBody: String, headers: Map<String, String>): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 5000
            readTimeout = 6500
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("User-Agent", "RedLineOS-Android/0.1")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        return try {
            conn.outputStream.use { it.write(jsonBody.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        private const val MAX_RESULTS = 15
        private const val SEARCH_CACHE_TTL_MS = 15 * 60_000L
        private val COORD_REGEX = Regex("""^\s*(-?\d+(?:\.\d+)?)\s*,\s*(-?\d+(?:\.\d+)?)\s*$""")
        private val URL_IN_TEXT_REGEX = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)
        private val BARE_MAPS_URL_REGEX = Regex("""(?:maps\.app\.goo\.gl|goo\.gl/maps|g\.co/maps|maps\.google\.[a-z.]+|www\.google\.[a-z.]+/maps)\S*""", RegexOption.IGNORE_CASE)
        private val CONSENT_CONTINUE_REGEX = Regex("""[?&]continue=([^&]+)""", RegexOption.IGNORE_CASE)
        private val GMAPS_3D_4D_REGEX = Regex("""(?:!|%21)3d(-?\d+\.\d+)(?:!|%21)4d(-?\d+\.\d+)""", RegexOption.IGNORE_CASE)
        private val GMAPS_2D_3D_REGEX = Regex("""(?:!|%21)2d(-?\d+\.\d+)(?:!|%21)3d(-?\d+\.\d+)""", RegexOption.IGNORE_CASE)
        private val GMAPS_AT_REGEX = Regex("""@(-?\d+\.\d+)(?:%2C|,)\s*(?:\+|%20)*(-?\d+\.\d+)""", RegexOption.IGNORE_CASE)
        private val GMAPS_Q_REGEX = Regex("""[?&](?:q|query|ll|destination|daddr|saddr)=(?:loc:)?(-?\d+\.\d+)(?:%2C|,)\s*(?:\+|%20)*(-?\d+\.\d+)""", RegexOption.IGNORE_CASE)
        private val GMAPS_DIR_DEST_REGEX = Regex("""/maps/dir/[^/]*/(-?\d+\.\d+)(?:%2C|,)\s*(?:\+|%20)*(-?\d+\.\d+)""", RegexOption.IGNORE_CASE)
        private val GMAPS_CENTER_REGEX = Regex("""[?&]center=(-?\d+\.\d+)(?:%2C|,)\s*(?:\+|%20)*(-?\d+\.\d+)""", RegexOption.IGNORE_CASE)
        private val GEO_URI_REGEX = Regex("""geo:(-?\d+\.\d+),(-?\d+\.\d+)""", RegexOption.IGNORE_CASE)
        private val GMAPS_PLACE_REGEX = Regex("""/maps/place/([^/?@]+)""")
        private val GMAPS_Q_TEXT_REGEX = Regex("""[?&](?:q|query|destination)=([^&]+)""", RegexOption.IGNORE_CASE)
        private val MAPPLS_ELOC_REGEX = Regex("""(?:mappls\.com|mmi\.in)/([A-Za-z0-9]{6})(?:[/?#]|$)""", RegexOption.IGNORE_CASE)
        private val MAPPLS_PLACE_NAME_REGEX = Regex("""mappls\.com/place-([^/?#@]+)""", RegexOption.IGNORE_CASE)
        private val MAPPLS_JSON_LAT_LNG_REGEX = Regex("""["']lat(?:itude)?["']\s*:\s*(-?\d+\.\d+).*?["'](?:lng|lon|longitude)["']\s*:\s*(-?\d+\.\d+)""", RegexOption.IGNORE_CASE)
        private val META_REFRESH_URL_REGEX = Regex("""content\s*=\s*["']\d+;\s*url=([^"']+)["']""", RegexOption.IGNORE_CASE)
        private val CANONICAL_URL_REGEX = Regex("""rel\s*=\s*["']canonical["']\s+href\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        private val OG_URL_REGEX = Regex("""property\s*=\s*["']og:url["']\s+content\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    }
}
