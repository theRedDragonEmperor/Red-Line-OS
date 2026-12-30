package com.redline.os.feature.navigation

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Lean-Responsive Bank Horizon Tilt overlay:
 * - Draws a sleek fighter-HUD artificial horizon wing line that rolls with live motorcycle lean angle.
 * - Whisper-subtle when upright (<4°), gracefully illuminates accent → amber (≥25°) → red (≥38°) in corners.
 * - Works cleanly over both Liquid Glass & Horizon Blueprint OS maps without jarring camera roll.
 */
@Composable
internal fun MapLeanHorizonOverlay(
    leanDeg: Float,
    accentColor: Color,
    isHorizonStyle: Boolean,
    isDaylight: Boolean,
    modifier: Modifier = Modifier,
) {
    val clampedTarget = leanDeg.coerceIn(-48f, 48f)
    val smoothLean by animateFloatAsState(
        targetValue = clampedTarget,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessLow,
        ),
        label = "mapLeanHorizonAngle",
    )
    val absLean = abs(smoothLean)
    // Stay virtually invisible on straightaways so the map remains ultra-clean
    if (absLean < 3.5f) return

    val intensity = ((absLean - 3.5f) / 36f).coerceIn(0f, 1f)
    val toneColor = when {
        absLean >= 38f -> Color(0xFFEF4444)
        absLean >= 25f -> Color(0xFFF59E0B)
        isHorizonStyle -> if (isDaylight) Color(0xFF0F1E2E) else Color(0xFFE6EEF7)
        else -> accentColor
    }

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.52f
            val span = (size.minDimension * 0.34f).coerceIn(110f, 260f)
            val wingGap = 34.dp.toPx()

            // Fixed subtle center reference notch
            val refAlpha = (intensity * 0.42f).coerceIn(0f, 0.42f)
            drawCircle(
                color = toneColor.copy(alpha = refAlpha),
                radius = 3.dp.toPx(),
                center = Offset(cx, cy),
            )

            // Tilting artificial horizon wing lines mirroring real bike roll angle
            rotate(degrees = -smoothLean, pivot = Offset(cx, cy)) {
                val strokeW = (if (isHorizonStyle) 1.5.dp else 2.2.dp).toPx()
                val lineAlpha = (0.18f + intensity * 0.62f).coerceIn(0f, 0.80f)
                val col = toneColor.copy(alpha = lineAlpha)

                // Left wing
                drawLine(
                    color = col,
                    start = Offset(cx - span, cy),
                    end = Offset(cx - wingGap, cy),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = col,
                    start = Offset(cx - span, cy),
                    end = Offset(cx - span, cy + 8.dp.toPx()),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round,
                )

                // Right wing
                drawLine(
                    color = col,
                    start = Offset(cx + wingGap, cy),
                    end = Offset(cx + span, cy),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = col,
                    start = Offset(cx + span, cy),
                    end = Offset(cx + span, cy + 8.dp.toPx()),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round,
                )

                // Subtle bank-degree reference arc underneath
                val arcR = span * 0.68f
                drawArc(
                    color = toneColor.copy(alpha = (intensity * 0.28f).coerceIn(0f, 0.28f)),
                    startAngle = 152f,
                    sweepAngle = -124f,
                    useCenter = false,
                    topLeft = Offset(cx - arcR, cy - arcR),
                    size = androidx.compose.ui.geometry.Size(arcR * 2f, arcR * 2f),
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
        }

        // Crisp numeric bank pill above center when leaning >= 10°
        if (absLean >= 10f) {
            val side = if (smoothLean < 0f) "L" else "R"
            val pillBg = when {
                isHorizonStyle && isDaylight -> Color(0xE8F5F9FD)
                isHorizonStyle -> Color(0xE0101821)
                isDaylight -> Color(0xDDF4F7FB)
                else -> Color(0xCC0D131D)
            }
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(top = 86.dp)
                    .clip(RoundedCornerShape(if (isHorizonStyle) 6.dp else 999.dp))
                    .background(pillBg)
                    .border(1.dp, toneColor.copy(alpha = 0.72f), RoundedCornerShape(if (isHorizonStyle) 6.dp else 999.dp))
                    .padding(horizontal = 9.dp, vertical = 2.dp),
            ) {
                Text(
                    text = "$side ${absLean.toInt()}°",
                    color = toneColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = if (isHorizonStyle) FontFamily.Monospace else FontFamily.Default,
                )
            }
        }
    }
}

/**
 * Sleek floating Mini Compass Rose & Cardinal Ticks adapting cleanly to both
 * Liquid Glass (frosted circular badge) & Horizon Blueprint OS (sharp CAD wireframe ring).
 */
@Composable
internal fun MapCompassRoseOverlay(
    bearingDeg: Float,
    accentColor: Color,
    isHorizonStyle: Boolean,
    isDaylight: Boolean,
    modifier: Modifier = Modifier,
) {
    val normTarget = ((bearingDeg % 360f) + 360f) % 360f
    // Shortest-arc visual rotation so 359° → 1° never spins backwards 358°
    val smoothBearing by animateFloatAsState(
        targetValue = normTarget,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "mapCompassRoseBearing",
    )
    val ink = if (isDaylight) Color(0xFF0F1E2E) else Color(0xFFF3F7FC)
    val bg = when {
        isHorizonStyle && isDaylight -> Color(0xE6F5F9FD)
        isHorizonStyle -> Color(0xD80E161F)
        isDaylight -> Color(0xCCF7FAFF)
        else -> Color(0xBF0B1220)
    }
    val ringColor = if (isHorizonStyle) ink.copy(alpha = if (isDaylight) 0.52f else 0.62f) else ink.copy(alpha = 0.28f)
    val northColor = Color(0xFFEF4444)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(bg)
                .border(1.dp, ringColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
                val r = size.minDimension * 0.48f
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f

                // Outer subtle hairline ring
                drawCircle(ringColor.copy(alpha = 0.35f), radius = r, center = Offset(cx, cy), style = Stroke(0.9.dp.toPx()))

                // Rotating 24 degree ticks + cardinal markers
                rotate(degrees = -smoothBearing, pivot = Offset(cx, cy)) {
                    for (i in 0 until 24) {
                        val isCardinal = i % 6 == 0
                        val isNorth = i == 0
                        val ang = Math.toRadians((i * 15.0) - 90.0)
                        val innerR = r - (if (isCardinal) 6.5.dp.toPx() else 3.2.dp.toPx())
                        val outerR = r - 1.dp.toPx()
                        val sx = cx + (cos(ang) * innerR).toFloat()
                        val sy = cy + (sin(ang) * innerR).toFloat()
                        val ex = cx + (cos(ang) * outerR).toFloat()
                        val ey = cy + (sin(ang) * outerR).toFloat()
                        drawLine(
                            color = when {
                                isNorth -> northColor
                                isCardinal -> ink.copy(alpha = 0.90f)
                                else -> ink.copy(alpha = 0.34f)
                            },
                            start = Offset(sx, sy),
                            end = Offset(ex, ey),
                            strokeWidth = if (isCardinal) 1.7.dp.toPx() else 0.9.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                    // North pointer chevron
                    val tri = Path().apply {
                        moveTo(cx, cy - r + 7.5.dp.toPx())
                        lineTo(cx - 3.6.dp.toPx(), cy - r + 13.5.dp.toPx())
                        lineTo(cx + 3.6.dp.toPx(), cy - r + 13.5.dp.toPx())
                        close()
                    }
                    drawPath(tri, color = northColor)
                }

                // Fixed top lubber triangle (rider heading mark)
                val lubber = Path().apply {
                    moveTo(cx, 0f)
                    lineTo(cx - 2.6.dp.toPx(), 4.dp.toPx())
                    lineTo(cx + 2.6.dp.toPx(), 4.dp.toPx())
                    close()
                }
                drawPath(lubber, color = accentColor)
            }

            // Center live heading readout
            Text(
                text = String.format(Locale.US, "%03d°", normTarget.toInt()),
                color = ink,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Black,
                fontFamily = if (isHorizonStyle) FontFamily.Monospace else FontFamily.Default,
            )
        }
    }
}
