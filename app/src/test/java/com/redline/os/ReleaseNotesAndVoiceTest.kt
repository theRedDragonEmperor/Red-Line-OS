package com.redline.os

import com.redline.os.core.audio.TtsEngine
import com.redline.os.feature.update.ReleaseNotes
import com.redline.os.feature.update.WhatsNewEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
    fun buildMultiUpdateEntries_requiresAtLeastTwoDistinctRealUpdates() {
        val singleOnly = listOf(
            WhatsNewEntry("aaa1111", "feat: auto speed limits"),
            WhatsNewEntry("bbb2222", "feedback(bug): demo [skip ci]"),
            WhatsNewEntry("ccc3333", "feedback(ui): test note"),
        )
        assertTrue(ReleaseNotes.buildMultiUpdateEntries(singleOnly).isEmpty())

        val twoUpdates = listOf(
            WhatsNewEntry("ddd4444", "feat: redesigned liquid glass media deck"),
            WhatsNewEntry("ddd4444", "feat: duplicate sha ignored"),
            WhatsNewEntry("eee5555", "ci: skip rebuild [skip ci]"),
            WhatsNewEntry("aaa1111", "feat: auto speed limits & female TTS"),
        )
        val combined = ReleaseNotes.buildMultiUpdateEntries(twoUpdates)
        assertEquals(2, combined.size)
        assertEquals("ddd4444", combined[0].tagLabel)
        assertEquals("aaa1111", combined[1].tagLabel)
    }

    @Test
    fun pendingHistoryCodec_roundTripsCleanly() {
        val original = listOf(
            WhatsNewEntry("111aaaa", "feat: first update", listOf("Bullet A", "Bullet B")),
            WhatsNewEntry("222bbbb", "feat: second update", listOf("Bullet C")),
        )
        val encoded = ReleaseNotes.encodePendingHistory(original)
        val decoded = ReleaseNotes.decodePendingHistory(encoded)
        assertEquals(original, decoded)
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

    @Test
    fun voiceArbiter_prioritizesUrgentAndPreventsCasualOverlap() {
        val now = 20_000L
        // Casual LOW update 2s after a HIGH curve alert must be suppressed
        org.junit.Assert.assertFalse(
            TtsEngine.shouldAllowAnnouncement(
                nowMs = now,
                lastSpokenMs = now - 2_000L,
                lastPriority = com.redline.os.core.audio.VoicePriority.HIGH,
                newPriority = com.redline.os.core.audio.VoicePriority.LOW,
            )
        )
        // CRITICAL hairpin always breaks through even 500ms after another alert
        assertTrue(
            TtsEngine.shouldAllowAnnouncement(
                nowMs = now,
                lastSpokenMs = now - 500L,
                lastPriority = com.redline.os.core.audio.VoicePriority.HIGH,
                newPriority = com.redline.os.core.audio.VoicePriority.CRITICAL,
            )
        )
        // NORMAL allowed after 4.5s cooldown
        assertTrue(
            TtsEngine.shouldAllowAnnouncement(
                nowMs = now,
                lastSpokenMs = now - 5_000L,
                lastPriority = com.redline.os.core.audio.VoicePriority.NORMAL,
                newPriority = com.redline.os.core.audio.VoicePriority.NORMAL,
            )
        )
    }
}
