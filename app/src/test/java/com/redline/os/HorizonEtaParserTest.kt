package com.redline.os

import com.redline.os.feature.cockpit.parseEtaMinutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HorizonEtaParserTest {
    @Test
    fun parseEtaMinutes_handlesHoursAndMinutesCleanly() {
        assertEquals(72, parseEtaMinutes("1h 12m"))
        assertEquals(120, parseEtaMinutes("2h"))
        assertEquals(45, parseEtaMinutes("45m"))
        assertEquals(32, parseEtaMinutes("32 mins"))
        assertEquals(18, parseEtaMinutes("18"))
        assertNull(parseEtaMinutes("--"))
        assertNull(parseEtaMinutes(""))
    }
}
