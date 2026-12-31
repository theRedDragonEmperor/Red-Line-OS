package com.redline.os.feature.navigation

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class CurveSeverity {
    SHARP_CURVE,
    HAIRPIN,
}

data class CurveWarning(
    val routeIndex: Int,
    val severity: CurveSeverity,
    val turnSide: String, // "left" or "right"
    val deflectionDeg: Double,
    val distanceMeters: Double,
) {
    fun spokenMessage(): String {
        val distRounded = ((distanceMeters / 10.0).toInt() * 10).coerceAtLeast(30)
        val kind = if (severity == CurveSeverity.HAIRPIN) "Hairpin" else "Sharp curve"
        return "$kind $turnSide in $distRounded meters"
    }

    fun badgeTitle(): String =
        if (severity == CurveSeverity.HAIRPIN) "HAIRPIN ${turnSide.uppercase()}"
        else "SHARP ${turnSide.uppercase()}"
}

data class RouteCurveMarker(
    val point: GeoPoint,
    val severity: CurveSeverity,
)

/**
 * Pure-Kotlin geometric curve & hairpin detector for active route polylines.
 * Measures signed bearing deflection across ~35m chords ahead of the rider so
 * Indian ghats, switchbacks, and blind curves warn well before entry.
 */
object CurveWarningHelper {

    /** Scans the entire route once to return spaced hairpin & sharp-curve pin markers for map plotting. */
    fun detectAllMarkers(
        coords: List<GeoPoint>,
        minSpacingMeters: Double = 110.0,
        maxCount: Int = 36,
    ): List<RouteCurveMarker> {
        if (coords.size < 5) return emptyList()
        val out = ArrayList<RouteCurveMarker>(maxCount.coerceAtMost(24))
        var lastMarkerPt: GeoPoint? = null
        var i = 1
        while (i < coords.lastIndex && out.size < maxCount) {
            val prev = lastMarkerPt
            if (prev != null && haversineMeters(prev, coords[i]) < minSpacingMeters) {
                i++
                continue
            }
            val backIdx = walkByDistance(coords, i, targetMeters = 32.0, step = -1)
            val fwdIdx = walkByDistance(coords, i, targetMeters = 32.0, step = 1)
            if (backIdx == null || fwdIdx == null) {
                i++
                continue
            }
            val inBrg = bearingDeg(coords[backIdx], coords[i])
            val outBrg = bearingDeg(coords[i], coords[fwdIdx])
            val absDelta = abs(signedDeltaDeg(inBrg, outBrg))
            val severity = when {
                absDelta >= 112.0 -> CurveSeverity.HAIRPIN
                absDelta >= 58.0 -> CurveSeverity.SHARP_CURVE
                else -> null
            }
            if (severity != null) {
                out.add(RouteCurveMarker(coords[i], severity))
                lastMarkerPt = coords[i]
            }
            i++
        }
        return out
    }

    fun detectAhead(
        coords: List<GeoPoint>,
        progressIndex: Int,
        minAheadMeters: Double = 45.0,
        maxAheadMeters: Double = 420.0,
    ): CurveWarning? {
        if (coords.size < 5) return null
        val startIdx = progressIndex.coerceIn(0, coords.lastIndex)
        var traveledM = 0.0

        for (i in startIdx until coords.lastIndex) {
            if (i > startIdx) {
                traveledM += haversineMeters(coords[i - 1], coords[i])
            }
            if (traveledM < minAheadMeters) continue
            if (traveledM > maxAheadMeters) break

            val backIdx = walkByDistance(coords, i, targetMeters = 32.0, step = -1) ?: continue
            val fwdIdx = walkByDistance(coords, i, targetMeters = 32.0, step = 1) ?: continue

            val inBrg = bearingDeg(coords[backIdx], coords[i])
            val outBrg = bearingDeg(coords[i], coords[fwdIdx])
            val delta = signedDeltaDeg(inBrg, outBrg)
            val absDelta = abs(delta)

            val severity = when {
                absDelta >= 112.0 -> CurveSeverity.HAIRPIN
                absDelta >= 58.0 -> CurveSeverity.SHARP_CURVE
                else -> null
            }
            if (severity != null) {
                // Positive clockwise bearing delta = right turn; negative = left turn
                val side = if (delta > 0.0) "right" else "left"
                return CurveWarning(
                    routeIndex = i,
                    severity = severity,
                    turnSide = side,
                    deflectionDeg = absDelta,
                    distanceMeters = traveledM,
                )
            }
        }
        return null
    }

    private fun walkByDistance(
        coords: List<GeoPoint>,
        originIdx: Int,
        targetMeters: Double,
        step: Int,
    ): Int? {
        var acc = 0.0
        var idx = originIdx
        while (idx + step in coords.indices) {
            val next = idx + step
            acc += haversineMeters(coords[idx], coords[next])
            idx = next
            if (acc >= targetMeters) return idx
        }
        return null
    }

    private fun signedDeltaDeg(fromDeg: Double, toDeg: Double): Double {
        var d = (toDeg - fromDeg) % 360.0
        if (d > 180.0) d -= 360.0
        if (d < -180.0) d += 360.0
        return d
    }

    private fun bearingDeg(a: GeoPoint, b: GeoPoint): Double {
        val lat1 = Math.toRadians(a.lat)
        val lat2 = Math.toRadians(b.lat)
        val dLon = Math.toRadians(b.lng - a.lng)
        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }

    private fun haversineMeters(a: GeoPoint, b: GeoPoint): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLon = Math.toRadians(b.lng - a.lng)
        val h = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) *
            sin(dLon / 2) * sin(dLon / 2)
        return r * 2.0 * atan2(sqrt(h), sqrt(1.0 - h))
    }
}
