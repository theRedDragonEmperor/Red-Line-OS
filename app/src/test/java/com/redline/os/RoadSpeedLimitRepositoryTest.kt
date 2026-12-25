package com.redline.os

import com.redline.os.feature.navigation.RoadSpeedLimitRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RoadSpeedLimitRepositoryTest {

    @Test
    fun parseMaxspeedKmh_handlesUnitsZonesAndBounds() {
        assertEquals(60, RoadSpeedLimitRepository.parseMaxspeedKmh("60"))
        assertEquals(80, RoadSpeedLimitRepository.parseMaxspeedKmh("80 km/h"))
        assertEquals(80, RoadSpeedLimitRepository.parseMaxspeedKmh("50 mph"))
        assertEquals(50, RoadSpeedLimitRepository.parseMaxspeedKmh("IN:urban"))
        assertEquals(80, RoadSpeedLimitRepository.parseMaxspeedKmh("IN:rural"))
        assertEquals(100, RoadSpeedLimitRepository.parseMaxspeedKmh("IN:motorway"))
        assertNull(RoadSpeedLimitRepository.parseMaxspeedKmh(""))
        assertNull(RoadSpeedLimitRepository.parseMaxspeedKmh("invalid"))
        assertNull(RoadSpeedLimitRepository.parseMaxspeedKmh("10"))
        assertNull(RoadSpeedLimitRepository.parseMaxspeedKmh("220"))
    }

    @Test
    fun inferLimitFromHighwayTags_handlesIndianRefsAndClasses() {
        assertEquals(100, RoadSpeedLimitRepository.inferLimitFromHighwayTags("motorway", "NE4"))
        assertEquals(100, RoadSpeedLimitRepository.inferLimitFromHighwayTags("trunk", "NE 1"))
        assertEquals(80, RoadSpeedLimitRepository.inferLimitFromHighwayTags("trunk", "NH48"))
        assertEquals(80, RoadSpeedLimitRepository.inferLimitFromHighwayTags("primary", "NH 44"))
        assertEquals(60, RoadSpeedLimitRepository.inferLimitFromHighwayTags("primary", "SH10"))
        assertEquals(60, RoadSpeedLimitRepository.inferLimitFromHighwayTags("primary", ""))
        assertEquals(50, RoadSpeedLimitRepository.inferLimitFromHighwayTags("secondary", ""))
        assertEquals(50, RoadSpeedLimitRepository.inferLimitFromHighwayTags("tertiary", ""))
        assertEquals(40, RoadSpeedLimitRepository.inferLimitFromHighwayTags("residential", ""))
        assertNull(RoadSpeedLimitRepository.inferLimitFromHighwayTags("footway", ""))
    }
}
