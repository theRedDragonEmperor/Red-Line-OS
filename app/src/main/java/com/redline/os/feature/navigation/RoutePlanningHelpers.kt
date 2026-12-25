package com.redline.os.feature.navigation

import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure-Kotlin helpers for the upgraded Route / GPX planner (zero Android/org.json dependencies):
 * - Escaping-safe serialization of [SavedPlace] slots in DataStore (zero DB migration needed)
 * - Scenic round-trip loop waypoint geometry (`computeLoopWaypoints`)
 * - 1-tap route reversal (`reverseRoute`)
 */
object RoutePlanningHelpers {

    private const val ROW_SEP = "\n"
    private const val COL_SEP = "\t"

    fun encodeSavedPlaces(places: List<SavedPlace>): String =
        places.joinToString(ROW_SEP) { p ->
            val safeLabel = p.label.replace(ROW_SEP, " ").replace(COL_SEP, " ").trim().ifBlank { p.slot.label }
            listOf(p.slot.name, safeLabel, p.lat.toString(), p.lng.toString()).joinToString(COL_SEP)
        }

    fun decodeSavedPlaces(raw: String): List<SavedPlace> {
        if (raw.isBlank()) return emptyList()
        return raw.split(ROW_SEP).mapNotNull { line ->
            val cols = line.split(COL_SEP)
            if (cols.size < 4) return@mapNotNull null
            val slot = runCatching { SavedPlaceSlot.valueOf(cols[0]) }.getOrNull() ?: return@mapNotNull null
            val lat = cols[2].toDoubleOrNull() ?: return@mapNotNull null
            val lng = cols[3].toDoubleOrNull() ?: return@mapNotNull null
            SavedPlace(
                slot = slot,
                label = cols[1].ifBlank { slot.label },
                lat = lat,
                lng = lng,
            )
        }
    }

    /**
     * Generates 2 outer triangle waypoints around [origin] so routing
     * `origin -> wp1 -> wp2 -> origin` approximates a [targetKm] scenic loop.
     */
    fun computeLoopWaypoints(
        origin: GeoPoint,
        targetKm: Double,
        headingDeg: Double,
    ): Pair<GeoPoint, GeoPoint> {
        val radiusKm = (targetKm.coerceIn(10.0, 300.0) / 4.2).coerceAtLeast(2.5)
        val wp1 = projectMeters(origin, radiusKm * 1000.0, headingDeg)
        val wp2 = projectMeters(origin, radiusKm * 1000.0, headingDeg + 95.0)
        return wp1 to wp2
    }

    /** Reverses an existing [RouteResult] for an instant return trip back to the start. */
    fun reverseRoute(route: RouteResult): RouteResult {
        val revCoords = route.coordinates.asReversed()
        val destLabel = if (route.destinationLabel.startsWith("Return:")) {
            route.destinationLabel.removePrefix("Return:").trim()
        } else {
            "Return: ${route.destinationLabel}"
        }
        val revSteps = if (revCoords.size >= 2) {
            listOf(
                TurnStep(
                    instruction = "Head back along reverse route",
                    distanceMeters = route.distanceKm * 1000.0,
                    maneuverType = "depart",
                    modifier = "",
                    maneuverPoint = revCoords.first(),
                ),
                TurnStep(
                    instruction = "Arrive back at start point",
                    distanceMeters = 0.0,
                    maneuverType = "arrive",
                    modifier = "",
                    maneuverPoint = revCoords.last(),
                ),
            )
        } else {
            emptyList()
        }
        return route.copy(
            destinationLabel = destLabel,
            coordinates = revCoords,
            steps = revSteps,
        )
    }

    private fun projectMeters(origin: GeoPoint, distanceM: Double, bearingDeg: Double): GeoPoint {
        val earthR = 6_371_000.0
        val angDist = distanceM / earthR
        val brg = Math.toRadians(bearingDeg)
        val lat1 = Math.toRadians(origin.lat)
        val lon1 = Math.toRadians(origin.lng)
        val lat2 = kotlin.math.asin(sin(lat1) * cos(angDist) + cos(lat1) * sin(angDist) * cos(brg))
        val lon2 = lon1 + kotlin.math.atan2(
            sin(brg) * sin(angDist) * cos(lat1),
            cos(angDist) - sin(lat1) * sin(lat2),
        )
        return GeoPoint(Math.toDegrees(lat2), Math.toDegrees(lon2))
    }
}
