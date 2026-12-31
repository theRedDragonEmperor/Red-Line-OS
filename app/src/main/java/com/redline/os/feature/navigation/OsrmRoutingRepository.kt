package com.redline.os.feature.navigation

import android.util.Log
import com.redline.os.BuildConfig
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 5-Engine Hybrid Live-Traffic + Open-Source Keyless Routing Repository:
 * 1. TomTom Live-Traffic Motorcycle (when BuildConfig.TOMTOM_API_KEY is set) — real Indian
 *    traffic=true jam-aware ETA, NH/SH road numbers, travelMode=motorcycle & thrilling twisty mode.
 * 2. Valhalla Motorcycle (valhalla1.openstreetmap.de) — TRUE motorcycle costing with
 *    use_highways / use_trails profiles for FASTEST, TWISTY & GRAVEL + polyline6 maneuvers.
 * 3. FOSSGIS OSRM Mirror (routing.openstreetmap.de/routed-car) — fast German OSM mirror.
 * 4. Project OSRM (router.project-osrm.org) — global OSRM server with alternates=3.
 * 5. BRouter (brouter.de) — open-source fastbike / car-eco / trekker GeoJSON fallback.
 *
 * Automatic failover guarantees a route even when any single server is throttled or offline.
 */
@Singleton
class OsrmRoutingRepository @Inject constructor() {

    suspend fun fetchRoute(
        origin: GeoPoint,
        destination: GeoPoint,
        destLabel: String,
        profile: RouteProfile,
        avoid: RouteAvoidOptions = RouteAvoidOptions(),
    ): RouteResult? = withContext(Dispatchers.IO) {
        val ttKey = BuildConfig.TOMTOM_API_KEY
        val attempts: List<Pair<String, () -> RouteResult?>> = buildList {
            when (profile) {
                RouteProfile.FASTEST -> {
                    if (ttKey.isNotBlank()) add("TomTom-Live" to { fetchTomTom(origin, destination, destLabel, profile, ttKey, avoid) })
                    add("FOSSGIS-OSRM" to { fetchOsrm(FOSSGIS_OSRM_BASE, origin, destination, destLabel, profile, avoid) })
                    add("Valhalla" to { fetchValhalla(origin, destination, destLabel, profile, avoid) })
                    add("Project-OSRM" to { fetchOsrm(PROJECT_OSRM_BASE, origin, destination, destLabel, profile, avoid) })
                    add("BRouter" to { fetchBRouter(origin, destination, destLabel, profile) })
                }
                RouteProfile.TWISTY -> {
                    if (ttKey.isNotBlank()) add("TomTom-Thrilling" to { fetchTomTom(origin, destination, destLabel, profile, ttKey, avoid) })
                    add("Valhalla" to { fetchValhalla(origin, destination, destLabel, profile, avoid) })
                    add("FOSSGIS-OSRM" to { fetchOsrm(FOSSGIS_OSRM_BASE, origin, destination, destLabel, profile, avoid) })
                    add("Project-OSRM" to { fetchOsrm(PROJECT_OSRM_BASE, origin, destination, destLabel, profile, avoid) })
                    add("BRouter" to { fetchBRouter(origin, destination, destLabel, profile) })
                }
                RouteProfile.GRAVEL -> {
                    add("Valhalla" to { fetchValhalla(origin, destination, destLabel, profile, avoid) })
                    if (ttKey.isNotBlank()) add("TomTom-Thrilling" to { fetchTomTom(origin, destination, destLabel, profile, ttKey, avoid) })
                    add("FOSSGIS-OSRM" to { fetchOsrm(FOSSGIS_OSRM_BASE, origin, destination, destLabel, profile, avoid) })
                    add("Project-OSRM" to { fetchOsrm(PROJECT_OSRM_BASE, origin, destination, destLabel, profile, avoid) })
                    add("BRouter" to { fetchBRouter(origin, destination, destLabel, profile) })
                }
            }
        }

        // Race the top 2 engines in parallel for ~2-3x faster rerouting & startup locks!
        if (attempts.size >= 2) {
            val fastWinner = raceParallel(attempts.take(2))
            if (fastWinner != null) {
                Log.i(TAG, "Route resolved (parallel race) via ${fastWinner.first} (${profile.name}, ${String.format(Locale.US, "%.1f", fastWinner.second.distanceKm)} km)")
                return@withContext fastWinner.second
            }
        }
        // Fallback through remaining mirrors if top 2 both failed
        for ((name, call) in attempts.drop(2.coerceAtMost(attempts.size))) {
            val res = call()
            if (res != null && res.coordinates.size >= 2) {
                Log.i(TAG, "Route resolved (fallback) via $name (${profile.name}, ${String.format(Locale.US, "%.1f", res.distanceKm)} km)")
                return@withContext res
            }
        }
        null
    }

    private suspend fun raceParallel(
        contenders: List<Pair<String, () -> RouteResult?>>
    ): Pair<String, RouteResult>? = coroutineScope {
        val winner = CompletableDeferred<Pair<String, RouteResult>?>()
        val remaining = AtomicInteger(contenders.size)
        val jobs = contenders.map { (name, call) ->
            launch(Dispatchers.IO) {
                val res = runCatching { call() }.getOrNull()
                if (res != null && res.coordinates.size >= 2) {
                    winner.complete(name to res)
                } else if (remaining.decrementAndGet() == 0) {
                    winner.complete(null)
                }
            }
        }
        val result = winner.await()
        jobs.forEach { it.cancel() }
        result
    }

    /** Generates a scenic multi-waypoint round-trip loop starting & ending at [origin]. */
    suspend fun fetchLoopRoute(
        origin: GeoPoint,
        targetKm: Int,
        profile: RouteProfile,
        avoid: RouteAvoidOptions = RouteAvoidOptions(),
        headingDeg: Double = 35.0,
    ): RouteResult? = withContext(Dispatchers.IO) {
        val (wp1, wp2) = RoutePlanningHelpers.computeLoopWaypoints(origin, targetKm.toDouble(), headingDeg)
        val label = "${targetKm} km Scenic Loop"
        // Prefer Valhalla multi-stop motorcycle costing, fallback to OSRM multi-waypoint
        val valhalla = fetchValhallaMulti(listOf(origin, wp1, wp2, origin), label, profile, avoid)
        if (valhalla != null && valhalla.coordinates.size >= 2) return@withContext valhalla
        val osrmCoords = "${origin.lng},${origin.lat};${wp1.lng},${wp1.lat};${wp2.lng},${wp2.lat};${origin.lng},${origin.lat}"
        val excludeParam = buildOsrmExclude(avoid)
        val url = "$PROJECT_OSRM_BASE/$osrmCoords?overview=full&geometries=geojson&steps=true$excludeParam"
        val body = httpGet(url) ?: return@withContext null
        runCatching {
            val root = JSONObject(body)
            if (root.optString("code") != "Ok") return@runCatching null
            val rt = root.optJSONArray("routes")?.optJSONObject(0) ?: return@runCatching null
            val coordsArr = rt.getJSONObject("geometry").getJSONArray("coordinates")
            val pts = buildList {
                for (i in 0 until coordsArr.length()) {
                    val pair = coordsArr.getJSONArray(i)
                    add(GeoPoint(pair.getDouble(1), pair.getDouble(0)))
                }
            }
            if (pts.size < 2) return@runCatching null
            val distKm = (rt.optDouble("distance", 0.0) / 1000.0).coerceAtLeast(1.0)
            val durMins = (rt.optDouble("duration", 0.0) / 60.0).toInt().coerceAtLeast(1)
            val legs = rt.optJSONArray("legs")
            val steps = buildList {
                if (legs != null) {
                    for (l in 0 until legs.length()) {
                        val stepsArr = legs.optJSONObject(l)?.optJSONArray("steps") ?: continue
                        for (i in 0 until stepsArr.length()) {
                            val s = stepsArr.getJSONObject(i)
                            val m = s.optJSONObject("maneuver") ?: continue
                            val locArr = m.optJSONArray("location")
                            val pt = if (locArr != null && locArr.length() >= 2) {
                                GeoPoint(locArr.getDouble(1), locArr.getDouble(0))
                            } else null
                            add(
                                TurnStep(
                                    instruction = formatInstruction(m.optString("type", "continue"), m.optString("modifier", ""), s.optString("name", "")),
                                    distanceMeters = s.optDouble("distance", 0.0),
                                    maneuverType = m.optString("type", "continue"),
                                    modifier = m.optString("modifier", ""),
                                    maneuverPoint = pt,
                                ),
                            )
                        }
                    }
                }
            }
            RouteResult(label, pts, distKm, durMins, steps, profile)
        }.getOrNull()
    }

    /** TomTom Routing API with real live traffic delays, NH/SH road numbers & motorcycle profile. */
    private fun fetchTomTom(
        origin: GeoPoint,
        destination: GeoPoint,
        destLabel: String,
        profile: RouteProfile,
        key: String,
        avoid: RouteAvoidOptions = RouteAvoidOptions(),
    ): RouteResult? {
        val routeType = if (profile == RouteProfile.FASTEST) "fastest" else "thrilling"
        val extra = if (routeType == "thrilling") "&hilliness=normal&windingness=normal" else ""
        val avoidParams = buildString {
            if (avoid.avoidTolls) append("&avoid=tollRoads")
            if (avoid.avoidHighways) append("&avoid=motorways")
            if (avoid.avoidUnpaved) append("&avoid=unpavedRoads")
        }
        val urlStr = "https://api.tomtom.com/routing/1/calculateRoute/" +
            "${origin.lat},${origin.lng}:${destination.lat},${destination.lng}/json" +
            "?key=$key&traffic=true&travelMode=motorcycle&instructionsType=text&routeType=$routeType$extra$avoidParams"
        val body = httpGet(urlStr) ?: return null
        return runCatching {
            val rt = JSONObject(body).optJSONArray("routes")?.optJSONObject(0) ?: return@runCatching null
            val leg = rt.optJSONArray("legs")?.optJSONObject(0) ?: return@runCatching null
            val ptsArr = leg.optJSONArray("points") ?: return@runCatching null
            val pts = buildList(ptsArr.length()) {
                for (i in 0 until ptsArr.length()) {
                    val p = ptsArr.optJSONObject(i) ?: continue
                    val lat = p.optDouble("latitude", Double.NaN)
                    val lng = p.optDouble("longitude", Double.NaN)
                    if (!lat.isNaN() && !lng.isNaN()) add(GeoPoint(lat, lng))
                }
            }
            if (pts.size < 2) return@runCatching null

            val instrArr = rt.optJSONObject("guidance")?.optJSONArray("instructions")
            val steps = buildList {
                if (instrArr != null) {
                    var prevOffset = 0.0
                    for (i in 0 until instrArr.length()) {
                        val ins = instrArr.optJSONObject(i) ?: continue
                        val offset = ins.optDouble("routeOffsetInMeters", prevOffset)
                        val deltaM = (offset - prevOffset).coerceAtLeast(0.0)
                        prevOffset = offset
                        val pObj = ins.optJSONObject("point")
                        val mp = if (pObj != null) {
                            val lat = pObj.optDouble("latitude", Double.NaN)
                            val lng = pObj.optDouble("longitude", Double.NaN)
                            if (!lat.isNaN() && !lng.isNaN()) GeoPoint(lat, lng) else null
                        } else null
                        val maneuverRaw = ins.optString("maneuver", "FOLLOW").lowercase(Locale.US)
                        val type = when {
                            maneuverRaw.contains("depart") -> "depart"
                            maneuverRaw.contains("arrive") -> "arrive"
                            maneuverRaw.contains("roundabout") -> "roundabout"
                            maneuverRaw.contains("fork") -> "fork"
                            maneuverRaw.contains("merge") -> "merge"
                            maneuverRaw.contains("turn") -> "turn"
                            else -> "continue"
                        }
                        val modifier = when {
                            maneuverRaw.contains("sharp_left") -> "sharp left"
                            maneuverRaw.contains("sharp_right") -> "sharp right"
                            maneuverRaw.contains("left") -> "left"
                            maneuverRaw.contains("right") -> "right"
                            maneuverRaw.contains("uturn") -> "uturn"
                            else -> ""
                        }
                        val text = ins.optString("message").ifBlank { "Continue ahead" }
                        add(
                            TurnStep(
                                instruction = text,
                                distanceMeters = deltaM,
                                maneuverType = type,
                                modifier = modifier,
                                maneuverPoint = mp
                            )
                        )
                    }
                }
            }

            val summary = rt.optJSONObject("summary")
            val distKm = ((summary?.optDouble("lengthInMeters", 0.0) ?: 0.0) / 1000.0)
                .takeIf { it > 0.0 } ?: (haversineKm(origin, destination) * 1.22)
            val durMins = ((summary?.optDouble("travelTimeInSeconds", 0.0) ?: 0.0) / 60.0)
                .toInt().coerceAtLeast(1)
            val delayMins = ((summary?.optDouble("trafficDelayInSeconds", 0.0) ?: 0.0) / 60.0)
                .toInt().coerceAtLeast(0)

            RouteResult(
                destinationLabel = destLabel,
                coordinates = pts,
                distanceKm = distKm,
                durationMinutes = durMins,
                steps = steps,
                profile = profile,
                trafficDelayMinutes = delayMins,
            )
        }.getOrNull()
    }

    /** Open-source Valhalla with true motorcycle costing & polyline6 turn geometry. */
    private fun fetchValhalla(
        origin: GeoPoint,
        destination: GeoPoint,
        destLabel: String,
        profile: RouteProfile,
        avoid: RouteAvoidOptions = RouteAvoidOptions(),
    ): RouteResult? = fetchValhallaMulti(listOf(origin, destination), destLabel, profile, avoid)

    private fun fetchValhallaMulti(
        waypoints: List<GeoPoint>,
        destLabel: String,
        profile: RouteProfile,
        avoid: RouteAvoidOptions = RouteAvoidOptions(),
    ): RouteResult? {
        val (baseHighways, useTrails) = when (profile) {
            RouteProfile.FASTEST -> 1.0 to 0.0
            RouteProfile.TWISTY -> 0.1 to 0.25
            RouteProfile.GRAVEL -> 0.05 to 1.0
        }
        val useHighways = if (avoid.avoidHighways) 0.0 else baseHighways
        val locArray = org.json.JSONArray().apply {
            waypoints.forEach { pt -> put(JSONObject().put("lat", pt.lat).put("lon", pt.lng)) }
        }
        val opts = JSONObject()
            .put("use_highways", useHighways)
            .put("use_trails", if (avoid.avoidUnpaved) 0.0 else useTrails)
            .put("use_tolls", if (avoid.avoidTolls) 0.0 else 0.85)
            .put("exclude_unpaved", avoid.avoidUnpaved)
        val payload = JSONObject().apply {
            put("locations", locArray)
            put("costing", "motorcycle")
            put("costing_options", JSONObject().put("motorcycle", opts))
            put("units", "kilometers")
            put("alternates", 0)
        }
        val body = httpPostJson(VALHALLA_URL, payload.toString()) ?: return null
        return runCatching {
            val trip = JSONObject(body).optJSONObject("trip") ?: return@runCatching null
            val legs = trip.optJSONArray("legs") ?: return@runCatching null
            val pts = ArrayList<GeoPoint>()
            val steps = ArrayList<TurnStep>()
            for (l in 0 until legs.length()) {
                val leg = legs.optJSONObject(l) ?: continue
                val legPts = decodePolyline6(leg.optString("shape"))
                val baseIdx = pts.size
                if (l > 0 && legPts.isNotEmpty()) pts.addAll(legPts.drop(1)) else pts.addAll(legPts)
                val maneuvers = leg.optJSONArray("maneuvers") ?: continue
                for (i in 0 until maneuvers.length()) {
                    val m = maneuvers.optJSONObject(i) ?: continue
                    val typeCode = m.optInt("type", 0)
                    val beginIdx = (baseIdx + m.optInt("begin_shape_index", 0) - if (l > 0) 1 else 0).coerceIn(0, (pts.size - 1).coerceAtLeast(0))
                    val instr = m.optString("instruction")
                        .ifBlank { m.optString("verbal_pre_transition_instruction") }
                        .ifBlank { "Continue ahead" }
                        .trimEnd('.')
                    val lenM = m.optDouble("length", 0.0) * 1000.0
                    steps.add(
                        TurnStep(
                            instruction = instr,
                            distanceMeters = lenM,
                            maneuverType = mapValhallaType(typeCode),
                            modifier = mapValhallaModifier(typeCode),
                            maneuverPoint = pts.getOrNull(beginIdx),
                        ),
                    )
                }
            }
            if (pts.size < 2) return@runCatching null
            val summary = trip.optJSONObject("summary")
            val distKm = summary?.optDouble("length", 0.0)?.takeIf { it > 0.0 }
                ?: (haversineKm(waypoints.first(), waypoints.last()) * 1.22)
            val durMins = ((summary?.optDouble("time", 0.0) ?: 0.0) / 60.0).toInt().coerceAtLeast(1)

            RouteResult(
                destinationLabel = destLabel,
                coordinates = pts,
                distanceKm = distKm,
                durationMinutes = durMins,
                steps = steps,
                profile = profile,
            )
        }.getOrNull()
    }

    private fun buildOsrmExclude(avoid: RouteAvoidOptions): String {
        val items = buildList {
            if (avoid.avoidTolls) add("toll")
            if (avoid.avoidHighways) add("motorway")
        }
        return if (items.isEmpty()) "" else "&exclude=${items.joinToString(",")}"
    }

    /** Generic OSRM v5 parser shared by FOSSGIS OSRM mirror & Project OSRM. */
    private fun fetchOsrm(
        baseUrl: String,
        origin: GeoPoint,
        destination: GeoPoint,
        destLabel: String,
        profile: RouteProfile,
        avoid: RouteAvoidOptions = RouteAvoidOptions(),
    ): RouteResult? {
        val altFlag = if (profile != RouteProfile.FASTEST) "&alternatives=3" else ""
        val excludeFlag = buildOsrmExclude(avoid)
        val urlStr = "$baseUrl/${origin.lng},${origin.lat};${destination.lng},${destination.lat}" +
            "?overview=full&geometries=geojson&steps=true$altFlag$excludeFlag"
        val body = httpGet(urlStr) ?: return null

        return runCatching {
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

    /** Keyless open-source BRouter fallback (GeoJSON track with distance & ETA). */
    private fun fetchBRouter(
        origin: GeoPoint,
        destination: GeoPoint,
        destLabel: String,
        profile: RouteProfile
    ): RouteResult? {
        val brouterProf = when (profile) {
            RouteProfile.FASTEST -> "car-eco"
            RouteProfile.TWISTY -> "fastbike"
            RouteProfile.GRAVEL -> "trekker"
        }
        val urlStr = "https://brouter.de/brouter?lonlats=${origin.lng},${origin.lat}|${destination.lng},${destination.lat}" +
            "&profile=$brouterProf&alternativeidx=0&format=geojson"
        val body = httpGet(urlStr) ?: return null

        return runCatching {
            val feature = JSONObject(body).optJSONArray("features")?.optJSONObject(0) ?: return@runCatching null
            val coordsArr = feature.optJSONObject("geometry")?.optJSONArray("coordinates") ?: return@runCatching null
            val pts = buildList {
                for (i in 0 until coordsArr.length()) {
                    val pair = coordsArr.getJSONArray(i)
                    add(GeoPoint(lat = pair.getDouble(1), lng = pair.getDouble(0)))
                }
            }
            if (pts.size < 2) return@runCatching null
            val props = feature.optJSONObject("properties")
            val distM = props?.optString("track-length")?.toDoubleOrNull() ?: 0.0
            val distKm = (distM / 1000.0).takeIf { it > 0.0 } ?: (haversineKm(origin, destination) * 1.25)
            // Estimate motorcycle speed (~48 km/h avg) if BRouter returns bicycle timing
            val rawSec = props?.optString("total-time")?.toDoubleOrNull() ?: 0.0
            val durMins = if (profile == RouteProfile.FASTEST && rawSec > 0.0) {
                (rawSec / 60.0).toInt().coerceAtLeast(1)
            } else {
                ((distKm / 48.0) * 60.0).toInt().coerceAtLeast(1)
            }
            val steps = listOf(
                TurnStep(
                    instruction = "Follow route toward $destLabel",
                    distanceMeters = distKm * 1000.0,
                    maneuverType = "depart",
                    modifier = "",
                    maneuverPoint = pts.first()
                ),
                TurnStep(
                    instruction = "Arrive at $destLabel",
                    distanceMeters = 0.0,
                    maneuverType = "arrive",
                    modifier = "",
                    maneuverPoint = pts.last()
                )
            )
            RouteResult(
                destinationLabel = destLabel,
                coordinates = pts,
                distanceKm = distKm,
                durationMinutes = durMins,
                steps = steps,
                profile = profile
            )
        }.getOrNull()
    }

    /** Decodes Valhalla's 6-decimal encoded polyline format into [GeoPoint] list. */
    private fun decodePolyline6(encoded: String): List<GeoPoint> {
        if (encoded.isEmpty()) return emptyList()
        val out = ArrayList<GeoPoint>(encoded.length / 4)
        var index = 0
        var lat = 0L
        var lng = 0L
        while (index < encoded.length) {
            var b: Int
            var shift = 0
            var result = 0L
            do {
                if (index >= encoded.length) return out
                b = encoded[index++].code - 63
                result = result or ((b and 0x1f).toLong() shl shift)
                shift += 5
            } while (b >= 0x20)
            val dLat = if ((result and 1L) != 0L) (result shr 1).inv() else result shr 1
            lat += dLat

            shift = 0
            result = 0L
            do {
                if (index >= encoded.length) return out
                b = encoded[index++].code - 63
                result = result or ((b and 0x1f).toLong() shl shift)
                shift += 5
            } while (b >= 0x20)
            val dLng = if ((result and 1L) != 0L) (result shr 1).inv() else result shr 1
            lng += dLng

            out.add(GeoPoint(lat / 1_000_000.0, lng / 1_000_000.0))
        }
        return out
    }

    private fun mapValhallaType(code: Int): String = when (code) {
        1, 2, 3 -> "depart"
        4, 5, 6 -> "arrive"
        9, 10, 11, 12, 13, 14, 15, 16 -> "turn"
        26, 27 -> "roundabout"
        18, 19, 20, 21 -> "fork"
        25 -> "merge"
        else -> "continue"
    }

    private fun mapValhallaModifier(code: Int): String = when (code) {
        9 -> "slight right"
        10 -> "right"
        11 -> "sharp right"
        12 -> "uturn"
        13 -> "uturn"
        14 -> "sharp left"
        15 -> "left"
        16 -> "slight left"
        18, 20 -> "right"
        19, 21 -> "left"
        else -> ""
    }

    private fun httpGet(urlStr: String): String? = runCatching {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 3500
            readTimeout = 5000
            setRequestProperty("User-Agent", "RedLineOS-Android/0.1")
        }
        try {
            if (conn.responseCode !in 200..299) null
            else conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun httpPostJson(urlStr: String, jsonBody: String): String? = runCatching {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 3500
            readTimeout = 5500
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("User-Agent", "RedLineOS-Android/0.1")
        }
        try {
            conn.outputStream.use { it.write(jsonBody.toByteArray(Charsets.UTF_8)) }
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

    companion object {
        private const val TAG = "RedLineRouting"
        private const val VALHALLA_URL = "https://valhalla1.openstreetmap.de/route"
        private const val FOSSGIS_OSRM_BASE = "https://routing.openstreetmap.de/routed-car/route/v1/driving"
        private const val PROJECT_OSRM_BASE = "https://router.project-osrm.org/route/v1/driving"
    }
}
