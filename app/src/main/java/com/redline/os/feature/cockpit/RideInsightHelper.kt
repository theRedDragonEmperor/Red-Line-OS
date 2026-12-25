package com.redline.os.feature.cockpit

import java.util.Calendar

/**
 * Pure-Kotlin helper generating a concise, fun achievement badge for the Ride Complete popup.
 */
object RideInsightHelper {

    fun badgeForRide(
        distanceKm: Double,
        avgSpeedKmh: Float,
        maxSpeedKmh: Float,
        elevationGainM: Float,
        completedAtMs: Long,
    ): String {
        val hour = Calendar.getInstance().apply { timeInMillis = completedAtMs }.get(Calendar.HOUR_OF_DAY)
        return when {
            distanceKm >= 100.0 -> "LONG HAUL"
            elevationGainM >= 450f -> "MOUNTAIN GOAT"
            hour >= 21 || hour <= 5 -> "NIGHT RIDER"
            avgSpeedKmh >= 65f || maxSpeedKmh >= 100f -> "HIGHWAY CRUISER"
            distanceKm >= 25.0 -> "WEEKEND RUN"
            avgSpeedKmh in 20f..55f && distanceKm >= 3.0 -> "SMOOTH CRUISE"
            else -> "CITY COMMUTER"
        }
    }
}
