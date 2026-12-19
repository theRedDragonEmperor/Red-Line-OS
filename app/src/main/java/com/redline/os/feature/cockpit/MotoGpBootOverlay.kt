package com.redline.os.feature.cockpit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val BootSubsystems = listOf("GPS LOCK", "IMU 0.0°", "OSRM ROUTE", "BLE WATCH", "ECU / OBD")

/**
 * Dramatic Landscape MotoGP Boot Splash (~2.7s):
 * - Carbon-fiber hex grid background + radial redline ambient glow
 * - Sweeping laser scanline + live subsystem boot ticker
 * - 5-light MotoGP gantry slam (spring scale + expanding shockwave ring + hot core)
 * - Metallic sheen + RGB chromatic glitch logo reveal
 * - Synchronized superbike rev & exhaust blip on LIGHTS OUT dissolve
 */
@Composable
fun MotoGpBootOverlay(
    accentColor: Color,
    onGantryLight: (Int) -> Unit = {},
    onLightsOut: () -> Unit = {},
    onFinished: () -> Unit
) {
    var litCount by remember { mutableIntStateOf(0) }
    var lightsOut by remember { mutableStateOf(false) }
    var glitchShiftPx by remember { mutableFloatStateOf(0f) }
    val shockwave = remember { Animatable(0f) }
    val progress = remember { Animatable(0f) }

    val infinite = rememberInfiniteTransition(label = "bootLoops")
    val scanlineY by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1350, easing = LinearEasing), RepeatMode.Restart),
        label = "scanline"
    )
    val sheenX by infinite.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(tween(1200, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "metallicSheen"
    )

    LaunchedEffect(Unit) {
        // Kick off progress line smoothly
        launch {
            progress.animateTo(1f, animationSpec = tween(2200, easing = LinearEasing))
        }
        // Brief metallic glitch snap on logo entrance
        launch {
            val offsets = listOf(10f, -8f, 6f, -3f, 0f)
            for (o in offsets) {
                glitchShiftPx = o
                delay(55L)
            }
        }
        // 5-light starting-grid gantry slam sequence
        for (i in 1..5) {
            delay(330L)
            litCount = i
            onGantryLight(i)
            launch {
                shockwave.snapTo(0.05f)
                shockwave.animateTo(1f, animationSpec = tween(320, easing = FastOutSlowInEasing))
            }
        }
        delay(290L)
        // LIGHTS OUT launch!
        lightsOut = true
        onLightsOut()
        launch {
            glitchShiftPx = -9f
            delay(65L)
            glitchShiftPx = 7f
            delay(55L)
            glitchShiftPx = 0f
        }
        launch {
            shockwave.snapTo(0.05f)
            shockwave.animateTo(1.6f, animationSpec = tween(560, easing = FastOutSlowInEasing))
        }
        delay(720L)
        onFinished()
    }

    val overlayAlpha by animateFloatAsState(
        targetValue = if (lightsOut) 0f else 1f,
        animationSpec = tween(680, easing = FastOutSlowInEasing),
        label = "bootFade"
    )
    val overlayScale by animateFloatAsState(
        targetValue = if (lightsOut) 1.07f else 1f,
        animationSpec = tween(680, easing = FastOutSlowInEasing),
        label = "bootZoom"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(overlayAlpha)
            .scale(overlayScale)
            .background(Color(0xFF040406))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onFinished
            )
    ) {
        // Carbon-fiber Hex Grid + Redline Ambient Glow + Shockwave + Scanline
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val center = Offset(w / 2f, h / 2f)

            // Subtle carbon hex grid pattern
            val hexR = 26f
            val hexH = (hexR * kotlin.math.sqrt(3.0)).toFloat()
            val hexColor = Color.White.copy(alpha = 0.045f)
            var col = 0
            var x = 0f
            while (x < w + hexR * 2) {
                val yOffset = if (col % 2 == 0) 0f else hexH / 2f
                var y = -hexH + yOffset
                while (y < h + hexH) {
                    val path = Path()
                    for (k in 0..5) {
                        val angle = Math.toRadians((60 * k).toDouble())
                        val px = x + (hexR * cos(angle)).toFloat()
                        val py = y + (hexR * sin(angle)).toFloat()
                        if (k == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    path.close()
                    drawPath(path, color = hexColor, style = Stroke(width = 1f))
                    y += hexH
                }
                x += hexR * 1.5f
                col++
            }

            // Dynamic redline ambient radial glow behind gantry
            val glowColor = if (lightsOut) Color(0xFF22C55E) else accentColor
            val glowAlpha = if (lightsOut) 0.36f else (0.10f + litCount * 0.045f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowColor.copy(alpha = glowAlpha), Color.Transparent),
                    center = center,
                    radius = w * 0.42f
                ),
                radius = w * 0.42f,
                center = center
            )

            // Expanding shockwave pulse ring on each gantry slam & launch
            if (shockwave.value > 0f && shockwave.value < 1.58f) {
                val ringAlpha = (1f - (shockwave.value / 1.6f)).coerceIn(0f, 1f) * 0.55f
                drawCircle(
                    color = glowColor.copy(alpha = ringAlpha),
                    radius = 80f + shockwave.value * (w * 0.46f),
                    center = center,
                    style = Stroke(width = if (lightsOut) 6f else 3f)
                )
            }

            // Laser scanline sweep
            val sy = scanlineY * h
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, accentColor.copy(alpha = 0.22f), Color.Transparent),
                    startY = sy - 22f,
                    endY = sy + 22f
                ),
                topLeft = Offset(0f, sy - 22f),
                size = androidx.compose.ui.geometry.Size(w, 44f)
            )
            drawLine(
                color = accentColor.copy(alpha = 0.55f),
                start = Offset(0f, sy),
                end = Offset(w, sy),
                strokeWidth = 1.5f
            )
        }

        // Center Gantry + Glitch/Metallic Wordmark
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Starting-Grid Gantry Housing + 5 Slamming Pods
            Row(
                modifier = Modifier
                    .fillMaxWidth(0.62f)
                    .background(Color(0xFF0A0A0E).copy(alpha = 0.92f), RoundedCornerShape(14.dp))
                    .border(1.5.dp, if (lightsOut) Color(0xFF22C55E).copy(alpha = 0.7f) else Color(0xFF26262F), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (i in 1..5) {
                    val activeRed = !lightsOut && i <= litCount
                    val activeGreen = lightsOut
                    val podScale by animateFloatAsState(
                        targetValue = if (activeRed || activeGreen) 1.08f else 0.94f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
                        label = "podScale$i"
                    )
                    val podColor = when {
                        activeGreen -> Color(0xFF22C55E)
                        activeRed -> accentColor
                        else -> Color(0xFF1A1A22)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(26.dp)
                            .scale(podScale)
                            .clip(RoundedCornerShape(7.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = if (activeRed || activeGreen) {
                                        listOf(Color.White.copy(alpha = 0.85f), podColor, podColor)
                                    } else {
                                        listOf(podColor, podColor)
                                    }
                                )
                            )
                            .border(
                                1.dp,
                                if (activeRed || activeGreen) Color.White.copy(alpha = 0.75f) else Color(0xFF2A2A35),
                                RoundedCornerShape(7.dp)
                            )
                    )
                }
            }

            // Metallic / Chromatic Glitch "REDLINE OS" Logo Reveal
            Box(contentAlignment = Alignment.Center) {
                if (glitchShiftPx != 0f) {
                    Text(
                        text = "REDLINE OS",
                        color = Color(0xFF38BDF8).copy(alpha = 0.65f),
                        fontSize = 42.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 7.sp,
                        modifier = Modifier.offset { IntOffset((-glitchShiftPx).roundToInt(), 0) }
                    )
                    Text(
                        text = "REDLINE OS",
                        color = accentColor.copy(alpha = 0.75f),
                        fontSize = 42.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 7.sp,
                        modifier = Modifier.offset { IntOffset(glitchShiftPx.roundToInt(), 0) }
                    )
                }

                Text(
                    text = "REDLINE OS",
                    fontSize = 42.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 7.sp,
                    style = TextStyle(
                        brush = Brush.linearGradient(
                            colorStops = arrayOf(
                                (sheenX - 0.35f).coerceIn(0f, 1f) to Color(0xFFD4D4D8),
                                sheenX.coerceIn(0f, 1f) to Color.White,
                                (sheenX + 0.35f).coerceIn(0f, 1f) to Color(0xFF9CA3AF)
                            )
                        )
                    )
                )
            }

            // Launch status subtitle
            Text(
                text = if (lightsOut) "LIGHTS OUT • LAUNCH" else "TACTICAL MOTORSPORT COCKPIT",
                color = if (lightsOut) Color(0xFF22C55E) else accentColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 3.sp
            )
        }

        // Bottom Live Telemetry Boot Ticker + Thin Progress Bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 32.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BootSubsystems.forEachIndexed { idx, label ->
                    val ready = idx < litCount || lightsOut
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(
                                    if (ready) Color(0xFF22C55E) else Color(0xFFF59E0B).copy(alpha = 0.7f),
                                    CircleShape
                                )
                        )
                        Text(
                            text = label,
                            color = if (ready) Color.White else Color(0xFF6B7280),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .height(2.5.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFF1F1F27))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.value.coerceIn(0f, 1f))
                        .height(2.5.dp)
                        .background(if (lightsOut) Color(0xFF22C55E) else accentColor)
                )
            }
        }
    }
}
