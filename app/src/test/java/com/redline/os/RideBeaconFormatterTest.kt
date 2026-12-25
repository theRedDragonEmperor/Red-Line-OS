package com.redline.os

import com.redline.os.core.model.CockpitTelemetryState
import com.redline.os.feature.safety.RideBeaconFormatter
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RideBeaconFormatterTest {

    @Test
    fun includesDestinationEtaAndMapsPinWhenRouteActive() {
        val msg = RideBeaconFormatter.buildMessage(
            telemetry = CockpitTelemetryState(
                latitude = 18.520412,
                longitude = 73.856734,
                speedKmh = 64f,
                batteryPct = 78,
                isRouteActive = true,
                etaText = "14:25",
                distLeftKm = 42.3,
            ),
            destinationLabel = "Lonavala",
        )
        assertTrue(msg.contains("Heading to: Lonavala"))
        assertTrue(msg.contains("ETA: 14:25 (42.3 km left)"))
        assertTrue(msg.contains("Speed: 64 km/h | Battery: 78%"))
        assertTrue(msg.contains("https://maps.google.com/?q=18.520412,73.856734"))
    }

    @Test
    fun omitsDestinationSectionInFreeRide() {
        val msg = RideBeaconFormatter.buildMessage(
            telemetry = CockpitTelemetryState(
                latitude = 19.0760,
                longitude = 72.8777,
                speedKmh = 0f,
                batteryPct = 95,
                isRouteActive = false,
            ),
        )
        assertFalse(msg.contains("Heading to:"))
        assertTrue(msg.contains("https://maps.google.com/?q=19.076000,72.877700"))
    }
}
