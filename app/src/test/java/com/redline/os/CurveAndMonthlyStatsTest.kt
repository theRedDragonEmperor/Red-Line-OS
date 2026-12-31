package com.redline.os

import com.redline.os.feature.garage.FuelSpendSample
import com.redline.os.feature.garage.MonthlyStatsHelper
import com.redline.os.feature.garage.RideStatSample
import com.redline.os.feature.navigation.CurveSeverity
import com.redline.os.feature.navigation.CurveWarningHelper
import com.redline.os.feature.navigation.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class CurveAndMonthlyStatsTest {

    @Test
    fun detectAhead_findsSharpRightCurveAndIgnoresStraightRoad() {
        // Straight line going north (~111m per 0.001 deg)
        val straight = (0..8).map { i -> GeoPoint(18.5000 + i * 0.0005, 73.8500) }
        assertNull(CurveWarningHelper.detectAhead(straight, progressIndex = 0))

        // Heading north, then sharp 90° right (east)
        val sharpRight = listOf(
            GeoPoint(18.5000, 73.8500),
            GeoPoint(18.5004, 73.8500),
            GeoPoint(18.5008, 73.8500),
            GeoPoint(18.5012, 73.8500),
            GeoPoint(18.5012, 73.8505),
            GeoPoint(18.5012, 73.8510),
        )
        val warn = CurveWarningHelper.detectAhead(sharpRight, progressIndex = 0)
        assertNotNull(warn)
        assertEquals(CurveSeverity.SHARP_CURVE, warn!!.severity)
        assertEquals("right", warn.turnSide)
    }

    @Test
    fun detectAhead_findsHairpinLeftSwitchback() {
        val hairpinLeft = listOf(
            GeoPoint(18.5000, 73.8500),
            GeoPoint(18.5005, 73.8500),
            GeoPoint(18.5010, 73.8500),
            GeoPoint(18.5015, 73.8500),
            GeoPoint(18.5010, 73.8498),
            GeoPoint(18.5004, 73.8496),
        )
        val warn = CurveWarningHelper.detectAhead(hairpinLeft, progressIndex = 0)
        assertNotNull(warn)
        assertEquals(CurveSeverity.HAIRPIN, warn!!.severity)
        assertEquals("left", warn.turnSide)
    }

    @Test
    fun monthlyStats_computesTotalsStreakAndFiltersOldMonth() {
        val zone = ZoneOffset.UTC
        val today = LocalDate.of(2026, 12, 26)
        fun epoch(d: LocalDate) = d.atStartOfDay(zone).toInstant().toEpochMilli()

        val rides = listOf(
            RideStatSample(epoch(today), distanceMeters = 42_500.0, maxSpeedKmh = 98f),
            RideStatSample(epoch(today.minusDays(1)), distanceMeters = 18_000.0, maxSpeedKmh = 82f),
            RideStatSample(epoch(today.minusDays(2)), distanceMeters = 12_500.0, maxSpeedKmh = 76f),
            RideStatSample(epoch(today.minusMonths(1)), distanceMeters = 150_000.0, maxSpeedKmh = 135f),
        )
        val fuel = listOf(
            FuelSpendSample(epoch(today), totalCost = 850f),
            FuelSpendSample(epoch(today.minusDays(4)), totalCost = 520f),
            FuelSpendSample(epoch(today.minusMonths(1)), totalCost = 1200f),
        )

        val stats = MonthlyStatsHelper.compute(rides, fuel, nowMs = epoch(today), zoneId = zone)
        assertEquals(73.0, stats.totalKm, 0.01)
        assertEquals(3, stats.rideCount)
        assertEquals(3, stats.streakDays)
        assertEquals(98f, stats.topSpeedKmh, 0.01f)
        assertEquals(1370f, stats.fuelSpendInr, 0.01f)
    }

    @Test
    fun detectAllMarkers_returnsSpacedCurvesForRoutePlotting() {
        val route = listOf(
            GeoPoint(18.5000, 73.8500),
            GeoPoint(18.5008, 73.8500),
            GeoPoint(18.5016, 73.8500),
            GeoPoint(18.5016, 73.8510),
            GeoPoint(18.5016, 73.8520),
            GeoPoint(18.5008, 73.8520),
            GeoPoint(18.5000, 73.8520),
        )
        val markers = CurveWarningHelper.detectAllMarkers(route, minSpacingMeters = 80.0, maxCount = 20)
        assertEquals(2, markers.size)
        assertEquals(CurveSeverity.SHARP_CURVE, markers[0].severity)
        assertEquals(CurveSeverity.SHARP_CURVE, markers[1].severity)
    }
}
