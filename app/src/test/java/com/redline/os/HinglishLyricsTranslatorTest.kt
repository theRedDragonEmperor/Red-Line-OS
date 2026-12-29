package com.redline.os

import com.redline.os.feature.media.HinglishLyricsTranslator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HinglishLyricsTranslatorTest {

    @Test
    fun detectsIndicAndForeignScripts() {
        assertTrue(HinglishLyricsTranslator.containsIndicScript("तुम ही हो"))
        assertTrue(HinglishLyricsTranslator.containsNonLatinScript("तुम ही हो"))
        assertFalse(HinglishLyricsTranslator.containsIndicScript("君の名は"))
        assertTrue(HinglishLyricsTranslator.containsNonLatinScript("君の名は"))
        assertFalse(HinglishLyricsTranslator.containsNonLatinScript("Midnight Ride"))
    }

    @Test
    fun parsesGoogleTranslateRomanizedAndTranslatedLines() {
        val sampleJson = """
            [
              [
                ["You are the one\n", "तुम ही हो\n", null, "Tum hi ho\n"],
                ["Only you", "बस तुम", null, "Bas tum"]
              ]
            ]
        """.trimIndent()

        val hinglish = HinglishLyricsTranslator.parseGtxLines(sampleJson, expectedCount = 2, preferRomanize = true)
        assertEquals(listOf("Tum hi ho", "Bas tum"), hinglish)

        val english = HinglishLyricsTranslator.parseGtxLines(sampleJson, expectedCount = 2, preferRomanize = false)
        assertEquals(listOf("You are the one", "Only you"), english)
    }
}
