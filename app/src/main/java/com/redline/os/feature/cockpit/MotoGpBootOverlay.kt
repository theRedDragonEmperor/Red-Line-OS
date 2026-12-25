package com.redline.os.feature.cockpit

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.redline.os.BuildConfig
import com.redline.os.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val BootSubsystems = listOf("GPS LOCK", "IMU 0.0°", "OSRM ROUTE", "BLE WATCH", "ECU / OBD")
private val BootBackdrop = Color(0xFF040508)
private val LaunchGreen = Color(0xFF22C55E)
private val GlitchCyan = Color(0xFF22D3EE)
private val GlitchRed = Color(0xFFEF4444)

/**
 * Cyber Grid Horizon + Logo Glitch Reveal + F1/MotoGP 5-Pod Starting Lights Gantry Splash (~2.7s):
 * - Matches cold-launch dark background (#040508) with zero flash
 * - Receding 3D perspective neon cyber grid floor + glowing horizon flare
 * - Synchronous painterResource logo with RGB chromatic-split glitch reveal locking cleanly into carbon shield
 * - Sequential 5-pod F1/MotoGP starting lights gantry synced to climbing beeps + Bass Drop Lights-Out exit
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

    var litCount by remember { mutableIntStateOf(0) }
    var lightsOut by remember { mutableStateOf(false) }
    var isExiting by remember { mutableStateOf(false) }
    var finishedDispatched by remember { mutableStateOf(false) }
    var glitchShiftPx by remember { mutableFloatStateOf(0f) }

    val entrance = remember { Animatable(0f) }
    val exitProgress = remember { Animatable(0f) }
    val shockwave = remember { Animatable(0f) }
    val progress = remember { Animatable(0f) }

    val inf = rememberInfiniteTransition(label = "cyberBootGrid")
    val gridScroll by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "gridScroll"
    )

    val activeAccent by animateColorAsState(
        targetValue = if (lightsOut) LaunchGreen else accentColor,
        animationSpec = tween(220),
        label = "bootAccent"
    )

    fun triggerExit(fast: Boolean) {
        if (isExiting) return
        isExiting = true
        scope.launch {
            exitProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = if (fast) 260 else 580, easing = FastOutSlowInEasing)
            )
            if (!finishedDispatched) {
                finishedDispatched = true
                currentOnFinished()
            }
        }
    }

    LaunchedEffect(Unit) {
        launch { entrance.animateTo(1f, tween(480, easing = FastOutSlowInEasing)) }
        launch { progress.animateTo(1f, tween(2350, easing = LinearEasing)) }

        // Tighter RGB micro-glitch as the emblem locks into the glass shield
        val glitchFrames = listOf(9f, -7f, 4f, -2f, 0f)
        for (g in glitchFrames) {
            glitchShiftPx = g
            delay(44L)
        }

        // Sequential F1 / MotoGP 5-pod starting lights gantry
        for (step in 1..5) {
            if (isExiting) return@LaunchedEffect
            litCount = step
            currentOnGantryLight(step)
            if (step == 3 || step == 5) {
                glitchShiftPx = if (step == 3) -4f else 3f
                delay(38L)
                glitchShiftPx = 0f
            }
            delay(280L)
        }

        if (isExiting) return@LaunchedEffect
        delay(220L)
        lightsOut = true
        currentOnLightsOut()
        launch { shockwave.animateTo(1f, tween(520, easing = FastOutSlowInEasing)) }
        delay(440L)
        triggerExit(fast = false)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = (1f - exitProgress.value).coerceIn(0f, 1f)
                val s = 1f + exitProgress.value * 0.06f
                scaleX = s
                scaleY = s
            }
            .background(BootBackdrop)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { triggerExit(fast = true) }
    ) {
        // 1. Cyber Grid Horizon Backdrop (receding 3D neon grid + horizon glow + shockwave)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val horizonY = h * 0.56f
            val vpX = w * 0.5f

            // Ambient radial sky wash
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(activeAccent.copy(alpha = 0.24f), Color.Transparent),
                    center = Offset(vpX, horizonY * 0.88f),
                    radius = w * 0.58f
                )
            )

            // Perspective vertical grid rays fanning out from vanishing point
            val rayCount = 14
            for (i in -rayCount..rayCount) {
                val frac = i.toFloat() / rayCount
                val bottomX = vpX + frac * w * 1.15f
                drawLine(
                    color = activeAccent.copy(alpha = (0.28f * (1f - kotlin.math.abs(frac) * 0.55f)).coerceAtLeast(0.05f)),
                    start = Offset(vpX, horizonY),
                    end = Offset(bottomX, h),
                    strokeWidth = 1.4f
                )
            }

            // Scrolling horizontal perspective bars accelerating toward rider
            val hLines = 10
            for (i in 0 until hLines) {
                val raw = ((i + gridScroll) / hLines).coerceIn(0f, 1f)
                val depth = raw * raw // perspective acceleration
                val y = horizonY + depth * (h - horizonY)
                drawLine(
                    color = activeAccent.copy(alpha = (depth * 0.42f).coerceIn(0.04f, 0.42f)),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1f + depth * 2f
                )
            }

            // Crisp neon horizon laser line
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(Color.Transparent, activeAccent, Color.White.copy(alpha = 0.85f), activeAccent, Color.Transparent)
                ),
                start = Offset(0f, horizonY),
                end = Offset(w, horizonY),
                strokeWidth = 2.6f
            )

            // Lights-out radial shockwave ring
            if (shockwave.value > 0f) {
                val r = shockwave.value * w * 0.65f
                drawCircle(
                    color = LaunchGreen.copy(alpha = (1f - shockwave.value) * 0.55f),
                    radius = r,
                    center = Offset(vpX, horizonY),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = (1f - shockwave.value) * 18f)
                )
            }

            // Soft edge vignette behind gantry & logo so foreground stays razor sharp
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, BootBackdrop.copy(alpha = 0.72f)),
                    center = Offset(vpX, h * 0.5f),
                    radius = w * 0.66f
                )
            )
        }

        // 2. Top F1 / MotoGP 5-Pod Starting Lights Gantry
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 24.dp)
                .width(340.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color(0xFF0C1424).copy(alpha = 0.72f))
                .border(
                    1.25.dp,
                    Brush.linearGradient(listOf(Color.White.copy(alpha = 0.56f), Color(0xFF38BDF8).copy(alpha = 0.30f))),
                    RoundedCornerShape(999.dp),
                )
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (i in 1..5) {
                val activeRed = !lightsOut && i <= litCount
                val activeGreen = lightsOut
                val podScale by animateFloatAsState(
                    targetValue = if (activeRed || activeGreen) 1.08f else 0.92f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
                    label = "gantryPod$i"
                )
                val podColor = when {
                    activeGreen -> LaunchGreen
                    activeRed -> GlitchRed
                    else -> Color(0xFF1A1D26)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(26.dp)
                        .graphicsLayer {
                            scaleX = podScale
                            scaleY = podScale
                        }
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            Brush.verticalGradient(
                                if (activeRed || activeGreen) {
                                    listOf(Color.White.copy(alpha = 0.88f), podColor, podColor.copy(alpha = 0.86f))
                                } else listOf(Color.White.copy(alpha = 0.14f), podColor)
                            )
                        )
                        .border(
                            if (activeRed || activeGreen) 1.3.dp else 1.dp,
                            if (activeRed || activeGreen) Color.White.copy(alpha = 0.90f) else Color.White.copy(alpha = 0.18f),
                            RoundedCornerShape(999.dp)
                        )
                )
            }
        }

        // 3. Center Glitch-Reveal Logo Lockup
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = 18.dp)
                .graphicsLayer {
                    val s = 0.88f + entrance.value * 0.12f
                    scaleX = s
                    scaleY = s
                    alpha = entrance.value.coerceIn(0f, 1f)
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Liquid Glass emblem shield with RGB chromatic-split glitch reveal
            Box(
                modifier = Modifier
                    .size(116.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0xFF0B1426).copy(alpha = 0.76f))
                    .border(
                        1.8.dp,
                        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.72f), activeAccent, Color(0xFF38BDF8).copy(alpha = 0.45f))),
                        RoundedCornerShape(28.dp),
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (glitchShiftPx != 0f) {
                    Image(
                        painter = painterResource(id = R.drawable.redline_logo),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        colorFilter = ColorFilter.tint(GlitchCyan.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxSize(0.84f)
                            .graphicsLayer { translationX = -glitchShiftPx }
                    )
                    Image(
                        painter = painterResource(id = R.drawable.redline_logo),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        colorFilter = ColorFilter.tint(GlitchRed.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxSize(0.84f)
                            .graphicsLayer { translationX = glitchShiftPx }
                    )
                }
                Image(
                    painter = painterResource(id = R.drawable.redline_logo),
                    contentDescription = "RedLine OS Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize(0.84f)
                        .graphicsLayer { translationX = glitchShiftPx * 0.35f }
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box {
                    if (glitchShiftPx != 0f) {
                        Text(
                            text = "REDLINE OS",
                            color = GlitchCyan.copy(alpha = 0.72f),
                            fontSize = 44.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 3.sp,
                            modifier = Modifier.graphicsLayer { translationX = -glitchShiftPx }
                        )
                        Text(
                            text = "REDLINE OS",
                            color = GlitchRed.copy(alpha = 0.72f),
                            fontSize = 44.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 3.sp,
                            modifier = Modifier.graphicsLayer { translationX = glitchShiftPx }
                        )
                    }
                    Text(
                        text = "REDLINE OS",
                        color = Color.White,
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 3.sp
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (lightsOut) "LIGHTS OUT • LAUNCHING COCKPIT" else "MOTORSPORT COCKPIT OS",
                        color = if (lightsOut) LaunchGreen else activeAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.6.sp
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "v${BuildConfig.VERSION_NAME}",
                            color = Color(0xFFD4D4D8),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                    }
                }
            }
        }

        // Subtle tap-to-skip cue
        Text(
            text = "TAP TO SKIP",
            color = Color.White.copy(alpha = 0.34f),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.6.sp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 28.dp, end = 24.dp)
        )

        // 4. Bottom Boot Telemetry Ticker + Progress Hairline
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 36.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(22.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (idx in BootSubsystems.indices) {
                    val ready = idx < litCount || lightsOut
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(
                                    if (ready) LaunchGreen else Color(0xFFF59E0B).copy(alpha = 0.55f),
                                    CircleShape
                                )
                        )
                        Text(
                            text = BootSubsystems[idx],
                            color = if (ready) Color(0xFFE4E4E7) else Color(0xFF52525B),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth(0.58f)
                    .height(2.5.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFF1A1D26))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(0f, 0.5f)
                            scaleX = progress.value.coerceIn(0f, 1f)
                        }
                        .background(Brush.horizontalGradient(listOf(activeAccent.copy(alpha = 0.5f), activeAccent)))
                )
            }
        }
    }
}
