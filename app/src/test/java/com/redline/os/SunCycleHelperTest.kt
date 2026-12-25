package com.redline.os

import com.redline.os.core.util.SunCycleHelper
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class SunCycleHelperTest {

    @Test
    fun puneEquinoxSunriseSunsetInExpectedRange() {
        // Pune: 18.5204 N, 73.8567 E, IST (+5.5)
        val window = SunCycleHelper.computeSunWindow(
            latDeg = 18.5204,
            lngDeg = 73.8567,
            dayOfYear = 80,
            tzOffsetHours = 5.5,
        )
        assertNotNull(window)
        window!!
        // Expect sunrise around 06:15–06:50 (375..410 min) and sunset around 18:25–19:00 (1105..1140 min)
        assertTrue("Sunrise out of range: ${window.sunriseMinutes}", window.sunriseMinutes in 360..420)
        assertTrue("Sunset out of range: ${window.sunsetMinutes}", window.sunsetMinutes in 1090..1155)
    }

    @Test
    fun detectsNoonAsDaytimeAndMidnightAsNight() {
        val ist = TimeZone.getTimeZone("Asia/Kolkata")
        val noon = Calendar.getInstance(ist).apply {
            set(2026, Calendar.JUNE, 21, 12, 30, 0)
        }.timeInMillis
        val midnight = Calendar.getInstance(ist).apply {
            set(2026, Calendar.JUNE, 21, 0, 30, 0)
        }.timeInMillis

        assertTrue(SunCycleHelper.isDaytimeNow(18.5204, 73.8567, noon, ist))
        assertFalse(SunCycleHelper.isDaytimeNow(18.5204, 73.8567, midnight, ist))
    }
}
