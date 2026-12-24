package com.redline.os.feature.garage

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.redline.os.core.database.TrackPointEntity
import com.redline.os.core.ui.theme.LocalRedLineColors
import com.redline.os.core.ui.theme.LocalRedLineUiTokens
import com.redline.os.feature.cockpit.RideTelemetryGraph
import java.util.Locale
import kotlin.math.abs

private val RouteSlowGreen = Color(0xFF22C55E)
private val RouteMidAmber = Color(0xFFF59E0B)
private val RouteFastRed = Color(0xFFEF4444)
private val ElevEmerald = Color(0xFF34D399)
private const val MAX_REPLAY_POINTS = 160

private data class DebriefMetrics(
    val replayPoints: List<TrackPointEntity>,
    val speeds: List<Float>,
    val leans: List<Float>,
    val alts: List<Float>,
    val minLat: Double,
    val maxLat: Double,
    val minLng: Double,
    val maxLng: Double,
    val maxSpd: Float,
    val minAlt: Float,
    val peakAlt: Float,
    val totalClimb: Float,
    val totalDescent: Float,
)

private fun computeDebriefMetrics(points: List<TrackPointEntity>): DebriefMetrics {
    val replay = if (points.size <= MAX_REPLAY_POINTS) {
        points
    } else {
        val stride = (points.size - 1).toFloat() / (MAX_REPLAY_POINTS - 1).toFloat()
        List(MAX_REPLAY_POINTS) { i ->
            points[(i * stride).toInt().coerceIn(0, points.lastIndex)]
        }
    }

    val speeds = ArrayList<Float>(replay.size)
    val leans = ArrayList<Float>(replay.size)
    val alts = ArrayList<Float>(replay.size)
    var minLat = Double.MAX_VALUE
    var maxLat = -Double.MAX_VALUE
    var minLng = Double.MAX_VALUE
    var maxLng = -Double.MAX_VALUE
    var maxSpd = 15f
    var minAlt = Float.MAX_VALUE
    var peakAlt = -Float.MAX_VALUE
    var climb = 0f
    var descent = 0f
    var prevAlt = Float.NaN

    for (p in replay) {
        speeds.add(p.speedKmh)
        leans.add(p.leanDeg)
        alts.add(p.altitudeM)
        if (p.lat < minLat) minLat = p.lat
        if (p.lat > maxLat) maxLat = p.lat
        if (p.lng < minLng) minLng = p.lng
        if (p.lng > maxLng) maxLng = p.lng
        if (p.speedKmh > maxSpd) maxSpd = p.speedKmh
        if (p.altitudeM < minAlt) minAlt = p.altitudeM
        if (p.altitudeM > peakAlt) peakAlt = p.altitudeM
        if (!prevAlt.isNaN()) {
            val d = p.altitudeM - prevAlt
            if (d > 1.2f) climb += d else if (d < -1.2f) descent += abs(d)
        }
        prevAlt = p.altitudeM
    }

    return DebriefMetrics(
        replayPoints = replay,
        speeds = speeds,
        leans = leans,
        alts = alts,
        minLat = minLat,
        maxLat = maxLat,
        minLng = minLng,
        maxLng = maxLng,
        maxSpd = maxSpd,
        minAlt = if (minAlt == Float.MAX_VALUE) 0f else minAlt,
        peakAlt = if (peakAlt == -Float.MAX_VALUE) 0f else peakAlt,
        totalClimb = climb,
        totalDescent = descent,
    )
}

/**
 * Full past-ride debrief card inside GarageScreen:
 * 1. Interactive Route Replay Map Preview (speed-heatmap polyline + scrub slider)
 * 2. GPX Elevation Profile Chart (altitude curve + total climb / descent / peak)
 * 3. Speed & Lean Telemetry Sparkline Graph
 */
@Composable
fun RideRouteDebriefCard(
    points: List<TrackPointEntity>,
    modifier: Modifier = Modifier,
) {
    val c = LocalRedLineColors.current
    val ui = LocalRedLineUiTokens.current

    if (points.size < 2) {
        Text(
            text = "Record at least 2 GPS points to unlock route replay & elevation debrief.",
            color = c.textSecondary,
            fontSize = 10.sp,
            modifier = modifier.padding(vertical = 4.dp),
        )
        return
    }

    val metrics = remember(points) { computeDebriefMetrics(points) }
    val replayPts = metrics.replayPoints
    var replayFrac by remember(points) { mutableFloatStateOf(1f) }
    val activeIdx = (replayFrac * replayPts.lastIndex).toInt().coerceIn(0, replayPts.lastIndex)
    val activePt = replayPts[activeIdx]

    val fullPath = remember { Path() }
    val elevLinePath = remember { Path() }
    val elevFillPath = remember { Path() }
    val elevFillBrush = remember {
        Brush.verticalGradient(listOf(ElevEmerald.copy(alpha = 0.35f), Color.Transparent))
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 1. Speed-Heatmap Route Replay Canvas + Scrub Slider
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(ui.controlCorner))
                .background(ui.glassControlBrush(c))
                .border(
                    ui.borderWidth,
                    if (ui.isGlass) Color.White.copy(alpha = 0.28f) else c.borderHairline,
                    RoundedCornerShape(ui.controlCorner),
                )
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "ROUTE REPLAY (HEATMAP)",
                    color = c.textSecondary,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.9.sp,
                )
                Text(
                    String.format(
                        Locale.US,
                        "%.0f km/h • %.0f° • %.0f m",
                        activePt.speedKmh,
                        activePt.leanDeg,
                        activePt.altitudeM,
                    ),
                    color = c.accent,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.30f)),
            ) {
                Canvas(modifier = Modifier.fillMaxWidth().height(104.dp).padding(10.dp)) {
                    val latSpan = (metrics.maxLat - metrics.minLat).coerceAtLeast(0.0001)
                    val lngSpan = (metrics.maxLng - metrics.minLng).coerceAtLeast(0.0001)
                    val scale = minOf(size.width / lngSpan.toFloat(), size.height / latSpan.toFloat())
                    val offsetX = (size.width - (lngSpan.toFloat() * scale)) / 2f
                    val offsetY = (size.height - (latSpan.toFloat() * scale)) / 2f

                    fun mapPt(p: TrackPointEntity): Offset = Offset(
                        x = offsetX + ((p.lng - metrics.minLng).toFloat() * scale),
                        y = size.height - offsetY - ((p.lat - metrics.minLat).toFloat() * scale),
                    )

                    fullPath.reset()
                    replayPts.forEachIndexed { idx, p ->
                        val o = mapPt(p)
                        if (idx == 0) fullPath.moveTo(o.x, o.y) else fullPath.lineTo(o.x, o.y)
                    }
                    drawPath(
                        path = fullPath,
                        color = Color.White.copy(alpha = 0.14f),
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )

                    val segStroke = 3.2.dp.toPx()
                    for (i in 1..activeIdx) {
                        val frac = (replayPts[i].speedKmh / metrics.maxSpd).coerceIn(0f, 1f)
                        val segColor = when {
                            frac >= 0.72f -> RouteFastRed
                            frac >= 0.42f -> RouteMidAmber
                            else -> RouteSlowGreen
                        }
                        drawLine(
                            color = segColor,
                            start = mapPt(replayPts[i - 1]),
                            end = mapPt(replayPts[i]),
                            strokeWidth = segStroke,
                            cap = StrokeCap.Round,
                        )
                    }

                    drawCircle(RouteSlowGreen, radius = 4.dp.toPx(), center = mapPt(replayPts.first()))
                    val activePos = mapPt(activePt)
                    drawCircle(c.accent.copy(alpha = 0.45f), radius = 7.dp.toPx(), center = activePos)
                    drawCircle(Color.White, radius = 3.5.dp.toPx(), center = activePos)
                }
            }

            Slider(
                value = replayFrac,
                onValueChange = { replayFrac = it },
                modifier = Modifier.fillMaxWidth().height(18.dp),
                colors = SliderDefaults.colors(
                    thumbColor = c.accent,
                    activeTrackColor = c.accent,
                    inactiveTrackColor = c.borderHairline,
                ),
            )
        }

        // 2. GPX Elevation Profile Chart
        val altSpan = (metrics.peakAlt - metrics.minAlt).coerceAtLeast(10f)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(ui.controlCorner))
                .background(ui.glassControlBrush(c))
                .border(
                    ui.borderWidth,
                    if (ui.isGlass) Color.White.copy(alpha = 0.28f) else c.borderHairline,
                    RoundedCornerShape(ui.controlCorner),
                )
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "ELEVATION PROFILE",
                    color = c.textSecondary,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.9.sp,
                )
                Text(
                    String.format(
                        Locale.US,
                        "+%.0fm  -%.0fm  •  PEAK %.0fm",
                        metrics.totalClimb,
                        metrics.totalDescent,
                        metrics.peakAlt,
                    ),
                    color = ElevEmerald,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
            }
            Canvas(modifier = Modifier.fillMaxWidth().height(42.dp)) {
                val alts = metrics.alts
                val stepX = size.width / (alts.size - 1).coerceAtLeast(1)
                elevLinePath.reset()
                elevFillPath.reset()
                alts.forEachIndexed { idx, alt ->
                    val x = idx * stepX
                    val norm = ((alt - metrics.minAlt) / altSpan).coerceIn(0f, 1f)
                    val y = size.height - (norm * size.height * 0.85f) - (size.height * 0.08f)
                    if (idx == 0) {
                        elevLinePath.moveTo(x, y)
                        elevFillPath.moveTo(x, size.height)
                        elevFillPath.lineTo(x, y)
                    } else {
                        elevLinePath.lineTo(x, y)
                        elevFillPath.lineTo(x, y)
                    }
                }
                elevFillPath.lineTo(size.width, size.height)
                elevFillPath.close()
                drawPath(path = elevFillPath, brush = elevFillBrush)
                drawPath(
                    path = elevLinePath,
                    color = ElevEmerald,
                    style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
        }

        // 3. Speed & Lean Sparkline
        RideTelemetryGraph(
            speedSamples = metrics.speeds,
            leanSamples = metrics.leans,
            height = 54.dp,
        )
    }
}
