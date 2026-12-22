package com.redline.os.feature.cockpit

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Straight
import androidx.compose.material.icons.rounded.TurnLeft
import androidx.compose.material.icons.rounded.TurnRight
import androidx.compose.material.icons.rounded.TurnSlightLeft
import androidx.compose.material.icons.rounded.TurnSlightRight
import androidx.compose.material.icons.rounded.UTurnLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.redline.os.core.model.CockpitTelemetryState
import com.redline.os.feature.telemetry.ObdSnapshot
import java.util.Locale
import kotlin.math.abs

/**
 * Pure-black (#000000) OLED Minimal HUD for thermal protection & night highway focus.
 * Displays oversized Speed + Turn-by-Turn Navigation card + essential live telemetries
 * (Lean, Covered Dist, Dist Left, Altitude, Heading, Weather, Battery, Temp, optional OBD-II).
 */
@Composable
fun OledMinimalHud(
    telemetry: CockpitTelemetryState,
    accentColor: Color,
    isThermalAuto: Boolean,
    obdSnapshot: ObdSnapshot? = null,
    onExit: () -> Unit
) {
    val speedFrac by animateFloatAsState(
        targetValue = (telemetry.speedKmh / 140f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "oledSpeedBar"
    )
    val speedBarColor by animateColorAsState(
        targetValue = when {
            telemetry.speedKmh >= 100f -> Color(0xFFEF4444)
            telemetry.speedKmh >= 75f -> Color(0xFFF59E0B)
            else -> accentColor
        },
        animationSpec = tween(durationMillis = 300),
        label = "oledSpeedColor"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(onClick = onExit)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // 1. Minimal Top Status Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .background(Color(0xFF0A0A0D), RoundedCornerShape(8.dp))
                        .border(1.dp, Color(0xFF1F1F24), RoundedCornerShape(8.dp))
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (telemetry.gpsLocked) Color(0xFF22C55E) else Color(0xFFF59E0B))
                    )
                    Text(
                        if (telemetry.gpsLocked) "GPS LOCK" else "GPS WAIT",
                        color = Color(0xFFD4D4D8),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.8.sp
                    )
                }
                OledMiniStatusPill(label = "BAT", value = "${telemetry.batteryPct}%", valueColor = if (telemetry.batteryPct <= 20) Color(0xFFEF4444) else Color.White)
                if (telemetry.btHelmetConnected) {
                    OledMiniStatusPill(label = "BT", value = "HELMET", valueColor = Color(0xFF38BDF8))
                }
            }

            if (isThermalAuto) {
                Text(
                    "THERMAL SAVER ACTIVE",
                    color = Color(0xFFF59E0B),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.6.sp,
                    modifier = Modifier
                        .background(Color(0xFF1A1204), RoundedCornerShape(8.dp))
                        .border(1.dp, Color(0xFFF59E0B).copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            } else {
                Text(
                    "OLED HUD",
                    color = Color(0xFF52525B),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OledMiniStatusPill(label = "WTH", value = telemetry.weatherText, valueColor = Color(0xFF38BDF8))
                if (telemetry.deviceTempC > 0f) {
                    val tempColor = when {
                        telemetry.deviceTempC >= 43f -> Color(0xFFEF4444)
                        telemetry.deviceTempC >= 38f -> Color(0xFFF59E0B)
                        else -> Color(0xFFD4D4D8)
                    }
                    OledMiniStatusPill(
                        label = "TMP",
                        value = String.format(Locale.US, "%.0f°C", telemetry.deviceTempC),
                        valueColor = tempColor
                    )
                }
            }
        }

        // 2. Main Hero Zone: Oversized Speed (Left) + Turn-by-Turn Navigation Card (Right)
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Speedometer + Minimal Linear Bar
            Column(
                modifier = Modifier.weight(0.95f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "${telemetry.speedKmh.toInt()}",
                    color = Color.White,
                    fontSize = 104.sp,
                    fontWeight = FontWeight.Black,
                    lineHeight = 96.sp
                )
                Text(
                    text = "KM/H",
                    color = speedBarColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 4.sp
                )
                Spacer(Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.72f)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0xFF18181B))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(speedFrac)
                            .clip(RoundedCornerShape(3.dp))
                            .background(speedBarColor)
                    )
                }
            }

            // Right: High-Contrast Turn-by-Turn Navigation Card
            Column(
                modifier = Modifier
                    .weight(1.35f)
                    .background(Color(0xFF07070A), RoundedCornerShape(18.dp))
                    .border(
                        width = if (telemetry.isRouteActive) 1.5.dp else 1.dp,
                        color = if (telemetry.isRouteActive) accentColor.copy(alpha = 0.72f) else Color(0xFF1F1F24),
                        shape = RoundedCornerShape(18.dp)
                    )
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (telemetry.isRouteActive) accentColor else Color(0xFF18181B)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = resolveOledTurnIcon(telemetry.nextTurnText, telemetry.isRouteActive),
                            contentDescription = "Next Turn",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = if (telemetry.isRouteActive) "NEXT MANEUVER" else "NAVIGATION",
                            color = if (telemetry.isRouteActive) accentColor else Color(0xFF71717A),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.6.sp
                        )
                        Text(
                            text = telemetry.nextTurnText,
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 26.sp
                        )
                        Text(
                            text = telemetry.nextTurnStreet,
                            color = Color(0xFFA1A1AA),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Route Summary Bar inside the Turn Card (ETA + Dist Left)
                if (telemetry.isRouteActive) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF0E0E12), RoundedCornerShape(10.dp))
                            .border(1.dp, Color(0xFF222228), RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("ETA", color = Color(0xFF71717A), fontSize = 10.sp, fontWeight = FontWeight.Black)
                            Text(telemetry.etaText, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("LEFT", color = Color(0xFF71717A), fontSize = 10.sp, fontWeight = FontWeight.Black)
                            Text(
                                String.format(Locale.US, "%.1f km", telemetry.distLeftKm),
                                color = accentColor,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }

        // 3. Bottom Basic Telemetries Strip (+ optional OBD-II live chip)
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val leanColor = when {
                    abs(telemetry.leanDeg) >= 35f -> Color(0xFFEF4444)
                    abs(telemetry.leanDeg) >= 20f -> Color(0xFFF59E0B)
                    else -> Color.White
                }
                OledTelemetryPill(
                    label = "LEAN",
                    value = String.format(Locale.US, "%.0f°", abs(telemetry.leanDeg)),
                    valueColor = leanColor
                )
                OledTelemetryPill(
                    label = "COV",
                    value = String.format(Locale.US, "%.1f km", telemetry.coveredKm),
                    valueColor = Color.White
                )
                OledTelemetryPill(
                    label = "ALT",
                    value = "${telemetry.altitudeM} m",
                    valueColor = Color(0xFFD4D4D8)
                )
                OledTelemetryPill(
                    label = "HDG",
                    value = compassLabel(telemetry.bearingDeg),
                    valueColor = Color(0xFFD4D4D8)
                )

                if (obdSnapshot != null && obdSnapshot.connected) {
                    Spacer(Modifier.width(4.dp))
                    Row(
                        modifier = Modifier
                            .background(Color(0xFF0A0A0E), RoundedCornerShape(10.dp))
                            .border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("G${obdSnapshot.gear}", color = accentColor, fontSize = 12.sp, fontWeight = FontWeight.Black)
                        Text("${obdSnapshot.rpm} RPM", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("${obdSnapshot.coolantTempC}°C", color = Color(0xFF38BDF8), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Text(
                "Tap anywhere to return to Cockpit",
                color = Color(0xFF3F3F46),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun OledMiniStatusPill(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier
            .background(Color(0xFF0A0A0D), RoundedCornerShape(8.dp))
            .border(1.dp, Color(0xFF1F1F24), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color(0xFF71717A), fontSize = 9.sp, fontWeight = FontWeight.Black)
        Text(value, color = valueColor, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun OledTelemetryPill(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier
            .background(Color(0xFF0A0A0D), RoundedCornerShape(10.dp))
            .border(1.dp, Color(0xFF1F1F24), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color(0xFF71717A), fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp)
        Text(value, color = valueColor, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
    }
}

private fun resolveOledTurnIcon(turnText: String, routeActive: Boolean): ImageVector {
    if (!routeActive) return Icons.Rounded.Navigation
    val t = turnText.lowercase(Locale.US)
    return when {
        "u-turn" in t || "uturn" in t -> Icons.Rounded.UTurnLeft
        "slight left" in t || "keep left" in t -> Icons.Rounded.TurnSlightLeft
        "slight right" in t || "keep right" in t -> Icons.Rounded.TurnSlightRight
        "left" in t -> Icons.Rounded.TurnLeft
        "right" in t -> Icons.Rounded.TurnRight
        "straight" in t || "continue" in t || "head" in t -> Icons.Rounded.Straight
        else -> Icons.AutoMirrored.Rounded.ArrowForward
    }
}

private fun compassLabel(bearingDeg: Float): String {
    val norm = ((bearingDeg % 360f) + 360f) % 360f
    val dirs = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    val idx = (((norm + 22.5f) / 45f).toInt()) % 8
    return "${dirs[idx]} ${norm.toInt()}°"
}
