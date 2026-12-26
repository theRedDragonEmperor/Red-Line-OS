package com.redline.os.feature.navigation

import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure-Kotlin lightweight exponential/Kalman-style GPS smoother with tunnel dead-reckoning.
 * Prevents jittery heading/speed jumps on handlebar mounts and smoothly projects position
 * for up to [MAX_DEAD_RECKON_MS] when GPS momentarily drops inside tunnels or underpasses.
 */
class GpsSmoothingFilter {

    data class FilteredFix(
        val lat: Double,
        val lng: Double,
        val speedKmh: Float,
        val bearingDeg: Float,
        val isDeadReckoned: Boolean,
    )

    private var hasFix = false
    private var forceSnap = false
    private var lastLat = 0.0
    private var lastLng = 0.0
    private var lastSpeedKmh = 0f
    private var lastBearingDeg = 0f
    private var lastFixTimeMs = 0L

    fun reset() {
        hasFix = false
        forceSnap = false
        lastFixTimeMs = 0L
    }

    /** Forces the next locked GPS fix to snap immediately with zero smoothing lag. */
    fun forceSnapNext() {
        forceSnap = true
    }

    fun update(
        lat: Double,
        lng: Double,
        speedKmh: Float,
        bearingDeg: Float,
        gpsLocked: Boolean,
        nowMs: Long = System.currentTimeMillis(),
    ): FilteredFix {
        if (gpsLocked) {
            val jumpMeters = if (hasFix) approxDistMeters(lastLat, lastLng, lat, lng) else Double.MAX_VALUE
            if (!hasFix || forceSnap || jumpMeters >= SNAP_JUMP_METERS) {
                hasFix = true
                forceSnap = false
                lastLat = lat
                lastLng = lng
                lastSpeedKmh = speedKmh.coerceAtLeast(0f)
                lastBearingDeg = normalizeBearing(bearingDeg)
                lastFixTimeMs = nowMs
                return FilteredFix(lastLat, lastLng, lastSpeedKmh, lastBearingDeg, isDeadReckoned = false)
            }
            val posAlpha = if (speedKmh > 25f) 0.62 else 0.48
            val spdAlpha = 0.45f
            val brgAlpha = if (speedKmh > 8f) 0.42f else 0.18f

            lastLat += (lat - lastLat) * posAlpha
            lastLng += (lng - lastLng) * posAlpha
            lastSpeedKmh += (speedKmh.coerceAtLeast(0f) - lastSpeedKmh) * spdAlpha
            val deltaBrg = shortestBearingDelta(lastBearingDeg, bearingDeg)
            lastBearingDeg = normalizeBearing(lastBearingDeg + deltaBrg * brgAlpha)
            lastFixTimeMs = nowMs
            return FilteredFix(lastLat, lastLng, lastSpeedKmh, lastBearingDeg, isDeadReckoned = false)
        }

        // GPS dropped — dead-reckon forward smoothly for up to 15s while moving
        val elapsedMs = (nowMs - lastFixTimeMs).coerceAtLeast(0L)
        if (hasFix && lastSpeedKmh >= 12f && elapsedMs in 1..MAX_DEAD_RECKON_MS) {
            val stepSec = (elapsedMs / 1000.0).coerceAtMost(2.5)
            val decayedMps = (lastSpeedKmh / 3.6) * (1.0 - (elapsedMs.toDouble() / (MAX_DEAD_RECKON_MS * 1.4)))
            val distM = (decayedMps * stepSec).coerceAtLeast(0.0)
            val (pLat, pLng) = projectForward(lastLat, lastLng, distM, lastBearingDeg.toDouble())
            lastLat = pLat
            lastLng = pLng
            return FilteredFix(lastLat, lastLng, (decayedMps * 3.6).toFloat(), lastBearingDeg, isDeadReckoned = true)
        }

        return FilteredFix(
            lat = if (hasFix) lastLat else lat,
            lng = if (hasFix) lastLng else lng,
            speedKmh = if (hasFix) 0f else speedKmh,
            bearingDeg = if (hasFix) lastBearingDeg else bearingDeg,
            isDeadReckoned = false,
        )
    }

    private fun normalizeBearing(b: Float): Float = ((b % 360f) + 360f) % 360f

    private fun shortestBearingDelta(fromDeg: Float, toDeg: Float): Float {
        var delta = (toDeg - fromDeg) % 360f
        if (delta > 180f) delta -= 360f
        if (delta < -180f) delta += 360f
        return delta
    }

    private fun projectForward(lat: Double, lng: Double, distM: Double, brgDeg: Double): Pair<Double, Double> {
        if (distM <= 0.0 || abs(brgDeg) > 3600.0) return lat to lng
        val r = 6_371_000.0
        val ang = distM / r
        val brg = Math.toRadians(brgDeg)
        val lat1 = Math.toRadians(lat)
        val lon1 = Math.toRadians(lng)
        val lat2 = asin(sin(lat1) * cos(ang) + cos(lat1) * sin(ang) * cos(brg))
        val lon2 = lon1 + atan2(sin(brg) * sin(ang) * cos(lat1), cos(ang) - sin(lat1) * sin(lat2))
        return Math.toDegrees(lat2) to Math.toDegrees(lon2)
    }

    private fun approxDistMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val dLat = (lat2 - lat1) * 111_320.0
        val dLng = (lng2 - lng1) * 111_320.0 * cos(Math.toRadians(lat2))
        return kotlin.math.sqrt(dLat * dLat + dLng * dLng)
    }

    companion object {
        const val MAX_DEAD_RECKON_MS = 15_000L
        const val SNAP_JUMP_METERS = 35.0
    }
}
