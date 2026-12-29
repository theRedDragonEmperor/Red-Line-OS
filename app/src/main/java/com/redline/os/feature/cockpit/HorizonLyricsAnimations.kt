package com.redline.os.feature.cockpit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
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
 */
internal enum class HorizonLyricsFxMode(val shortLabel: String) {
    MORPH_INFLATE("INFL"),
    SCRAMBLE("SCRM"),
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
        val stepDelayMs = 30L
        for (step in 1..steps) {
            val frac = step.toFloat() / steps.toFloat()
            progress = frac
            val lockedCount = (frac * len).toInt()
            val sb = StringBuilder(len)
            for (i in 0 until len) {
                val ch = text[i]
                if (ch.isWhitespace() || i < lockedCount || step == steps) {
                    sb.append(ch)
                } else {
                    sb.append(SCRAMBLE_GLYPHS[Random.nextInt(SCRAMBLE_GLYPHS.length)])
                }
            }
            displayed = sb.toString()
            if (step < steps) delay(stepDelayMs)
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
            // Mid-inflation puff swell (peaks around p = 0.5)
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
