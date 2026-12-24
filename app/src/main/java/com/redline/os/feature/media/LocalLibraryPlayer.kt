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
) {
    val currentTrack: LocalAudioTrack?
        get() = queue.getOrNull(currentIndex)
}

/**
 * Lightweight on-device Media3 ExoPlayer controller powering the Library tab.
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
        p.setMediaItems(items, safeIdx, 0L)
        p.prepare()
        p.play()
        _state.value = LocalPlayerState(
            queue = tracks,
            currentIndex = safeIdx,
            isPlaying = true,
            positionMs = 0L,
            durationMs = tracks[safeIdx].durationMs,
        )
        startProgressLoop()
    }

    fun togglePlayPause() {
        val p = exoPlayer ?: return
        if (p.isPlaying) p.pause() else p.play()
    }

    fun skipNext() {
        val p = exoPlayer ?: return
        if (p.hasNextMediaItem()) p.seekToNextMediaItem() else if (p.mediaItemCount > 0) p.seekTo(0, 0L)
    }

    fun skipPrev() {
        val p = exoPlayer ?: return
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
        exoPlayer?.stop()
        _state.update { it.copy(isPlaying = false, positionMs = 0L) }
    }

    private fun startProgressLoop() {
        if (progressJob?.isActive == true) return
        progressJob = scope.launch {
            while (true) {
                val p = exoPlayer ?: break
                _state.update {
                    it.copy(
                        positionMs = p.currentPosition.coerceAtLeast(0L),
                        durationMs = p.duration.coerceAtLeast(it.currentTrack?.durationMs ?: 0L),
                    )
                }
                delay(500L)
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
}
