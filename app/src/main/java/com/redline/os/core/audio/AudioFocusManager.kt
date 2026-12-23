package com.redline.os.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import com.redline.os.core.model.DuckingMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

@Singleton
class AudioFocusManager @Inject constructor(
    @ApplicationContext context: Context
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Any()

    private var focusRequest: AudioFocusRequest? = null
    private var baseVolumeIndex: Int? = null
    private var preDuckVolumeIndex: Int? = null
    private var lastDuckedVolumeIndex: Int? = null
    private var activeModifier: VolumeModifier = VolumeModifier.NORMAL

    // Ref-counted ducking so sequential chime -> TTS handoffs keep music smoothly lowered
    private var duckCount: Int = 0
    private var pendingAbandonJob: Job? = null
    private var volumeRampJob: Job? = null

    private var duckingMode: DuckingMode = DuckingMode.DUCK_SOFT
    private var musicDuckPct: Int = 25

    enum class VolumeModifier { NORMAL, HIGHWAY_BOOST, TRAFFIC_DIP }

    fun configureDucking(mode: DuckingMode, musicBalancePct: Int) {
        synchronized(lock) {
            duckingMode = mode
            musicDuckPct = musicBalancePct.coerceIn(10, 100)
        }
    }

    /**
     * True when STREAM_NOTIFICATION has audible volume so announcements (TTS + chimes)
     * can play at full clarity while STREAM_MUSIC is actively lowered underneath.
     */
    fun canUseSeparateAnnouncementStream(): Boolean {
        return runCatching {
            audioManager.ringerMode == AudioManager.RINGER_MODE_NORMAL &&
                audioManager.getStreamVolume(AudioManager.STREAM_NOTIFICATION) > 0
        }.getOrDefault(false)
    }

    fun requestDuckFocus(): Boolean {
        val mode: DuckingMode
        val duckPct: Int
        val shouldAcquire: Boolean
        synchronized(lock) {
            mode = duckingMode
            duckPct = musicDuckPct
            if (mode == DuckingMode.OFF) return false
            pendingAbandonJob?.cancel()
            pendingAbandonJob = null
            duckCount++
            shouldAcquire = (duckCount == 1)
        }

        if (!shouldAcquire) return true

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

        val focusGain = when (mode) {
            DuckingMode.PAUSE -> AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
            DuckingMode.DUCK_STRONG, DuckingMode.DUCK_SOFT -> AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
            DuckingMode.OFF -> return false
        }

        val req = AudioFocusRequest.Builder(focusGain)
            .setAudioAttributes(attrs)
            .setOnAudioFocusChangeListener { }
            .build()
        synchronized(lock) { focusRequest = req }
        val granted = runCatching {
            audioManager.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }.getOrDefault(false)

        // Actively smooth-dip STREAM_MUSIC when announcements can use the separate notification
        // stream, so players that ignore MAY_DUCK (e.g. Mochy) still duck cleanly without muffling TTS.
        if (mode != DuckingMode.PAUSE && canUseSeparateAnnouncementStream()) {
            val ratio = when (mode) {
                DuckingMode.DUCK_STRONG -> (duckPct / 100f).coerceIn(0.15f, 0.70f)
                DuckingMode.DUCK_SOFT -> (duckPct / 100f).coerceIn(0.42f, 0.70f)
                else -> 1f
            }
            val cur = runCatching { audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) }.getOrDefault(0)
            val dipped = (cur * ratio).roundToInt().coerceAtLeast(1)
            if (dipped < cur) {
                val needDip = synchronized(lock) {
                    if (preDuckVolumeIndex == null) {
                        preDuckVolumeIndex = cur
                        lastDuckedVolumeIndex = dipped
                        true
                    } else false
                }
                if (needDip) rampMusicVolume(from = cur, to = dipped, durationMs = 110L)
            }
        }
        return granted
    }

    fun abandonDuckFocus(immediate: Boolean = false) {
        val shouldReleaseNow: Boolean
        synchronized(lock) {
            if (duckCount > 0) duckCount--
            if (duckCount > 0 && !immediate) return
            if (immediate) {
                duckCount = 0
                pendingAbandonJob?.cancel()
                pendingAbandonJob = null
                shouldReleaseNow = true
            } else {
                shouldReleaseNow = false
            }
        }

        if (shouldReleaseNow) {
            restoreDuckState(smooth = false)
            return
        }

        val job = scope.launch {
            // Short grace hold so sequential chime -> TTS stays smoothly ducked with no bounce
            delay(380L)
            val stillIdle = synchronized(lock) { duckCount == 0 }
            if (stillIdle) restoreDuckState(smooth = true)
        }
        synchronized(lock) {
            pendingAbandonJob?.cancel()
            pendingAbandonJob = job
        }
    }

    private fun restoreDuckState(smooth: Boolean) {
        val original: Int?
        val lastDucked: Int?
        val req: AudioFocusRequest?
        synchronized(lock) {
            original = preDuckVolumeIndex
            lastDucked = lastDuckedVolumeIndex
            preDuckVolumeIndex = null
            lastDuckedVolumeIndex = null
            req = focusRequest
            focusRequest = null
        }
        if (original != null) {
            val cur = runCatching { audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) }.getOrDefault(original)
            // Restore only if user didn't manually change media volume mid-announcement
            val userChangedManually = lastDucked != null && cur != lastDucked && cur > original
            if (!userChangedManually && cur != original) {
                if (smooth) {
                    rampMusicVolume(from = cur, to = original, durationMs = 160L)
                } else {
                    synchronized(lock) {
                        volumeRampJob?.cancel()
                        volumeRampJob = null
                    }
                    runCatching { audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, original, 0) }
                }
            }
        }
        req?.let { r -> runCatching { audioManager.abandonAudioFocusRequest(r) } }
    }

    private fun rampMusicVolume(from: Int, to: Int, durationMs: Long) {
        if (from == to) return
        val newJob = scope.launch {
            val steps = 3
            val stepDelay = (durationMs / steps).coerceAtLeast(25L)
            for (i in 1..steps) {
                val frac = i.toFloat() / steps.toFloat()
                val v = (from + (to - from) * frac).roundToInt()
                runCatching { audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, v, 0) }
                if (i < steps) delay(stepDelay)
            }
        }
        synchronized(lock) {
            volumeRampJob?.cancel()
            volumeRampJob = newJob
        }
    }

    /**
     * Speed-adaptive media volume:
     * - Highway (>80 km/h): gentle +15% boost
     * - Traffic stop (<5 km/h): -30% dip for situational awareness
     * - Normal (5-80 km/h): restores rider's baseline volume
     */
    fun applySpeedAdaptiveVolume(enabled: Boolean, speedKmh: Float) {
        // Never fight active announcement ducking
        val isDucking = synchronized(lock) { duckCount > 0 || preDuckVolumeIndex != null }
        if (isDucking) return

        if (!enabled) {
            restoreBaselineVolume()
            return
        }
        val target = when {
            speedKmh > 80f -> VolumeModifier.HIGHWAY_BOOST
            speedKmh < 5f -> VolumeModifier.TRAFFIC_DIP
            else -> VolumeModifier.NORMAL
        }
        if (target == activeModifier) return

        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        if (activeModifier == VolumeModifier.NORMAL && baseVolumeIndex == null) {
            baseVolumeIndex = curVol
        }
        val baseline = baseVolumeIndex ?: curVol
        val nextVol = when (target) {
            VolumeModifier.HIGHWAY_BOOST -> (baseline * 1.15f).roundToInt().coerceIn(0, maxVol)
            VolumeModifier.TRAFFIC_DIP -> (baseline * 0.70f).roundToInt().coerceIn(0, maxVol)
            VolumeModifier.NORMAL -> baseline.coerceIn(0, maxVol)
        }
        runCatching { audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextVol, 0) }
        activeModifier = target
        if (target == VolumeModifier.NORMAL) baseVolumeIndex = null
    }

    private fun restoreBaselineVolume() {
        val base = baseVolumeIndex ?: return
        runCatching { audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, base, 0) }
        baseVolumeIndex = null
        activeModifier = VolumeModifier.NORMAL
    }
}
