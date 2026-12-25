package com.redline.os

import com.redline.os.feature.cockpit.RideInsightHelper
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class RideInsightHelperTest {

    @Test
    fun assignsAccurateBadgesForRideProfiles() {
        val noon = Calendar.getInstance().apply { set(2026, Calendar.JUNE, 21, 13, 0, 0) }.timeInMillis
        val midnight = Calendar.getInstance().apply { set(2026, Calendar.JUNE, 21, 23, 30, 0) }.timeInMillis

        assertEquals("LONG HAUL", RideInsightHelper.badgeForRide(120.0, 58f, 95f, 120f, noon))
        assertEquals("MOUNTAIN GOAT", RideInsightHelper.badgeForRide(45.0, 40f, 75f, 620f, noon))
        assertEquals("NIGHT RIDER", RideInsightHelper.badgeForRide(18.0, 42f, 80f, 40f, midnight))
        assertEquals("HIGHWAY CRUISER", RideInsightHelper.badgeForRide(60.0, 78f, 118f, 50f, noon))
        assertEquals("SMOOTH CRUISE", RideInsightHelper.badgeForRide(12.0, 38f, 54f, 15f, noon))
        assertEquals("CITY COMMUTER", RideInsightHelper.badgeForRide(2.1, 18f, 35f, 5f, noon))
    }
}
