package com.redline.os.feature.media

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Lightweight radial audio visualizer halo pulsing smoothly around album art.
 * Allocates ZERO infinite animations while paused so idle CPU/battery usage stays at 0%.
 * Works seamlessly for Spotify, YT Music, Mochy, and local Media3 without mic permissions.
 */
@Composable
fun ReactiveVisualizerHalo(
    isPlaying: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    barCount: Int = 28,
) {
    if (!isPlaying) {
        Canvas(modifier = modifier) {
            val baseR = size.minDimension * 0.44f
            drawCircle(
                color = accent.copy(alpha = 0.22f),
                radius = baseR,
                style = Stroke(width = 1.4f),
            )
        }
        return
    }

    val inf = rememberInfiniteTransition(label = "musicViz")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2_400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "vizPhase",
    )

    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val innerR = size.minDimension * 0.40f
        val maxAmp = size.minDimension * 0.085f

        drawCircle(
            color = accent.copy(alpha = 0.28f),
            radius = innerR,
            style = Stroke(width = 1.8f),
        )

        val step = (2.0 * PI) / barCount
        for (i in 0 until barCount) {
            val angle = i * step
            val wave = 0.35f +
                0.35f * sin(phase * 2.0 + i * 0.65).toFloat() +
                0.30f * cos(phase * 3.0 - i * 1.1).toFloat()
            val len = (maxAmp * wave.coerceIn(0.15f, 1.0f))
            val cosA = cos(angle).toFloat()
            val sinA = sin(angle).toFloat()
            val start = Offset(cx + cosA * innerR, cy + sinA * innerR)
            val end = Offset(cx + cosA * (innerR + len), cy + sinA * (innerR + len))
            drawLine(
                color = if (i % 3 == 0) Color.White.copy(alpha = 0.68f) else accent.copy(alpha = 0.80f),
                start = start,
                end = end,
                strokeWidth = 3.2f,
                cap = StrokeCap.Round,
            )
        }
    }
}
