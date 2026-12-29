package com.redline.os.feature.cockpit

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.redline.os.core.model.CockpitTelemetryState
import com.redline.os.feature.telemetry.ObdSnapshot
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pure-black (#000000) OLED Minimal HUD for thermal protection & night highway focus.
 * Balanced, uncluttered layout featuring:
 * - Subtle anti-burn-in pixel shift (periodic gentle drift)
 * - Oversized Hero Speed + segmented shift bar + Speed Limit badge + overspeed glow
 * - Turn-by-Turn Navigation card with shrinking distance progress bar
 * - Visual Lean Angle curved arc gauge + essential telemetries
 */
@Composable
fun OledMinimalHud(
    telemetry: CockpitTelemetryState,
    accentColor: Color,
    isThermalAuto: Boolean,
    overspeedLimitKmh: Int = 0,
    obdSnapshot: ObdSnapshot? = null,
    isHorizonStyle: Boolean = false,
    onExit: () -> Unit
) {
    val context = LocalContext.current
    val startMs = remember { System.currentTimeMillis() }
    var nowMs by remember { mutableLongStateOf(startMs) }

    // Subtle anti-burn-in pixel shift positions (cycles smoothly every 45s)
    var burnInStep by remember { mutableIntStateOf(0) }
    val shiftTargets = remember {
        listOf(
            0f to 0f,
            5f to -3f,
            -4f to 3f,
            4f to 4f,
            -5f to -2f
        )
    }

    LaunchedEffect(Unit) {
        while (true) {
            val current = System.currentTimeMillis()
            nowMs = current
            val msToNextSecond = (1_000L - (current % 1_000L)).coerceAtLeast(100L)
            delay(msToNextSecond + 16L)
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(45_000L)
            burnInStep = (burnInStep + 1) % shiftTargets.size
        }
    }

    val (targetShiftX, targetShiftY) = shiftTargets[burnInStep]
    val shiftX by animateFloatAsState(
        targetValue = targetShiftX,
        animationSpec = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
        label = "oledShiftX"
    )
    val shiftY by animateFloatAsState(
        targetValue = targetShiftY,
        animationSpec = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
        label = "oledShiftY"
    )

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

    val isOverspeed = overspeedLimitKmh > 0 && telemetry.gpsLocked && telemetry.speedKmh > overspeedLimitKmh
    val limitScale = if (overspeedLimitKmh > 0) (overspeedLimitKmh * 1.25f).coerceAtLeast(60f) else 140f
    val speedFrac by animateFloatAsState(
        targetValue = (telemetry.speedKmh / limitScale).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "oledSpeedBar"
    )
    val speedAccentColor by animateColorAsState(
        targetValue = when {
            isOverspeed -> Color(0xFFEF4444)
            overspeedLimitKmh > 0 && telemetry.speedKmh >= overspeedLimitKmh * 0.9f -> Color(0xFFF59E0B)
            telemetry.speedKmh >= 100f -> Color(0xFFEF4444)
            telemetry.speedKmh >= 75f -> Color(0xFFF59E0B)
            else -> accentColor
        },
        animationSpec = tween(durationMillis = 280),
        label = "oledSpeedColor"
    )

    // Subtle pulsing red border/edge glow when exceeding speed limit
    val overspeedPulse = if (isOverspeed) {
        val inf = rememberInfiniteTransition(label = "oledOverspeedGlow")
        inf.animateFloat(
            initialValue = 0.25f,
            targetValue = 0.85f,
            animationSpec = infiniteRepeatable(
                animation = tween(550, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "oledPulseAlpha"
        ).value
    } else 0f

    // Shrinking countdown progress strip for upcoming turn (1.0 far -> 0.0 right at turn)
    val turnMeters = parseTurnMeters(telemetry.nextTurnText)
    val turnBarFrac by animateFloatAsState(
        targetValue = if (telemetry.isRouteActive && turnMeters != null) {
            (turnMeters / 1000f).coerceIn(0.05f, 1f)
        } else 0f,
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "oledTurnStrip"
    )

    if (isHorizonStyle) {
        HorizonOledSchematicHud(
            telemetry = telemetry,
            timeText = timeText,
            dateText = dateText,
            tripTimerStr = tripTimerStr,
            overspeedLimitKmh = overspeedLimitKmh,
            isOverspeed = isOverspeed,
            overspeedPulse = overspeedPulse,
            isThermalAuto = isThermalAuto,
            turnBarFrac = turnBarFrac,
            obdSnapshot = obdSnapshot,
            shiftX = shiftX,
            shiftY = shiftY,
            onExit = onExit,
        )
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onExit
            )
    ) {
        // Pure-OLED subtle red overspeed edge glow
        if (isOverspeed) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Transparent,
                                Color(0xFFEF4444).copy(alpha = 0.16f * overspeedPulse)
                            )
                        )
                    )
                    .border(2.dp, Color(0xFFEF4444).copy(alpha = 0.72f * overspeedPulse))
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(shiftX.roundToInt(), shiftY.roundToInt()) }
                .padding(horizontal = 28.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 1. Top Status Bar (Balanced Left | Center | Right — WTH removed)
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
                            .background(Color(0xFF0A0A0D), RoundedCornerShape(8.dp))
                            .border(1.dp, Color(0xFF1F1F24), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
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

            // 2. Hero Zone: Evenly balanced 48% Speed + Limit Badge + Shift Bar | 52% Turn-by-Turn Card
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left Hero: Larger Speed + Speed Limit Badge + Segmented F1 Shift Bar
                Column(
                    modifier = Modifier.weight(0.95f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = "${telemetry.speedKmh.toInt()}",
                            color = if (isOverspeed) Color(0xFFFEE2E2) else Color.White,
                            fontSize = 124.sp,
                            fontWeight = FontWeight.Black,
                            lineHeight = 112.sp,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                        if (overspeedLimitKmh > 0) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(if (isOverspeed) Color(0xFF2B0A0A) else Color(0xFF0A0A0D))
                                    .border(
                                        width = if (isOverspeed) 3.5.dp else 3.dp,
                                        color = if (isOverspeed) Color(0xFFEF4444) else Color(0xFFE4E4E7),
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$overspeedLimitKmh",
                                    color = if (isOverspeed) Color(0xFFEF4444) else Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Black,
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (isOverspeed) "OVERSPEED • KM/H" else "KM/H",
                        color = speedAccentColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 3.6.sp
                    )

                    Spacer(Modifier.height(14.dp))
                    // Subtle segmented F1-style shift bar (12 crisp segments)
                    OledSegmentedShiftBar(
                        fraction = speedFrac,
                        isOverspeed = isOverspeed,
                        accentColor = accentColor,
                        modifier = Modifier.fillMaxWidth(0.84f)
                    )
                }

                // Right Hero: Clean Turn-by-Turn Navigation Card
                Column(
                    modifier = Modifier
                        .weight(1.15f)
                        .background(Color(0xFF07070A), RoundedCornerShape(18.dp))
                        .border(
                            width = if (telemetry.isRouteActive) 1.5.dp else 1.dp,
                            color = if (telemetry.isRouteActive) accentColor.copy(alpha = 0.72f) else Color(0xFF1F1F24),
                            shape = RoundedCornerShape(18.dp)
                        )
                        .padding(horizontal = 20.dp, vertical = 18.dp),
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
                                fontSize = 23.sp,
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
                                Text(telemetry.etaText, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, style = TextStyle(fontFeatureSettings = "tnum"))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("LEFT", color = Color(0xFF71717A), fontSize = 9.5.sp, fontWeight = FontWeight.Black)
                                Text(String.format(Locale.US, "%.1f km", telemetry.distLeftKm), color = accentColor, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, style = TextStyle(fontFeatureSettings = "tnum"))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("FUEL", color = Color(0xFF71717A), fontSize = 9.5.sp, fontWeight = FontWeight.Black)
                                Text(String.format(Locale.US, "%.1f km", telemetry.nextFuelKm), color = Color(0xFF10B981), fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, style = TextStyle(fontFeatureSettings = "tnum"))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("REST", color = Color(0xFF71717A), fontSize = 9.5.sp, fontWeight = FontWeight.Black)
                                Text(String.format(Locale.US, "%.1f km", telemetry.nextHotelKm), color = Color(0xFF38BDF8), fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, style = TextStyle(fontFeatureSettings = "tnum"))
                            }
                        }
                    }
                }
            }

            // 3. Bottom Strip: Visual Lean Angle Arc Gauge + Evenly Spaced Telemetry Pills (bottom hint removed)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OledLeanAngleArc(
                    leanDeg = telemetry.leanDeg,
                    accentColor = accentColor
                )
                OledTelemetryPill("COV", String.format(Locale.US, "%.1f km", telemetry.coveredKm), Color.White)
                OledTelemetryPill("ALT", "${telemetry.altitudeM} m", Color(0xFFD4D4D8))
                OledTelemetryPill("HDG", compassLabel(telemetry.bearingDeg), Color(0xFFD4D4D8))
                if (obdSnapshot != null && obdSnapshot.connected) {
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
        }
    }
}

@Composable
private fun OledSegmentedShiftBar(
    fraction: Float,
    isOverspeed: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val segments = 12
    val activeCount = (fraction * segments).roundToInt().coerceIn(0, segments)
    Row(
        modifier = modifier.height(6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 0 until segments) {
            val active = i < activeCount
            val segColor = when {
                !active -> Color(0xFF18181B)
                isOverspeed -> Color(0xFFEF4444)
                i >= 9 -> Color(0xFFEF4444)
                i >= 6 -> Color(0xFFF59E0B)
                else -> accentColor
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(segColor)
            )
        }
    }
}

@Composable
private fun OledLeanAngleArc(
    leanDeg: Float,
    accentColor: Color
) {
    val clamped = leanDeg.coerceIn(-55f, 55f)
    val smoothLean by animateFloatAsState(
        targetValue = clamped,
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
        label = "oledLeanArc"
    )
    val absLean = abs(smoothLean)
    val leanColor by animateColorAsState(
        targetValue = when {
            absLean >= 35f -> Color(0xFFEF4444)
            absLean >= 20f -> Color(0xFFF59E0B)
            else -> accentColor
        },
        animationSpec = tween(durationMillis = 180),
        label = "oledLeanColor"
    )
    val sideLabel = when {
        smoothLean <= -1f -> "L"
        smoothLean >= 1f -> "R"
        else -> ""
    }

    Row(
        modifier = Modifier
            .background(Color(0xFF0A0A0D), RoundedCornerShape(12.dp))
            .border(1.dp, Color(0xFF1F1F24), RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(modifier = Modifier.width(92.dp).height(34.dp)) {
            val strokePx = 4.5.dp.toPx()
            val radius = (size.width - strokePx * 2f) / 2f
            val center = Offset(size.width / 2f, size.height - 4.dp.toPx())
            val topLeft = Offset(center.x - radius, center.y - radius)
            val arcSize = Size(radius * 2f, radius * 2f)

            // Subtle base track semicircle (210° -> 330° = 120° total sweep centered at 270°)
            drawArc(
                color = Color(0xFF1F1F24),
                startAngle = 200f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Live lean fill arc from top center (270°)
            val sweep = (smoothLean / 55f) * 70f
            if (abs(sweep) > 1f) {
                drawArc(
                    color = leanColor,
                    startAngle = 270f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }

            // Center 0° tick
            val tickTop = Offset(center.x, center.y - radius - 3.dp.toPx())
            val tickBot = Offset(center.x, center.y - radius + 3.dp.toPx())
            drawLine(Color(0xFF71717A), tickTop, tickBot, strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round)

            // Live glowing indicator dot along the arc
            val angleRad = ((270f + sweep) * PI / 180.0)
            val dotPos = Offset(
                x = center.x + (radius * cos(angleRad)).toFloat(),
                y = center.y + (radius * sin(angleRad)).toFloat()
            )
            drawCircle(color = leanColor.copy(alpha = 0.38f), radius = 6.5.dp.toPx(), center = dotPos)
            drawCircle(color = Color.White, radius = 3.2.dp.toPx(), center = dotPos)
        }
        Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
            Text(
                text = "LEAN",
                color = Color(0xFF71717A),
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.9.sp
            )
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (sideLabel.isNotEmpty()) {
                    Text(
                        text = sideLabel,
                        color = leanColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                Text(
                    text = String.format(Locale.US, "%.0f°", absLean),
                    color = if (absLean >= 20f) leanColor else Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }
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
            .background(Color(0xFF0A0D14), RoundedCornerShape(999.dp))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color(0xFF94A3B8), fontSize = 9.sp, fontWeight = FontWeight.Black)
        Text(
            value,
            color = valueColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1
        )
    }
}

@Composable
private fun OledTelemetryPill(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier
            .background(Color(0xFF0A0D14), RoundedCornerShape(999.dp))
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(999.dp))
            .padding(horizontal = 14.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color(0xFF94A3B8), fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp)
        Text(
            value,
            color = valueColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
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

/**
 * Pure-black (#000000) Horizon Blueprint OLED schematic mode.
 * Ultra-minimal wireframe CAD layout with zero heavy fills for maximum OLED burn-in safety,
 * battery life, and night highway focus while keeping Horizon's exact aesthetic DNA.
 */
@Composable
private fun HorizonOledSchematicHud(
    telemetry: CockpitTelemetryState,
    timeText: String,
    dateText: String,
    tripTimerStr: String,
    overspeedLimitKmh: Int,
    isOverspeed: Boolean,
    overspeedPulse: Float,
    isThermalAuto: Boolean,
    turnBarFrac: Float,
    obdSnapshot: ObdSnapshot?,
    shiftX: Float,
    shiftY: Float,
    onExit: () -> Unit,
) {
    val lineBright = Color(0xFFE6EEF7)
    val lineSoft = lineBright.copy(alpha = 0.42f)
    val lineDim = lineBright.copy(alpha = 0.18f)
    val warnColor = Color(0xFFF59E0B)
    val dangerColor = Color(0xFFEF4444)
    val okColor = Color(0xFF34D399)
    val maxScale = if (overspeedLimitKmh > 0) (overspeedLimitKmh * 2f).coerceAtLeast(160f) else 180f
    val smoothSpd by animateFloatAsState(
        targetValue = telemetry.speedKmh.coerceIn(0f, maxScale),
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "hOledSpd",
    )
    val smoothLean by animateFloatAsState(
        targetValue = telemetry.leanDeg.coerceIn(-60f, 60f),
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "hOledLean",
    )
    val tnum = remember { TextStyle(fontFeatureSettings = "tnum") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .then(
                if (isOverspeed) Modifier.border(2.dp, dangerColor.copy(alpha = 0.78f * overspeedPulse))
                else Modifier
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onExit,
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(shiftX.roundToInt(), shiftY.roundToInt()) }
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top Wireframe Status Rail
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.8.dp, lineDim, RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(timeText, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Black, style = tnum)
                    Text("•", color = lineSoft, fontSize = 10.sp)
                    Text(dateText.uppercase(Locale.US), color = lineBright.copy(alpha = 0.68f), fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                    Text("•", color = lineSoft, fontSize = 10.sp)
                    Text(compassLabel(telemetry.bearingDeg), color = lineBright.copy(alpha = 0.82f), fontSize = 9.5.sp, fontWeight = FontWeight.Bold, style = tnum)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (isThermalAuto) {
                        Text("THERMAL GUARD", color = warnColor, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp)
                    }
                    Text(
                        if (telemetry.gpsLocked) "GPS LOCK" else "GPS SEARCH",
                        color = if (telemetry.gpsLocked) okColor else warnColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.7.sp,
                    )
                    Text("•", color = lineSoft, fontSize = 10.sp)
                    Text(
                        "BAT ${telemetry.batteryPct}%",
                        color = if (telemetry.batteryPct <= 20) dangerColor else lineBright.copy(alpha = 0.82f),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        style = tnum,
                    )
                    Text("•", color = lineSoft, fontSize = 10.sp)
                    Text("HORIZON OLED", color = lineBright.copy(alpha = 0.56f), fontSize = 8.5.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                }
            }

            // Main 3-Zone Wireframe Telemetry Stage
            Row(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // LEFT: 60-Tick Wireframe Speed Gauge + Dual Lean Arcs on pure #000000
                Box(
                    modifier = Modifier.weight(0.36f).fillMaxHeight(),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.size(216.dp)) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val rOuter = size.minDimension * 0.46f
                        val startDeg = 140f
                        val sweepDeg = 260f

                        drawArc(
                            color = lineDim,
                            startAngle = startDeg,
                            sweepAngle = sweepDeg,
                            useCenter = false,
                            topLeft = Offset(cx - rOuter, cy - rOuter),
                            size = Size(rOuter * 2f, rOuter * 2f),
                            style = Stroke(1.2.dp.toPx(), cap = StrokeCap.Round),
                        )
                        val activeSweep = sweepDeg * (smoothSpd / maxScale).coerceIn(0f, 1f)
                        drawArc(
                            color = if (isOverspeed) dangerColor else lineBright,
                            startAngle = startDeg,
                            sweepAngle = activeSweep,
                            useCenter = false,
                            topLeft = Offset(cx - rOuter, cy - rOuter),
                            size = Size(rOuter * 2f, rOuter * 2f),
                            style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round),
                        )

                        // 60 precision blueprint ticks
                        for (i in 0..60) {
                            val frac = i / 60f
                            val ang = Math.toRadians((startDeg + sweepDeg * frac).toDouble())
                            val major = i % 10 == 0
                            val rIn = rOuter - if (major) 12.dp.toPx() else 6.dp.toPx()
                            drawLine(
                                color = if (major) lineBright.copy(alpha = 0.78f) else lineSoft.copy(alpha = 0.35f),
                                start = Offset(cx + (rIn * cos(ang)).toFloat(), cy + (rIn * sin(ang)).toFloat()),
                                end = Offset(cx + (rOuter * cos(ang)).toFloat(), cy + (rOuter * sin(ang)).toFloat()),
                                strokeWidth = if (major) 1.5.dp.toPx() else 0.9.dp.toPx(),
                            )
                        }

                        // Speed limit amber CAD tick
                        if (overspeedLimitKmh > 0) {
                            val limFrac = (overspeedLimitKmh / maxScale).coerceIn(0f, 1f)
                            val limAng = Math.toRadians((startDeg + sweepDeg * limFrac).toDouble())
                            val rIn = rOuter - 15.dp.toPx()
                            drawLine(
                                color = warnColor,
                                start = Offset(cx + (rIn * cos(limAng)).toFloat(), cy + (rIn * sin(limAng)).toFloat()),
                                end = Offset(cx + ((rOuter + 3.dp.toPx()) * cos(limAng)).toFloat(), cy + ((rOuter + 3.dp.toPx()) * sin(limAng)).toFloat()),
                                strokeWidth = 2.4.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }

                        // Crisp bottom cornering lean arc
                        val leanR = rOuter * 0.78f
                        drawArc(
                            color = lineDim,
                            startAngle = 55f,
                            sweepAngle = 70f,
                            useCenter = false,
                            topLeft = Offset(cx - leanR, cy - leanR),
                            size = Size(leanR * 2f, leanR * 2f),
                            style = Stroke(1.4.dp.toPx(), cap = StrokeCap.Round),
                        )
                        val leanSweep = (smoothLean / 55f).coerceIn(-1f, 1f) * 35f
                        if (abs(leanSweep) > 0.5f) {
                            drawArc(
                                color = if (abs(smoothLean) >= 35f) warnColor else okColor,
                                startAngle = 90f,
                                sweepAngle = -leanSweep,
                                useCenter = false,
                                topLeft = Offset(cx - leanR, cy - leanR),
                                size = Size(leanR * 2f, leanR * 2f),
                                style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round),
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = String.format(Locale.US, "%.0f", smoothSpd),
                            color = if (isOverspeed) dangerColor else Color.White,
                            fontSize = 62.sp,
                            fontWeight = FontWeight.Black,
                            style = tnum,
                        )
                        Text(
                            text = "KM/H",
                            color = lineBright.copy(alpha = 0.62f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.6.sp,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = String.format(Locale.US, "L %.0f°  •  R %.0f°", telemetry.peakLeanLeftDeg, telemetry.peakLeanRightDeg),
                            color = warnColor.copy(alpha = 0.88f),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            style = tnum,
                        )
                    }
                }

                // CENTER: Crisp Wireframe Navigation Card + Trip Hairline Grid
                Column(
                    modifier = Modifier.weight(0.42f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, if (telemetry.isRouteActive) lineBright.copy(alpha = 0.72f) else lineDim, RoundedCornerShape(10.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(
                                resolveOledTurnIcon(telemetry.nextTurnStreet, telemetry.isRouteActive),
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(30.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    if (telemetry.isRouteActive) telemetry.nextTurnText.ifBlank { "--" } else "FREE RIDE",
                                    color = Color.White,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Black,
                                    style = tnum,
                                )
                                Text(
                                    if (telemetry.isRouteActive) telemetry.nextTurnStreet.ifBlank { "Continue on route" } else "Minimal night schematic active",
                                    color = lineBright.copy(alpha = 0.72f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (telemetry.isRouteActive) {
                            Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(lineDim)) {
                                Box(modifier = Modifier.fillMaxHeight().fillMaxWidth(turnBarFrac).background(okColor))
                            }
                        }
                    }

                    // Hairline metric table
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.8.dp, lineDim, RoundedCornerShape(10.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        HorizonOledMetricRow("TRIP DISTANCE", String.format(Locale.US, "%.1f km", telemetry.coveredKm), lineBright, tnum)
                        Box(Modifier.fillMaxWidth().height(0.6.dp).background(lineDim))
                        HorizonOledMetricRow(
                            "ETA / REMAIN",
                            if (telemetry.isRouteActive) "${telemetry.etaText.ifBlank { "--" }}  •  ${String.format(Locale.US, "%.1f km", telemetry.distLeftKm)}" else "FREE",
                            lineBright,
                            tnum,
                        )
                        Box(Modifier.fillMaxWidth().height(0.6.dp).background(lineDim))
                        HorizonOledMetricRow(
                            "LIMIT / ALT",
                            "${if (overspeedLimitKmh > 0) "$overspeedLimitKmh km/h" else "OFF"}  •  ${telemetry.altitudeM} m",
                            if (isOverspeed) dangerColor else lineBright,
                            tnum,
                        )
                    }
                }

                // RIGHT: Minimal Wireframe Session & ECU Readout
                Column(
                    modifier = Modifier
                        .weight(0.22f)
                        .border(0.8.dp, lineDim, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Text("SESSION", color = lineSoft, fontSize = 8.5.sp, fontWeight = FontWeight.Black, letterSpacing = 1.1.sp)
                    HorizonOledMiniPair("TIMER", tripTimerStr, Color.White, tnum)
                    HorizonOledMiniPair("LEAN", String.format(Locale.US, "%.0f°", abs(telemetry.leanDeg)), if (abs(telemetry.leanDeg) >= 35f) warnColor else Color.White, tnum)
                    if (obdSnapshot != null) {
                        Box(Modifier.fillMaxWidth().height(0.6.dp).background(lineDim))
                        HorizonOledMiniPair("RPM", "${obdSnapshot.rpm}", Color.White, tnum)
                        HorizonOledMiniPair("GEAR", obdSnapshot.gear.ifBlank { "-" }, okColor, tnum)
                        HorizonOledMiniPair("ECT", "${obdSnapshot.coolantTempC}°C", if (obdSnapshot.coolantTempC >= 104) dangerColor else lineBright, tnum)
                    } else {
                        Box(Modifier.fillMaxWidth().height(0.6.dp).background(lineDim))
                        HorizonOledMiniPair("LIMIT", if (overspeedLimitKmh > 0) "$overspeedLimitKmh" else "OFF", warnColor, tnum)
                    }
                }
            }

            // Bottom Exit Hint
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    "TAP ANYWHERE TO RETURN TO HORIZON COCKPIT",
                    color = lineBright.copy(alpha = 0.36f),
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.3.sp,
                )
            }
        }
    }
}

@Composable
private fun HorizonOledMetricRow(label: String, value: String, valueColor: Color, tnum: TextStyle) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color(0xFFE6EEF7).copy(alpha = 0.56f), fontSize = 8.5.sp, fontWeight = FontWeight.Black, letterSpacing = 0.7.sp)
        Text(value, color = valueColor, fontSize = 11.sp, fontWeight = FontWeight.Bold, style = tnum)
    }
}

@Composable
private fun HorizonOledMiniPair(label: String, value: String, valueColor: Color, tnum: TextStyle) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(label, color = Color(0xFFE6EEF7).copy(alpha = 0.48f), fontSize = 8.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp)
        Text(value, color = valueColor, fontSize = 13.sp, fontWeight = FontWeight.Black, style = tnum)
    }
}
