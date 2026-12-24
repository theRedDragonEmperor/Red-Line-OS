package com.redline.os.feature.cockpit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.redline.os.core.ui.theme.LocalRedLineColors
import com.redline.os.core.ui.theme.LocalRedLineUiTokens
import java.util.Locale
import kotlin.math.abs

private const val MAX_SPARKLINE_POINTS = 64

private data class TelemetryGraphStats(
    val rawMaxSpeed: Float,
    val scaleMaxSpeed: Float,
    val peakLeft: Float,
    val peakRight: Float,
    val drawSpeeds: List<Float>,
    val drawLeans: List<Float>,
)

/**
 * Zero-dependency MotoGP/Strava-style telemetry sparkline graph.
 * Renders Speed curve (gradient area + accent stroke) and Lean Angle curve (cyan/secondary stroke).
 */
@Composable
fun RideTelemetryGraph(
    speedSamples: List<Float>,
    leanSamples: List<Float>,
    modifier: Modifier = Modifier,
    height: Dp = 76.dp,
) {
    val c = LocalRedLineColors.current
    val ui = LocalRedLineUiTokens.current

    val stats = remember(speedSamples, leanSamples) {
        var rawMax = 0f
        for (s in speedSamples) {
            if (s > rawMax) rawMax = s
        }
        var peakL = 0f
        var peakR = 0f
        for (l in leanSamples) {
            if (l < 0f) {
                val a = abs(l)
                if (a > peakL) peakL = a
            } else if (l > peakR) {
                peakR = l
            }
        }
        TelemetryGraphStats(
            rawMaxSpeed = rawMax,
            scaleMaxSpeed = rawMax.coerceAtLeast(20f),
            peakLeft = peakL,
            peakRight = peakR,
            drawSpeeds = downsample(speedSamples),
            drawLeans = downsample(leanSamples),
        )
    }

    val linePath = remember { Path() }
    val fillPath = remember { Path() }
    val leanPath = remember { Path() }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 6f)) }
    val speedFillBrush = remember(c.accent) {
        Brush.verticalGradient(colors = listOf(c.accent.copy(alpha = 0.34f), Color.Transparent))
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ui.controlCorner))
            .background(ui.glassControlBrush(c))
            .border(
                ui.borderWidth,
                if (ui.isGlass) Color.White.copy(alpha = 0.28f) else c.borderHairline,
                RoundedCornerShape(ui.controlCorner),
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "TELEMETRY • SPEED & LEAN",
                color = c.textSecondary,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.9.sp,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = String.format(Locale.US, "MAX %.0f", stats.rawMaxSpeed),
                    color = c.accent,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
                Text(
                    text = String.format(Locale.US, "L %.0f° / R %.0f°", stats.peakLeft, stats.peakRight),
                    color = c.secondaryGlow,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
            }
        }

        if (stats.drawSpeeds.size < 2 && stats.drawLeans.size < 2) {
            Text(
                text = "Record a short ride to view speed & lean curves",
                color = c.textSecondary,
                fontSize = 10.sp,
            )
        } else {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(height),
            ) {
                val w = size.width
                val h = size.height
                val midY = h / 2f

                // Dashed 0° lean reference line
                drawLine(
                    color = Color.White.copy(alpha = 0.14f),
                    start = Offset(0f, midY),
                    end = Offset(w, midY),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dashEffect,
                )

                // Speed curve + gradient fill
                if (stats.drawSpeeds.size >= 2) {
                    val stepX = w / (stats.drawSpeeds.size - 1).coerceAtLeast(1)
                    linePath.reset()
                    fillPath.reset()
                    stats.drawSpeeds.forEachIndexed { idx, spd ->
                        val x = idx * stepX
                        val norm = (spd / stats.scaleMaxSpeed).coerceIn(0f, 1f)
                        val y = h - (norm * (h * 0.88f)) - (h * 0.06f)
                        if (idx == 0) {
                            linePath.moveTo(x, y)
                            fillPath.moveTo(x, h)
                            fillPath.lineTo(x, y)
                        } else {
                            linePath.lineTo(x, y)
                            fillPath.lineTo(x, y)
                        }
                    }
                    fillPath.lineTo(w, h)
                    fillPath.close()

                    drawPath(path = fillPath, brush = speedFillBrush)
                    drawPath(
                        path = linePath,
                        color = c.accent,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }

                // Lean angle curve (centered around midY, +/- 55° scale)
                if (stats.drawLeans.size >= 2) {
                    val stepX = w / (stats.drawLeans.size - 1).coerceAtLeast(1)
                    leanPath.reset()
                    stats.drawLeans.forEachIndexed { idx, lean ->
                        val x = idx * stepX
                        val norm = (lean / 55f).coerceIn(-1f, 1f)
                        val y = midY - (norm * (h * 0.40f))
                        if (idx == 0) leanPath.moveTo(x, y) else leanPath.lineTo(x, y)
                    }
                    drawPath(
                        path = leanPath,
                        color = c.secondaryGlow.copy(alpha = 0.88f),
                        style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
            }
        }
    }
}

private fun downsample(values: List<Float>): List<Float> {
    if (values.size <= MAX_SPARKLINE_POINTS) return values
    val stride = (values.size - 1).toFloat() / (MAX_SPARKLINE_POINTS - 1).toFloat()
    return List(MAX_SPARKLINE_POINTS) { idx ->
        values[(idx * stride).toInt().coerceIn(0, values.lastIndex)]
    }
}
