package com.redline.os.core.util

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
 * Offline astronomical sunrise/sunset calculator (NOAA approximation, accurate to ~2 minutes).
 * Used to smoothly auto-switch RedLine OS between Liquid Glass Dark & Daylight without network.
 */
object SunCycleHelper {

    data class SunWindow(
        val sunriseMinutes: Int,
        val sunsetMinutes: Int,
    )

    /** Returns sunrise/sunset in local minutes from midnight, or null at polar extremes. */
    fun computeSunWindow(
        latDeg: Double,
        lngDeg: Double,
        dayOfYear: Int,
        tzOffsetHours: Double,
    ): SunWindow? {
        val gamma = (2.0 * Math.PI / 365.0) * (dayOfYear - 1)
        val eqTimeMin = 229.18 * (
            0.000075 +
                0.001868 * cos(gamma) -
                0.032077 * sin(gamma) -
                0.014615 * cos(2.0 * gamma) -
                0.040849 * sin(2.0 * gamma)
            )
        val declRad = 0.006918 -
            0.399912 * cos(gamma) +
            0.070257 * sin(gamma) -
            0.006758 * cos(2.0 * gamma) +
            0.000907 * sin(2.0 * gamma) -
            0.002697 * cos(3.0 * gamma) +
            0.00148 * sin(3.0 * gamma)

        val latRad = Math.toRadians(latDeg.coerceIn(-89.0, 89.0))
        val zenithRad = Math.toRadians(90.833)
        val cosHa = (cos(zenithRad) / (cos(latRad) * cos(declRad))) - (tan(latRad) * tan(declRad))
        if (cosHa.isNaN() || cosHa < -1.0 || cosHa > 1.0) return null

        val haDeg = Math.toDegrees(acos(cosHa))
        val sunriseMin = (720.0 - 4.0 * (lngDeg + haDeg) - eqTimeMin + (tzOffsetHours * 60.0)).toInt()
        val sunsetMin = (720.0 - 4.0 * (lngDeg - haDeg) - eqTimeMin + (tzOffsetHours * 60.0)).toInt()
        return SunWindow(
            sunriseMinutes = sunriseMin.coerceIn(0, 1439),
            sunsetMinutes = sunsetMin.coerceIn(0, 1439),
        )
    }

    /** Returns true when current local time is between sunrise and sunset at [latDeg], [lngDeg]. */
    fun isDaytimeNow(
        latDeg: Double,
        lngDeg: Double,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Boolean {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)
        val tzOffsetHours = timeZone.getOffset(nowMillis) / 3_600_000.0
        val minuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val window = computeSunWindow(latDeg, lngDeg, dayOfYear, tzOffsetHours)
            ?: return minuteOfDay in (6 * 60)..(18 * 60 + 30)
        return minuteOfDay in window.sunriseMinutes until window.sunsetMinutes
    }
}
