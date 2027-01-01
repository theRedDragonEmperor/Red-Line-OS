package com.redline.os

import com.redline.os.core.audio.OverspeedRoastHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OverspeedRoastHelperTest {

    @Test
    fun returnsCleanSafetyLineWhenRoastDisabled() {
        val line = OverspeedRoastHelper.nextLine(roastEnabled = false, modeRaw = "SAVAGE")
        assertEquals(OverspeedRoastHelper.CLEAN_SAFETY_LINE, line)
    }

    @Test
    fun cyclesWithoutImmediateRepeatForSavageAndFunny() {
        val first = OverspeedRoastHelper.nextLine(true, "SAVAGE")
        val second = OverspeedRoastHelper.nextLine(true, "SAVAGE")
        assertTrue(first in OverspeedRoastHelper.SAVAGE_LINES)
        assertTrue(second in OverspeedRoastHelper.SAVAGE_LINES)
        assertNotEquals(first, second)

        val f1 = OverspeedRoastHelper.nextLine(true, "FUNNY")
        val f2 = OverspeedRoastHelper.nextLine(true, "FUNNY")
        assertTrue(f1 in OverspeedRoastHelper.FUNNY_LINES)
        assertNotEquals(f1, f2)
    }

    @Test
    fun invalidModeFallsBackToAllMix() {
        val pool = OverspeedRoastHelper.linesForMode(OverspeedRoastHelper.RoastMode.fromName("UNKNOWN"))
        assertEquals(
            OverspeedRoastHelper.SAVAGE_LINES.size +
                OverspeedRoastHelper.SPICY_LINES.size +
                OverspeedRoastHelper.FUNNY_LINES.size,
            pool.size,
        )
    }
}
