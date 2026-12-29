package com.redline.os.feature.cockpit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin
import kotlin.random.Random

/**
 * User-chosen Horizon Blueprint OS lyrics text animations:
 * - [MORPH_INFLATE]: Jitter-inspired "Morph: Inflating Text" where words puff, swell & bounce in.
 * - [SCRAMBLE]: Cockpit HUD cipher scramble rapidly locking left-to-right into real lyrics.
 * - [GLITCH]: Momentary chromatic red/cyan slice glitch & horizontal scanline snap on line change.
 * - [WIPE]: Smooth left-to-right neon karaoke fill sweeping across the active lyric line.
 * - [BEAT_PULSE]: Rhythmic breathing scale + glowing CAD mini waveform bars under the active line.
 */
internal enum class HorizonLyricsFxMode(val shortLabel: String) {
    MORPH_INFLATE("INFL"),
    SCRAMBLE("SCRM"),
    GLITCH("GLCH"),
    WIPE("WIPE"),
    BEAT_PULSE("BEAT");

    fun next(): HorizonLyricsFxMode {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

private const val SCRAMBLE_GLYPHS = "!<>-_\\/[]{}—=+*^?#01X"

/**
 * Text Scramble / Cipher Decode reveal for the active Horizon lyric line.
 */
@Composable
internal fun ScrambleLyricLineText(
    text: String,
    activeKey: Any,
    color: Color,
    accentColor: Color,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
) {
    var displayed by remember(activeKey, text) { mutableStateOf(text) }
    var progress by remember(activeKey, text) { mutableFloatStateOf(0f) }

    LaunchedEffect(activeKey, text) {
        if (text.isBlank()) {
            displayed = ""
            progress = 1f
            return@LaunchedEffect
        }
        val len = text.length
        val steps = 14
        for (step in 1..steps) {
            val frac = step.toFloat() / steps.toFloat()
            progress = frac
            val lockedCount = (frac * len).toInt()
            val sb = StringBuilder(len)
            for (i in 0 until len) {
                val ch = text[i]
                if ((ch.isWhitespace() || i < lockedCount) || step == steps) {
                    sb.append(ch)
                } else {
                    sb.append(SCRAMBLE_GLYPHS[Random.nextInt(SCRAMBLE_GLYPHS.length)])
                }
            }
            displayed = sb.toString()
            if (step < steps) delay(30L)
        }
        displayed = text
        progress = 1f
    }

    val isDecoding = progress < 0.99f
    Text(
        text = displayed,
        color = if (isDecoding) accentColor else color,
        fontSize = fontSize,
        lineHeight = fontSize * 1.24f,
        fontWeight = FontWeight.Black,
        fontFamily = if (isDecoding) FontFamily.Monospace else FontFamily.Default,
        letterSpacing = if (isDecoding) 0.4.sp else 0.sp,
        textAlign = TextAlign.Center,
        modifier = modifier,
    )
}

/**
 * Jitter-inspired "Morph: Inflating Text" reveal where each word puffs, swells, and
 * settles elastically with staggered timing across the active lyric line.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MorphInflateLyricLineText(
    text: String,
    activeKey: Any,
    color: Color,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
) {
    val words = remember(text) { text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() } }
    val scales = remember(activeKey, words) { words.map { Animatable(0.58f) } }
    val puffs = remember(activeKey, words) { words.map { Animatable(0f) } }

    LaunchedEffect(activeKey, words) {
        scales.forEachIndexed { idx, anim ->
            launch {
                delay((idx * 52L).coerceAtMost(320L))
                anim.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                )
            }
        }
        puffs.forEachIndexed { idx, anim ->
            launch {
                delay((idx * 52L).coerceAtMost(320L))
                anim.animateTo(1f, tween(durationMillis = 360, easing = FastOutSlowInEasing))
            }
        }
    }

    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        words.forEachIndexed { idx, word ->
            val s = scales[idx].value
            val p = puffs[idx].value
            val swell = sin(p * Math.PI).toFloat() * 0.22f
            Text(
                text = word,
                color = color.copy(alpha = (0.35f + 0.65f * p).coerceIn(0f, 1f)),
                fontSize = fontSize,
                lineHeight = fontSize * 1.18f,
                fontWeight = FontWeight.Black,
                letterSpacing = (swell * 1.6f).sp,
                modifier = Modifier.graphicsLayer {
                    scaleX = (s + swell * 0.85f).coerceAtLeast(0.4f)
                    scaleY = (s + swell * 1.15f).coerceAtLeast(0.4f)
                    translationY = (1f - p) * 6f
                    transformOrigin = TransformOrigin.Center
                },
            )
        }
    }
}

/**
 * Glitch Scanline Slice reveal: brief chromatic red/cyan ghost split + horizontal slice jitter
 * snapping razor sharp into the active lyric line (native Horizon CAD feel).
 */
@Composable
internal fun GlitchLyricLineText(
    text: String,
    activeKey: Any,
    color: Color,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
) {
    val glitchT = remember(activeKey, text) { Animatable(1f) }

    LaunchedEffect(activeKey, text) {
        glitchT.snapTo(1f)
        glitchT.animateTo(0f, tween(durationMillis = 420, easing = FastOutSlowInEasing))
    }

    val g = glitchT.value
    val jitterX = if (g > 0.04f) sin(g * 38f) * 6f * g else 0f

    Box(
        modifier = modifier.clipToBounds(),
        contentAlignment = Alignment.Center,
    ) {
        if (g > 0.05f) {
            Text(
                text = text,
                color = Color(0xFFEF4444).copy(alpha = (g * 0.72f).coerceIn(0f, 0.72f)),
                fontSize = fontSize,
                lineHeight = fontSize * 1.24f,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer {
                    translationX = -jitterX - (3.5f * g)
                    translationY = -1f * g
                },
            )
            Text(
                text = text,
                color = Color(0xFF06B6D4).copy(alpha = (g * 0.72f).coerceIn(0f, 0.72f)),
                fontSize = fontSize,
                lineHeight = fontSize * 1.24f,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer {
                    translationX = jitterX + (3.5f * g)
                    translationY = 1f * g
                },
            )
        }
        Text(
            text = text,
            color = color,
            fontSize = fontSize,
            lineHeight = fontSize * 1.24f,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .graphicsLayer { translationX = jitterX * 0.45f }
                .drawWithContent {
                    drawContent()
                    if (g > 0.06f) {
                        val scanY = (1f - g) * size.height
                        drawRect(
                            color = color.copy(alpha = g * 0.55f),
                            topLeft = Offset(0f, scanY),
                            size = Size(size.width, 1.5.dp.toPx()),
                        )
                    }
                },
        )
    }
}

/**
 * Neon Karaoke Wipe reveal: muted base line overlaid with a crisp left-to-right clipped
 * glowing accent fill sweeping smoothly across the active lyric line.
 */
@Composable
internal fun NeonWipeLyricLineText(
    text: String,
    activeKey: Any,
    color: Color,
    accentColor: Color,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
) {
    val wipe = remember(activeKey, text) { Animatable(0f) }

    LaunchedEffect(activeKey, text) {
        wipe.snapTo(0f)
        wipe.animateTo(1f, tween(durationMillis = 1250, easing = LinearEasing))
    }

    val p = wipe.value
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = color.copy(alpha = 0.34f),
            fontSize = fontSize,
            lineHeight = fontSize * 1.24f,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
        )
        Text(
            text = text,
            color = color,
            fontSize = fontSize,
            lineHeight = fontSize * 1.24f,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            modifier = Modifier.drawWithContent {
                val fillW = size.width * p
                clipRect(left = 0f, top = 0f, right = fillW, bottom = size.height) {
                    this@drawWithContent.drawContent()
                }
                if (p in 0.02f..0.98f) {
                    val glowW = 14.dp.toPx()
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, accentColor.copy(alpha = 0.85f), Color.Transparent),
                            startX = (fillW - glowW).coerceAtLeast(0f),
                            endX = (fillW + glowW * 0.4f).coerceAtMost(size.width),
                        ),
                        topLeft = Offset((fillW - glowW).coerceAtLeast(0f), 0f),
                        size = Size(glowW * 1.4f, size.height),
                    )
                }
            },
        )
    }
}

/**
 * Auto-Beat Pulse & Glow: active lyric gently breathes in scale with a subtle radial glow
 * and a thin 9-bar CAD mini waveform equalizer right underneath.
 */
@Composable
internal fun BeatPulseLyricLineText(
    text: String,
    activeKey: Any,
    color: Color,
    accentColor: Color,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
) {
    val inf = rememberInfiniteTransition(label = "horizonBeatPulse_$activeKey")
    val beat by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "beatScale",
    )
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "eqPhase",
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = text,
            color = color,
            fontSize = fontSize,
            lineHeight = fontSize * 1.24f,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            modifier = Modifier.graphicsLayer {
                val s = 1f + beat * 0.045f
                scaleX = s
                scaleY = s
                transformOrigin = TransformOrigin.Center
            },
        )
        Canvas(
            modifier = Modifier
                .width(66.dp)
                .height(6.dp),
        ) {
            val barCount = 9
            val gap = 3.dp.toPx()
            val barW = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(1.5f)
            for (i in 0 until barCount) {
                val wave = (sin(phase + i * 0.85f) * 0.5f + 0.5f)
                val centerBias = 1f - (kotlin.math.abs(i - 4) / 5.5f)
                val h = (size.height * (0.28f + 0.72f * wave * centerBias)).coerceAtLeast(1.5.dp.toPx())
                drawRoundRect(
                    color = accentColor.copy(alpha = 0.52f + 0.45f * wave),
                    topLeft = Offset(i * (barW + gap), (size.height - h) * 0.5f),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                )
            }
        }
    }
}

/** Single dispatcher for all 5 selectable Horizon Blueprint OS lyrics animations. */
@Composable
internal fun RenderHorizonAnimatedLyric(
    text: String,
    activeKey: Any,
    fxMode: HorizonLyricsFxMode,
    color: Color,
    accentColor: Color,
    fontSize: TextUnit,
) {
    when (fxMode) {
        HorizonLyricsFxMode.MORPH_INFLATE -> MorphInflateLyricLineText(text, activeKey, color, fontSize)
        HorizonLyricsFxMode.SCRAMBLE -> ScrambleLyricLineText(text, activeKey, color, accentColor, fontSize)
        HorizonLyricsFxMode.GLITCH -> GlitchLyricLineText(text, activeKey, color, fontSize)
        HorizonLyricsFxMode.WIPE -> NeonWipeLyricLineText(text, activeKey, color, accentColor, fontSize)
        HorizonLyricsFxMode.BEAT_PULSE -> BeatPulseLyricLineText(text, activeKey, color, accentColor, fontSize)
    }
}
