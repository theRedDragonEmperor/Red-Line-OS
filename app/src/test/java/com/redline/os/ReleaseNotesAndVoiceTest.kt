package com.redline.os

import com.redline.os.core.audio.TtsEngine
import com.redline.os.feature.update.ReleaseNotes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReleaseNotesAndVoiceTest {

    @Test
    fun extractShortBullets_filtersNoiseAndCapsItems() {
        val raw = """
            ## Release v1.2
            - Auto speed limits from live OSM roads
            * Floating top-center glass alerts
            • Better India search
            - commit_ts:1798229000
            - sha256: deadbeef
            - Female voice for helmet announcements
            - Extra item that should be trimmed
        """.trimIndent()

        val bullets = ReleaseNotes.extractShortBullets(raw, maxItems = 4)
        assertEquals(4, bullets.size)
        assertEquals("Auto speed limits from live OSM roads", bullets[0])
        assertEquals("Female voice for helmet announcements", bullets[3])
    }

    @Test
    fun pickFemaleVoiceName_prefersIndianFemaleAndSkipsMale() {
        val voices = listOf(
            "en-us-x-iom-local",     // male US
            "en-us-x-tpf-local",     // female US
            "en-in-x-end-local",     // male IN
            "en-in-x-ene-local",     // female IN
            "hi-in-x-hia-local",     // non-English
        )
        assertEquals("en-in-x-ene-local", TtsEngine.pickFemaleVoiceName(voices))
        assertNull(TtsEngine.pickFemaleVoiceName(listOf("hi-in-x-hia-local", "de-de-x-deg-local")))
    }

    @Test
    fun pickFemaleVoiceName_fallsBackToUsOrGbFemale() {
        val voices = listOf(
            "en-gb-x-rjs-local", // male UK
            "en-gb-x-gba-local", // female UK
            "en-us-x-sfg-local", // female US
        )
        assertEquals("en-gb-x-gba-local", TtsEngine.pickFemaleVoiceName(voices))
    }
}
