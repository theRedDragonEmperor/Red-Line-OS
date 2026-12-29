package com.redline.os.feature.safety

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.redline.os.core.ui.theme.GlassTopReflection
import com.redline.os.core.ui.theme.LocalRedLineBrushes
import com.redline.os.core.ui.theme.LocalRedLineUiTokens
import kotlinx.coroutines.delay
import java.util.Locale

private const val SOS_COUNTDOWN_SECONDS = 18

/**
 * Smooth 60-120fps Radial 18s Crash SOS Takeover + Sonar Radar Wave + Medical ICE Card.
 * Automatically dispatches pinpoint GPS SMS to all configured emergency contacts when countdown ends.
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
    var secsLeft by remember { mutableIntStateOf(SOS_COUNTDOWN_SECONDS) }
    var sent by remember { mutableStateOf(false) }

    val primaryDialNumber = remember(emergencyPhone) {
        SosEmergencyDispatcher.parseEmergencyContacts(emergencyPhone).firstOrNull() ?: "112"
    }
    val contactCount = remember(emergencyPhone) {
        SosEmergencyDispatcher.parseEmergencyContacts(emergencyPhone)
            .count { it != "112" && it.length >= 7 }
    }

    LaunchedEffect(sent) {
        if (sent) return@LaunchedEffect
        while (secsLeft > 0) {
            onSosBeep()
            delay(1000L)
            secsLeft -= 1
        }
        if (!sent) {
            sent = true
            onDispatched()
        }
    }

    val ringColor by animateColorAsState(
        targetValue = if (sent) Color(0xFF22C55E) else Color(0xFFEF4444),
        animationSpec = tween(350),
        label = "sosRingColor",
    )
    val sweepAngleState = animateFloatAsState(
        targetValue = if (sent) 360f else (secsLeft / SOS_COUNTDOWN_SECONDS.toFloat()) * 360f,
        animationSpec = tween(durationMillis = if (sent) 350 else 950, easing = LinearEasing),
        label = "sosSweep",
    )
    val sonar = rememberInfiniteTransition(label = "sosSonar")
    val sonarProgress = sonar.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1150, easing = LinearEasing), RepeatMode.Restart),
        label = "sonarWave",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF3A0A10),
                        Color(0xFF1B0508),
                        Color(0xFF0A0305),
                    ),
                ),
            )
            .padding(22.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    if (sent) "SOS DISPATCHED • ${dispatchStatus ?: "GPS PIN SENT"}"
                    else "IMPACT DETECTED (>${String.format(Locale.US, "%.1f", impactG)}G)",
                    color = ringColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp,
                )
                Text(
                    if (contactCount > 0) "Will auto-send pinpoint location to $contactCount emergency contact${if (contactCount > 1) "s" else ""}"
                    else "No personal ICE number saved — will open SMS / call 112",
                    color = Color(0xFFFECACA),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                "GPS: $gpsLabel",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Smooth Radial 18s Countdown Arc + Expanding Sonar Ring
            Box(
                modifier = Modifier
                    .size(182.dp)
                    .drawBehind {
                        val baseR = size.minDimension * 0.42f
                        if (!sent) {
                            val sp = sonarProgress.value
                            drawCircle(
                                color = ringColor.copy(alpha = (1f - sp) * 0.45f),
                                radius = baseR + sp * 46.dp.toPx(),
                                style = Stroke(width = 3.dp.toPx()),
                            )
                        }
                        val strokeW = 14.dp.toPx()
                        drawArc(
                            color = Color.White.copy(alpha = 0.14f),
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round),
                        )
                        drawArc(
                            color = ringColor,
                            startAngle = -90f,
                            sweepAngle = sweepAngleState.value,
                            useCenter = false,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round),
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (sent) "SENT" else "${secsLeft}s",
                        color = Color.White,
                        fontSize = 42.sp,
                        fontWeight = FontWeight.Black,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                    Text(
                        if (sent) "LOCATION SENT" else "AUTO SEND",
                        color = ringColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            val ui = LocalRedLineUiTokens.current
            val isHorizon = LocalRedLineBrushes.current.isHorizon
            val iceShape = RoundedCornerShape(ui.overlayCorner)
            // Adaptive Medical ICE Card (Liquid Glass crystal or sharp Horizon CAD wireframe)
            Column(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            colors = if (isHorizon) {
                                listOf(Color(0xEE101821), Color(0xF00D141C))
                            } else {
                                listOf(
                                    Color.White.copy(alpha = 0.14f),
                                    Color(0xFF14070A).copy(alpha = 0.78f),
                                    Color(0xFF0A0406).copy(alpha = 0.86f),
                                )
                            },
                        ),
                        iceShape,
                    )
                    .border(
                        if (isHorizon) 1.dp else 1.3.dp,
                        Brush.linearGradient(
                            colors = if (isHorizon) {
                                listOf(ringColor.copy(alpha = 0.85f), Color(0xFFE6EEF7).copy(alpha = 0.55f))
                            } else {
                                listOf(
                                    Color.White.copy(alpha = 0.56f),
                                    ringColor.copy(alpha = 0.72f),
                                    Color.White.copy(alpha = 0.22f),
                                )
                            },
                        ),
                        iceShape,
                    )
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                GlassTopReflection()
                Text("RESPONDER ICE INFO", color = Color(0xFFFCA5A5), fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.1.sp)
                Text("Rider: $riderName  •  Blood: $bloodGroup", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("Allergies: $allergies", color = Color(0xFFE5E7EB), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "ICE ($emergencyContactName): $emergencyPhone",
                    color = Color(0xFF4ADE80),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text("Bike Plate: $bikePlate", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }
        }

        val btnShape = RoundedCornerShape(if (LocalRedLineBrushes.current.isHorizon) 10.dp else 999.dp)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = onCancel,
                colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                shape = btnShape,
                modifier = Modifier.weight(1.4f).height(56.dp),
            ) {
                Text("✓ I'M OK — CANCEL SOS", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 14.sp)
            }
            Button(
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$primaryDialNumber")))
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                shape = btnShape,
                modifier = Modifier.weight(0.9f).height(56.dp),
            ) {
                Text("CALL ICE", color = Color.White, fontWeight = FontWeight.Black, fontSize = 13.sp)
            }
            Button(
                onClick = {
                    if (!sent) {
                        sent = true
                        onDispatched()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B)),
                shape = btnShape,
                modifier = Modifier.weight(0.8f).height(56.dp),
            ) {
                Text("SEND NOW", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 13.sp)
            }
        }
    }
}
