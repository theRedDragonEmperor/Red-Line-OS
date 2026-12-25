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
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalParking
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.redline.os.core.model.CompletedRideBanner
import com.redline.os.core.ui.theme.GlassTopReflection
import com.redline.os.core.ui.theme.LocalRedLineBrushes
import com.redline.os.core.ui.theme.LocalRedLineColors
import com.redline.os.core.ui.theme.redLineGlassChip
import com.redline.os.core.ui.theme.redLineInsetCard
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
    val isSpark: Boolean,
)

private val QUICK_RIDE_TAGS = listOf("Commute", "Tour", "Twisties", "Night Ride")

/**
 * Redesigned Liquid Glass Ride Complete Trophy Popup:
 * - Deeper frosted backdrop so satellite/taskbar never bleeds through
 * - Checkered flag bar cleanly clipped INSIDE the 26.dp rounded glass card corners
 * - Achievement insight badge (Long Haul / Mountain Goat / Night Rider / Highway Cruiser / etc.)
 * - Uniform 74.dp height across ALL 5 stat tiles (Distance, Duration, Max Spd, Avg Spd, Climb — no Peak Lean!)
 * - Glowing mini Route Silhouette preview when GPS coordinates exist
 * - Smart Arrival "Save Parking Pin" 1-tap prompt + quick ride tag chips
 * - 15s auto-dismiss countdown strip (pauses when rider taps card)
 */
@Composable
fun RideCompleteOverlay(
    banner: CompletedRideBanner,
    onShareCard: () -> Unit,
    onShareGpx: () -> Unit,
    onSaveParkingPin: () -> Unit = {},
    onRenameRide: (String) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val c = LocalRedLineColors.current
    val brushes = LocalRedLineBrushes.current

    val burstProgress = remember(banner.completedAtMs) { Animatable(0f) }
    val countProgress = remember(banner.completedAtMs) { Animatable(0f) }
    val trophyScale = remember(banner.completedAtMs) { Animatable(0.35f) }
    var timerPaused by remember(banner.completedAtMs) { mutableStateOf(false) }
    val remainingFrac = remember(banner.completedAtMs) { Animatable(1f) }

    val particles = remember(banner.completedAtMs) {
        val rng = Random(banner.completedAtMs)
        List(40) { idx ->
            val deg = -165f + (rng.nextFloat() * 150f)
            ConfettiParticle(
                angleRad = Math.toRadians(deg.toDouble()).toFloat(),
                speedPx = 220f + rng.nextFloat() * 360f,
                sizeDp = 5f + rng.nextFloat() * 7f,
                spinDeg = (rng.nextFloat() - 0.5f) * 720f,
                colorIndex = idx % 5,
                isSpark = idx % 3 == 0,
            )
        }
    }
    val palette = remember(c.accent, c.success) {
        listOf(c.accent, c.success, Color(0xFFF59E0B), Color(0xFF38BDF8), Color.White)
    }

    val glowTransition = rememberInfiniteTransition(label = "rideCompleteGlow")
    val glowPulse by glowTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "rideCompletePulse",
    )

    LaunchedEffect(banner.completedAtMs) {
        trophyScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
    }
    LaunchedEffect(banner.completedAtMs) {
        countProgress.animateTo(1f, tween(920, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(banner.completedAtMs) {
        burstProgress.animateTo(1f, tween(2400, easing = LinearEasing))
    }
    LaunchedEffect(banner.completedAtMs, timerPaused) {
        if (timerPaused) return@LaunchedEffect
        val totalMs = 15_000L
        val stepMs = 80L
        var elapsed = ((1f - remainingFrac.value) * totalMs).toLong()
        while (elapsed < totalMs) {
            delay(stepMs)
            elapsed += stepMs
            remainingFrac.snapTo((1f - elapsed.toFloat() / totalMs).coerceIn(0f, 1f))
        }
        onDismiss()
    }

    val timestampLabel = remember(banner.completedAtMs) {
        SimpleDateFormat("EEE, dd MMM • h:mm a", Locale.US).format(Date(banner.completedAtMs))
    }
    val achievementBadge = remember(banner) {
        RideInsightHelper.badgeForRide(
            distanceKm = banner.distanceKm,
            avgSpeedKmh = banner.avgSpeedKmh,
            maxSpeedKmh = banner.maxSpeedKmh,
            elevationGainM = banner.elevationGainM,
            completedAtMs = banner.completedAtMs,
        )
    }
    val dispDist = banner.distanceKm * countProgress.value
    val dispMax = banner.maxSpeedKmh * countProgress.value
    val dispAvg = banner.avgSpeedKmh * countProgress.value
    val dispClimb = banner.elevationGainM * countProgress.value
    val dispElapsedSec = (banner.elapsedSec * countProgress.value).toLong()
    val elapsedText = remember(dispElapsedSec) {
        val h = dispElapsedSec / 3600L
        val m = (dispElapsedSec % 3600L) / 60L
        val s = dispElapsedSec % 60L
        if (h > 0L) String.format(Locale.US, "%dh %02dm", h, m)
        else String.format(Locale.US, "%d:%02d", m, s)
    }
    val cardShape = RoundedCornerShape(26.dp)
    val deepScrimAlpha = 0.84f + (0.04f * brushes.daylightProgress)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bgCockpit.copy(alpha = deepScrimAlpha))
            .background(brushes.ambientBackdrop)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.Center,
    ) {
        // Confetti burst layer
        if (burstProgress.value < 0.99f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val origin = Offset(size.width / 2f, size.height * 0.25f)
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
                            drawRect(color = col, topLeft = Offset(x - sz * 0.7f, y - sz * 0.35f), size = Size(sz * 1.4f, sz * 0.7f))
                        }
                    }
                }
            }
        }

        // Main Liquid Glass Celebration Card (clipped BEFORE drawing top checkered bar!)
        Column(
            modifier = Modifier
                .width(580.dp)
                .clip(cardShape)
                .background(brushes.cardFill)
                .border(
                    width = 1.6.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.70f),
                            c.success.copy(alpha = glowPulse),
                            c.accent.copy(alpha = glowPulse * 0.85f),
                        ),
                    ),
                    shape = cardShape,
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { timerPaused = true },
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Cleanly clipped Checkered Flag Header Strip inside rounded corners
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(11.dp)
                    .background(Color(0xFF0A0D14)),
            ) {
                val cell = size.height / 2f
                val cols = (size.width / cell).toInt() + 1
                for (row in 0..1) {
                    for (col in 0 until cols) {
                        val isLight = (row + col) % 2 == 0
                        drawRect(
                            color = if (isLight) Color.White.copy(alpha = 0.90f) else Color(0xFF0F172A),
                            topLeft = Offset(col * cell, row * cell),
                            size = Size(cell, cell),
                        )
                    }
                }
            }

            GlassTopReflection()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(11.dp),
            ) {
                // Header: Trophy + Title + Achievement Pill + Bike Badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .scale(trophyScale.value)
                            .clip(CircleShape)
                            .background(Brush.radialGradient(listOf(c.success.copy(alpha = 0.34f), c.accent.copy(alpha = 0.14f))))
                            .border(1.5.dp, c.success.copy(alpha = 0.85f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = "Ride Complete", tint = Color(0xFFF59E0B), modifier = Modifier.size(28.dp))
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("RIDE COMPLETE", color = c.success, fontSize = 9.5.sp, fontWeight = FontWeight.Black, letterSpacing = 1.4.sp)
                            Text(
                                achievementBadge,
                                color = Color(0xFFF59E0B),
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.8.sp,
                                modifier = Modifier
                                    .redLineGlassChip(accentColor = Color(0xFFF59E0B))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                        Text(
                            text = banner.routeLabel.ifBlank { banner.title },
                            color = c.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (timerPaused) "$timestampLabel • Paused" else timestampLabel,
                            color = c.textSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }

                    if (!banner.bikeLabel.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .redLineGlassChip()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(Icons.Rounded.TwoWheeler, contentDescription = null, tint = c.accent, modifier = Modifier.size(14.dp))
                            Text(banner.bikeLabel, color = c.textPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                // Equal-height 5-Tile Stats Row (Distance, Duration, Max Spd, Avg Spd, Climb — no Peak Lean!)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CelebrationStatTile("DISTANCE", String.format(Locale.US, "%.1f", dispDist), "km", c.accent, Modifier.weight(1.05f))
                    CelebrationStatTile("DURATION", elapsedText, "time", c.textPrimary, Modifier.weight(1f))
                    CelebrationStatTile("MAX SPD", String.format(Locale.US, "%.0f", dispMax), "km/h", Color(0xFFF59E0B), Modifier.weight(1f))
                    CelebrationStatTile("AVG SPD", String.format(Locale.US, "%.0f", dispAvg), "km/h", Color(0xFF38BDF8), Modifier.weight(1f))
                    CelebrationStatTile("CLIMB", String.format(Locale.US, "+%.0f", dispClimb), "m", c.success, Modifier.weight(1f))
                }

                // Mini Route Silhouette Preview + Quick Tags & Parking Pin Prompt
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (banner.routePoints.size >= 2) {
                        MiniRouteSilhouette(
                            points = banner.routePoints,
                            accent = c.accent,
                            modifier = Modifier.width(126.dp).height(52.dp),
                        )
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            QUICK_RIDE_TAGS.forEach { tag ->
                                val isActive = banner.routeLabel.equals(tag, ignoreCase = true)
                                Text(
                                    tag,
                                    color = if (isActive) Color.White else c.textPrimary,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .redLineGlassChip(active = isActive)
                                        .clickable {
                                            timerPaused = true
                                            onRenameRide(tag)
                                        }
                                        .padding(horizontal = 9.dp, vertical = 4.dp),
                                )
                            }
                        }

                        // Smart Arrival Parking Pin 1-Tap Prompt
                        Row(
                            modifier = Modifier
                                .redLineGlassChip(
                                    active = banner.parkingSaved,
                                    accentColor = if (banner.parkingSaved) c.success else Color(0xFF38BDF8),
                                )
                                .clickable(enabled = !banner.parkingSaved) {
                                    timerPaused = true
                                    onSaveParkingPin()
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                Icons.Rounded.LocalParking,
                                contentDescription = "Save parking pin",
                                tint = if (banner.parkingSaved) Color.White else Color(0xFF38BDF8),
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                if (banner.parkingSaved) "Parking Pin Saved" else "Save Parking Pin Here",
                                color = if (banner.parkingSaved) Color.White else c.textPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                // Action Buttons Row
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = { timerPaused = true; onShareCard() },
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1.15f).height(44.dp),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share Card", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                    Button(
                        onClick = { timerPaused = true; onShareGpx() },
                        colors = ButtonDefaults.buttonColors(containerColor = c.success.copy(alpha = 0.22f)),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .weight(1.15f)
                            .height(44.dp)
                            .border(1.2.dp, c.success.copy(alpha = 0.72f), RoundedCornerShape(999.dp)),
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = c.success, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share .GPX", color = c.success, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = c.surfaceElevated),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(0.8f).height(44.dp),
                    ) {
                        Text("Done", color = c.textPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }

            // 15s Auto-Dismiss Strip
            Box(modifier = Modifier.fillMaxWidth().height(4.dp).background(Color.White.copy(alpha = 0.14f))) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(remainingFrac.value.coerceIn(0f, 1f))
                        .background(if (timerPaused) Color(0xFF94A3B8) else c.success),
                )
            }
        }
    }
}

@Composable
private fun MiniRouteSilhouette(
    points: List<Pair<Double, Double>>,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val path = remember { Path() }
    Box(
        modifier = modifier
            .redLineInsetCard(cornerOverride = 14.dp)
            .padding(6.dp),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            var minLat = Double.MAX_VALUE
            var maxLat = -Double.MAX_VALUE
            var minLng = Double.MAX_VALUE
            var maxLng = -Double.MAX_VALUE
            for ((lat, lng) in points) {
                if (lat < minLat) minLat = lat
                if (lat > maxLat) maxLat = lat
                if (lng < minLng) minLng = lng
                if (lng > maxLng) maxLng = lng
            }
            val latSpan = (maxLat - minLat).coerceAtLeast(0.0001)
            val lngSpan = (maxLng - minLng).coerceAtLeast(0.0001)
            val scale = minOf(size.width / lngSpan.toFloat(), size.height / latSpan.toFloat())
            val offX = (size.width - lngSpan.toFloat() * scale) / 2f
            val offY = (size.height - latSpan.toFloat() * scale) / 2f
            fun map(pt: Pair<Double, Double>): Offset = Offset(
                x = offX + (pt.second - minLng).toFloat() * scale,
                y = size.height - offY - (pt.first - minLat).toFloat() * scale,
            )
            path.reset()
            points.forEachIndexed { idx, pt ->
                val o = map(pt)
                if (idx == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
            }
            drawPath(path, color = accent.copy(alpha = 0.32f), style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(path, color = accent, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawCircle(Color(0xFF34D399), radius = 3.dp.toPx(), center = map(points.first()))
            drawCircle(Color.White, radius = 3.dp.toPx(), center = map(points.last()))
        }
    }
}

@Composable
private fun CelebrationStatTile(
    label: String,
    value: String,
    unit: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val c = LocalRedLineColors.current
    Column(
        modifier = modifier
            .height(74.dp)
            .redLineInsetCard()
            .padding(horizontal = 8.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = c.textSecondary, fontSize = 8.5.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp, maxLines = 1)
        Text(
            text = value,
            color = accent,
            fontSize = 18.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1,
        )
        Text(unit, color = c.textSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}
