package com.redline.os

import com.redline.os.feature.navigation.RouteElevationProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RouteElevationProfileTest {

    @Test
    fun rejectsShortSamplesAndComputesClimbAndPeak() {
        assertNull(RouteElevationProfile.fromSamples(listOf(550f, 560f)))

        val prof = RouteElevationProfile.fromSamples(listOf(500f, 520f, 560f, 540f, 610f))
        assertNotNull(prof)
        prof!!
        assertEquals(500f, prof.minM, 0.01f)
        assertEquals(610f, prof.peakM, 0.01f)
        assertEquals(130f, prof.totalClimbM, 0.01f) // +20 +40 +70
        assertEquals(20f, prof.totalDescentM, 0.01f)
    }
}
