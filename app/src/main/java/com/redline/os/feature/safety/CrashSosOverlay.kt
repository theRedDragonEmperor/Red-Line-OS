package com.redline.os.feature.safety

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * Phase 5 Radial 15s Crash SOS Takeover + High-Contrast Medical ICE Card.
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

    val ringColor = if (sent) Color(0xFF22C55E) else Color(0xFFEF4444)
    val sweepAngle = if (sent) 360f else (secsLeft / 15f) * 360f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1A0507))
            .padding(22.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (sent) "SOS DISPATCHED • GPS SENT" else "IMPACT DETECTED (>${String.format("%.1f", impactG)}G)",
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
            // Radial 15s Countdown Arc
            Box(modifier = Modifier.size(168.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawArc(
                        color = Color.White.copy(alpha = 0.14f),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = sweepAngle,
                        useCenter = false,
                        style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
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
