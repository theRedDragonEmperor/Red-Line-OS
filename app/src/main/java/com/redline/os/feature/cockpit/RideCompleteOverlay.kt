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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.redline.os.core.model.CompletedRideBanner
import com.redline.os.core.ui.theme.LocalRedLineBrushes
import com.redline.os.core.ui.theme.LocalRedLineColors
import com.redline.os.core.ui.theme.LocalRedLineUiTokens
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class ConfettiParticle(
    val angleRad: Float,
    val speedPx: Float,
    val sizeDp: Float,
    val spinDeg: Float,
    val colorIndex: Int,
    val isSpark: Boolean
)

/**
 * Full-screen celebratory Ride Complete Popup with:
 * - Animated checkered flag header + trophy emblem + glowing border
 * - Confetti / spark burst on open
 * - Smooth counting-up telemetry tiles (distance, time, max/avg speed, peak lean)
 * - Route label, timestamp & active bike plate badge
 * - 15s auto-dismiss countdown bar (pauses if rider taps the card)
 * - 1-tap Share Card, Share .GPX & Done buttons
 */
@Composable
fun RideCompleteOverlay(
    banner: CompletedRideBanner,
    onShareCard: () -> Unit,
    onShareGpx: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalRedLineColors.current

    // 1. Confetti burst progress (0f -> 1f over 2.6s)
    val burstProgress = remember(banner.completedAtMs) { Animatable(0f) }
    // 2. Count-up animation for telemetry stats (0f -> 1f over 950ms)
    val countProgress = remember(banner.completedAtMs) { Animatable(0f) }
    // 3. Trophy bounce scale
    val trophyScale = remember(banner.completedAtMs) { Animatable(0.35f) }
    // 4. Auto-dismiss countdown (15s, pauses when rider taps card to inspect stats)
    var timerPaused by remember(banner.completedAtMs) { mutableStateOf(false) }
    val remainingFrac = remember(banner.completedAtMs) { Animatable(1f) }

    val particles = remember(banner.completedAtMs) {
        val rng = Random(banner.completedAtMs)
        List(44) { idx ->
            val deg = -165f + (rng.nextFloat() * 150f) // upward fan burst
            ConfettiParticle(
                angleRad = Math.toRadians(deg.toDouble()).toFloat(),
                speedPx = 220f + rng.nextFloat() * 440f,
                sizeDp = 4.5f + rng.nextFloat() * 5.5f,
                spinDeg = (rng.nextFloat() - 0.5f) * 720f,
                colorIndex = idx % 5,
                isSpark = idx % 3 == 0
            )
        }
    }
    val palette = remember(c.accent, c.success) {
        listOf(c.accent, c.success, Color(0xFFF59E0B), Color.White, Color(0xFF38BDF8))
    }

    // Subtle pulsing border glow
    val glowPulse by rememberInfiniteTransition(label = "rideDoneGlow").animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowAlpha"
    )

    LaunchedEffect(banner.completedAtMs) {
        trophyScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
        )
    }
    LaunchedEffect(banner.completedAtMs) {
        burstProgress.animateTo(1f, animationSpec = tween(durationMillis = 2600, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(banner.completedAtMs) {
        countProgress.animateTo(1f, animationSpec = tween(durationMillis = 950, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(banner.completedAtMs, timerPaused) {
        if (timerPaused) return@LaunchedEffect
        val totalMs = 15_000L
        val leftMs = (remainingFrac.value * totalMs).toLong().coerceAtLeast(0L)
        if (leftMs <= 0L) {
            onDismiss()
            return@LaunchedEffect
        }
        remainingFrac.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = leftMs.toInt(), easing = LinearEasing)
        )
        delay(80L)
        if (!timerPaused) onDismiss()
    }

    val timestampLabel = remember(banner.completedAtMs) {
        SimpleDateFormat("EEE, dd MMM • h:mm a", Locale.US).format(Date(banner.completedAtMs))
    }

    val dispDist = banner.distanceKm * countProgress.value
    val dispMax = banner.maxSpeedKmh * countProgress.value
    val dispAvg = banner.avgSpeedKmh * countProgress.value
    val dispLean = banner.peakLeanDeg * countProgress.value
    val dispElapsedSec = (banner.elapsedSec * countProgress.value).toLong()
    val elapsedText = remember(dispElapsedSec) {
        val h = dispElapsedSec / 3600L
        val m = (dispElapsedSec % 3600L) / 60L
        val s = dispElapsedSec % 60L
        if (h > 0L) String.format(Locale.US, "%dh %02dm", h, m)
        else String.format(Locale.US, "%d:%02d", m, s)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        // Confetti & spark burst layer behind/around the card
        if (burstProgress.value < 0.99f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val origin = Offset(size.width / 2f, size.height * 0.28f)
                val t = burstProgress.value
                val alpha = (1f - (t * t)).coerceIn(0f, 1f)
                val gravity = 520f * t * t
                for (p in particles) {
                    val dist = p.speedPx * t * (1f - t * 0.25f)
                    val x = origin.x + cos(p.angleRad) * dist
                    val y = origin.y + sin(p.angleRad) * dist + gravity
                    val col = palette[p.colorIndex].copy(alpha = alpha)
                    val sz = p.sizeDp.dp.toPx()
                    if (p.isSpark) {
                        drawCircle(color = col, radius = sz * 0.52f, center = Offset(x, y))
                    } else {
                        rotate(degrees = p.spinDeg * t, pivot = Offset(x, y)) {
                            drawRect(
                                color = col,
                                topLeft = Offset(x - sz * 0.7f, y - sz * 0.35f),
                                size = Size(sz * 1.4f, sz * 0.7f)
                            )
                        }
                    }
                }
            }
        }

        // Main Celebration Popup Card (adapts to Liquid Glass / Tactical Carbon / Neon Cyber)
        val ui = LocalRedLineUiTokens.current
        val brushes = LocalRedLineBrushes.current
        Column(
            modifier = Modifier
                .width(560.dp)
                .clip(RoundedCornerShape(ui.overlayCorner))
                .background(brushes.cardFill)
                .border(
                    width = 1.8.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            c.success.copy(alpha = glowPulse),
                            c.accent.copy(alpha = glowPulse * 0.9f),
                            c.success.copy(alpha = glowPulse * 0.8f)
                        )
                    ),
                    shape = RoundedCornerShape(ui.overlayCorner)
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { timerPaused = true }
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Animated Checkered Flag Racing Header Strip
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .background(Color(0xFF0A0A0D))
            ) {
                val cell = size.height / 2f
                val cols = (size.width / cell).toInt() + 1
                for (row in 0..1) {
                    for (col in 0 until cols) {
                        val isLight = (row + col) % 2 == 0
                        drawRect(
                            color = if (isLight) Color.White.copy(alpha = 0.88f) else Color(0xFF111318),
                            topLeft = Offset(col * cell, row * cell),
                            size = Size(cell, cell)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Trophy Emblem + Congrats Title + Bike Badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .scale(trophyScale.value)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        c.success.copy(alpha = 0.34f),
                                        c.accent.copy(alpha = 0.14f)
                                    )
                                )
                            )
                            .border(1.5.dp, c.success.copy(alpha = 0.85f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = "Ride Complete",
                            tint = Color(0xFFF59E0B),
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "CHECKERED FLAG • RIDE COMPLETE",
                            color = c.success,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.4.sp
                        )
                        Text(
                            text = banner.routeLabel.ifBlank { banner.title },
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (timerPaused) "$timestampLabel • Timer paused" else timestampLabel,
                            color = c.textSecondary,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    if (!banner.bikeLabel.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(c.surfaceElevated)
                                .border(1.dp, c.borderHairline, RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TwoWheeler,
                                contentDescription = null,
                                tint = c.accent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = banner.bikeLabel,
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // 5-Tile Counting-Up Telemetry Stats Grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CelebrationStatTile(
                        label = "DISTANCE",
                        value = String.format(Locale.US, "%.1f", dispDist),
                        unit = "km",
                        accent = c.accent,
                        modifier = Modifier.weight(1.1f)
                    )
                    CelebrationStatTile(
                        label = "DURATION",
                        value = elapsedText,
                        unit = "",
                        accent = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    CelebrationStatTile(
                        label = "MAX SPD",
                        value = String.format(Locale.US, "%.0f", dispMax),
                        unit = "km/h",
                        accent = Color(0xFFF59E0B),
                        modifier = Modifier.weight(1f)
                    )
                    CelebrationStatTile(
                        label = "AVG SPD",
                        value = String.format(Locale.US, "%.0f", dispAvg),
                        unit = "km/h",
                        accent = Color(0xFF38BDF8),
                        modifier = Modifier.weight(1f)
                    )
                    CelebrationStatTile(
                        label = "PEAK LEAN",
                        value = String.format(Locale.US, "%.0f°", dispLean),
                        unit = "",
                        accent = c.success,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Speed & Lean Telemetry Debrief Graph (shown when ride has samples)
                if (banner.speedSamples.size >= 2 || banner.leanSamples.size >= 2) {
                    RideTelemetryGraph(
                        speedSamples = banner.speedSamples,
                        leanSamples = banner.leanSamples,
                        height = 58.dp
                    )
                }

                // Action Row: Share Card | Share .GPX | Done
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            timerPaused = true
                            onShareCard()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1.15f).height(44.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share Card", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                    Button(
                        onClick = {
                            timerPaused = true
                            onShareGpx()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = c.success.copy(alpha = 0.2f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1.15f)
                            .height(44.dp)
                            .border(1.dp, c.success.copy(alpha = 0.72f), RoundedCornerShape(12.dp))
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = c.success, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share .GPX", color = c.success, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = c.surfaceElevated),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(0.8f).height(44.dp)
                    ) {
                        Text("Done", color = c.textPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }

            // 15s Auto-Dismiss Countdown Progress Strip (pauses on tap)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(Color(0xFF181A20))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(remainingFrac.value.coerceIn(0f, 1f))
                        .background(if (timerPaused) Color(0xFF71717A) else c.success)
                )
            }
        }
    }
}

@Composable
private fun CelebrationStatTile(
    label: String,
    value: String,
    unit: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val c = LocalRedLineColors.current
    val ui = LocalRedLineUiTokens.current
    val brushes = LocalRedLineBrushes.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(ui.controlCorner))
            .background(brushes.controlFill)
            .border(ui.borderWidth, brushes.controlRim, RoundedCornerShape(ui.controlCorner))
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            color = c.textSecondary,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.8.sp,
            maxLines = 1
        )
        Text(
            text = value,
            color = accent,
            fontSize = 18.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1
        )
        if (unit.isNotEmpty()) {
            Text(
                text = unit,
                color = c.textSecondary,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}
