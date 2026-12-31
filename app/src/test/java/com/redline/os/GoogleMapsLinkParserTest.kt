package com.redline.os

import com.redline.os.feature.navigation.GeocodingRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class GoogleMapsLinkParserTest {

    private val repo = GeocodingRepository()

    @Test
    fun parsesStandard3d4dPlaceUrl() {
        val url = "https://www.google.com/maps/place/Charminar/@17.3615636,78.4720896,17z/data=!3m1!4b1!4m6!3m5!1s0x3bcb978a6e1a939b:0xcb5a69e4aaf113fb!8m2!3d17.3615636!4d78.4746645"
        val res = repo.extractCoordsFromUrl(url)
        assertNotNull(res)
        assertEquals(17.3615636, res!!.point.lat, 0.0001)
        assertEquals(78.4746645, res.point.lng, 0.0001)
        assertEquals("Charminar", res.shortName)
    }

    @Test
    fun parsesUrlEncoded213d214d() {
        val url = "https://www.google.com/maps/place/Nandi+Hills/data=%213d13.3702%214d77.6835"
        val res = repo.extractCoordsFromUrl(url)
        assertNotNull(res)
        assertEquals(13.3702, res!!.point.lat, 0.0001)
        assertEquals(77.6835, res.point.lng, 0.0001)
    }

    @Test
    fun parsesQueryLocAndEncodedSpace() {
        val url = "https://maps.google.com/maps?q=loc:12.9716,%2077.5946"
        val res = repo.extractCoordsFromUrl(url)
        assertNotNull(res)
        assertEquals(12.9716, res!!.point.lat, 0.0001)
        assertEquals(77.5946, res.point.lng, 0.0001)
    }

    @Test
    fun parsesDestinationDirApiUrl() {
        val url = "https://www.google.com/maps/dir/?api=1&destination=18.5204%2C73.8567"
        val res = repo.extractCoordsFromUrl(url)
        assertNotNull(res)
        assertEquals(18.5204, res!!.point.lat, 0.0001)
        assertEquals(73.8567, res.point.lng, 0.0001)
    }

    @Test
    fun parsesGeoUri() {
        val res = repo.extractCoordsFromUrl("geo:19.0760,72.8777?q=Mumbai")
        assertNotNull(res)
        assertEquals(19.0760, res!!.point.lat, 0.0001)
        assertEquals(72.8777, res.point.lng, 0.0001)
    }

    @Test
    fun parsesSwapped2d3dFormat() {
        val url = "https://www.google.com/maps/place/Test/data=!2d77.2090!3d28.6139"
        val res = repo.extractCoordsFromUrl(url)
        assertNotNull(res)
        assertEquals(28.6139, res!!.point.lat, 0.0001)
        assertEquals(77.2090, res.point.lng, 0.0001)
    }
}
