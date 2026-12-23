package com.redline.os.feature.cockpit

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.redline.os.core.model.CockpitTelemetryState
import com.redline.os.feature.telemetry.ObdSnapshot
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Pure-black (#000000) OLED Minimal HUD for thermal protection & night highway focus.
 * Includes Live Digital Clock + Trip Timer, Turn-by-Turn Navigation card with shrinking
 * Turn Distance Progress Bar, Fuel/Rest stop estimates, and essential live telemetries.
 */
@Composable
fun OledMinimalHud(
    telemetry: CockpitTelemetryState,
    accentColor: Color,
    isThermalAuto: Boolean,
    obdSnapshot: ObdSnapshot? = null,
    onExit: () -> Unit
) {
    val context = LocalContext.current
    val startMs = remember { System.currentTimeMillis() }
    var nowMs by remember { mutableLongStateOf(startMs) }

    LaunchedEffect(Unit) {
        while (true) {
            val current = System.currentTimeMillis()
            nowMs = current
            val msToNextSecond = (1_000L - (current % 1_000L)).coerceAtLeast(100L)
            delay(msToNextSecond + 16L)
        }
    }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                nowMs = System.currentTimeMillis()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    val is24Hour = DateFormat.is24HourFormat(context)
    val timeFormatter = remember(is24Hour) {
        SimpleDateFormat(if (is24Hour) "HH:mm:ss" else "h:mm:ss a", Locale.US)
    }
    val dateFormatter = remember {
        SimpleDateFormat("EEE, dd MMM", Locale.US)
    }
    val timeText = remember(nowMs / 1_000L, timeFormatter) {
        timeFormatter.format(Date(nowMs))
    }
    val dateText = remember(nowMs / 60_000L, dateFormatter) {
        dateFormatter.format(Date(nowMs))
    }

    val elapsedSec = ((nowMs - startMs) / 1000L).coerceAtLeast(0L)
    val tripTimerStr = remember(elapsedSec) {
        val h = elapsedSec / 3600L
        val m = (elapsedSec % 3600L) / 60L
        val s = elapsedSec % 60L
        if (h > 0L) String.format(Locale.US, "%dh %02dm", h, m)
        else String.format(Locale.US, "%02d:%02d", m, s)
    }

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

    // Shrinking countdown progress strip for upcoming turn (1.0 far -> 0.0 right at turn)
    val turnMeters = parseTurnMeters(telemetry.nextTurnText)
    val turnBarFrac by animateFloatAsState(
        targetValue = if (telemetry.isRouteActive && turnMeters != null) {
            (turnMeters / 1000f).coerceIn(0.05f, 1f)
        } else 0f,
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "oledTurnStrip"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(onClick = onExit)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // 1. Top Status Strip: Live Clock + Trip Timer | GPS | Battery | Thermal | Weather | Temp
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Taskbar-matched live clock pill (HH:mm:ss • EEE, dd MMM with tnum)
                Row(
                    modifier = Modifier
                        .background(Color(0xFF0A0A0D), RoundedCornerShape(7.dp))
                        .border(1.dp, Color(0xFF1F1F24), RoundedCornerShape(7.dp))
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = timeText,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "•",
                        color = accentColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = dateText,
                        color = Color(0xFFA1A1AA),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                        softWrap = false
                    )
                }
                OledMiniStatusPill(label = "TRIP", value = tripTimerStr, valueColor = accentColor)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .background(Color(0xFF0A0A0D), RoundedCornerShape(8.dp))
                        .border(1.dp, Color(0xFF1F1F24), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (telemetry.gpsLocked) Color(0xFF22C55E) else Color(0xFFF59E0B))
                    )
                    Text(
                        if (telemetry.gpsLocked) "GPS" else "WAIT",
                        color = Color(0xFFD4D4D8),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                OledMiniStatusPill(
                    label = "BAT",
                    value = "${telemetry.batteryPct}%",
                    valueColor = if (telemetry.batteryPct <= 20) Color(0xFFEF4444) else Color.White
                )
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

        // 2. Hero Zone: Oversized Speed (Left) + Turn-by-Turn Navigation Card (Right)
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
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
                verticalArrangement = Arrangement.spacedBy(11.dp)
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

                // Shrinking Turn Distance Progress Strip
                if (telemetry.isRouteActive && turnMeters != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFF18181B))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(turnBarFrac)
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (turnMeters <= 150f) Color(0xFFF59E0B) else accentColor)
                        )
                    }
                }

                // Route Summary + Fuel / Rest Stop Estimate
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
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("ETA", color = Color(0xFF71717A), fontSize = 9.5.sp, fontWeight = FontWeight.Black)
                            Text(telemetry.etaText, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("LEFT", color = Color(0xFF71717A), fontSize = 9.5.sp, fontWeight = FontWeight.Black)
                            Text(String.format(Locale.US, "%.1f km", telemetry.distLeftKm), color = accentColor, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("FUEL", color = Color(0xFF71717A), fontSize = 9.5.sp, fontWeight = FontWeight.Black)
                            Text(String.format(Locale.US, "%.1f km", telemetry.nextFuelKm), color = Color(0xFF10B981), fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("REST", color = Color(0xFF71717A), fontSize = 9.5.sp, fontWeight = FontWeight.Black)
                            Text(String.format(Locale.US, "%.1f km", telemetry.nextHotelKm), color = Color(0xFF38BDF8), fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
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
                OledTelemetryPill("LEAN", String.format(Locale.US, "%.0f°", abs(telemetry.leanDeg)), leanColor)
                OledTelemetryPill("COV", String.format(Locale.US, "%.1f km", telemetry.coveredKm), Color.White)
                OledTelemetryPill("ALT", "${telemetry.altitudeM} m", Color(0xFFD4D4D8))
                OledTelemetryPill("HDG", compassLabel(telemetry.bearingDeg), Color(0xFFD4D4D8))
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

private fun parseTurnMeters(text: String): Float? {
    val t = text.trim().lowercase(Locale.US)
    val num = Regex("""(\d+(?:\.\d+)?)""").find(t)?.groupValues?.get(1)?.toFloatOrNull() ?: return null
    return when {
        "km" in t -> num * 1000f
        "m" in t -> num
        else -> null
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
