package com.redline.os.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.redline.os.core.model.ThermalChimeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tanh

enum class VoicePriority(val level: Int) {
    LOW(1),       // Milestones, routine ETA, ambient weather
    NORMAL(2),    // Speed limit, city border, 350m turn
    HIGH(3),      // Sharp curve, speed breaker, approaching camera
    CRITICAL(4),  // Hairpin, urgent camera <100m, turn <100m, SOS
}

/**
 * Helmet Voice TTS with AudioFocus ducking + priority anti-spam arbiter + motorsport SFX:
 * - Climbing harmonic MotoGP gantry start beeps (1..5)
 * - Punchy F1/MotoGP lights-out sub-bass drop
 * - Warm harmonic pit-radio double chime (nav turn) + urgent MotoGP triple chirp
 * - F1 shift-light triple pip (5.0s cooldown gate)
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
    private val activeDuckedUtterances = ConcurrentHashMap.newKeySet<String>()
    private val duckTimeoutJobs = ConcurrentHashMap<String, Job>()
    private var tts: TextToSpeech? = null
    private var ready = false
    private var lastOverspeedChimeMs = 0L
    private var lastSpokenAtMs = 0L
    private var lastSpokenPriority = VoicePriority.LOW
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
                val engine = tts ?: return@TextToSpeech
                engine.language = Locale("en", "IN")
                selectBestFemaleVoice(engine)
                engine.setSpeechRate(speechRate)
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit
                    override fun onDone(utteranceId: String?) = finishUtterance(utteranceId)
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) = finishUtterance(utteranceId)
                    override fun onError(utteranceId: String?, errorCode: Int) = finishUtterance(utteranceId)
                })
            } else {
                Log.w(TAG, "TextToSpeech init failed with status=$status")
            }
        }
    }

    private fun selectBestFemaleVoice(engine: TextToSpeech) {
        runCatching {
            val allVoices = engine.voices.orEmpty().filter { !it.isNetworkConnectionRequired }
            val chosenName = pickFemaleVoiceName(allVoices.map { it.name })
            val chosen = if (chosenName != null) allVoices.firstOrNull { it.name == chosenName } else null
            if (chosen != null) {
                engine.voice = chosen
                engine.setPitch(1.04f)
                Log.i(TAG, "Selected female TTS voice: ${chosen.name} (${chosen.locale})")
            } else {
                // Graceful fallback on single-voice devices: gently lift pitch for a warmer female tone
                engine.setPitch(1.16f)
                Log.i(TAG, "No explicit female voice found among ${allVoices.size}; applied pitch=1.16f")
            }
        }.onFailure { err ->
            Log.w(TAG, "Could not select female TTS voice: ${err.message}")
            runCatching { engine.setPitch(1.12f) }
        }
    }

    private fun finishUtterance(utteranceId: String?) {
        if (utteranceId == null) return
        duckTimeoutJobs.remove(utteranceId)?.cancel()
        if (activeDuckedUtterances.remove(utteranceId)) {
            audioFocusManager.abandonDuckFocus()
        }
    }

    private fun speakWithParams(text: String, utteranceId: String, hasDuckToken: Boolean): Boolean {
        val useNotifStream = audioFocusManager.canUseSeparateAnnouncementStream()
        val params = android.os.Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, voiceVolume)
            putInt(
                TextToSpeech.Engine.KEY_PARAM_STREAM,
                if (useNotifStream) AudioManager.STREAM_NOTIFICATION else AudioManager.STREAM_MUSIC
            )
        }
        if (hasDuckToken) {
            activeDuckedUtterances.add(utteranceId)
            // Safety net: if OEM TTS engine silently drops callback, never leave music ducked forever
            duckTimeoutJobs[utteranceId] = scope.launch {
                delay(18_000L)
                finishUtterance(utteranceId)
            }
        }
        tts?.setSpeechRate(speechRate)
        val result = tts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId) ?: TextToSpeech.ERROR
        if (result != TextToSpeech.SUCCESS) {
            finishUtterance(utteranceId)
            return false
        }
        return true
    }

    fun speakTurn(
        text: String,
        muted: Boolean,
        urgent: Boolean = false,
        priority: VoicePriority = if (urgent) VoicePriority.HIGH else VoicePriority.NORMAL,
    ) {
        if (muted || text.isBlank()) return
        val nowMs = System.currentTimeMillis()
        if (!shouldAllowAnnouncement(nowMs, lastSpokenAtMs, lastSpokenPriority, priority)) {
            return
        }
        lastSpokenAtMs = nowMs
        lastSpokenPriority = priority
        scope.launch {
            val focused = audioFocusManager.requestDuckFocus()
            if (urgent || priority == VoicePriority.CRITICAL) playMotoGpTripleChirp() else playPitRadioDoubleBeep()
            if (ready) {
                val id = "rl_turn_${System.nanoTime()}"
                speakWithParams(text, id, hasDuckToken = focused)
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
                val id = "rl_preview_${System.nanoTime()}"
                speakWithParams("In 200 meters, turn right", id, hasDuckToken = focused)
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

    /** Clean F1/MotoGP lights-out trigger: punchy sub-bass drop (no engine rev SFX). */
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

    /** Crisp ascending motorsport chime when a new ride starts. */
    fun playRideStartChime() {
        scope.launch {
            playRichSequence(
                listOf(
                    RichTone(523.25, 85, 0.62, harmonic2 = 0.25, decayRate = 9.0, transientClick = true),
                    RichTone(0.0, 24, 0.0),
                    RichTone(659.25, 85, 0.66, harmonic2 = 0.28, decayRate = 8.5, transientClick = true),
                    RichTone(0.0, 24, 0.0),
                    RichTone(1046.50, 160, 0.72, harmonic2 = 0.30, harmonic3 = 0.10, decayRate = 5.5)
                ),
                duckMusic = true
            )
        }
    }

    /** Celebratory triple-note victory chord when arriving / completing a ride. */
    fun playRideEndVictoryChime() {
        scope.launch {
            playRichSequence(
                listOf(
                    RichTone(783.99, 95, 0.64, harmonic2 = 0.26, decayRate = 8.0, transientClick = true),
                    RichTone(0.0, 22, 0.0),
                    RichTone(987.77, 95, 0.66, harmonic2 = 0.28, decayRate = 7.5),
                    RichTone(0.0, 22, 0.0),
                    RichTone(1318.51, 210, 0.74, harmonic2 = 0.32, harmonic3 = 0.12, decayRate = 4.6)
                ),
                duckMusic = true
            )
        }
    }

    /** Clean pit-radio double chirp when crossing a city / highway boundary. */
    fun playCityBorderChime() {
        scope.launch {
            playRichSequence(
                listOf(
                    RichTone(587.33, 75, 0.58, harmonic2 = 0.24, decayRate = 9.5, transientClick = true),
                    RichTone(0.0, 28, 0.0),
                    RichTone(880.00, 125, 0.64, harmonic2 = 0.28, decayRate = 6.5)
                ),
                duckMusic = true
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

    fun resetOverspeedCooldown() {
        lastOverspeedChimeMs = 0L
    }

    /** Crisp F1-style shift-light triple pip (5.0s cooldown unless forced). */
    fun playOverspeedShiftChime(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastOverspeedChimeMs < 5_000L) return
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

    /**
     * Synthesizes a gaming-inspired sci-fi HUD transition SFX with zero external audio assets.
     * - [toHorizon] = true: Cyberpunk/Mech HUD engage (sub-bass thump + rising dual FM sweep + lock ping)
     * - [toHorizon] = false: Glass power-down shimmer (warm falling sweep + glassy resolve chord)
     */
    fun playUiSwitchSfx(toHorizon: Boolean) {
        scope.launch {
            val sr = SAMPLE_RATE
            val durMs = if (toHorizon) 440 else 380
            val totalSamples = (sr * durMs) / 1000
            val pcm = ShortArray(totalSamples)
            var phaseMain = 0.0
            var phaseHarm = 0.0
            var phasePing = 0.0

            for (i in 0 until totalSamples) {
                val u = i.toDouble() / totalSamples.toDouble()
                val t = i.toDouble() / sr
                val attack = min(1.0, u / 0.03)
                val release = min(1.0, (1.0 - u) / 0.16)
                val masterEnv = attack * release

                val sample: Double = if (toHorizon) {
                    // 1. Tight sub-bass engage thump (first 160ms)
                    val thumpEnv = exp(-t * 24.0)
                    val thumpFreq = 92.0 - 48.0 * min(1.0, t / 0.14)
                    val thump = sin(2.0 * PI * thumpFreq * t) * thumpEnv * 0.52

                    // 2. Rising detuned dual-harmonic sci-fi FM sweep (210Hz -> 1160Hz)
                    val sweepEase = u * u * (3.0 - 2.0 * u)
                    val freqMain = 210.0 + 950.0 * sweepEase
                    val freqHarm = freqMain * 1.502 // sci-fi fifth detune
                    phaseMain += 2.0 * PI * freqMain / sr
                    phaseHarm += 2.0 * PI * freqHarm / sr
                    val fmMod = sin(2.0 * PI * 38.0 * t) * 0.35 * (1.0 - u * 0.6)
                    val sweepEnv = exp(-u * 1.45) * 0.44
                    val sweep = (sin(phaseMain + fmMod) + 0.42 * sin(phaseHarm)) * sweepEnv

                    // 3. Crystalline HUD lock-on double ping (kicks in at u >= 0.52)
                    val ping = if (u >= 0.52) {
                        val pu = (u - 0.52) / 0.48
                        val pingFreq = if (pu < 0.36) 1760.0 else 2349.32 // A6 -> D7
                        phasePing += 2.0 * PI * pingFreq / sr
                        val pingEnv = exp(-pu * 5.2) * 0.36
                        sin(phasePing) * pingEnv
                    } else 0.0

                    thump + sweep + ping
                } else {
                    // Liquid Glass resolve: warm descending sweep + airy chord shimmer
                    val sweepEase = 1.0 - (1.0 - u) * (1.0 - u)
                    val freqMain = 940.0 - 700.0 * sweepEase
                    val freqHarm = freqMain * 0.501
                    phaseMain += 2.0 * PI * freqMain / sr
                    phaseHarm += 2.0 * PI * freqHarm / sr
                    val sweepEnv = exp(-u * 1.8) * 0.42
                    val sweep = (sin(phaseMain) + 0.38 * sin(phaseHarm)) * sweepEnv

                    val chime = if (u >= 0.25) {
                        val cu = (u - 0.25) / 0.75
                        val cEnv = exp(-cu * 4.4) * 0.28
                        (sin(2.0 * PI * 1318.51 * t) + 0.6 * sin(2.0 * PI * 987.77 * t)) * 0.6 * cEnv
                    } else 0.0

                    sweep + chime
                }

                val limited = tanh(sample * 1.25) * masterEnv * 0.72
                pcm[i] = (limited * Short.MAX_VALUE)
                    .toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()
            }

            playPcmBuffer(pcm, durMs.toLong(), duckMusic = false, tag = "ui_switch_sfx")
        }
    }

    /**
     * Synthesizes a catchy, cinematic ~2.0s startup signature with zero external audio assets.
     * - Liquid Glass (`isHorizon = false`): warm turbine sub-swell -> 4-note D-major pentatonic
     *   bell pluck arpeggio (D4, F#4, A4, D5) -> lush Dmaj9 resolve chord & sub drop.
     * - Horizon Blueprint (`isHorizon = true`): relay power thump -> futuristic A-major synth
     *   arpeggio (A4, C#5, E5, A5) with FM shimmer -> Amaj7 lock-on chord & crystalline HUD ping.
     */
    fun playCinematicBootSound(isHorizon: Boolean) {
        scope.launch {
            val sr = SAMPLE_RATE
            val durMs = 2050
            val totalSamples = (sr * durMs) / 1000
            val pcm = ShortArray(totalSamples)

            val notes = if (isHorizon) {
                doubleArrayOf(440.0, 554.37, 659.25, 880.0) // A4, C#5, E5, A5
            } else {
                doubleArrayOf(293.66, 369.99, 440.0, 587.33) // D4, F#4, A4, D5
            }
            val chord = if (isHorizon) {
                doubleArrayOf(220.0, 329.63, 415.30, 554.37, 659.25) // Amaj7
            } else {
                doubleArrayOf(146.83, 220.0, 293.66, 369.99, 554.37, 659.25) // Dmaj9
            }
            val noteTimes = doubleArrayOf(0.36, 0.56, 0.76, 0.96)
            var swellPhase = 0.0

            for (i in 0 until totalSamples) {
                val t = i.toDouble() / sr
                val u = i.toDouble() / totalSamples.toDouble()
                val fadeOut = if (u > 0.80) ((1.0 - u) / 0.20).coerceIn(0.0, 1.0) else 1.0
                val fadeIn = (t / 0.03).coerceIn(0.0, 1.0)
                var mix = 0.0

                // 1. Opening swell / relay thump (0.0 -> 0.55s)
                if (t < 0.58) {
                    if (isHorizon) {
                        val thumpEnv = exp(-t * 14.0)
                        val tf = 98.0 - 46.0 * min(1.0, t / 0.18)
                        mix += sin(2.0 * PI * tf * t) * thumpEnv * 0.50
                        // Subtle rising radar sweep
                        val rf = 220.0 + 480.0 * (t / 0.58)
                        swellPhase += 2.0 * PI * rf / sr
                        val rEnv = sin(PI * (t / 0.58)).coerceAtLeast(0.0) * 0.14
                        mix += sin(swellPhase) * rEnv
                    } else {
                        val sU = (t / 0.58).coerceIn(0.0, 1.0)
                        val sFreq = 52.0 + 62.0 * (sU * sU)
                        swellPhase += 2.0 * PI * sFreq / sr
                        val sEnv = sin(PI * sU).coerceAtLeast(0.0) * 0.36
                        mix += (sin(swellPhase) + 0.32 * sin(swellPhase * 2.0)) * sEnv
                    }
                }

                // 2. Catchy 4-note rising synth arpeggio (0.36s .. 1.55s)
                for (n in notes.indices) {
                    val dt = t - noteTimes[n]
                    if (dt in 0.0..0.65) {
                        val freq = notes[n]
                        val env = (dt / 0.008).coerceIn(0.0, 1.0) * exp(-dt * if (isHorizon) 5.8 else 4.2)
                        val body = if (isHorizon) {
                            val mod = sin(2.0 * PI * freq * 2.0 * dt) * 0.55 * exp(-dt * 12.0)
                            sin(2.0 * PI * freq * dt + mod) + 0.30 * sin(2.0 * PI * freq * 1.003 * dt)
                        } else {
                            sin(2.0 * PI * freq * dt) +
                                0.36 * sin(2.0 * PI * freq * 2.0 * dt) * exp(-dt * 9.0) +
                                0.25 * sin(2.0 * PI * freq * 1.004 * dt)
                        }
                        mix += body * env * 0.24
                    }
                }

                // 3. Dramatic ignition bass drop + lush shimmer resolve chord (1.20s -> 2.05s)
                val ct = t - 1.20
                if (ct >= 0.0) {
                    val bassFreq = if (isHorizon) 55.0 else 73.42 // A1 vs D2
                    val dropEnv = exp(-ct * 4.5) * 0.44
                    mix += sin(2.0 * PI * bassFreq * ct) * dropEnv

                    val cAttack = (ct / 0.045).coerceIn(0.0, 1.0)
                    val cDecay = exp(-ct * 2.15)
                    var cSum = 0.0
                    for (cf in chord) {
                        cSum += sin(2.0 * PI * cf * ct) + 0.16 * sin(2.0 * PI * cf * 1.003 * ct)
                    }
                    mix += (cSum / chord.size) * cAttack * cDecay * 0.56

                    // Sparkling high lock-on bell (Horizon double ping / Glass halo chime)
                    if (isHorizon) {
                        if (ct in 0.05..0.55) {
                            val p1 = ct - 0.05
                            mix += sin(2.0 * PI * 1318.51 * p1) * exp(-p1 * 8.0) * 0.22 // E6
                        }
                        if (ct in 0.18..0.80) {
                            val p2 = ct - 0.18
                            mix += sin(2.0 * PI * 1760.0 * p2) * exp(-p2 * 6.0) * 0.24 // A6
                        }
                    } else if (ct in 0.02..0.85) {
                        mix += sin(2.0 * PI * 1174.66 * ct) * exp(-ct * 4.5) * 0.18 // D6 halo
                    }
                }

                val limited = tanh(mix * 1.15) * fadeIn * fadeOut * 0.80
                pcm[i] = (limited * Short.MAX_VALUE)
                    .toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()
            }

            playPcmBuffer(pcm, durMs.toLong(), duckMusic = false, tag = "cinematic_boot_sfx")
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
        val useNotifStream = audioFocusManager.canUseSeparateAnnouncementStream()
        var track: AudioTrack? = null
        try {
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(
                            if (useNotifStream && duckMusic) AudioAttributes.USAGE_NOTIFICATION_EVENT
                            else AudioAttributes.USAGE_MEDIA
                        )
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
        duckTimeoutJobs.values.forEach { it.cancel() }
        duckTimeoutJobs.clear()
        activeDuckedUtterances.clear()
        audioFocusManager.abandonDuckFocus(immediate = true)
        tts?.stop()
        tts?.shutdown()
        tts = null
        ready = false
    }

    companion object {
        private const val TAG = "RedLineAudio"
        private const val SAMPLE_RATE = 44100 // Upgraded from 22.05 kHz -> crisp full-bandwidth 44.1 kHz

        // Known Google / Android TTS female voice codes across en-IN, en-GB & en-US
        private val FEMALE_HINTS = listOf(
            "female", "woman", "girl", "samantha", "karen", "moira", "veena", "rishi_f",
            "en-in-x-ena", "en-in-x-enc", "en-in-x-ene", "en-in-x-ahp", "en-in-x-cxx",
            "en-gb-x-gba", "en-gb-x-gbg", "en-gb-x-fis",
            "en-us-x-sfg", "en-us-x-tpf", "en-us-x-iob", "en-us-x-iog",
            "-f0", "-f1", "-f2", "_f0", "_f1",
        )
        private val MALE_HINTS = listOf(
            "en-in-x-end", "en-in-x-inm",
            "en-gb-x-gbb", "en-gb-x-gbc", "en-gb-x-rjs",
            "en-us-x-tpd", "en-us-x-iom", "en-us-x-iol", "en-us-x-sfg_m",
        )
        private val MALE_WORD_REGEX = Regex("""(^|[-_\s])(male|man)([-_\s]|$)""")

        /** Priority anti-spam arbiter: prevents casual updates from interrupting urgent alerts. */
        fun shouldAllowAnnouncement(
            nowMs: Long,
            lastSpokenMs: Long,
            lastPriority: VoicePriority,
            newPriority: VoicePriority,
        ): Boolean {
            if (lastSpokenMs == 0L) return true
            if (newPriority == VoicePriority.CRITICAL) return true
            val elapsedMs = (nowMs - lastSpokenMs).coerceAtLeast(0L)
            if (newPriority.level > lastPriority.level) return true
            val minGapMs = when (newPriority) {
                VoicePriority.HIGH -> 1_600L
                VoicePriority.NORMAL -> 4_500L
                else -> 8_000L
            }
            return elapsedMs >= minGapMs
        }

        /** Selects the best available English female voice name (preferring en-IN > en-GB > en-US). */
        fun pickFemaleVoiceName(voiceNames: List<String>): String? {
            if (voiceNames.isEmpty()) return null
            val scored = voiceNames.mapNotNull { name ->
                val low = name.lowercase(Locale.US)
                val isEnglish = low.startsWith("en-") || low.startsWith("en_") || low.contains("english")
                if (!isEnglish) return@mapNotNull null
                val isMale = MALE_HINTS.any { it in low } ||
                    (MALE_WORD_REGEX.containsMatchIn(low) && "female" !in low)
                if (isMale) return@mapNotNull null

                var score = 0
                if (low.startsWith("en-in") || low.startsWith("en_in")) score += 40
                else if (low.startsWith("en-gb") || low.startsWith("en_gb")) score += 25
                else if (low.startsWith("en-us") || low.startsWith("en_us")) score += 20
                else score += 10

                if (FEMALE_HINTS.any { it in low }) score += 100
                if ("local" in low) score += 12
                if ("network" in low) score -= 25
                score to name
            }
            return scored
                .filter { it.first >= 100 }
                .maxByOrNull { it.first }
                ?.second
                ?: scored.maxByOrNull { it.first }?.second
        }
    }
}
