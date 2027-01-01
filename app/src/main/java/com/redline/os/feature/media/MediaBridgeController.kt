package com.redline.os.feature.media

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.provider.Settings
import com.redline.os.core.model.MediaUiState
import com.redline.os.core.model.QueueTrack
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MediaBridgeController @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val sessionManager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
    private val listenerComponent = ComponentName(context, RedLineNotificationListener::class.java)
    private var activeController: MediaController? = null
    private var observing = false
    private var pausedByBtDrop = false
    private var localShuffle = false
    private var localRepeat = 0 // 0=off, 1=all, 2=one

    private val _mediaState = MutableStateFlow(MediaUiState())
    val mediaState: StateFlow<MediaUiState> = _mediaState.asStateFlow()

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        pickBestController(controllers.orEmpty())
    }

    private val controllerCallback: MediaController.Callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = pushState()
        override fun onPlaybackStateChanged(state: PlaybackState?) = pushState()
        override fun onQueueChanged(queue: MutableList<MediaSession.QueueItem>?) =
            pushState(queueOverride = queue)
        override fun onQueueTitleChanged(title: CharSequence?) =
            pushState(queueTitleOverride = title)
        override fun onSessionDestroyed() {
            activeController?.unregisterCallback(controllerCallback)
            activeController = null
            refreshSessions()
        }
    }

    fun hasNotificationAccess(): Boolean {
        val enabled = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: ""
        return enabled.contains(context.packageName)
    }

    fun startObserving() {
        if (!hasNotificationAccess()) return
        if (observing) {
            refreshSessions()
            return
        }
        runCatching {
            sessionManager.addOnActiveSessionsChangedListener(sessionsListener, listenerComponent)
            observing = true
            pickBestController(sessionManager.getActiveSessions(listenerComponent))
        }
    }

    fun refreshSessions() {
        if (!hasNotificationAccess()) return
        runCatching {
            pickBestController(sessionManager.getActiveSessions(listenerComponent))
        }
    }

    fun stopObserving() {
        if (!observing) return
        runCatching { sessionManager.removeOnActiveSessionsChangedListener(sessionsListener) }
        activeController?.unregisterCallback(controllerCallback)
        activeController = null
        observing = false
    }

    private fun pickBestController(controllers: List<MediaController>) {
        val external = controllers.filter { it.packageName != context.packageName }
        val chosen = external.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: external.firstOrNull()
        if (chosen?.sessionToken != activeController?.sessionToken) {
            activeController?.unregisterCallback(controllerCallback)
            activeController = chosen
            activeController?.registerCallback(controllerCallback)
        }
        pushState()
    }

    private fun estimatePositionMs(ps: PlaybackState?, durationMs: Long): Long {
        if (ps == null) return 0L
        val base = ps.position.coerceAtLeast(0L)
        if (ps.state != PlaybackState.STATE_PLAYING) return base
        val delta = ((SystemClock.elapsedRealtime() - ps.lastPositionUpdateTime) * ps.playbackSpeed).toLong()
        val est = (base + delta).coerceAtLeast(0L)
        return if (durationMs > 0L) est.coerceAtMost(durationMs) else est
    }

    fun refreshPositionTick() {
        val c = activeController ?: return
        val ps = c.playbackState ?: return
        if (ps.state != PlaybackState.STATE_PLAYING) return
        val cur = _mediaState.value
        val nextPos = estimatePositionMs(ps, cur.durationMs)
        if (kotlin.math.abs(nextPos - cur.positionMs) >= 400L) {
            _mediaState.update { it.copy(positionMs = nextPos) }
        }
    }

    private fun pushState(
        queueOverride: List<MediaSession.QueueItem>? = null,
        queueTitleOverride: CharSequence? = null,
    ) {
        val c = activeController ?: run {
            _mediaState.value = MediaUiState()
            return
        }
        val md = c.metadata
        val ps = c.playbackState
        val pkg = c.packageName
        val appLabel = when {
            pkg.contains("mochy", ignoreCase = true) -> "AUTO • MOCHY"
            pkg.contains("spotify", ignoreCase = true) -> "AUTO • SPOTIFY"
            pkg.contains("youtube.music", ignoreCase = true) -> "AUTO • YT MUSIC"
            pkg.contains("podcast", ignoreCase = true) -> "AUTO • PODCAST"
            else -> "AUTO • ${pkg.substringAfterLast('.').uppercase()}"
        }
        val trackTitle = md?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: md?.description?.title?.toString()
            ?: "Active Track"
        val dur = md?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        val artBitmap = md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: md?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
            ?: md?.description?.iconBitmap
        val artUri = md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
            ?: md?.getString(MediaMetadata.METADATA_KEY_ART_URI)
            ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI)
            ?: md?.description?.iconUri?.toString()
        val activeQueueId = ps?.activeQueueItemId ?: MediaSession.QueueItem.UNKNOWN_ID.toLong()
        val rawQueueTitle = (queueTitleOverride ?: runCatching { c.queueTitle }.getOrNull())
            ?.toString()
            ?.trim()
            .orEmpty()
        val queueItems = runCatching {
            val rawList = queueOverride ?: c.queue.orEmpty()
            val mapped = rawList.asSequence().take(MAX_QUEUE_ITEMS).map { item ->
                Triple(
                    item.queueId,
                    item.description?.title?.toString()?.takeIf { it.isNotBlank() } ?: "Track #${item.queueId}",
                    item.description?.subtitle?.toString()?.takeIf { it.isNotBlank() } ?: appLabel
                )
            }.toList()
            buildQueueTracks(
                rawItems = mapped,
                activeQueueItemId = activeQueueId,
                currentTitle = trackTitle,
            )
        }.getOrDefault(emptyList())

        _mediaState.value = MediaUiState(
            sourceLabel = appLabel,
            packageName = pkg,
            title = trackTitle,
            artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                ?: md?.description?.subtitle?.toString()
                ?: pkg,
            isPlaying = ps?.state == PlaybackState.STATE_PLAYING,
            isPodcast = dur > 12 * 60 * 1000L || pkg.contains("podcast", ignoreCase = true),
            positionMs = estimatePositionMs(ps, dur),
            durationMs = dur,
            shuffleEnabled = localShuffle,
            repeatMode = localRepeat,
            artworkUri = artUri,
            artworkBitmap = artBitmap,
            queueTitle = rawQueueTitle,
            activeQueueItemId = activeQueueId,
            queue = queueItems
        )
    }

    fun playPause() {
        val c = activeController ?: return
        pausedByBtDrop = false
        if (c.playbackState?.state == PlaybackState.STATE_PLAYING) {
            c.transportControls.pause()
        } else {
            c.transportControls.play()
        }
    }

    fun pauseForBtDrop() {
        val c = activeController ?: return
        if (c.playbackState?.state == PlaybackState.STATE_PLAYING) {
            pausedByBtDrop = true
            c.transportControls.pause()
        }
    }

    fun resumeForBtReconnect() {
        if (!pausedByBtDrop) return
        pausedByBtDrop = false
        activeController?.transportControls?.play()
    }

    fun skipNext() { activeController?.transportControls?.skipToNext() }
    fun skipPrev() { activeController?.transportControls?.skipToPrevious() }

    fun skipToQueueItem(id: Long) {
        activeController?.transportControls?.skipToQueueItem(id)
    }

    fun toggleShuffle() {
        localShuffle = !localShuffle
        _mediaState.update { it.copy(shuffleEnabled = localShuffle) }
    }

    fun cycleRepeatMode() {
        localRepeat = (localRepeat + 1) % 3
        _mediaState.update { it.copy(repeatMode = localRepeat) }
    }

    fun seekByMs(deltaMs: Long) {
        val c = activeController ?: return
        val cur = estimatePositionMs(c.playbackState, _mediaState.value.durationMs)
        seekToMs(cur + deltaMs)
    }

    fun seekToMs(positionMs: Long) {
        val target = positionMs.coerceAtLeast(0L)
        activeController?.transportControls?.seekTo(target)
        _mediaState.update { it.copy(positionMs = target) }
    }

    fun openActiveApp(): Boolean {
        val pkg = activeController?.packageName ?: return false
        val launch = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launch)
        return true
    }

    companion object {
        /** Generous ceiling matching Android Binder limits so full playlists display without lag. */
        const val MAX_QUEUE_ITEMS = 500

        /**
         * Maps raw MediaSession queue entries (id, title, subtitle) into UI tracks without
         * artificially truncating playlists, marking the active item via queueId (or title fallback).
         */
        fun buildQueueTracks(
            rawItems: List<Triple<Long, String, String>>,
            activeQueueItemId: Long,
            currentTitle: String,
        ): List<QueueTrack> {
            val capped = rawItems.take(MAX_QUEUE_ITEMS)
            val hasKnownId = activeQueueItemId != MediaSession.QueueItem.UNKNOWN_ID.toLong() &&
                capped.any { it.first == activeQueueItemId }
            val normTitle = currentTitle.trim().lowercase()
            var fallbackMarked = false
            return capped.map { (id, title, subtitle) ->
                val isCurrent = if (hasKnownId) {
                    id == activeQueueItemId
                } else if (!fallbackMarked && normTitle.isNotEmpty() && title.trim().lowercase() == normTitle) {
                    fallbackMarked = true
                    true
                } else {
                    false
                }
                QueueTrack(
                    id = id,
                    title = title,
                    subtitle = subtitle,
                    isCurrent = isCurrent,
                )
            }
        }
    }
}
