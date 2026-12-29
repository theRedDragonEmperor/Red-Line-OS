package com.redline.os.feature.safety

import android.content.Intent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.redline.os.core.ui.theme.GlassTopReflection
import com.redline.os.core.ui.theme.LocalRedLineBrushes
import com.redline.os.core.ui.theme.LocalRedLineUiTokens
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin
import kotlin.time.Duration.Companion.seconds

private const val SOS_COUNTDOWN_SECONDS = 18

/**
 * Adaptive Crash SOS Emergency Takeover (Horizon Blueprint CAD wireframe & Liquid Glass).
 * Counts down 18s with radial gauge + sonar pulse before automatically dispatching
 * pinpoint GPS SMS alerts to all saved ICE emergency contacts.
 */
@Composable
fun CrashSosOverlay(
    impactG: Float,
    gpsLabel: String,
    riderName: String = "Rider",
    bloodGroup: String = "O+",
    allergies: String = "None",
    emergencyContactName: String = "Emergency",
    emergencyPhone: String = "112",
    bikePlate: String = "--",
    dispatchStatus: String? = null,
    onSosBeep: () -> Unit = {},
    onCancel: () -> Unit,
    onDispatched: () -> Unit,
) {
    val context = LocalContext.current
    val ui = LocalRedLineUiTokens.current
    val isHorizon = LocalRedLineBrushes.current.isHorizon
    var secsLeft by remember { mutableIntStateOf(SOS_COUNTDOWN_SECONDS) }
    var sent by remember { mutableStateOf(value = false) }
    val tnum = remember { TextStyle(fontFeatureSettings = "tnum") }

    val primaryDialNumber = remember(emergencyPhone) {
        SosEmergencyDispatcher.parseEmergencyContacts(emergencyPhone).firstOrNull() ?: "112"
    }
    val contactCount = remember(emergencyPhone) {
        SosEmergencyDispatcher.parseEmergencyContacts(emergencyPhone)
            .count { (it != "112") && (it.length >= 7) }
    }

    LaunchedEffect(sent) {
        if (sent) return@LaunchedEffect
        while (secsLeft > 0) {
            onSosBeep()
            delay(1.seconds)
            secsLeft -= 1
        }
        if (!sent) {
            sent = true
            onDispatched()
        }
    }

    val ringColor by animateColorAsState(
        targetValue = if (sent) Color(0xFF34D399) else Color(0xFFEF4444),
        animationSpec = tween(320),
        label = "sosRingColor",
    )
    val sweepAngleState = animateFloatAsState(
        targetValue = if (sent) 360f else (secsLeft / SOS_COUNTDOWN_SECONDS.toFloat()) * 360f,
        animationSpec = tween(durationMillis = if (sent) 350 else 920, easing = LinearEasing),
        label = "sosSweep",
    )
    val sonar = rememberInfiniteTransition(label = "sosSonar")
    val sonarProgress = sonar.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1150, easing = LinearEasing), RepeatMode.Restart),
        label = "sonarWave",
    )
    val blinkAlpha = sonar.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(520, easing = LinearEasing), RepeatMode.Reverse),
        label = "sosBlink",
    )

    val wireLine = Color(0xFFE6EEF7)
    val cardShape = RoundedCornerShape(if (isHorizon) 12.dp else ui.overlayCorner)
    val btnShape = RoundedCornerShape(if (isHorizon) 10.dp else 999.dp)
    val backdropBrush = remember(isHorizon, sent) {
        if (isHorizon) {
            Brush.verticalGradient(
                listOf(
                    if (sent) Color(0xFF0A1A16) else Color(0xFF1B1014),
                    Color(0xFF0D131A),
                    Color(0xFF090D12),
                ),
            )
        } else {
            Brush.radialGradient(
                listOf(
                    if (sent) Color(0xFF0A2E20) else Color(0xFF3A0A10),
                    Color(0xFF170609),
                    Color(0xFF090305),
                ),
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(backdropBrush)
            .then(
                if (isHorizon) Modifier.border(2.dp, ringColor.copy(alpha = 0.65f))
                else Modifier,
            )
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // 1. Tactical Header Rail
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(if (isHorizon) Color(0xD8101821) else Color.White.copy(alpha = 0.06f))
                .border(1.dp, ringColor.copy(alpha = 0.65f), cardShape)
                .padding(horizontal = 14.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(if (isHorizon) 7.dp else 999.dp))
                        .background(ringColor.copy(alpha = 0.20f))
                        .border(1.dp, ringColor.copy(alpha = 0.72f), RoundedCornerShape(if (isHorizon) 7.dp else 999.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (sent) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = ringColor,
                        modifier = Modifier.size(17.dp),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(if (isHorizon) RoundedCornerShape(2.dp) else CircleShape)
                                .background(ringColor.copy(alpha = if (sent) 1f else blinkAlpha.value)),
                        )
                        Text(
                            if (sent) "SOS DISPATCHED • ${dispatchStatus ?: "GPS PIN SENT"}"
                            else "IMPACT DETECTED  •  >${String.format(Locale.US, "%.1f", impactG)}G",
                            color = if (isHorizon) Color.White else ringColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.9.sp,
                            style = tnum,
                        )
                    }
                    Text(
                        if (contactCount > 0) "Auto-SMS pinpoint GPS to $contactCount emergency contact${if (contactCount > 1) "s" else ""}"
                        else "No personal ICE number saved — will prompt SMS / call 112",
                        color = wireLine.copy(alpha = 0.74f),
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(if (isHorizon) 7.dp else 999.dp))
                    .background(Color.Black.copy(alpha = 0.36f))
                    .border(0.8.dp, wireLine.copy(alpha = 0.36f), RoundedCornerShape(if (isHorizon) 7.dp else 999.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(Icons.Rounded.MyLocation, null, tint = Color(0xFF34D399), modifier = Modifier.size(12.dp))
                Text(gpsLabel, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, style = tnum)
            }
        }

        // 2. Center Split: Precision Radial Countdown | Structured Medical ICE Card
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .weight(0.42f)
                    .fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(196.dp)
                        .drawBehind {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val baseR = size.minDimension * 0.42f
                            if (!sent) {
                                val sp = sonarProgress.value
                                drawCircle(
                                    color = ringColor.copy(alpha = (1f - sp) * 0.42f),
                                    radius = baseR + sp * 36.dp.toPx(),
                                    style = Stroke(width = if (isHorizon) 1.5.dp.toPx() else 2.5.dp.toPx()),
                                )
                            }
                            if (isHorizon) {
                                // 36 precision CAD ticks around the countdown ring
                                for (i in 0 until 36) {
                                    val ang = Math.toRadians((i * 10.0) - 90.0)
                                    val major = i % 3 == 0
                                    val rOut = baseR + 10.dp.toPx()
                                    val rIn = rOut - if (major) 7.dp.toPx() else 4.dp.toPx()
                                    drawLine(
                                        color = if (major) wireLine.copy(alpha = 0.56f) else wireLine.copy(alpha = 0.22f),
                                        start = Offset(cx + (rIn * cos(ang)).toFloat(), cy + (rIn * sin(ang)).toFloat()),
                                        end = Offset(cx + (rOut * cos(ang)).toFloat(), cy + (rOut * sin(ang)).toFloat()),
                                        strokeWidth = if (major) 1.3.dp.toPx() else 0.8.dp.toPx(),
                                    )
                                }
                            }
                            val strokeW = if (isHorizon) 7.dp.toPx() else 12.dp.toPx()
                            val arcTopLeft = Offset(cx - baseR, cy - baseR)
                            val arcSize = Size(baseR * 2f, baseR * 2f)
                            drawArc(
                                color = wireLine.copy(alpha = 0.14f),
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = arcTopLeft,
                                size = arcSize,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round),
                            )
                            drawArc(
                                color = ringColor,
                                startAngle = -90f,
                                sweepAngle = sweepAngleState.value,
                                useCenter = false,
                                topLeft = arcTopLeft,
                                size = arcSize,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round),
                            )
                            if (!sent && sweepAngleState.value > 4f) {
                                val tipAng = Math.toRadians((sweepAngleState.value - 90f).toDouble())
                                val tipPos = Offset(
                                    cx + (baseR * cos(tipAng)).toFloat(),
                                    cy + (baseR * sin(tipAng)).toFloat(),
                                )
                                drawCircle(Color.White, radius = 4.dp.toPx(), center = tipPos)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (sent) "SENT" else "${secsLeft}s",
                            color = Color.White,
                            fontSize = if (sent) 30.sp else 46.sp,
                            fontWeight = FontWeight.Black,
                            style = tnum,
                        )
                        Text(
                            if (sent) "LOCATION DISPATCHED" else "AUTO SEND IN",
                            color = ringColor,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp,
                        )
                    }
                }
            }

            // Structured Responder Medical ICE Card (2x2 clean grid + blood badge)
            Column(
                modifier = Modifier
                    .weight(0.58f)
                    .clip(cardShape)
                    .background(
                        Brush.verticalGradient(
                            if (isHorizon) listOf(Color(0xE8101821), Color(0xF00B1219))
                            else listOf(Color.White.copy(alpha = 0.12f), Color(0xFF14070A).copy(alpha = 0.84f)),
                        ),
                    )
                    .border(
                        if (isHorizon) 1.dp else 1.2.dp,
                        if (isHorizon) wireLine.copy(alpha = 0.56f) else ringColor.copy(alpha = 0.65f),
                        cardShape,
                    )
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!isHorizon) GlassTopReflection()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Shield, null, tint = Color(0xFFFCA5A5), modifier = Modifier.size(14.dp))
                        Text(
                            "RESPONDER MEDICAL ICE",
                            color = if (isHorizon) wireLine else Color(0xFFFCA5A5),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(if (isHorizon) 6.dp else 999.dp))
                            .background(Color(0xFFEF4444).copy(alpha = 0.24f))
                            .border(1.dp, Color(0xFFEF4444).copy(alpha = 0.85f), RoundedCornerShape(if (isHorizon) 6.dp else 999.dp))
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                    ) {
                        Text(bloodGroup.ifBlank { "—" }, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black)
                    }
                }

                Box(Modifier.fillMaxWidth().height(0.7.dp).background(wireLine.copy(alpha = 0.18f)))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SosInfoTile("RIDER", riderName.ifBlank { "Rider" }, Color.White, isHorizon, Modifier.weight(1f))
                    SosInfoTile("BIKE PLATE", bikePlate.ifBlank { "—" }, Color.White, isHorizon, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SosInfoTile("ALLERGIES", allergies.ifBlank { "None" }, Color(0xFFFDE68A), isHorizon, Modifier.weight(1f))
                    SosInfoTile(
                        "ICE • ${emergencyContactName.ifBlank { "Emergency" }.uppercase(Locale.US)}",
                        emergencyPhone.ifBlank { "112" },
                        Color(0xFF4ADE80),
                        isHorizon,
                        Modifier.weight(1f),
                    )
                }
            }
        }

        // 3. Bottom Glove-Friendly Action Bar
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onCancel,
                colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                shape = btnShape,
                modifier = Modifier.weight(1.45f).height(52.dp),
            ) {
                Text("✓  I'M OK — CANCEL SOS", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 13.5.sp)
            }
            Button(
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_DIAL, "tel:$primaryDialNumber".toUri()))
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                shape = btnShape,
                modifier = Modifier.weight(0.85f).height(52.dp),
            ) {
                Icon(Icons.Rounded.Call, null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("CALL ICE", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.5.sp)
            }
            Button(
                onClick = {
                    if (!sent) {
                        sent = true
                        onDispatched()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = if (sent) Color(0xFF10B981) else Color(0xFFF59E0B)),
                shape = btnShape,
                modifier = Modifier.weight(0.85f).height(52.dp),
            ) {
                Icon(
                    if (sent) Icons.Rounded.CheckCircle else Icons.AutoMirrored.Rounded.Send,
                    null,
                    tint = Color.Black,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(if (sent) "SENT" else "SEND NOW", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 12.5.sp)
            }
        }
    }
}

@Composable
private fun SosInfoTile(
    label: String,
    value: String,
    valueColor: Color,
    isHorizon: Boolean,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(if (isHorizon) 8.dp else 12.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(Color.Black.copy(alpha = 0.28f))
            .border(0.75.dp, Color(0xFFE6EEF7).copy(alpha = if (isHorizon) 0.26f else 0.14f), shape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            label,
            color = Color(0xFFE6EEF7).copy(alpha = 0.56f),
            fontSize = 8.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.7.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            value,
            color = valueColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
