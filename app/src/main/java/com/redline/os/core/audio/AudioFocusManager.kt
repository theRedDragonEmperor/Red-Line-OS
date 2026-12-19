package com.redline.os.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

@Singleton
class AudioFocusManager @Inject constructor(
    @ApplicationContext context: Context
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var focusRequest: AudioFocusRequest? = null
    private var baseVolumeIndex: Int? = null
    private var activeModifier: VolumeModifier = VolumeModifier.NORMAL

    enum class VolumeModifier { NORMAL, HIGHWAY_BOOST, TRAFFIC_DIP }

    fun requestDuckFocus(): Boolean {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attrs)
            .setOnAudioFocusChangeListener { }
            .build()
        focusRequest = req
        return audioManager.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    fun abandonDuckFocus() {
        focusRequest?.let { req ->
            audioManager.abandonAudioFocusRequest(req)
        }
        focusRequest = null
    }

    /**
     * Speed-adaptive media volume:
     * - Highway (>80 km/h): gentle +15% boost
     * - Traffic stop (<5 km/h): -30% dip for situational awareness
     * - Normal (5-80 km/h): restores rider's baseline volume
     */
    fun applySpeedAdaptiveVolume(enabled: Boolean, speedKmh: Float) {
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

    fun currentVolumeRatio(): Float {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        return cur.toFloat() / max.toFloat()
    }
}
