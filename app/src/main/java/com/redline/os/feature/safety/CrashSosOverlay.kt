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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Smooth 60-120fps Radial 15s Crash SOS Takeover + Sonar Radar Wave + Medical ICE Card.
 */
@Composable
fun CrashSosOverlay(
    impactG: Float,
    gpsLabel: String,
    bloodGroup: String = "O+",
    allergies: String = "None",
    emergencyPhone: String = "112",
    bikePlate: String = "MH-12-RL-2026",
    onSosBeep: () -> Unit = {},
    onCancel: () -> Unit,
    onDispatched: () -> Unit
) {
    val context = LocalContext.current
    var secsLeft by remember { mutableIntStateOf(15) }
    var sent by remember { mutableStateOf(false) }

    LaunchedEffect(sent) {
        if (sent) return@LaunchedEffect
        while (secsLeft > 0) {
            onSosBeep()
            delay(1000L)
            secsLeft -= 1
        }
        sent = true
        onDispatched()
    }

    val ringColor by animateColorAsState(
        targetValue = if (sent) Color(0xFF22C55E) else Color(0xFFEF4444),
        animationSpec = tween(350),
        label = "sosRingColor"
    )
    // Smooth continuous radial sweep instead of jerky 1s jumps
    val sweepAngleState = animateFloatAsState(
        targetValue = if (sent) 360f else (secsLeft / 15f) * 360f,
        animationSpec = tween(durationMillis = if (sent) 350 else 950, easing = LinearEasing),
        label = "sosSweep"
    )
    val sonar = rememberInfiniteTransition(label = "sosSonar")
    val sonarProgress = sonar.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1150, easing = LinearEasing), RepeatMode.Restart),
        label = "sonarWave"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1A0507))
            .padding(22.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (sent) "SOS DISPATCHED • GPS SENT" else "IMPACT DETECTED (>${String.format(Locale.US, "%.1f", impactG)}G)",
                color = ringColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp
            )
            Text("GPS: $gpsLabel", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Smooth Radial 15s Countdown Arc + Expanding Sonar Ring (drawBehind skips extra node)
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
                                style = Stroke(width = 3.dp.toPx())
                            )
                        }
                        val strokeW = 14.dp.toPx()
                        drawArc(
                            color = Color.White.copy(alpha = 0.14f),
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = ringColor,
                            startAngle = -90f,
                            sweepAngle = sweepAngleState.value,
                            useCenter = false,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (sent) "SENT" else "${secsLeft}s",
                        color = Color.White,
                        fontSize = 42.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        if (sent) "SMS PIN OK" else "AUTO SOS",
                        color = ringColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Medical ICE Card
            Column(
                modifier = Modifier
                    .background(Color(0xFF0B0506), RoundedCornerShape(14.dp))
                    .border(1.dp, ringColor.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text("RESPONDER ICE INFO", color = Color(0xFFFCA5A5), fontSize = 10.sp, fontWeight = FontWeight.Black)
                Text("Blood: $bloodGroup  •  Allergies: $allergies", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("Contact: $emergencyPhone", color = Color(0xFF4ADE80), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("Bike Plate: $bikePlate", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = onCancel,
                colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1.4f).height(56.dp)
            ) {
                Text("✓ I'M OK — CANCEL SOS", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 14.sp)
            }
            Button(
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$emergencyPhone")))
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(0.9f).height(56.dp)
            ) {
                Text("CALL 112 / ICE", color = Color.White, fontWeight = FontWeight.Black, fontSize = 13.sp)
            }
            Button(
                onClick = {
                    sent = true
                    onDispatched()
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(0.8f).height(56.dp)
            ) {
                Text("SEND NOW", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 13.sp)
            }
        }
    }
}
