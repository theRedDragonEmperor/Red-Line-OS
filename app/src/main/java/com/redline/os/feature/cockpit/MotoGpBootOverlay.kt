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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.redline.os.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private val BootSubsystems = listOf("GPS LOCK", "IMU 0.0°", "OSRM ROUTE", "BLE WATCH", "ECU / OBD")
private val BootBackdrop = Color(0xFF040406)
private val LaunchGreen = Color(0xFF22C55E)

/**
 * 120fps Landscape MotoGP TFT Cluster Boot Splash (~2.7s):
 * - Matches Android 12+ system splash (#040406 + emblem) for a zero-flash cold launch
 * - Synchronous painterResource logo inside a machined smoked-obsidian tachometer medallion
 *   (no async Coil blank frame / pop-in, no stark pasted-sticker edge)
 * - Live RPM sweep arc + micro-ticks + glass sheen + 5-pod starting-grid gantry + hex backdrop
 * - Single choreographed exitProgress Animatable dissolves smoothly into the live cockpit
 *   (including fast 280ms smooth fade on tap-to-skip — never a hard cut)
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
    val rpm = remember { Animatable(0f) }
    val shockwave = remember { Animatable(0f) }
    val progress = remember { Animatable(0f) }

    val infinite = rememberInfiniteTransition(label = "bootLoops")
    val scanlineState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart),
        label = "scanline"
    )
    val sheenState = infinite.animateFloat(
        initialValue = -0.45f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "metallicSheen"
    )

    val triggerSmoothExit: (Int) -> Unit = remember {
        { durationMs ->
            if (!isExiting) {
                isExiting = true
                scope.launch {
                    exitProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMs, easing = FastOutSlowInEasing)
                    )
                    if (!finishedDispatched) {
                        finishedDispatched = true
                        currentOnFinished()
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        launch {
            entrance.animateTo(1f, animationSpec = tween(420, easing = FastOutSlowInEasing))
        }
        launch {
            progress.animateTo(1f, animationSpec = tween(2150, easing = LinearEasing))
        }
        launch {
            val offsets = floatArrayOf(8f, -6f, 4f, -2f, 0f)
            for (i in offsets.indices) {
                glitchShiftPx = offsets[i]
                delay(48L)
            }
        }
        val rpmTargets = floatArrayOf(0.18f, 0.36f, 0.56f, 0.78f, 0.96f)
        for (i in 1..5) {
            delay(320L)
            if (isExiting) return@LaunchedEffect
            litCount = i
            currentOnGantryLight(i)
            launch {
                rpm.animateTo(
                    targetValue = rpmTargets[i - 1],
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
            launch {
                shockwave.snapTo(0.05f)
                shockwave.animateTo(1f, animationSpec = tween(340, easing = FastOutSlowInEasing))
            }
        }
        delay(270L)
        if (isExiting) return@LaunchedEffect
        lightsOut = true
        currentOnLightsOut()
        launch {
            rpm.animateTo(1f, animationSpec = tween(220, easing = FastOutSlowInEasing))
        }
        launch {
            glitchShiftPx = -7f
            delay(55L)
            glitchShiftPx = 5f
            delay(50L)
            glitchShiftPx = 0f
        }
        launch {
            shockwave.snapTo(0.05f)
            shockwave.animateTo(1.55f, animationSpec = tween(620, easing = FastOutSlowInEasing))
        }
        delay(260L)
        triggerSmoothExit(640)
    }

    val activeAccent by animateColorAsState(
        targetValue = if (lightsOut) LaunchGreen else accentColor,
        animationSpec = tween(240, easing = FastOutSlowInEasing),
        label = "activeAccent"
    )
    val hexStroke = remember { Stroke(width = 1f) }
    val clickSource = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val exit = exitProgress.value
                alpha = (1f - exit).coerceIn(0f, 1f)
            }
            .background(BootBackdrop)
            .clickable(
                indication = null,
                interactionSource = clickSource,
                onClick = { triggerSmoothExit(280) }
            )
            // Single cached Path for carbon hex grid — zero per-frame allocations
            .drawWithCache {
                val w = size.width
                val h = size.height
                val hexR = 26f
                val hexH = (hexR * sqrt(3.0)).toFloat()
                val hexPath = Path()
                var col = 0
                var x = 0f
                while (x < w + hexR * 2) {
                    val yOffset = if (col % 2 == 0) 0f else hexH / 2f
                    var y = -hexH + yOffset
                    while (y < h + hexH) {
                        for (k in 0..5) {
                            val angle = Math.toRadians((60 * k).toDouble())
                            val px = x + (hexR * cos(angle)).toFloat()
                            val py = y + (hexR * sin(angle)).toFloat()
                            if (k == 0) hexPath.moveTo(px, py) else hexPath.lineTo(px, py)
                        }
                        hexPath.close()
                        y += hexH
                    }
                    x += hexR * 1.5f
                    col++
                }
                val hexColor = Color.White.copy(alpha = 0.032f)
                val emblemGlowCenter = Offset(w * 0.30f, h * 0.48f)
                val glowRadius = h * 0.62f

                onDrawBehind {
                    drawPath(hexPath, color = hexColor, style = hexStroke)

                    // Ambient backlight synced with gantry count & anchored behind the emblem
                    val glowAlpha = if (lightsOut) 0.34f else (0.14f + litCount * 0.032f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(activeAccent.copy(alpha = glowAlpha), Color.Transparent),
                            center = emblemGlowCenter,
                            radius = glowRadius
                        ),
                        radius = glowRadius,
                        center = emblemGlowCenter
                    )

                    // Subtle ignition shockwave radiating from emblem
                    val sw = shockwave.value
                    if (sw > 0f && sw < 1.52f) {
                        val ringAlpha = (1f - (sw / 1.55f)).coerceIn(0f, 1f) * 0.48f
                        drawCircle(
                            color = activeAccent.copy(alpha = ringAlpha),
                            radius = 90f + sw * (w * 0.44f),
                            center = emblemGlowCenter,
                            style = Stroke(width = if (lightsOut) 5f else 2.5f)
                        )
                    }

                    // Subtle sweeping horizon scanline
                    val sy = scanlineState.value * h
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                activeAccent.copy(alpha = 0.14f),
                                Color.Transparent
                            ),
                            startY = sy - 18f,
                            endY = sy + 18f
                        ),
                        topLeft = Offset(0f, sy - 18f),
                        size = Size(w, 36f)
                    )
                    drawLine(
                        color = activeAccent.copy(alpha = 0.35f),
                        start = Offset(0f, sy),
                        end = Offset(w, sy),
                        strokeWidth = 1.2f
                    )

                    // Top edge precision accent hairline
                    drawLine(
                        brush = Brush.horizontalGradient(
                            listOf(Color.Transparent, activeAccent.copy(alpha = 0.6f), Color.Transparent)
                        ),
                        start = Offset(0f, 2f),
                        end = Offset(w, 2f),
                        strokeWidth = 2.5f
                    )
                }
            }
    ) {
        // Subtle top motorsport header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 32.dp, vertical = 18.dp)
                .graphicsLayer {
                    alpha = (entrance.value * (1f - exitProgress.value * 1.4f)).coerceIn(0f, 1f)
                },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "REDLINE // TFT CLUSTER",
                color = Color(0xFF52525B),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.5.sp
            )
            Text(
                text = if (lightsOut) "LAUNCHING" else "TAP TO SKIP",
                color = if (lightsOut) LaunchGreen.copy(alpha = 0.85f) else Color(0xFF3F3F46),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )
        }

        // Main horizontal widescreen hero lockup
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = (-8).dp)
                .padding(horizontal = 44.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(38.dp)
        ) {
            // Left: Machined Smoked-Obsidian Tachometer Medallion with Native Logo
            Box(
                modifier = Modifier
                    .size(194.dp)
                    .graphicsLayer {
                        val enterScale = 0.92f + 0.08f * entrance.value
                        val exitScale = 1f + 0.14f * exitProgress.value
                        val s = enterScale * exitScale
                        scaleX = s
                        scaleY = s
                        alpha = entrance.value
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeW = 5.dp.toPx()
                    val inset = strokeW / 2f + 2.dp.toPx()
                    val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                    val topLeft = Offset(inset, inset)
                    val startAngle = 135f
                    val maxSweep = 270f
                    val curRpm = rpm.value.coerceIn(0f, 1f)

                    // Base tachometer track
                    drawArc(
                        color = Color(0xFF1E1E26),
                        startAngle = startAngle,
                        sweepAngle = maxSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(strokeW, cap = StrokeCap.Round)
                    )

                    // Active RPM arc
                    if (curRpm > 0.005f) {
                        val sweep = maxSweep * curRpm
                        drawArc(
                            color = activeAccent,
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(strokeW, cap = StrokeCap.Round)
                        )
                        // Leading spark indicator dot on tip of RPM needle
                        val tipRad = Math.toRadians((startAngle + sweep).toDouble())
                        val arcR = (size.width - inset * 2) / 2f
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val tip = Offset(
                            cx + (arcR * cos(tipRad)).toFloat(),
                            cy + (arcR * sin(tipRad)).toFloat()
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.9f),
                            radius = 3.2.dp.toPx(),
                            center = tip
                        )
                    }

                    // 28 radial micro tach ticks
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val rOuter = size.width / 2f - 14.dp.toPx()
                    val rInner = rOuter - 5.dp.toPx()
                    val ticks = 28
                    for (i in 0..ticks) {
                        val frac = i / ticks.toFloat()
                        val rad = Math.toRadians((startAngle + frac * maxSweep).toDouble())
                        val active = frac <= curRpm
                        val major = i % 7 == 0
                        val rIn = if (major) rInner - 2.5.dp.toPx() else rInner
                        drawLine(
                            color = when {
                                active && lightsOut -> LaunchGreen
                                active && frac > 0.8f -> Color(0xFFFF4D4D)
                                active -> Color.White.copy(alpha = 0.88f)
                                else -> Color(0xFF2B2B35)
                            },
                            start = Offset(cx + (rIn * cos(rad)).toFloat(), cy + (rIn * sin(rad)).toFloat()),
                            end = Offset(cx + (rOuter * cos(rad)).toFloat(), cy + (rOuter * sin(rad)).toFloat()),
                            strokeWidth = if (major) 2.dp.toPx() else 1.2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }

                // Brushed Gunmetal Inner Bezel + Smoked Obsidian Disc (logo integrates seamlessly!)
                Box(
                    modifier = Modifier
                        .size(144.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color(0xFF1A1A22), Color(0xFF0E0E13), Color(0xFF07070A))
                            )
                        )
                        .border(
                            width = 2.dp,
                            brush = Brush.linearGradient(
                                listOf(
                                    Color(0xFF5A5A66),
                                    Color(0xFF24242C),
                                    if (lightsOut) LaunchGreen.copy(alpha = 0.7f) else Color(0xFF3E3E49)
                                )
                            ),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    // Synchronous local drawable -> instant frame-0 draw, zero pop-in
                    Image(
                        painter = painterResource(R.drawable.redline_logo),
                        contentDescription = "RedLine OS Emblem",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(126.dp)
                            .offset(y = (-2).dp)
                    )

                    // Subtle moving glass specular sheen across the circular bezel lens
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithCache {
                                onDrawWithContent {
                                    drawContent()
                                    val shift = sheenState.value * size.width * 1.35f - size.width * 0.25f
                                    drawRect(
                                        brush = Brush.linearGradient(
                                            colorStops = arrayOf(
                                                0.0f to Color.Transparent,
                                                0.48f to Color.White.copy(alpha = 0.085f),
                                                0.55f to Color.White.copy(alpha = 0.025f),
                                                1.0f to Color.Transparent
                                            ),
                                            start = Offset(shift - size.width * 0.35f, 0f),
                                            end = Offset(shift + size.width * 0.35f, size.height)
                                        )
                                    )
                                }
                            }
                    )
                }
            }

            // Right: Editorial Motorsport Wordmark + Matching 5-Pod Gantry
            Column(
                modifier = Modifier
                    .width(346.dp)
                    .graphicsLayer {
                        val enterShift = (1f - entrance.value) * 28f
                        val exitShift = exitProgress.value * 24f
                        translationX = enterShift + exitShift
                        alpha = entrance.value
                    },
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(18.dp)
                            .height(2.dp)
                            .background(activeAccent)
                    )
                    Text(
                        text = if (lightsOut) "LIGHTS OUT • LAUNCH" else "IGNITION SEQUENCE",
                        color = activeAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 3.sp
                    )
                }

                // Metallic / Chromatic Glitch "REDLINE OS" Wordmark
                Box(contentAlignment = Alignment.CenterStart) {
                    if (glitchShiftPx != 0f) {
                        Text(
                            text = "REDLINE OS",
                            color = Color(0xFF38BDF8).copy(alpha = 0.6f),
                            fontSize = 44.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 5.sp,
                            modifier = Modifier.offset { IntOffset((-glitchShiftPx).roundToInt(), 0) }
                        )
                        Text(
                            text = "REDLINE OS",
                            color = activeAccent.copy(alpha = 0.72f),
                            fontSize = 44.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 5.sp,
                            modifier = Modifier.offset { IntOffset(glitchShiftPx.roundToInt(), 0) }
                        )
                    }

                    val sheenX = sheenState.value
                    Text(
                        text = "REDLINE OS",
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 5.sp,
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

                // Starting-Grid 5-Pod Gantry aligned cleanly to wordmark width
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0A0A0F).copy(alpha = 0.94f), RoundedCornerShape(12.dp))
                        .border(
                            width = 1.dp,
                            color = if (lightsOut) LaunchGreen.copy(alpha = 0.7f) else Color(0xFF23232C),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (i in 1..5) {
                        val activeRed = !lightsOut && i <= litCount
                        val activeGreen = lightsOut
                        val podScaleState = animateFloatAsState(
                            targetValue = if (activeRed || activeGreen) 1.06f else 0.96f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessHigh
                            ),
                            label = "podScale$i"
                        )
                        val podColor = when {
                            activeGreen -> LaunchGreen
                            activeRed -> accentColor
                            else -> Color(0xFF191922)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(20.dp)
                                .graphicsLayer {
                                    val s = podScaleState.value
                                    scaleX = s
                                    scaleY = s
                                }
                                .clip(RoundedCornerShape(5.dp))
                                .background(
                                    Brush.verticalGradient(
                                        colors = if (activeRed || activeGreen) {
                                            listOf(Color.White.copy(alpha = 0.8f), podColor, podColor)
                                        } else {
                                            listOf(podColor, Color(0xFF14141B))
                                        }
                                    )
                                )
                                .border(
                                    1.dp,
                                    if (activeRed || activeGreen) Color.White.copy(alpha = 0.72f) else Color(0xFF2A2A35),
                                    RoundedCornerShape(5.dp)
                                )
                        )
                    }
                }

                Text(
                    text = "TACTICAL MOTORSPORT COCKPIT",
                    color = Color(0xFF71717A),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.6.sp
                )
            }
        }

        // Bottom Live Telemetry Boot Ticker + Thin Progress Hairline
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 36.dp, vertical = 20.dp)
                .graphicsLayer {
                    val enterShift = (1f - entrance.value) * 18f
                    val exitShift = exitProgress.value * 16f
                    translationY = enterShift + exitShift
                    alpha = (entrance.value * (1f - exitProgress.value * 1.3f)).coerceIn(0f, 1f)
                },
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
                    .height(2.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFF1A1A22))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(0f, 0.5f)
                            scaleX = progress.value.coerceIn(0f, 1f)
                        }
                        .background(
                            Brush.horizontalGradient(
                                listOf(activeAccent.copy(alpha = 0.5f), activeAccent)
                            )
                        )
                )
            }
        }
    }
}
