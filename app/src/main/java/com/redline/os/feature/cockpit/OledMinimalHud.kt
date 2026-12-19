package com.redline.os.feature.cockpit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.redline.os.core.model.CockpitTelemetryState
import com.redline.os.feature.telemetry.ObdSnapshot

/**
 * Phase 4 OLED Minimal HUD (#000000) for thermal protection & night highway focus.
 * Shows live speed, next turn, and optional OBD-II Gear • RPM • Coolant °C chip.
 */
@Composable
fun OledMinimalHud(
    telemetry: CockpitTelemetryState,
    accentColor: Color,
    isThermalAuto: Boolean,
    obdSnapshot: ObdSnapshot? = null,
    onExit: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(onClick = onExit)
            .padding(24.dp)
    ) {
        if (isThermalAuto) {
            Text(
                "THERMAL SAVER ACTIVE",
                color = Color(0xFFF59E0B),
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.sp,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }

        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "${telemetry.speedKmh.toInt()}",
                color = Color.White,
                fontSize = 96.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                text = "KM/H",
                color = accentColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 3.sp
            )
            Text(
                text = "${telemetry.nextTurnText} • ${telemetry.nextTurnStreet}",
                color = Color(0xFF9CA3AF),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )

            if (obdSnapshot != null && obdSnapshot.connected) {
                Row(
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .background(Color(0xFF101014), RoundedCornerShape(10.dp))
                        .border(1.dp, Color(0xFF27272A), RoundedCornerShape(10.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("GEAR ${obdSnapshot.gear}", color = accentColor, fontSize = 12.sp, fontWeight = FontWeight.Black)
                    Text("${obdSnapshot.rpm} RPM", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("${obdSnapshot.coolantTempC}°C", color = Color(0xFF38BDF8), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Text(
            "Tap anywhere to return to Cockpit",
            color = Color(0xFF52525B),
            fontSize = 11.sp,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}
