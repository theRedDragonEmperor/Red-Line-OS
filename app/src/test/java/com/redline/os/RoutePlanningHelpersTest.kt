package com.redline.os

import com.redline.os.feature.navigation.GeoPoint
import com.redline.os.feature.navigation.RoutePlanningHelpers
import com.redline.os.feature.navigation.RouteProfile
import com.redline.os.feature.navigation.RouteResult
import com.redline.os.feature.navigation.SavedPlace
import com.redline.os.feature.navigation.SavedPlaceSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutePlanningHelpersTest {

    @Test
    fun encodesAndDecodesSavedPlacesCleanly() {
        val original = listOf(
            SavedPlace(SavedPlaceSlot.HOME, "Home Pune", 18.5204, 73.8567),
            SavedPlace(SavedPlaceSlot.WORK, "Hinjewadi IT Park", 18.5912, 73.7389),
        )
        val encoded = RoutePlanningHelpers.encodeSavedPlaces(original)
        val decoded = RoutePlanningHelpers.decodeSavedPlaces(encoded)
        assertEquals(2, decoded.size)
        assertEquals(original[0], decoded[0])
        assertEquals(original[1], decoded[1])
        assertTrue(RoutePlanningHelpers.decodeSavedPlaces("not-json").isEmpty())
    }

    @Test
    fun computesDistinctLoopWaypointsAndReversesRoute() {
        val origin = GeoPoint(18.5204, 73.8567)
        val (wp1, wp2) = RoutePlanningHelpers.computeLoopWaypoints(origin, targetKm = 60.0, headingDeg = 35.0)
        assertNotEquals(origin, wp1)
        assertNotEquals(wp1, wp2)

        val route = RouteResult(
            destinationLabel = "Lonavala",
            coordinates = listOf(GeoPoint(18.52, 73.85), GeoPoint(18.60, 73.60), GeoPoint(18.75, 73.40)),
            distanceKm = 65.0,
            durationMinutes = 75,
            steps = emptyList(),
            profile = RouteProfile.TWISTY,
        )
        val reversed = RoutePlanningHelpers.reverseRoute(route)
        assertEquals("Return: Lonavala", reversed.destinationLabel)
        assertEquals(route.coordinates.last(), reversed.coordinates.first())
        assertEquals(route.coordinates.first(), reversed.coordinates.last())
        assertEquals("Lonavala", RoutePlanningHelpers.reverseRoute(reversed).destinationLabel)
    }
}
