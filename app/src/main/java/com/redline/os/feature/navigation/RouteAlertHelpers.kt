package com.redline.os.feature.navigation

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class RoadHazardSpot(
    val id: String,
    val label: String,
    val kind: HazardKind,
    val point: GeoPoint
)

enum class HazardKind { SPEED_CAMERA, TOLL_PLAZA }

data class ProximityAlert(
    val message: String,
    val distanceMeters: Int,
    val isWeather: Boolean = false
)

/**
 * Computes:
 * - Live Weather Alerts Along Route (Rain / Fog / High Wind / Storm)
 * - Offline Speed Camera / Toll Plaza proximity warnings (< 1.5 km, cooldown-gated)
 */
object RouteAlertHelpers {

    private val defaultSpots = listOf(
        RoadHazardSpot("toll_khed", "Khed Shivapur Toll Plaza", HazardKind.TOLL_PLAZA, GeoPoint(18.3324, 73.8447)),
        RoadHazardSpot("toll_khalapur", "Khalapur Toll Plaza", HazardKind.TOLL_PLAZA, GeoPoint(18.8172, 73.2665)),
        RoadHazardSpot("cam_lonavala", "Expressway Speed Camera (80)", HazardKind.SPEED_CAMERA, GeoPoint(18.7557, 73.4091)),
        RoadHazardSpot("cam_hadapsar", "NH-65 Speed Camera (70)", HazardKind.SPEED_CAMERA, GeoPoint(18.5089, 73.9259))
    )

    fun evaluateWeatherAlert(snapshot: WeatherSnapshot?): ProximityAlert? {
        if (snapshot == null) return null
        val cond = snapshot.condition.lowercase()
        return when {
            "storm" in cond -> ProximityAlert("Storm Alert (${snapshot.tempC}°C) — Pull over safely", 0, isWeather = true)
            "rain" in cond || "shower" in cond -> ProximityAlert("Rain Ahead (${snapshot.tempC}°C) — Wet road, ease throttle", 0, isWeather = true)
            "fog" in cond -> ProximityAlert("Fog Warning (${snapshot.tempC}°C) — Low visibility", 0, isWeather = true)
            snapshot.windKmh >= 32 -> ProximityAlert("High Crosswinds (${snapshot.windKmh} km/h) — Stay centered", 0, isWeather = true)
            else -> null
        }
    }

    fun findNearbySpot(
        rider: GeoPoint,
        customSpots: List<RoadHazardSpot> = emptyList(),
        alertRadiusMeters: Double = 1500.0
    ): ProximityAlert? {
        val all = defaultSpots + customSpots
        var closest: Pair<RoadHazardSpot, Double>? = null
        for (spot in all) {
            val d = distanceMeters(rider, spot.point)
            if (d <= alertRadiusMeters && (closest == null || d < closest.second)) {
                closest = spot to d
            }
        }
        val (spot, dist) = closest ?: return null
        val prefix = if (spot.kind == HazardKind.SPEED_CAMERA) "Speed Camera" else "Toll Plaza"
        return ProximityAlert("$prefix in ${dist.toInt()}m — ${spot.label}", dist.toInt(), isWeather = false)
    }

    private fun distanceMeters(a: GeoPoint, b: GeoPoint): Double {
        val r = 6371000.0
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLon = Math.toRadians(b.lng - a.lng)
        val h = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) *
            sin(dLon / 2) * sin(dLon / 2)
        return r * 2 * atan2(sqrt(h), sqrt(1 - h))
    }
}
