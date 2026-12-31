package com.redline.os.feature.navigation

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * 1. Next-Turn Edge Sweep:
 * Directional left/right glow + 3 sequential animated chevrons along the corresponding map edge
 * whenever a turn is within 120m. Completely unmounted when riding straight (zero idle cost).
 */
@Composable
internal fun MapNextTurnEdgeSweep(
    turnDirectionText: String,
    turnDistMeters: Int?,
    accentColor: Color,
    isHorizonStyle: Boolean,
    modifier: Modifier = Modifier,
) {
    if (turnDistMeters == null || turnDistMeters !in 1..120) return
    val low = turnDirectionText.lowercase(Locale.US)
    val isLeft = "left" in low || "u-turn" in low || "uturn" in low
    val isRight = "right" in low
    if (!isLeft && !isRight) return

    val urgency = (1f - (turnDistMeters / 120f)).coerceIn(0.15f, 1f)
    val glowColor = if (turnDistMeters <= 50) Color(0xFFF59E0B) else accentColor
    val inf = rememberInfiniteTransition(label = "nextTurnEdgeSweep")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (turnDistMeters <= 50) 560 else 820, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "turnSweepPhase",
    )
    val chevPath = remember { Path() }

    Canvas(modifier = modifier.fillMaxSize()) {
        val edgeWidth = (56.dp + (28.dp * urgency)).toPx()
        val cy = size.height * 0.50f
        val startX = if (isLeft) 0f else size.width
        val endX = if (isLeft) edgeWidth else size.width - edgeWidth

        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(glowColor.copy(alpha = 0.24f * urgency), Color.Transparent),
                startX = startX,
                endX = endX,
            ),
            topLeft = Offset(if (isLeft) 0f else size.width - edgeWidth, 0f),
            size = androidx.compose.ui.geometry.Size(edgeWidth, size.height),
        )

        val stepW = 14.dp.toPx()
        val halfH = 18.dp.toPx()
        val strokeW = (if (isHorizonStyle) 2.2.dp else 3.2.dp).toPx()
        val dir = if (isLeft) -1f else 1f
        val baseCx = if (isLeft) 38.dp.toPx() else size.width - 38.dp.toPx()

        for (i in 0..2) {
            val wave = ((phase + (i * 0.33f)) % 1f)
            val a = ((1f - wave) * urgency * 0.92f).coerceIn(0.08f, 0.92f)
            val x = baseCx + (dir * (i - 1) * stepW) + (dir * wave * 8.dp.toPx())
            chevPath.reset()
            chevPath.moveTo(x - (dir * 7.dp.toPx()), cy - halfH)
            chevPath.lineTo(x + (dir * 7.dp.toPx()), cy)
            chevPath.lineTo(x - (dir * 7.dp.toPx()), cy + halfH)
            drawPath(
                path = chevPath,
                color = glowColor.copy(alpha = a),
                style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

private data class RainDrop(val xFrac: Float, val yOffset: Float, val speed: Float, val lenDp: Float, val alpha: Float)

/**
 * 2. Live Rain / Storm Streaks Atmosphere:
 * Lightweight animated diagonal droplets across the map viewport when live weather reports rain/storm.
 * Completely unmounted during dry weather (zero idle CPU/GPU cost).
 */
@Composable
internal fun MapRainAtmosphereOverlay(
    isRaining: Boolean,
    isStorm: Boolean,
    isDaylight: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!isRaining) return
    val drops = remember(isStorm) {
        val rng = Random(if (isStorm) 77 else 42)
        val count = if (isStorm) 28 else 18
        List(count) {
            RainDrop(
                xFrac = rng.nextFloat(),
                yOffset = rng.nextFloat(),
                speed = 0.7f + rng.nextFloat() * 0.9f,
                lenDp = 12f + rng.nextFloat() * (if (isStorm) 16f else 10f),
                alpha = 0.16f + rng.nextFloat() * (if (isStorm) 0.24f else 0.16f),
            )
        }
    }
    var tick by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isRaining, isStorm) {
        val step = if (isStorm) 0.065f else 0.045f
        while (true) {
            tick = (tick + step) % 100f
            delay(55L) // calm ~18 FPS keeps phone cool while streaks feel crisp
        }
    }
    val tint = when {
        isStorm && isDaylight -> Color(0xFF1E3A5F)
        isStorm -> Color(0xFF93C5FD)
        isDaylight -> Color(0xFF334155)
        else -> Color(0xFFCBD5E1)
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val skew = if (isStorm) -0.28f else -0.18f
        val strokeW = (if (isStorm) 1.5.dp else 1.1.dp).toPx()
        for (d in drops) {
            val yFrac = (d.yOffset + tick * d.speed) % 1.15f - 0.10f
            val x = (d.xFrac * w) + (yFrac * h * skew * 0.25f)
            val y = yFrac * h
            val len = d.lenDp.dp.toPx()
            drawLine(
                color = tint.copy(alpha = d.alpha),
                start = Offset(x, y),
                end = Offset(x + len * skew, y + len),
                strokeWidth = strokeW,
                cap = StrokeCap.Round,
            )
        }
    }
}

/**
 * 3. Scrolling Horizon Compass Tape:
 * Smooth N · NE · E · SE · S · SW · W · NW heading bar synced live to bike bearing.
 * Reads animated bearing strictly inside Draw phase to avoid Compose recompositions.
 */
@Composable
internal fun MapHorizonCompassTape(
    bearingDeg: Float,
    accentColor: Color,
    isHorizonStyle: Boolean,
    isDaylight: Boolean,
    modifier: Modifier = Modifier,
) {
    val normTarget = ((bearingDeg % 360f) + 360f) % 360f
    // Shortest-path unwrapped angle avoids 359° -> 0° spin-around glitches
    val unwrapped = remember { mutableFloatStateOf(normTarget) }
    val curMod = ((unwrapped.floatValue % 360f) + 360f) % 360f
    var delta = normTarget - curMod
    if (delta > 180f) delta -= 360f
    if (delta < -180f) delta += 360f
    if (abs(delta) > 0.4f) unwrapped.floatValue += delta

    val smoothHeading = animateFloatAsState(
        targetValue = unwrapped.floatValue,
        animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow),
        label = "horizonCompassTapeHeading",
    )

    val textMeasurer = rememberTextMeasurer()
    val ink = if (isDaylight) Color(0xFF0F1E2E) else Color(0xFFF3F7FC)
    val bg = when {
        isHorizonStyle && isDaylight -> Color(0xE8F5F9FD)
        isHorizonStyle -> Color(0xDC0E161F)
        isDaylight -> Color(0xCCF7FAFF)
        else -> Color(0xBF0B1220)
    }
    val borderCol = if (isHorizonStyle) ink.copy(alpha = if (isDaylight) 0.48f else 0.56f) else ink.copy(alpha = 0.22f)
    val shape = RoundedCornerShape(if (isHorizonStyle) 6.dp else 999.dp)
    val labelStyle = remember(ink, isHorizonStyle) {
        TextStyle(
            color = ink.copy(alpha = 0.88f),
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Black,
            fontFamily = if (isHorizonStyle) FontFamily.Monospace else FontFamily.Default,
        )
    }
    val degText = remember(normTarget.roundToInt()) { String.format(Locale.US, "%03d°", normTarget.roundToInt() % 360) }
    val cardinals = remember(textMeasurer, labelStyle) {
        mapOf(
            0 to "N", 45 to "NE", 90 to "E", 135 to "SE",
            180 to "S", 225 to "SW", 270 to "W", 315 to "NW",
        ).mapValues { (_, lbl) -> textMeasurer.measure(lbl, style = labelStyle) }
    }

    Row(
        modifier = modifier
            .height(26.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, borderCol, shape)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(modifier = Modifier.width(142.dp).height(22.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val centerDeg = ((smoothHeading.value % 360f) + 360f) % 360f
                val cx = size.width * 0.5f
                val pxPerDeg = size.width / 110f // ~110° FOV visible on tape

                // Lubber marker at exact center
                val lubber = Path().apply {
                    moveTo(cx, 0f)
                    lineTo(cx - 3.dp.toPx(), 4.5.dp.toPx())
                    lineTo(cx + 3.dp.toPx(), 4.5.dp.toPx())
                    close()
                }
                drawPath(lubber, color = accentColor)

                var d = -60
                while (d <= 60) {
                    val absDeg = ((((centerDeg + d).toInt() / 15) * 15) + 360) % 360
                    var diff = absDeg - centerDeg
                    if (diff > 180f) diff -= 360f
                    if (diff < -180f) diff += 360f
                    val x = cx + diff * pxPerDeg
                    if (x in 4f..(size.width - 4f)) {
                        val layout = cardinals[absDeg]
                        val edgeFade = (1f - (abs(x - cx) / cx).coerceIn(0f, 1f)).coerceIn(0.18f, 1f)
                        if (layout != null) {
                            drawText(
                                textLayoutResult = layout,
                                color = if (absDeg == 0) Color(0xFFEF4444).copy(alpha = edgeFade) else ink.copy(alpha = 0.90f * edgeFade),
                                topLeft = Offset(x - layout.size.width / 2f, size.height - layout.size.height),
                            )
                        } else {
                            drawLine(
                                color = ink.copy(alpha = 0.34f * edgeFade),
                                start = Offset(x, size.height - 5.dp.toPx()),
                                end = Offset(x, size.height - 1.dp.toPx()),
                                strokeWidth = 1.dp.toPx(),
                            )
                        }
                    }
                    d += 15
                }
            }
        }
        Box(modifier = Modifier.width(1.dp).height(14.dp).background(borderCol))
        Text(
            text = degText,
            color = accentColor,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Black,
            fontFamily = if (isHorizonStyle) FontFamily.Monospace else FontFamily.Default,
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
    }
}

/**
 * 4. Live Arrival Clock & Traffic Delay Pill:
 * Shows real projected clock arrival time (e.g. 14:32), remaining km & traffic delay delta (+5m).
 * Adapts seamlessly to both Liquid Glass and Horizon Blueprint OS.
 */
@Composable
internal fun MapArrivalEtaPill(
    remainingKm: Double,
    durationMinutes: Int,
    trafficDelayMinutes: Int,
    accentColor: Color,
    isHorizonStyle: Boolean,
    isDaylight: Boolean,
    modifier: Modifier = Modifier,
) {
    val etaMin = durationMinutes.coerceAtLeast(1)
    val arrivalClock = remember(etaMin) {
        val ms = System.currentTimeMillis() + (etaMin * 60_000L)
        SimpleDateFormat("HH:mm", Locale.US).format(Date(ms))
    }
    val ink = if (isDaylight) Color(0xFF0F1E2E) else Color(0xFFF3F7FC)
    val bg = when {
        isHorizonStyle && isDaylight -> Color(0xE8F5F9FD)
        isHorizonStyle -> Color(0xE00E161F)
        isDaylight -> Color(0xDDF7FAFF)
        else -> Color(0xCC0B1220)
    }
    val borderCol = if (isHorizonStyle) ink.copy(alpha = if (isDaylight) 0.48f else 0.56f) else ink.copy(alpha = 0.24f)
    val shape = RoundedCornerShape(if (isHorizonStyle) 6.dp else 999.dp)
    val mono = if (isHorizonStyle) FontFamily.Monospace else FontFamily.Default
    val delayColor = when {
        trafficDelayMinutes >= 10 -> Color(0xFFEF4444)
        trafficDelayMinutes >= 3 -> Color(0xFFF59E0B)
        else -> Color(0xFF10B981)
    }

    Row(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, borderCol, shape)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Icon(Icons.Rounded.Schedule, contentDescription = "Arrival time", tint = accentColor, modifier = Modifier.size(13.dp))
        Text(
            text = arrivalClock,
            color = ink,
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            fontFamily = mono,
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
        Box(modifier = Modifier.width(1.dp).height(11.dp).background(borderCol))
        Icon(Icons.Rounded.Flag, contentDescription = "Remaining", tint = ink.copy(alpha = 0.72f), modifier = Modifier.size(11.dp))
        Text(
            text = String.format(Locale.US, "%.1f km", remainingKm.coerceAtLeast(0.0)),
            color = ink.copy(alpha = 0.90f),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = mono,
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
        if (trafficDelayMinutes >= 3) {
            Text(
                text = "+${trafficDelayMinutes}m",
                color = delayColor,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Black,
                fontFamily = mono,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(delayColor.copy(alpha = 0.16f))
                    .padding(horizontal = 5.dp, vertical = 1.dp),
            )
        } else {
            Box(modifier = Modifier.size(6.dp).background(delayColor, CircleShape))
        }
    }
}
