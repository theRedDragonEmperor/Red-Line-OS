package com.redline.os.feature.garage

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class RideStatSample(
    val startedAtMs: Long,
    val distanceMeters: Double,
    val maxSpeedKmh: Float,
)

data class FuelSpendSample(
    val timestampMs: Long,
    val totalCost: Float,
)

data class MonthlyRideStats(
    val totalKm: Double,
    val rideCount: Int,
    val streakDays: Int,
    val topSpeedKmh: Float,
    val fuelSpendInr: Float,
)

/**
 * Pure-Kotlin monthly riding stats & active daily streak calculator for the Garage dashboard.
 */
object MonthlyStatsHelper {

    fun compute(
        rides: List<RideStatSample>,
        fuelLogs: List<FuelSpendSample>,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): MonthlyRideStats {
        val today = Instant.ofEpochMilli(nowMs).atZone(zoneId).toLocalDate()
        val monthRides = rides.filter { r ->
            val d = Instant.ofEpochMilli(r.startedAtMs).atZone(zoneId).toLocalDate()
            d.year == today.year && d.month == today.month
        }
        val monthFuel = fuelLogs.filter { f ->
            val d = Instant.ofEpochMilli(f.timestampMs).atZone(zoneId).toLocalDate()
            d.year == today.year && d.month == today.month
        }

        val rideDays = rides.map { Instant.ofEpochMilli(it.startedAtMs).atZone(zoneId).toLocalDate() }.toSet()
        val streak = computeStreak(rideDays, today)

        return MonthlyRideStats(
            totalKm = monthRides.sumOf { it.distanceMeters } / 1000.0,
            rideCount = monthRides.size,
            streakDays = streak,
            topSpeedKmh = monthRides.maxOfOrNull { it.maxSpeedKmh } ?: 0f,
            fuelSpendInr = monthFuel.sumOf { it.totalCost.toDouble() }.toFloat(),
        )
    }

    private fun computeStreak(rideDays: Set<LocalDate>, today: LocalDate): Int {
        if (rideDays.isEmpty()) return 0
        // Count consecutive days ending today (or yesterday if user hasn't ridden yet today)
        var cursor = if (today in rideDays) today else today.minusDays(1)
        if (cursor !in rideDays) return 0
        var count = 0
        while (cursor in rideDays) {
            count++
            cursor = cursor.minusDays(1)
        }
        return count
    }
}
