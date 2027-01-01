package com.redline.os

import com.redline.os.feature.media.LocalLibraryPlayer
import com.redline.os.feature.media.MediaBridgeController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicPlayerEnhancementsTest {

    @Test
    fun computeFadeVolume_rampsInOutAndStaysFlatMidTrack() {
        // Gapless (0s) stays full volume everywhere
        assertEquals(1f, LocalLibraryPlayer.computeFadeVolume(0L, 120_000L, 0), 0.001f)
        // Mid-track stays full volume
        assertEquals(1f, LocalLibraryPlayer.computeFadeVolume(60_000L, 120_000L, 4), 0.001f)
        // Start of track fades in
        val fadeInVol = LocalLibraryPlayer.computeFadeVolume(1_000L, 120_000L, 4)
        assertTrue("Expected fade-in < 0.5, got $fadeInVol", fadeInVol in 0.1f..0.4f)
        // End of track fades out
        val fadeOutVol = LocalLibraryPlayer.computeFadeVolume(119_000L, 120_000L, 4)
        assertTrue("Expected fade-out < 0.5, got $fadeOutVol", fadeOutVol in 0.1f..0.4f)
        // Very short track skips fading
        assertEquals(1f, LocalLibraryPlayer.computeFadeVolume(500L, 5_000L, 4), 0.001f)
    }

    @Test
    fun cycleOptions_wrapCleanly() {
        assertEquals(2, LocalLibraryPlayer.nextCrossfadeOption(0))
        assertEquals(4, LocalLibraryPlayer.nextCrossfadeOption(2))
        assertEquals(6, LocalLibraryPlayer.nextCrossfadeOption(4))
        assertEquals(0, LocalLibraryPlayer.nextCrossfadeOption(6))

        assertEquals(15, LocalLibraryPlayer.nextSleepTimerOption(0))
        assertEquals(30, LocalLibraryPlayer.nextSleepTimerOption(15))
        assertEquals(60, LocalLibraryPlayer.nextSleepTimerOption(45))
        assertEquals(0, LocalLibraryPlayer.nextSleepTimerOption(60))
    }

    @Test
    fun lyricsAnimationStyles_allHaveValidLabelsAndUniqueNames() {
        val styles = com.redline.os.core.model.LyricsAnimationStyle.entries
        assertEquals(6, styles.size)
        assertEquals(styles.size, styles.map { it.label }.toSet().size)
        assertTrue(styles.all { it.label.isNotBlank() && it.subtitle.isNotBlank() })
    }

    @Test
    fun buildQueueTracks_preservesFullPlaylistAndMarksActiveById() {
        val raw = (1L..85L).map { id -> Triple(id, "Song $id", "Artist $id") }
        val result = MediaBridgeController.buildQueueTracks(
            rawItems = raw,
            activeQueueItemId = 42L,
            currentTitle = "Song 1",
        )
        assertEquals(85, result.size)
        assertTrue(result[41].isCurrent)
        assertFalse(result[0].isCurrent)
        assertEquals(1, result.count { it.isCurrent })
    }

    @Test
    fun buildQueueTracks_unknownActiveIdFallsBackToFirstTitleMatch() {
        val raw = listOf(
            Triple(10L, "Alpha", "A"),
            Triple(20L, "Beta", "B"),
            Triple(30L, "beta", "C"),
        )
        val result = MediaBridgeController.buildQueueTracks(
            rawItems = raw,
            activeQueueItemId = -1L,
            currentTitle = "BETA",
        )
        assertEquals(3, result.size)
        assertFalse(result[0].isCurrent)
        assertTrue(result[1].isCurrent)
        assertFalse(result[2].isCurrent)
    }

    @Test
    fun buildQueueTracks_capsAtMaxQueueItemsSafetyCeiling() {
        val raw = (1L..600L).map { id -> Triple(id, "Track $id", "Sub") }
        val result = MediaBridgeController.buildQueueTracks(
            rawItems = raw,
            activeQueueItemId = -1L,
            currentTitle = "",
        )
        assertEquals(MediaBridgeController.MAX_QUEUE_ITEMS, result.size)
    }
}
