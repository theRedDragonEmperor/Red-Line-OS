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
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Helmet Voice TTS with AudioFocus ducking + studio-grade synthesized motorsport SFX:
 * - Climbing harmonic MotoGP gantry start beeps (1..5)
 * - Punchy inline-4/V4 superbike rev, quickshift blip & overrun crackle (~1.35s)
 * - Warm harmonic pit-radio double chime (nav turn) + urgent MotoGP triple chirp
 * - F1 shift-light triple pip (4.5s cooldown gate)
 * - Thermal saver chimes (Dual / Sonar / Klaxon / Off)
 * - Emergency crash SOS dual-tone beacon pulse
 * - Tactile radar pin-drop & descending pin-clear chimes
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
    private var voiceVolume: Float = 1.0f
    private var speechRate: Float = 1.0f

    fun configureVoice(ttsBalancePct: Int, speechRate: Float) {
        this.voiceVolume = (ttsBalancePct / 100f).coerceIn(0.2f, 1.0f)
        this.speechRate = speechRate.coerceIn(0.75f, 1.4f)
        tts?.setSpeechRate(this.speechRate)
    }

    fun initialize() {
        if (tts != null) return
        tts = TextToSpeech(context) { status ->
            ready = status == TextToSpeech.SUCCESS
            if (ready) {
                tts?.language = Locale("en", "IN")
                tts?.setSpeechRate(speechRate)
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

    private fun speakWithParams(text: String, utteranceId: String) {
        val params = android.os.Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, voiceVolume)
        }
        tts?.setSpeechRate(speechRate)
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
    }

    fun speakTurn(text: String, muted: Boolean, urgent: Boolean = false) {
        if (muted || text.isBlank()) return
        scope.launch {
            val focused = audioFocusManager.requestDuckFocus()
            if (urgent) playMotoGpTripleChirp() else playPitRadioDoubleBeep()
            if (ready) {
                speakWithParams(text, "rl_turn_${System.currentTimeMillis()}")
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
                speakWithParams("In 200 meters, turn right", "rl_preview_${System.currentTimeMillis()}")
            } else if (focused) {
                audioFocusManager.abandonDuckFocus()
            }
        }
    }

    /** Crisp climbing dual-harmonic race-start gantry beep (1..5). */
    fun playBootGantryBeep(step: Int) {
        scope.launch {
            val baseFreq = 587.33 + (step.coerceIn(1, 5) - 1) * 78.0 // D5 climbing cleanly
            playRichSequence(
                listOf(
                    RichTone(
                        freqHz = baseFreq,
                        durationMs = 110,
                        gain = 0.62,
                        harmonic2 = 0.32,
                        harmonic3 = 0.12,
                        decayRate = 9.0,
                        transientClick = true
                    )
                ),
                duckMusic = false
            )
        }
    }

    /** Dramatic F1/MotoGP lights-out trigger: punchy sub-bass drop + superbike rev & shift blip. */
    fun playLightsOutChime() {
        scope.launch {
            playRichSequence(
                listOf(
                    RichTone(115.0, 90, 0.78, harmonic2 = 0.25, decayRate = 4.2, transientClick = true),
                    RichTone(68.0, 120, 0.85, harmonic2 = 0.18, decayRate = 3.5),
                    RichTone(42.0, 210, 0.82, harmonic2 = 0.12, decayRate = 2.6)
                ),
                duckMusic = false
            )
            playSuperbikeRevAndBlip()
        }
    }

    /** Crisp tactile radar blip when dropping a Hazard or Voice Memo pin. */
    fun playPinDropChime() {
        scope.launch {
            playRichSequence(
                listOf(
                    RichTone(698.46, 55, 0.56, harmonic2 = 0.25, decayRate = 12.0, transientClick = true),
                    RichTone(0.0, 18, 0.0),
                    RichTone(1046.50, 130, 0.62, harmonic2 = 0.30, harmonic3 = 0.10, decayRate = 6.5)
                ),
                duckMusic = false
            )
        }
    }

    /** Subtle descending swoosh tone when deleting/clearing map pins. */
    fun playPinClearChime() {
        scope.launch {
            playRichSequence(
                listOf(
                    RichTone(880.0, 65, 0.50, harmonic2 = 0.20, decayRate = 10.0),
                    RichTone(0.0, 15, 0.0),
                    RichTone(523.25, 110, 0.48, harmonic2 = 0.18, decayRate = 8.0)
                ),
                duckMusic = false
            )
        }
    }

    /** Crisp dual-ring cockpit chime for incoming SIM/VoIP calls. */
    fun playIncomingCallChime() {
        scope.launch {
            playRichSequence(
                listOf(
                    RichTone(880.00, 90, 0.65, harmonic2 = 0.30, decayRate = 8.0, transientClick = true),
                    RichTone(0.0, 35, 0.0),
                    RichTone(1174.66, 120, 0.70, harmonic2 = 0.32, decayRate = 7.0),
                    RichTone(0.0, 90, 0.0),
                    RichTone(880.00, 90, 0.65, harmonic2 = 0.30, decayRate = 8.0, transientClick = true),
                    RichTone(0.0, 35, 0.0),
                    RichTone(1174.66, 130, 0.72, harmonic2 = 0.32, decayRate = 6.5)
                ),
                duckMusic = true
            )
        }
    }

    /**
     * Synthesizes a deep superbike rev, quickshift upshift & exhaust crackle (~1.35s)
     * using multi-harmonic firing orders, airbox intake hiss, sub-bass punch, and tanh saturation.
     */
    private suspend fun playSuperbikeRevAndBlip() {
        val sampleRate = SAMPLE_RATE
        val durationMs = 1350
        val totalSamples = (sampleRate * durationMs) / 1000
        val pcm = ShortArray(totalSamples)
        var phase = 0.0
        var subPhase = 0.0
        var rng = 0x1337BEEFL

        for (i in 0 until totalSamples) {
            val u = i.toDouble() / totalSamples.toDouble()
            // Aggressive MotoGP launch RPM contour
            val baseFreq = when {
                u < 0.12 -> 72.0 + (u / 0.12) * 52.0                     // deep idle -> rev spool
                u < 0.40 -> 124.0 + ((u - 0.12) / 0.28) * 216.0          // screaming climb -> 340 Hz
                u < 0.47 -> 340.0 - ((u - 0.40) / 0.07) * 112.0          // razor quickshift cut
                u < 0.70 -> 228.0 + ((u - 0.47) / 0.23) * 138.0          // launch pull -> 366 Hz
                else -> 366.0 - ((u - 0.70) / 0.30) * 210.0              // overrun burble decay
            }

            phase += (2.0 * PI * baseFreq) / sampleRate
            subPhase += (2.0 * PI * (baseFreq * 0.5)) / sampleRate

            val rawTone =
                0.52 * sin(phase) +
                0.38 * sin(phase * 2.0 + 0.35) +
                0.24 * sin(phase * 3.0 + 1.05) +
                0.15 * sin(phase * 4.0 + 0.22) +
                0.09 * sin(phase * 5.0 + 0.75) +
                0.18 * sin(subPhase)

            // Filtered exhaust bark & quickshift crackle pops
            rng = rng * 6364136223846793005L + 1442695040888963407L
            val white = ((rng ushr 33).toDouble() / Int.MAX_VALUE.toDouble()) - 1.0
            val crackleEnv = when {
                u in 0.40..0.48 -> 0.38 * (1.0 - (u - 0.40) / 0.08)
                u in 0.71..0.90 -> 0.28 * exp(-(u - 0.71) * 10.0)
                else -> 0.055
            }

            // Soft tube-style saturation for warm meaty exhaust presence
            val driven = (rawTone + white * crackleEnv) * 1.85
            val saturated = tanh(driven)

            // Brief ignition cut gap on quickshift for unmistakable realism
            val shiftDip = if (u in 0.40..0.425) 0.42 else 1.0
            val env = when {
                u < 0.04 -> u / 0.04
                u < 0.76 -> 0.94
                else -> (1.0 - (u - 0.76) / 0.24).coerceAtLeast(0.0)
            } * shiftDip

            val sample = saturated * env * 0.84
            pcm[i] = (sample * Short.MAX_VALUE)
                .toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }

        playPcmBuffer(pcm, durationMs.toLong(), duckMusic = true, tag = "superbike rev")
    }

    fun resetOverspeedCooldown() {
        lastOverspeedChimeMs = 0L
    }

    /** Crisp F1-style shift-light triple pip (4.5s cooldown unless forced). */
    fun playOverspeedShiftChime(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastOverspeedChimeMs < 4_500L) return
        lastOverspeedChimeMs = now
        scope.launch {
            playRichSequence(
                listOf(
                    RichTone(1567.98, 58, 0.74, harmonic2 = 0.28, decayRate = 11.0, transientClick = true),
                    RichTone(0.0, 26, 0.0),
                    RichTone(1760.00, 58, 0.76, harmonic2 = 0.30, decayRate = 11.0, transientClick = true),
                    RichTone(0.0, 26, 0.0),
                    RichTone(2093.00, 95, 0.80, harmonic2 = 0.34, harmonic3 = 0.12, decayRate = 7.5, transientClick = true)
                ),
                duckMusic = true
            )
        }
    }

    fun playThermalChime(mode: ThermalChimeMode) {
        if (mode == ThermalChimeMode.OFF) return
        scope.launch {
            val seq = when (mode) {
                ThermalChimeMode.DUAL -> listOf(
                    RichTone(659.25, 115, 0.72, harmonic2 = 0.26, decayRate = 7.0),
                    RichTone(0.0, 38, 0.0),
                    RichTone(493.88, 155, 0.70, harmonic2 = 0.24, decayRate = 6.0)
                )
                ThermalChimeMode.SONAR -> listOf(
                    RichTone(783.99, 280, 0.74, harmonic2 = 0.18, decayRate = 4.2)
                )
                ThermalChimeMode.KLAXON -> listOf(
                    RichTone(932.33, 82, 0.76, harmonic2 = 0.35, harmonic3 = 0.14, decayRate = 6.0, transientClick = true),
                    RichTone(0.0, 22, 0.0),
                    RichTone(698.46, 82, 0.72, harmonic2 = 0.32, decayRate = 6.0),
                    RichTone(0.0, 22, 0.0),
                    RichTone(932.33, 105, 0.78, harmonic2 = 0.36, harmonic3 = 0.16, decayRate = 5.5, transientClick = true)
                )
                ThermalChimeMode.OFF -> emptyList()
            }
            if (seq.isNotEmpty()) playRichSequence(seq, duckMusic = true)
        }
    }

    fun playSosBeep() {
        scope.launch {
            playRichSequence(
                listOf(
                    RichTone(1480.0, 125, 0.80, harmonic2 = 0.30, harmonic3 = 0.12, decayRate = 5.0, transientClick = true),
                    RichTone(0.0, 40, 0.0),
                    RichTone(1046.5, 135, 0.76, harmonic2 = 0.26, decayRate = 5.5)
                ),
                duckMusic = true
            )
        }
    }

    /** Warm melodic pit-radio double chime (C6 -> E6 glass/marimba rise). */
    private suspend fun playPitRadioDoubleBeep() = playRichSequence(
        listOf(
            RichTone(1046.50, 95, 0.68, harmonic2 = 0.28, harmonic3 = 0.08, decayRate = 9.5, transientClick = true),
            RichTone(0.0, 28, 0.0),
            RichTone(1318.51, 145, 0.72, harmonic2 = 0.32, harmonic3 = 0.10, decayRate = 6.5)
        ),
        duckMusic = false
    )

    /** Urgent MotoGP race-control ascending triad (D#6 -> G6 -> B6). */
    private suspend fun playMotoGpTripleChirp() = playRichSequence(
        listOf(
            RichTone(1244.51, 68, 0.70, harmonic2 = 0.26, decayRate = 11.0, transientClick = true),
            RichTone(0.0, 20, 0.0),
            RichTone(1567.98, 68, 0.73, harmonic2 = 0.28, decayRate = 11.0, transientClick = true),
            RichTone(0.0, 20, 0.0),
            RichTone(1975.53, 120, 0.77, harmonic2 = 0.32, harmonic3 = 0.12, decayRate = 7.0, transientClick = true)
        ),
        duckMusic = false
    )

    private data class RichTone(
        val freqHz: Double,
        val durationMs: Int,
        val gain: Double,
        val harmonic2: Double = 0.0,
        val harmonic3: Double = 0.0,
        val decayRate: Double = 6.0,
        val transientClick: Boolean = false
    )

    private suspend fun playRichSequence(notes: List<RichTone>, duckMusic: Boolean) {
        val sampleRate = SAMPLE_RATE
        val totalSamples = notes.sumOf { (sampleRate * it.durationMs) / 1000 }
        if (totalSamples <= 0) return

        val pcm = ShortArray(totalSamples)
        var cursor = 0
        val attackSamples = (sampleRate * 0.005).toInt().coerceAtLeast(1)
        val releaseSamples = (sampleRate * 0.022).toInt().coerceAtLeast(1)
        val clickSamples = (sampleRate * 0.004).toInt().coerceAtLeast(1)

        for (note in notes) {
            val count = (sampleRate * note.durationMs) / 1000
            for (i in 0 until count) {
                if (note.freqHz > 0.0) {
                    val t = i.toDouble() / sampleRate
                    val u = i.toDouble() / count.toDouble()
                    val attack = min(1.0, i.toDouble() / attackSamples)
                    val release = min(1.0, (count - i).toDouble() / releaseSamples)
                    val decay = exp(-u * note.decayRate * 0.32)
                    val env = attack * release * decay

                    // Fundamental + warm 2nd/3rd harmonics + subtle transient click
                    val w = 2.0 * PI * note.freqHz * t
                    var tone = sin(w) + note.harmonic2 * sin(w * 2.0) + note.harmonic3 * sin(w * 3.0)
                    if (note.transientClick && i < clickSamples) {
                        tone += 0.35 * sin(w * 4.5) * (1.0 - i.toDouble() / clickSamples)
                    }
                    // Gentle limiter via tanh so layered harmonics never clip harshly
                    val norm = 1.0 + note.harmonic2 + note.harmonic3
                    val sample = tanh((tone / norm) * 1.15) * env * note.gain
                    pcm[cursor] = (sample * Short.MAX_VALUE)
                        .toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        .toShort()
                }
                cursor++
            }
        }

        val totalMs = notes.sumOf { it.durationMs }.toLong()
        playPcmBuffer(pcm, totalMs, duckMusic, tag = "chime")
    }

    private suspend fun playPcmBuffer(pcm: ShortArray, totalMs: Long, duckMusic: Boolean, tag: String) {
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
                        .setSampleRate(SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(pcm.size * 2)
                .build()

            if (track.state == AudioTrack.STATE_UNINITIALIZED) {
                Log.w(TAG, "$tag AudioTrack failed to initialize (state=${track.state})")
                return
            }

            val written = track.write(pcm, 0, pcm.size)
            if (written <= 0 || track.state != AudioTrack.STATE_INITIALIZED) {
                Log.w(TAG, "$tag AudioTrack.write failed (written=$written, state=${track.state})")
                return
            }

            track.play()
            delay(totalMs + 140L)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to play $tag: ${t.message}")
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
        private const val SAMPLE_RATE = 44100 // Upgraded from 22.05 kHz -> crisp full-bandwidth 44.1 kHz
    }
}
