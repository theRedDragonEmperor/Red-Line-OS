package com.redline.os.feature.media

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

data class LocalPlayerState(
    val queue: List<LocalAudioTrack> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val crossfadeSec: Int = 0, // 0 = Gapless, 2/4/6 = smooth fade envelope
    val sleepTimerMinutes: Int = 0, // 0 = OFF, 15/30/45/60 = active timer
    val sleepTimerEndsAtMs: Long = 0L,
) {
    val currentTrack: LocalAudioTrack?
        get() = queue.getOrNull(currentIndex)
}

/**
 * Lightweight on-device Media3 ExoPlayer controller powering the Library tab.
 * Supports gapless playback, configurable crossfade envelope (2/4/6s), and sleep timer (15–60m).
 * Lazily allocated only when the rider actually plays a local track.
 */
@Singleton
class LocalLibraryPlayer @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var exoPlayer: ExoPlayer? = null
    private var progressJob: Job? = null

    private val _state = MutableStateFlow(LocalPlayerState())
    val state: StateFlow<LocalPlayerState> = _state.asStateFlow()

    private fun ensurePlayer(): ExoPlayer {
        exoPlayer?.let { return it }
        val attrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        return ExoPlayer.Builder(context)
            .setAudioAttributes(attrs, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .also { p ->
                p.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _state.update { it.copy(isPlaying = isPlaying) }
                        if (isPlaying) startProgressLoop() else stopProgressLoop()
                    }

                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        val idx = p.currentMediaItemIndex
                        _state.update {
                            it.copy(
                                currentIndex = idx,
                                positionMs = 0L,
                                durationMs = p.duration.coerceAtLeast(it.queue.getOrNull(idx)?.durationMs ?: 0L),
                            )
                        }
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_READY) {
                            _state.update {
                                it.copy(durationMs = p.duration.coerceAtLeast(it.currentTrack?.durationMs ?: 0L))
                            }
                        }
                    }
                })
                exoPlayer = p
            }
    }

    fun playQueue(tracks: List<LocalAudioTrack>, startIndex: Int) {
        if (tracks.isEmpty()) return
        val safeIdx = startIndex.coerceIn(0, tracks.lastIndex)
        val p = ensurePlayer()
        val items = tracks.map { t ->
            MediaItem.Builder()
                .setMediaId(t.id.toString())
                .setUri(t.uri)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(t.title)
                        .setArtist(t.artist)
                        .setAlbumTitle(t.album)
                        .build(),
                )
                .build()
        }
        p.volume = 1f
        p.setMediaItems(items, safeIdx, 0L)
        p.prepare()
        p.play()
        _state.update { prev ->
            prev.copy(
                queue = tracks,
                currentIndex = safeIdx,
                isPlaying = true,
                positionMs = 0L,
                durationMs = tracks[safeIdx].durationMs,
            )
        }
        startProgressLoop()
    }

    fun cycleCrossfade() {
        val next = nextCrossfadeOption(_state.value.crossfadeSec)
        _state.update { it.copy(crossfadeSec = next) }
        if (next == 0) exoPlayer?.volume = 1f
    }

    fun cycleSleepTimer() {
        val next = nextSleepTimerOption(_state.value.sleepTimerMinutes)
        val endMs = if (next > 0) System.currentTimeMillis() + (next * 60_000L) else 0L
        _state.update { it.copy(sleepTimerMinutes = next, sleepTimerEndsAtMs = endMs) }
        if (next == 0) exoPlayer?.volume = 1f
        if (next > 0 && _state.value.isPlaying) startProgressLoop()
    }

    fun togglePlayPause() {
        val p = exoPlayer ?: return
        if (p.isPlaying) {
            p.pause()
        } else {
            p.volume = 1f
            p.play()
        }
    }

    fun skipNext() {
        val p = exoPlayer ?: return
        p.volume = 1f
        if (p.hasNextMediaItem()) p.seekToNextMediaItem() else if (p.mediaItemCount > 0) p.seekTo(0, 0L)
    }

    fun skipPrev() {
        val p = exoPlayer ?: return
        p.volume = 1f
        if (p.currentPosition > 3_500L) p.seekTo(0L)
        else if (p.hasPreviousMediaItem()) p.seekToPreviousMediaItem()
    }

    fun seekByMs(deltaMs: Long) {
        val p = exoPlayer ?: return
        val target = (p.currentPosition + deltaMs).coerceIn(0L, p.duration.coerceAtLeast(0L))
        p.seekTo(target)
        _state.update { it.copy(positionMs = target) }
    }

    fun seekToMs(positionMs: Long) {
        val p = exoPlayer ?: return
        val target = positionMs.coerceIn(0L, p.duration.coerceAtLeast(0L))
        p.seekTo(target)
        _state.update { it.copy(positionMs = target) }
    }

    fun stop() {
        stopProgressLoop()
        exoPlayer?.volume = 1f
        exoPlayer?.stop()
        _state.update { it.copy(isPlaying = false, positionMs = 0L, sleepTimerMinutes = 0, sleepTimerEndsAtMs = 0L) }
    }

    private fun startProgressLoop() {
        if (progressJob?.isActive == true) return
        progressJob = scope.launch {
            while (true) {
                val p = exoPlayer ?: break
                val pos = p.currentPosition.coerceAtLeast(0L)
                val dur = p.duration.coerceAtLeast(_state.value.currentTrack?.durationMs ?: 0L)
                val snap = _state.value

                // Check sleep timer fade-out & auto-pause
                var targetVol = computeFadeVolume(pos, dur, snap.crossfadeSec)
                if (snap.sleepTimerEndsAtMs > 0L) {
                    val leftMs = snap.sleepTimerEndsAtMs - System.currentTimeMillis()
                    if (leftMs <= 0L) {
                        p.pause()
                        p.volume = 1f
                        _state.update { it.copy(isPlaying = false, sleepTimerMinutes = 0, sleepTimerEndsAtMs = 0L) }
                        break
                    } else if (leftMs < 8_000L) {
                        targetVol = minOf(targetVol, (leftMs / 8_000f).coerceIn(0.05f, 1f))
                    }
                }
                p.volume = targetVol

                _state.update { it.copy(positionMs = pos, durationMs = dur) }
                // Use 220ms precision only when fading/timing out; 500ms saves battery during normal gapless play
                val pollMs = if (snap.crossfadeSec > 0 || snap.sleepTimerEndsAtMs > 0L) 220L else 500L
                delay(pollMs)
            }
        }
    }

    private fun stopProgressLoop() {
        progressJob?.cancel()
        progressJob = null
    }

    fun release() {
        stopProgressLoop()
        exoPlayer?.release()
        exoPlayer = null
    }

    companion object {
        val CROSSFADE_OPTIONS = listOf(0, 2, 4, 6)
        val SLEEP_TIMER_OPTIONS = listOf(0, 15, 30, 45, 60)

        fun nextCrossfadeOption(currentSec: Int): Int {
            val idx = CROSSFADE_OPTIONS.indexOf(currentSec)
            return CROSSFADE_OPTIONS[(idx + 1) % CROSSFADE_OPTIONS.size]
        }

        fun nextSleepTimerOption(currentMins: Int): Int {
            val idx = SLEEP_TIMER_OPTIONS.indexOf(currentMins)
            return SLEEP_TIMER_OPTIONS[(idx + 1) % SLEEP_TIMER_OPTIONS.size]
        }

        /** Smooth fade-in/fade-out gain multiplier (pure Kotlin, JVM-testable). */
        fun computeFadeVolume(positionMs: Long, durationMs: Long, crossfadeSec: Int): Float {
            if (crossfadeSec <= 0 || durationMs <= crossfadeSec * 2_500L) return 1f
            val fadeMs = crossfadeSec * 1_000f
            val fadeIn = (positionMs / fadeMs).coerceIn(0.08f, 1f)
            val remaining = (durationMs - positionMs).coerceAtLeast(0L)
            val fadeOut = (remaining / fadeMs).coerceIn(0.08f, 1f)
            return minOf(fadeIn, fadeOut)
        }
    }
}
