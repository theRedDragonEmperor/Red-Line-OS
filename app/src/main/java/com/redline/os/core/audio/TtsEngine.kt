package com.redline.os.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.redline.os.core.model.ThermalChimeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * Helmet Voice TTS with AudioFocus ducking + synthesized motorsport sound effects:
 * - boot gantry beeps & lights-out launch chime
 * - pit radio double beep (nav turn)
 * - motogp urgent triple chirp
 * - overspeed shift-light triple ping (4.5s cooldown gate)
 * - thermal saver chimes (Dual / Sonar / Klaxon / Off)
 * - crash SOS sonar alarm pulse
 */
@Singleton
class TtsEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val audioFocusManager: AudioFocusManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var tts: TextToSpeech? = null
    private var ready = false
    private var lastOverspeedChimeMs = 0L

    fun initialize() {
        if (tts != null) return
        tts = TextToSpeech(context) { status ->
            ready = status == TextToSpeech.SUCCESS
            if (ready) {
                tts?.language = Locale("en", "IN")
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit
                    override fun onDone(utteranceId: String?) = audioFocusManager.abandonDuckFocus()
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) = audioFocusManager.abandonDuckFocus()
                })
            } else {
                Log.w(TAG, "TextToSpeech init failed with status=$status")
            }
        }
    }

    fun speakTurn(text: String, muted: Boolean, urgent: Boolean = false) {
        if (muted || text.isBlank()) return
        scope.launch {
            val focused = audioFocusManager.requestDuckFocus()
            if (urgent) playMotoGpTripleChirp() else playPitRadioDoubleBeep()
            if (ready) {
                tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "rl_turn_${System.currentTimeMillis()}")
            } else if (focused) {
                audioFocusManager.abandonDuckFocus()
            }
        }
    }

    fun playNavPreviewChime() {
        scope.launch {
            val focused = audioFocusManager.requestDuckFocus()
            playPitRadioDoubleBeep()
            if (ready) {
                tts?.speak("In 200 meters, turn right", TextToSpeech.QUEUE_FLUSH, null, "rl_preview_${System.currentTimeMillis()}")
            } else if (focused) {
                audioFocusManager.abandonDuckFocus()
            }
        }
    }

    fun playBootGantryBeep(step: Int) {
        scope.launch {
            val freq = 660.0 + (step.coerceIn(1, 5) - 1) * 75.0
            playToneSequence(listOf(ToneSpec(freq, 95, 0.58)), duckMusic = false)
        }
    }

    fun playLightsOutChime() {
        scope.launch {
            playSuperbikeRevAndBlip()
        }
    }

    /**
     * Synthesizes a deep superbike rev & exhaust blip (~1.25s) using multi-harmonic
     * engine firing orders, soft-clipping saturation, and a crisp lift-off exhaust pop.
     */
    private suspend fun playSuperbikeRevAndBlip() {
        val sampleRate = 22050
        val durationMs = 1250
        val totalSamples = (sampleRate * durationMs) / 1000
        val pcm = ShortArray(totalSamples)
        var phase = 0.0
        var rng = 0x1337BEEFL

        for (i in 0 until totalSamples) {
            val u = i.toDouble() / totalSamples.toDouble() // 0..1 progress
            // RPM curve: low rumble -> snappy rev blip -> upshift crack -> tail decay
            val baseFreq = when {
                u < 0.14 -> 78.0 + (u / 0.14) * 42.0                   // idle growl -> build
                u < 0.42 -> 120.0 + ((u - 0.14) / 0.28) * 195.0        // hard rev climb to ~315 Hz
                u < 0.50 -> 315.0 - ((u - 0.42) / 0.08) * 95.0         // quickshift drop
                u < 0.72 -> 220.0 + ((u - 0.50) / 0.22) * 110.0        // second launch pull
                else -> 330.0 - ((u - 0.72) / 0.28) * 185.0            // exhaust overrun decay
            }

            phase += (2.0 * PI * baseFreq) / sampleRate
            // Multi-harmonic exhaust tone (inline-4 / twin bark)
            val rawTone =
                0.55 * sin(phase) +
                0.35 * sin(phase * 2.0 + 0.4) +
                0.22 * sin(phase * 3.0 + 1.1) +
                0.14 * sin(phase * 4.0 + 0.2) +
                0.08 * sin(phase * 0.5) // sub-octave thump

            // Subtle exhaust crackle/pop at quickshift & overrun
            rng = rng * 6364136223846793005L + 1442695040888963407L
            val white = ((rng ushr 33).toDouble() / Int.MAX_VALUE.toDouble()) - 1.0
            val crackleEnv = when {
                u in 0.43..0.50 -> 0.28 * (1.0 - (u - 0.43) / 0.07)
                u in 0.74..0.88 -> 0.22 * (1.0 - (u - 0.74) / 0.14)
                else -> 0.04
            }

            // Soft-clip distortion for gritty exhaust saturation
            val driven = (rawTone + white * crackleEnv) * 1.65
            val saturated = kotlin.math.tanh(driven)

            // Smooth amplitude envelope
            val env = when {
                u < 0.05 -> u / 0.05
                u < 0.78 -> 0.92
                else -> (1.0 - (u - 0.78) / 0.22).coerceAtLeast(0.0)
            }

            val sample = (saturated * env * 0.82)
            pcm[i] = (sample * Short.MAX_VALUE)
                .toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }

        val focused = audioFocusManager.requestDuckFocus()
        var track: AudioTrack? = null
        try {
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(pcm.size * 2)
                .build()

            if (track.state == AudioTrack.STATE_UNINITIALIZED) {
                Log.w(TAG, "Rev AudioTrack uninitialized")
                return
            }
            val written = track.write(pcm, 0, pcm.size)
            if (written <= 0 || track.state != AudioTrack.STATE_INITIALIZED) {
                Log.w(TAG, "Rev AudioTrack write failed (written=$written, state=${track.state})")
                return
            }
            track.play()
            delay(durationMs + 160L)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to play superbike rev: ${t.message}")
        } finally {
            runCatching { track?.stop() }
            runCatching { track?.release() }
            if (focused) audioFocusManager.abandonDuckFocus()
        }
    }

    fun playOverspeedShiftChime(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastOverspeedChimeMs < 4_500L) return
        lastOverspeedChimeMs = now
        scope.launch {
            playToneSequence(
                listOf(
                    ToneSpec(1760.0, 65, 0.72),
                    ToneSpec(0.0, 25, 0.0),
                    ToneSpec(2093.0, 65, 0.74),
                    ToneSpec(0.0, 25, 0.0),
                    ToneSpec(2637.0, 95, 0.78)
                ),
                duckMusic = true
            )
        }
    }

    fun resetOverspeedCooldown() {
        lastOverspeedChimeMs = 0L
    }

    fun playThermalChime(mode: ThermalChimeMode) {
        if (mode == ThermalChimeMode.OFF) return
        scope.launch {
            val seq = when (mode) {
                ThermalChimeMode.DUAL -> listOf(
                    ToneSpec(587.33, 120, 0.72),
                    ToneSpec(0.0, 40, 0.0),
                    ToneSpec(440.0, 140, 0.68)
                )
                ThermalChimeMode.SONAR -> listOf(
                    ToneSpec(783.99, 240, 0.72)
                )
                ThermalChimeMode.KLAXON -> listOf(
                    ToneSpec(880.0, 85, 0.75),
                    ToneSpec(0.0, 22, 0.0),
                    ToneSpec(659.25, 85, 0.72),
                    ToneSpec(0.0, 22, 0.0),
                    ToneSpec(880.0, 95, 0.75)
                )
                ThermalChimeMode.OFF -> emptyList()
            }
            if (seq.isNotEmpty()) playToneSequence(seq, duckMusic = true)
        }
    }

    fun playSosBeep() {
        scope.launch {
            playToneSequence(
                listOf(
                    ToneSpec(1480.0, 120, 0.80),
                    ToneSpec(0.0, 45, 0.0),
                    ToneSpec(1046.5, 120, 0.76)
                ),
                duckMusic = true
            )
        }
    }

    private suspend fun playPitRadioDoubleBeep() = playToneSequence(
        listOf(
            ToneSpec(1046.5, 85, 0.68),
            ToneSpec(0.0, 35, 0.0),
            ToneSpec(1318.5, 105, 0.72)
        ),
        duckMusic = false
    )

    private suspend fun playMotoGpTripleChirp() = playToneSequence(
        listOf(
            ToneSpec(1244.5, 70, 0.70),
            ToneSpec(0.0, 22, 0.0),
            ToneSpec(1568.0, 70, 0.72),
            ToneSpec(0.0, 22, 0.0),
            ToneSpec(1975.5, 90, 0.75)
        ),
        duckMusic = false
    )

    private data class ToneSpec(val freqHz: Double, val durationMs: Int, val gain: Double)

    private suspend fun playToneSequence(notes: List<ToneSpec>, duckMusic: Boolean) {
        val sampleRate = 22050
        val totalSamples = notes.sumOf { (sampleRate * it.durationMs) / 1000 }
        if (totalSamples <= 0) return

        val pcm = ShortArray(totalSamples)
        var cursor = 0
        val attackSamples = (sampleRate * 0.008).toInt().coerceAtLeast(1)
        val releaseSamples = (sampleRate * 0.025).toInt().coerceAtLeast(1)

        for (note in notes) {
            val count = (sampleRate * note.durationMs) / 1000
            for (i in 0 until count) {
                if (note.freqHz > 0.0) {
                    val t = i.toDouble() / sampleRate
                    val attack = min(1.0, i.toDouble() / attackSamples)
                    val release = min(1.0, (count - i).toDouble() / releaseSamples)
                    val env = attack * release
                    val sample = sin(2.0 * PI * note.freqHz * t) * env * note.gain
                    pcm[cursor] = (sample * Short.MAX_VALUE)
                        .toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        .toShort()
                }
                cursor++
            }
        }

        val focused = if (duckMusic) audioFocusManager.requestDuckFocus() else false
        var track: AudioTrack? = null
        try {
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(pcm.size * 2)
                .build()

            if (track.state == AudioTrack.STATE_UNINITIALIZED) {
                Log.w(TAG, "AudioTrack failed to initialize (state=${track.state})")
                return
            }

            val written = track.write(pcm, 0, pcm.size)
            if (written <= 0 || track.state != AudioTrack.STATE_INITIALIZED) {
                Log.w(TAG, "AudioTrack.write failed (written=$written, state=${track.state})")
                return
            }

            track.play()
            val totalMs = notes.sumOf { it.durationMs }.toLong()
            delay(totalMs + 140L)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to play chime: ${t.message}")
        } finally {
            runCatching { track?.stop() }
            runCatching { track?.release() }
            if (focused) audioFocusManager.abandonDuckFocus()
        }
    }

    fun release() {
        audioFocusManager.abandonDuckFocus()
        tts?.stop()
        tts?.shutdown()
        tts = null
        ready = false
    }

    companion object {
        private const val TAG = "RedLineAudio"
    }
}
