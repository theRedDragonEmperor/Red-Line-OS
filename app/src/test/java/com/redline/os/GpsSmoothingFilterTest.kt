package com.redline.os

import com.redline.os.feature.navigation.GpsSmoothingFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GpsSmoothingFilterTest {

    @Test
    fun smoothsHeadingAcrossNorthWrapAroundWithoutJumping() {
        val filter = GpsSmoothingFilter()
        val start = filter.update(18.52, 73.85, speedKmh = 45f, bearingDeg = 355f, gpsLocked = true, nowMs = 1_000L)
        assertFalse(start.isDeadReckoned)

        val next = filter.update(18.5202, 73.8501, speedKmh = 48f, bearingDeg = 5f, gpsLocked = true, nowMs = 2_000L)
        // Shortest delta from 355° to 5° is +10°, so smoothed heading should wrap cleanly near 355..5
        assertTrue(
            "Heading wrapped wrong way: ${next.bearingDeg}",
            next.bearingDeg >= 355f || next.bearingDeg <= 5f,
        )
    }

    @Test
    fun snapsImmediatelyOnLargeJumpOrForceSnap() {
        val filter = GpsSmoothingFilter()
        filter.update(18.5200, 73.8500, speedKmh = 0f, bearingDeg = 0f, gpsLocked = true, nowMs = 1_000L)
        // ~500m jump from stale cached fix to real satellite lock must snap instantly
        val jumped = filter.update(18.5245, 73.8500, speedKmh = 0f, bearingDeg = 0f, gpsLocked = true, nowMs = 2_000L)
        assertEquals(18.5245, jumped.lat, 1e-6)
        assertEquals(73.8500, jumped.lng, 1e-6)

        // Small jitter after explicit Recenter should also snap cleanly on first fix
        filter.forceSnapNext()
        val snapped = filter.update(18.5246, 73.8501, speedKmh = 0f, bearingDeg = 0f, gpsLocked = true, nowMs = 3_000L)
        assertEquals(18.5246, snapped.lat, 1e-6)
        assertEquals(73.8501, snapped.lng, 1e-6)
    }

    @Test
    fun deadReckonsForwardDuringShortGpsTunnelDrop() {
        val filter = GpsSmoothingFilter()
        filter.update(18.5200, 73.8500, speedKmh = 72f, bearingDeg = 0f, gpsLocked = true, nowMs = 10_000L)
        val tunnelFix = filter.update(18.5200, 73.8500, speedKmh = 0f, bearingDeg = 0f, gpsLocked = false, nowMs = 12_000L)
        assertTrue(tunnelFix.isDeadReckoned)
        assertTrue("Expected latitude to project northward: ${tunnelFix.lat}", tunnelFix.lat > 18.5200)
        assertTrue("Expected decayed speed > 0: ${tunnelFix.speedKmh}", tunnelFix.speedKmh > 0f)
    }
}
