package com.redline.os.feature.cockpit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocalParking
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TwoWheeler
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.redline.os.core.model.CompletedRideBanner
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val HORIZON_RIDE_TAGS = listOf("COMMUTE", "TOUR", "TWISTIES", "NIGHT RIDE")

/**
 * Dedicated Horizon Blueprint OS Ride Complete CAD Debrief Screen.
 * Mirrors the technical drafting aesthetic (monospace telemetry matrix,
 * wireframe route plot with crosshairs, corner ticks, zero Liquid Glass styling).
 */
@Composable
fun HorizonRideCompleteOverlay(
    banner: CompletedRideBanner,
    isDaylight: Boolean,
    accentColor: Color,
    onShareCard: () -> Unit,
    onShareGpx: () -> Unit,
    onSaveParkingPin: () -> Unit = {},
    onRenameRide: (String) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val pal = rememberHorizonPalette(isDay = isDaylight)
    val countProgress = remember(banner.completedAtMs) { Animatable(0f) }
    var timerPaused by remember(banner.completedAtMs) { mutableStateOf(false) }
    val remainingFrac = remember(banner.completedAtMs) { Animatable(1f) }

    val pulse = rememberInfiniteTransition(label = "horizonRideEndPulse")
    val statusDotAlpha by pulse.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "horizonStatusDot",
    )

    LaunchedEffect(banner.completedAtMs) {
        countProgress.animateTo(1f, tween(760, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(banner.completedAtMs, timerPaused) {
        if (timerPaused) return@LaunchedEffect
        val totalMs = 15_000L
        val stepMs = 100L
        var elapsed = ((1f - remainingFrac.value) * totalMs).toLong()
        while (elapsed < totalMs) {
            delay(stepMs)
            elapsed += stepMs
            remainingFrac.snapTo((1f - elapsed.toFloat() / totalMs).coerceIn(0f, 1f))
        }
        onDismiss()
    }

    val timestampLabel = remember(banner.completedAtMs) {
        SimpleDateFormat("dd MMM • HH:mm", Locale.US).format(Date(banner.completedAtMs)).uppercase(Locale.US)
    }
    val achievementBadge = remember(banner) {
        RideInsightHelper.badgeForRide(
            distanceKm = banner.distanceKm,
            avgSpeedKmh = banner.avgSpeedKmh,
            maxSpeedKmh = banner.maxSpeedKmh,
            elevationGainM = banner.elevationGainM,
            completedAtMs = banner.completedAtMs,
        ).uppercase(Locale.US)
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
        else String.format(Locale.US, "%02d:%02d", m, s)
    }
    val paceLabel = remember(banner.distanceKm, banner.elapsedSec) {
        if (banner.distanceKm < 0.2 || banner.elapsedSec <= 10L) "--"
        else {
            val secPerKm = (banner.elapsedSec / banner.distanceKm).toLong().coerceIn(1L, 99 * 60L)
            String.format(Locale.US, "%d:%02d/KM", secPerKm / 60L, secPerKm % 60L)
        }
    }
    val secsLeft = ((remainingFrac.value * 15f).toInt()).coerceIn(0, 15)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.bg.copy(alpha = if (pal.isDay) 0.90f else 0.88f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.Center,
    ) {
        // Drafting Card Container
        Box(
            modifier = Modifier
                .widthIn(min = 520.dp, max = 660.dp)
                .fillMaxWidth(0.84f)
                .clip(RoundedCornerShape(10.dp))
                .background(pal.panel)
                .border(1.2.dp, pal.line.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { timerPaused = true },
                ),
        ) {
            // Subtle CAD corner registration ticks
            Canvas(modifier = Modifier.matchParentSize()) {
                val len = 14.dp.toPx()
                val stroke = 2.dp.toPx()
                val c = accentColor.copy(alpha = 0.85f)
                val pad = 4.dp.toPx()
                // Top-left
                drawLine(c, Offset(pad, pad), Offset(pad + len, pad), stroke)
                drawLine(c, Offset(pad, pad), Offset(pad, pad + len), stroke)
                // Top-right
                drawLine(c, Offset(size.width - pad, pad), Offset(size.width - pad - len, pad), stroke)
                drawLine(c, Offset(size.width - pad, pad), Offset(size.width - pad, pad + len), stroke)
                // Bottom-left
                drawLine(c, Offset(pad, size.height - pad), Offset(pad + len, size.height - pad), stroke)
                drawLine(c, Offset(pad, size.height - pad), Offset(pad, size.height - pad - len), stroke)
                // Bottom-right
                drawLine(c, Offset(size.width - pad, size.height - pad), Offset(size.width - pad - len, size.height - pad), stroke)
                drawLine(c, Offset(size.width - pad, size.height - pad), Offset(size.width - pad, size.height - pad - len), stroke)
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                // Header Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(pal.disc)
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(pal.ok.copy(alpha = statusDotAlpha), CircleShape),
                    )
                    Text(
                        text = "HORIZON OS // RIDE COMPLETE",
                        color = pal.ok,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.2.sp,
                    )
                    Box(
                        modifier = Modifier
                            .border(1.dp, pal.warn.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            achievementBadge,
                            color = pal.warn,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (!banner.bikeLabel.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.TwoWheeler, contentDescription = null, tint = accentColor, modifier = Modifier.size(13.dp))
                            Text(
                                banner.bikeLabel.uppercase(Locale.US),
                                color = pal.ink.copy(alpha = 0.85f),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Text(
                        text = if (timerPaused) "HOLD" else "${secsLeft}S",
                        color = pal.ink.copy(alpha = 0.55f),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                    )
                }

                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(pal.lineSoft))

                // Main Split Body: Telemetry Matrix (Left) + Wireframe Route Trace (Right)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(0.60f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = (banner.routeLabel.ifBlank { banner.title }).uppercase(Locale.US),
                                color = pal.ink,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = timestampLabel,
                                color = pal.ink.copy(alpha = 0.56f),
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 0.8.sp,
                            )
                        }

                        // Hero Distance + 2x2 Matrix
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(pal.disc)
                                .border(1.dp, pal.lineSoft, RoundedCornerShape(6.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                "DISTANCE",
                                color = pal.ink.copy(alpha = 0.55f),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 1.sp,
                            )
                            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = String.format(Locale.US, "%.1f", dispDist),
                                    color = accentColor,
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.Monospace,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                )
                                Text(
                                    "KM",
                                    color = pal.ink.copy(alpha = 0.65f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.padding(bottom = 4.dp),
                                )
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HorizonDebriefCell("TIME", elapsedText, "", pal.ink, pal, Modifier.weight(1f))
                            HorizonDebriefCell("MAX SPD", String.format(Locale.US, "%.0f", dispMax), "KM/H", pal.warn, pal, Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HorizonDebriefCell("AVG SPD", String.format(Locale.US, "%.0f", dispAvg), "KM/H", accentColor, pal, Modifier.weight(1f))
                            HorizonDebriefCell("CLIMB", String.format(Locale.US, "+%.0f", dispClimb), "M", pal.ok, pal, Modifier.weight(1f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("PACE // $paceLabel", color = pal.ink.copy(alpha = 0.62f), fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                            Text("PTS // ${banner.routePoints.size}", color = pal.ink.copy(alpha = 0.62f), fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Right CAD Route Plot + Speed Tempo Trace
                    Column(modifier = Modifier.weight(0.40f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HorizonRouteWireframeBox(
                            points = banner.routePoints,
                            accentColor = accentColor,
                            pal = pal,
                            modifier = Modifier.fillMaxWidth().height(102.dp),
                        )

                        if (banner.speedSamples.size >= 2) {
                            RideSpeedSparkline(
                                samples = banner.speedSamples,
                                lineColor = pal.warn,
                                labelColor = pal.ink.copy(alpha = 0.62f),
                                isMono = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(pal.disc)
                                    .border(1.dp, pal.lineSoft, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                            )
                        }

                        // Parking Pin Wire Button
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (banner.parkingSaved) pal.ok.copy(alpha = 0.16f) else pal.disc)
                                .border(1.dp, if (banner.parkingSaved) pal.ok else pal.lineSoft, RoundedCornerShape(6.dp))
                                .clickable(enabled = !banner.parkingSaved) {
                                    timerPaused = true
                                    onSaveParkingPin()
                                }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                if (banner.parkingSaved) Icons.Rounded.Check else Icons.Rounded.LocalParking,
                                contentDescription = null,
                                tint = if (banner.parkingSaved) pal.ok else accentColor,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = if (banner.parkingSaved) "PARK PIN SAVED" else "SAVE PARK PIN",
                                color = if (banner.parkingSaved) pal.ok else pal.ink,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                            )
                        }
                    }
                }

                // Quick Tag Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "TAG:",
                        color = pal.ink.copy(alpha = 0.5f),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                    )
                    HORIZON_RIDE_TAGS.forEach { tag ->
                        val active = banner.routeLabel.equals(tag, ignoreCase = true)
                        Text(
                            text = tag,
                            color = if (active) accentColor else pal.ink.copy(alpha = 0.8f),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (active) accentColor.copy(alpha = 0.14f) else pal.disc)
                                .border(1.dp, if (active) accentColor else pal.lineSoft, RoundedCornerShape(4.dp))
                                .clickable {
                                    timerPaused = true
                                    onRenameRide(tag.lowercase(Locale.US).replaceFirstChar { it.uppercaseChar() })
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(pal.lineSoft))

                // Action Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1.1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(accentColor.copy(alpha = 0.20f))
                            .border(1.2.dp, accentColor, RoundedCornerShape(6.dp))
                            .clickable { timerPaused = true; onShareCard() },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, tint = accentColor, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("SHARE CARD", color = pal.ink, fontSize = 10.5.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                    }
                    Row(
                        modifier = Modifier
                            .weight(1.1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(pal.ok.copy(alpha = 0.14f))
                            .border(1.2.dp, pal.ok.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                            .clickable { timerPaused = true; onShareGpx() },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Text("EXPORT .GPX", color = pal.ok, fontSize = 10.5.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                    }
                    Row(
                        modifier = Modifier
                            .weight(0.75f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(pal.disc)
                            .border(1.dp, pal.lineSoft, RoundedCornerShape(6.dp))
                            .clickable(onClick = onDismiss),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Text("DONE", color = pal.ink, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }
                }

                // Bottom Hairline Countdown
                Box(modifier = Modifier.fillMaxWidth().height(3.dp).background(pal.lineDim)) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(remainingFrac.value.coerceIn(0f, 1f))
                            .background(if (timerPaused) pal.ink.copy(alpha = 0.4f) else accentColor),
                    )
                }
            }
        }
    }
}

@Composable
private fun HorizonDebriefCell(
    label: String,
    value: String,
    unit: String,
    accent: Color,
    pal: HorizonPalette,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(pal.disc)
            .border(1.dp, pal.lineSoft, RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, color = pal.ink.copy(alpha = 0.52f), fontSize = 8.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, letterSpacing = 0.8.sp)
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                value,
                color = accent,
                fontSize = 16.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
            )
            if (unit.isNotEmpty()) {
                Text(unit, color = pal.ink.copy(alpha = 0.5f), fontSize = 8.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(bottom = 2.dp))
            }
        }
    }
}

@Composable
private fun HorizonRouteWireframeBox(
    points: List<Pair<Double, Double>>,
    accentColor: Color,
    pal: HorizonPalette,
    modifier: Modifier = Modifier,
) {
    val path = remember { Path() }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(pal.disc)
            .border(1.dp, pal.lineSoft, RoundedCornerShape(6.dp))
            .padding(10.dp),
    ) {
        Text(
            "ROUTE TRACE",
            color = pal.ink.copy(alpha = 0.48f),
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.align(Alignment.TopStart),
        )
        Canvas(modifier = Modifier.fillMaxSize().padding(top = 12.dp)) {
            val grid = pal.lineDim
            val dash = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))
            // CAD crosshairs
            drawLine(grid, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), 1f, pathEffect = dash)
            drawLine(grid, Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), 1f, pathEffect = dash)
            if (points.size < 2) {
                // Minimal concentric radar ring fallback
                drawCircle(grid, radius = size.minDimension * 0.34f, style = Stroke(1.2f, pathEffect = dash))
                drawCircle(accentColor, radius = 4.dp.toPx(), center = center)
                return@Canvas
            }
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
            val padPx = 8.dp.toPx()
            val scale = minOf((size.width - padPx * 2) / lngSpan.toFloat(), (size.height - padPx * 2) / latSpan.toFloat())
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
            drawPath(path, accentColor.copy(alpha = 0.28f), style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(path, accentColor, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            val startO = map(points.first())
            val endO = map(points.last())
            drawCircle(pal.ok, radius = 4.dp.toPx(), center = startO)
            drawRect(color = accentColor, topLeft = Offset(endO.x - 4.dp.toPx(), endO.y - 4.dp.toPx()), size = Size(8.dp.toPx(), 8.dp.toPx()))
        }
    }
}
