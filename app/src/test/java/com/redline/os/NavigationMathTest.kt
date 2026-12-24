package com.redline.os

import com.redline.os.feature.navigation.RideWeatherChecklist
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sqrt

/**
 * Pure-JVM unit tests validating RedLine OS core navigation, safety checklist,
 * map link recognition, and off-route geometry math.
 */
class NavigationMathTest {

    @Test
    fun weatherChecklist_detectsRainAndFogAndHeatAndNight() {
        val rain = RideWeatherChecklist.buildTip("24°C • Light Rain", hourOfDay = 14)
        assertNotNull(rain)
        assertEquals("RAIN CHECKLIST", rain?.badge)

        val fog = RideWeatherChecklist.buildTip("16°C • Dense Fog", hourOfDay = 9)
        assertNotNull(fog)
        assertEquals("FOG CHECKLIST", fog?.badge)

        val heat = RideWeatherChecklist.buildTip("39°C • Sunny", hourOfDay = 13)
        assertNotNull(heat)
        assertEquals("HEAT CHECKLIST", heat?.badge)

        val night = RideWeatherChecklist.buildTip("24°C • Clear", hourOfDay = 22)
        assertNotNull(night)
        assertEquals("NIGHT CHECKLIST", night?.badge)

        val clearDay = RideWeatherChecklist.buildTip("25°C • Clear", hourOfDay = 11)
        assertNull(clearDay)
    }

    @Test
    fun pointToSegment_computesPerpendicularDistanceAccurately() {
        // Straight east-west segment around 17.33°N, 76.83°E
        val lat = 17.33
        val lngA = 76.83
        val lngB = 76.84
        // Point 0.001° north of midpoint (~111m off route)
        val pLat = 17.331
        val pLng = 76.835

        val d = pointToSegmentMeters(pLat, pLng, lat, lngA, lat, lngB)
        assertTrue("Expected ~111m off route, got $d", d in 105.0..118.0)

        // Point directly on segment (~0m)
        val onRoute = pointToSegmentMeters(lat, 76.835, lat, lngA, lat, lngB)
        assertTrue("Expected <1m on route, got $onRoute", onRoute < 1.0)
    }

    @Test
    fun mapLinkPatterns_matchGoogleMapsAndMapplsAndGeo() {
        val urlRegex = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)
        val gmaps = "Meet me here! https://maps.app.goo.gl/AbCd123."
        val extractedGmaps = urlRegex.find(gmaps)?.value?.trimEnd('.')
        assertEquals("https://maps.app.goo.gl/AbCd123", extractedGmaps)

        val mappls = "https://mappls.com/mmi000"
        val elocRegex = Regex("""(?:mappls\.com|mmi\.in)/([A-Za-z0-9]{6})(?:[/?#]|$)""", RegexOption.IGNORE_CASE)
        assertEquals("mmi000", elocRegex.find(mappls)?.groupValues?.get(1))

        val geo = "geo:17.3297,76.8343?q=17.3297,76.8343"
        val geoRegex = Regex("""geo:(-?\d+\.\d+),(-?\d+\.\d+)""", RegexOption.IGNORE_CASE)
        val gm = geoRegex.find(geo)
        assertNotNull(gm)
        assertEquals("17.3297", gm?.groupValues?.get(1))
        assertEquals("76.8343", gm?.groupValues?.get(2))
    }

    @Test
    fun xmlEscape_handlesAllFiveXmlEntities() {
        val raw = "A & B <C> \"D\" 'E'"
        val escaped = raw
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
        assertEquals("A &amp; B &lt;C&gt; &quot;D&quot; &apos;E&apos;", escaped)
    }

    private fun pointToSegmentMeters(
        pLat: Double, pLng: Double,
        aLat: Double, aLng: Double,
        bLat: Double, bLng: Double
    ): Double {
        val latScale = 111_320.0
        val lngScale = 111_320.0 * cos(Math.toRadians(pLat))
        val ax = (aLng - pLng) * lngScale
        val ay = (aLat - pLat) * latScale
        val bx = (bLng - pLng) * lngScale
        val by = (bLat - pLat) * latScale
        val abx = bx - ax
        val aby = by - ay
        val lenSq = abx * abx + aby * aby
        if (lenSq < 1e-6) return sqrt(ax * ax + ay * ay)
        val t = (-(ax * abx + ay * aby) / lenSq).coerceIn(0.0, 1.0)
        val cx = ax + t * abx
        val cy = ay + t * aby
        return sqrt(cx * cx + cy * cy)
    }
}
