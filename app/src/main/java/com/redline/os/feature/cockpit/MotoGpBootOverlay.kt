package com.redline.os.feature.cockpit

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.redline.os.R
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

private val BootSubsystems = listOf("GPS", "IMU 0°", "OSRM", "BLE", "AUDIO")
private val CarbonDark = Color(0xFF06070B)
private val RedlineCrimson = Color(0xFFEF4444)
private val LaunchGreen = Color(0xFF22C55E)

/**
 * Dark Carbon Emblem + Arc Tachometer Sweep (0 -> 14k RPM) + Split Doors / Shutter Reveal:
 * - Synchronous painterResource logo centered inside machined dark carbon tachometer ring
 * - Animated 240-degree RPM arc sweep with micro-ticks, glowing tip dot & redline zone (11k–14k)
 * - Smooth Split-Door Shutter exit slides left & right halves cleanly away to unveil the live cockpit!
 */
@Composable
fun MotoGpBootOverlay(
    accentColor: Color,
    onGantryLight: (Int) -> Unit = {},
    onLightsOut: () -> Unit = {},
    onFinished: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val currentOnFinished by rememberUpdatedState(onFinished)
    val currentOnGantryLight by rememberUpdatedState(onGantryLight)
    val currentOnLightsOut by rememberUpdatedState(onLightsOut)

    val rpmFrac = remember { Animatable(0f) } // 0f -> 1f (0..14,000 RPM)
    val shutterOpen = remember { Animatable(0f) } // 0f = closed, 1f = split wide open
    val emblemAlpha = remember { Animatable(0f) }
    var readyStep by remember { mutableIntStateOf(0) }
    var launched by remember { mutableStateOf(false) }
    var isExiting by remember { mutableStateOf(false) }
    var finishedDispatched by remember { mutableStateOf(false) }

    val activeAccent by animateColorAsState(
        targetValue = if (launched) LaunchGreen else if (rpmFrac.value > 0.78f) RedlineCrimson else accentColor,
        animationSpec = tween(220),
        label = "tachAccent"
    )

    fun triggerShutterExit(fast: Boolean) {
        if (isExiting) return
        isExiting = true
        scope.launch {
            shutterOpen.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = if (fast) 280 else 640, easing = FastOutSlowInEasing)
            )
            if (!finishedDispatched) {
                finishedDispatched = true
                currentOnFinished()
            }
        }
    }

    LaunchedEffect(Unit) {
        launch { emblemAlpha.animateTo(1f, tween(380, easing = FastOutSlowInEasing)) }

        // Crisp rev sweep 0 -> 14k RPM with climbing beeps synced to 5 milestones
        launch {
            rpmFrac.animateTo(1f, tween(1650, easing = FastOutSlowInEasing))
        }
        for (step in 1..5) {
            if (isExiting) return@LaunchedEffect
            readyStep = step
            currentOnGantryLight(step)
            delay(310L)
        }

        if (isExiting) return@LaunchedEffect
        launched = true
        currentOnLightsOut()
        delay(260L)
        triggerShutterExit(fast = false)
    }

    val rpmValue = (rpmFrac.value * 14000f).toInt()
    val contentAlpha = (emblemAlpha.value * (1f - shutterOpen.value * 1.45f)).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { triggerShutterExit(fast = true) }
    ) {
        // Split-Door Left Shutter Panel
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.502f)
                .align(Alignment.CenterStart)
                .graphicsLayer {
                    translationX = -size.width * shutterOpen.value
                }
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFF040507), Color(0xFF0B0D13))
                    )
                )
        ) {
            // Subtle glowing center seam edge (ignites cleanly as shutter doors split open)
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(2.dp)
                    .fillMaxHeight()
                    .graphicsLayer { alpha = (shutterOpen.value * 2.8f).coerceIn(0f, 0.85f) }
                    .background(activeAccent)
            )
        }

        // Split-Door Right Shutter Panel
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.502f)
                .align(Alignment.CenterEnd)
                .graphicsLayer {
                    translationX = size.width * shutterOpen.value
                }
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFF0B0D13), Color(0xFF040507))
                    )
                )
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(2.dp)
                    .fillMaxHeight()
                    .graphicsLayer { alpha = (shutterOpen.value * 2.8f).coerceIn(0f, 0.85f) }
                    .background(activeAccent)
            )
        }

        // Center Dark Carbon Emblem + 240° Arc Tachometer Sweep (0 -> 14k RPM)
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(270.dp)
                .graphicsLayer {
                    alpha = contentAlpha
                    val s = 0.90f + emblemAlpha.value * 0.10f + shutterOpen.value * 0.08f
                    scaleX = s
                    scaleY = s
                },
            contentAlignment = Alignment.Center
        ) {
            // Subtle carbon radial vignette
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeW = 14.dp.toPx()
                val pad = 16.dp.toPx()
                val arcSize = Size(size.width - pad * 2f, size.height - pad * 2f)
                val topLeft = Offset(pad, pad)
                val startAngle = 150f
                val totalSweep = 240f
                val cx = size.width / 2f
                val cy = size.height / 2f
                val radius = arcSize.width / 2f

                // Track arc
                drawArc(
                    color = Color(0xFF1A1E28),
                    startAngle = startAngle,
                    sweepAngle = totalSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
                // Redline zone (11k -> 14k RPM)
                drawArc(
                    color = RedlineCrimson.copy(alpha = 0.35f),
                    startAngle = startAngle + totalSweep * 0.78f,
                    sweepAngle = totalSweep * 0.22f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
                // Active RPM sweep arc
                val curSweep = totalSweep * rpmFrac.value.coerceIn(0f, 1f)
                drawArc(
                    color = activeAccent,
                    startAngle = startAngle,
                    sweepAngle = curSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )

                // Micro-ticks (0..14k)
                val tickCount = 28
                for (i in 0..tickCount) {
                    val frac = i.toFloat() / tickCount
                    val angRad = Math.toRadians((startAngle + totalSweep * frac).toDouble())
                    val isMajor = i % 2 == 0
                    val inner = radius - (if (isMajor) 24.dp.toPx() else 18.dp.toPx())
                    val outer = radius - 11.dp.toPx()
                    val x1 = cx + (inner * cos(angRad)).toFloat()
                    val y1 = cy + (inner * sin(angRad)).toFloat()
                    val x2 = cx + (outer * cos(angRad)).toFloat()
                    val y2 = cy + (outer * sin(angRad)).toFloat()
                    val col = when {
                        frac <= rpmFrac.value && frac > 0.78f -> RedlineCrimson
                        frac <= rpmFrac.value -> Color.White
                        frac > 0.78f -> RedlineCrimson.copy(alpha = 0.35f)
                        else -> Color(0xFF3F4554)
                    }
                    drawLine(col, Offset(x1, y1), Offset(x2, y2), strokeWidth = if (isMajor) 3f else 1.5f)
                }

                // Glowing tip dot on active sweep end
                val tipRad = Math.toRadians((startAngle + curSweep).toDouble())
                val tx = cx + (radius * cos(tipRad)).toFloat()
                val ty = cy + (radius * sin(tipRad)).toFloat()
                drawCircle(color = activeAccent.copy(alpha = 0.45f), radius = 14.dp.toPx(), center = Offset(tx, ty))
                drawCircle(color = Color.White, radius = 5.5.dp.toPx(), center = Offset(tx, ty))
            }

            // Inner Dark Carbon Medallion + Synchronous Logo
            Column(
                modifier = Modifier
                    .size(168.dp)
                    .clip(CircleShape)
                    .background(CarbonDark)
                    .border(2.dp, Color.White.copy(alpha = 0.14f), CircleShape),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.redline_logo),
                    contentDescription = "RedLine OS Emblem",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(92.dp).clip(CircleShape)
                )
                Text(
                    text = String.format(Locale.US, "%,d", rpmValue),
                    color = if (rpmFrac.value > 0.78f && !launched) RedlineCrimson else Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp
                )
                Text(
                    text = if (launched) "LAUNCH" else "RPM",
                    color = if (launched) LaunchGreen else Color(0xFF71717A),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp
                )
            }
        }

        // Bottom Wordmark & Subsystem Check Bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 26.dp)
                .graphicsLayer { alpha = contentAlpha },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "REDLINE OS",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 4.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                BootSubsystems.forEachIndexed { idx, label ->
                    val ok = idx < readyStep || launched
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (ok) LaunchGreen else Color(0xFF3F3F46))
                        )
                        Text(
                            label,
                            color = if (ok) Color(0xFFE4E4E7) else Color(0xFF52525B),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    }
                }
            }
        }
    }
}
