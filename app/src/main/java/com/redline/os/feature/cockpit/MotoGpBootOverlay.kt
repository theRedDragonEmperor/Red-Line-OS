package com.redline.os.feature.cockpit

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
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
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.redline.os.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val PrismEmerald = Color(0xFF10B981)
private val PrismCyan = Color(0xFF38BDF8)
private val PrismAmber = Color(0xFFF59E0B)
private val BootEaseOut = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

/**
 * Completely Redesigned Dual-Style Cinematic Startup Sequence (~2.5s, 1-tap skip):
 * - Liquid Glass: "Obsidian Prism Hyper-HUD" — sweeping aurora prism, floating frosted medallion,
 *   rotating chromatic dual arcs, triple-ring lock shockwave, hairline progress pill & bloom exit.
 * - Horizon OS: "Avionics Drafting Boot" — asymmetric CAD split console, live gyro reticle +
 *   oscilloscope wave, 4-channel diagnostic matrix, 16-block power bar & vertical shutter exit.
 */
@Composable
fun MotoGpBootOverlay(
    accentColor: Color,
    isHorizonStyle: Boolean = false,
    isDaylight: Boolean = false,
    onBootSfx: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onGantryLight: (Int) -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onLightsOut: () -> Unit = {},
    onFinished: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val currentOnFinished by rememberUpdatedState(onFinished)
    val currentOnBootSfx by rememberUpdatedState(onBootSfx)

    var stageIndex by remember { mutableIntStateOf(0) } // 0..4 (4 = ONLINE/READY)
    var isReady by remember { mutableStateOf(false) }
    var isExiting by remember { mutableStateOf(false) }
    var finishedDispatched by remember { mutableStateOf(false) }

    val entrance = remember { Animatable(0f) }
    val sheen = remember { Animatable(-0.6f) }
    val shockwave = remember { Animatable(0f) }
    val progress = remember { Animatable(0f) }
    val exitFrac = remember { Animatable(0f) }

    val inf = rememberInfiniteTransition(label = "bootInf")
    val spinState = inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4600, easing = LinearEasing), RepeatMode.Restart),
        label = "bootSpin",
    )
    val waveState = inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1350, easing = LinearEasing), RepeatMode.Restart),
        label = "bootWave",
    )

    fun triggerExit() {
        if (isExiting || finishedDispatched) return
        isExiting = true
        scope.launch {
            exitFrac.animateTo(1f, tween(if (isHorizonStyle) 430 else 470, easing = BootEaseOut))
            if (!finishedDispatched) {
                finishedDispatched = true
                currentOnFinished()
            }
        }
    }

    LaunchedEffect(Unit) {
        currentOnBootSfx()
        launch { entrance.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow)) }
        launch { progress.animateTo(1f, tween(1360, easing = BootEaseOut)) }
        launch {
            delay(180L)
            sheen.animateTo(1.65f, tween(820, easing = BootEaseOut))
        }
        delay(270L)
        stageIndex = 1
        delay(230L)
        stageIndex = 2
        delay(230L)
        stageIndex = 3
        delay(240L)
        stageIndex = 4
        isReady = true
        launch { shockwave.animateTo(1f, tween(760, easing = BootEaseOut)) }
        delay(980L)
        triggerExit()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { triggerExit() },
            ),
    ) {
        if (isHorizonStyle) {
            HorizonAvionicsBoot(
                accentColor = accentColor,
                isDaylight = isDaylight,
                stageIndex = stageIndex,
                isReady = isReady,
                entrance = entrance.asState(),
                shockwave = shockwave.asState(),
                progress = progress.asState(),
                exitFrac = exitFrac.asState(),
                spinState = spinState,
                waveState = waveState,
            )
        } else {
            LiquidGlassPrismBoot(
                accentColor = accentColor,
                isDaylight = isDaylight,
                stageIndex = stageIndex,
                isReady = isReady,
                entrance = entrance.asState(),
                sheen = sheen.asState(),
                shockwave = shockwave.asState(),
                progress = progress.asState(),
                exitFrac = exitFrac.asState(),
                spinState = spinState,
                waveState = waveState,
            )
        }
    }
}

/* ──────────────────────────────────────────────────────────────────────────
 * 1) LIQUID GLASS — "Obsidian Prism Hyper-HUD"
 * ────────────────────────────────────────────────────────────────────────── */
@Composable
private fun LiquidGlassPrismBoot(
    accentColor: Color,
    isDaylight: Boolean,
    stageIndex: Int,
    isReady: Boolean,
    entrance: State<Float>,
    sheen: State<Float>,
    shockwave: State<Float>,
    progress: State<Float>,
    exitFrac: State<Float>,
    spinState: State<Float>,
    waveState: State<Float>,
) {
    val bgTop = if (isDaylight) Color(0xFFF1F5FB) else Color(0xFF04060B)
    val bgMid = if (isDaylight) Color(0xFFE3ECFA) else Color(0xFF080E1B)
    val bgBot = if (isDaylight) Color(0xFFD5E2F5) else Color(0xFF030509)
    val ink = if (isDaylight) Color(0xFF0B1324) else Color(0xFFF8FAFC)
    val subInk = if (isDaylight) Color(0xFF475569) else Color(0xFF94A3B8)
    val cardFill = if (isDaylight) Color.White.copy(alpha = 0.72f) else Color(0xFF0D1526).copy(alpha = 0.74f)
    val cardRim = if (isDaylight) Color.White.copy(alpha = 0.94f) else Color.White.copy(alpha = 0.22f)
    val statusColor by animateColorAsState(
        targetValue = if (isReady) PrismEmerald else accentColor,
        animationSpec = tween(260),
        label = "prismStatusCol",
    )
    val stageLabels = remember {
        listOf("IGNITION CORE", "IMU TELEMETRY", "SAT-NAV LOCK", "AUDIO BRIDGE", "READY TO RIDE")
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = (1f - exitFrac.value * 1.05f).coerceIn(0f, 1f)
                val s = 1f + exitFrac.value * 0.06f
                scaleX = s
                scaleY = s
            }
            .background(Brush.verticalGradient(listOf(bgTop, bgMid, bgBot))),
    ) {
        // Sweeping chromatic prism aurora + horizon light beams + triple shockwave burst
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.44f
            val breath = 0.92f + 0.08f * sin(waveState.value * 2f * PI.toFloat())
            val orbitRad = spinState.value * PI.toFloat() / 180f

            // Orbiting aurora blooms
            val orb1 = Offset(cx + cos(orbitRad) * w * 0.22f, cy + sin(orbitRad) * h * 0.14f)
            val orb2 = Offset(cx - cos(orbitRad * 0.8f) * w * 0.24f, cy - sin(orbitRad * 0.8f) * h * 0.12f)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(accentColor.copy(alpha = if (isDaylight) 0.22f else 0.30f), Color.Transparent),
                    center = orb1,
                    radius = w * 0.46f * breath,
                ),
                radius = w * 0.46f * breath,
                center = orb1,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(PrismCyan.copy(alpha = if (isDaylight) 0.18f else 0.24f), Color.Transparent),
                    center = orb2,
                    radius = w * 0.42f * breath,
                ),
                radius = w * 0.42f * breath,
                center = orb2,
            )

            // Fine subtle horizon specular beam behind medallion
            drawRect(
                brush = Brush.horizontalGradient(
                    listOf(Color.Transparent, statusColor.copy(alpha = 0.24f), Color.White.copy(alpha = 0.38f), statusColor.copy(alpha = 0.24f), Color.Transparent),
                ),
                topLeft = Offset(0f, cy - 1.dp.toPx()),
                size = Size(w, 2.dp.toPx()),
            )

            // Subtle floating glass dot matrix
            val spacing = 46.dp.toPx()
            val dotCol = ink.copy(alpha = if (isDaylight) 0.06f else 0.055f)
            var gx = spacing * 0.5f
            while (gx < w) {
                var gy = spacing * 0.5f
                while (gy < h) {
                    drawCircle(dotCol, radius = 1.2.dp.toPx(), center = Offset(gx, gy))
                    gy += spacing
                }
                gx += spacing
            }

            // Triple concentric shockwave ring on READY lock
            val sw = shockwave.value
            if (sw > 0f && sw < 1f) {
                val baseR = size.minDimension * 0.12f
                listOf(0.46f, 0.34f, 0.22f).forEachIndexed { idx, spread ->
                    val frac = (sw - idx * 0.08f).coerceIn(0f, 1f)
                    if (frac > 0f) {
                        val r = baseR + frac * size.maxDimension * spread
                        drawCircle(
                            color = (if (idx == 0) PrismEmerald else PrismCyan).copy(alpha = (1f - frac) * 0.55f),
                            radius = r,
                            center = Offset(cx, cy),
                            style = Stroke(width = (3.6f - idx * 0.9f).dp.toPx() * (1f - frac * 0.6f)),
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Minimalist top eyebrow pill
            Row(
                modifier = Modifier
                    .graphicsLayer {
                        alpha = entrance.value.coerceIn(0f, 1f)
                        translationY = (1f - entrance.value) * -14f
                    }
                    .clip(RoundedCornerShape(999.dp))
                    .background(cardFill)
                    .border(1.dp, cardRim, RoundedCornerShape(999.dp))
                    .padding(horizontal = 14.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(statusColor),
                )
                Text(
                    "LIQUID GLASS COCKPIT  •  v2",
                    color = ink.copy(alpha = 0.85f),
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.6.sp,
                )
            }

            // Center hero: Floating Prism Medallion + Wordmark + Kinetic Status Dots
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.graphicsLayer {
                    val e = entrance.value
                    alpha = e.coerceIn(0f, 1f)
                    val s = 0.82f + 0.18f * e
                    scaleX = s
                    scaleY = s
                },
            ) {
                Box(
                    modifier = Modifier.size(138.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    // Dual counter-rotating chromatic halo arcs
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = 2.6.dp.toPx()
                        val pad = 5.dp.toPx()
                        val arcSize = Size(size.width - pad * 2, size.height - pad * 2)
                        drawCircle(
                            color = ink.copy(alpha = 0.08f),
                            radius = size.minDimension * 0.46f,
                            style = Stroke(1.dp.toPx()),
                        )
                        rotate(spinState.value) {
                            drawArc(
                                brush = Brush.sweepGradient(listOf(Color.Transparent, accentColor, PrismCyan, Color.Transparent)),
                                startAngle = 0f,
                                sweepAngle = 155f,
                                useCenter = false,
                                topLeft = Offset(pad, pad),
                                size = arcSize,
                                style = Stroke(stroke, cap = StrokeCap.Round),
                            )
                        }
                        rotate(-spinState.value * 1.25f) {
                            drawArc(
                                brush = Brush.sweepGradient(listOf(Color.Transparent, if (isReady) PrismEmerald else PrismCyan, Color.Transparent)),
                                startAngle = 190f,
                                sweepAngle = 120f,
                                useCenter = false,
                                topLeft = Offset(pad + 9.dp.toPx(), pad + 9.dp.toPx()),
                                size = Size(arcSize.width - 18.dp.toPx(), arcSize.height - 18.dp.toPx()),
                                style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round),
                            )
                        }
                    }

                    // Inner frosted medallion with diagonal specular sheen
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        if (isDaylight) Color.White.copy(alpha = 0.94f) else Color(0xFF162036).copy(alpha = 0.92f),
                                        if (isDaylight) Color(0xFFE2EBF8).copy(alpha = 0.90f) else Color(0xFF0A0F1D).copy(alpha = 0.94f),
                                    ),
                                ),
                            )
                            .border(
                                1.4.dp,
                                Brush.linearGradient(listOf(Color.White.copy(alpha = if (isDaylight) 1f else 0.45f), statusColor.copy(alpha = 0.65f))),
                                RoundedCornerShape(28.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_launcher_foreground),
                            contentDescription = "RedLine OS",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(84.dp),
                        )
                        // Animated diagonal specular sweep
                        Canvas(modifier = Modifier.matchParentSize()) {
                            val sx = size.width * sheen.value
                            drawLine(
                                brush = Brush.linearGradient(
                                    listOf(Color.Transparent, Color.White.copy(alpha = 0.55f), Color.Transparent),
                                    start = Offset(sx - 24f, 0f),
                                    end = Offset(sx + 24f, size.height),
                                ),
                                start = Offset(sx - 20f, -10f),
                                end = Offset(sx + 20f, size.height + 10f),
                                strokeWidth = 26.dp.toPx(),
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "REDLINE",
                            color = ink,
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 5.sp,
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(statusColor.copy(alpha = 0.22f))
                                .border(1.dp, statusColor.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                "OS",
                                color = if (isDaylight) statusColor else Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.5.sp,
                            )
                        }
                    }
                    Text(
                        "PRECISION MOTORCYCLE COCKPIT",
                        color = subInk,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.8.sp,
                    )
                }

                // Floating glass status pill with 5 kinetic LED dots
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(cardFill)
                        .border(1.dp, if (isReady) PrismEmerald.copy(alpha = 0.72f) else cardRim, RoundedCornerShape(999.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        repeat(5) { idx ->
                            val lit = idx <= stageIndex
                            val dotCol by animateColorAsState(
                                targetValue = when {
                                    isReady -> PrismEmerald
                                    lit -> accentColor
                                    else -> ink.copy(alpha = 0.16f)
                                },
                                animationSpec = tween(180),
                                label = "dot_$idx",
                            )
                            Box(
                                modifier = Modifier
                                    .size(if (idx == stageIndex && !isReady) 9.dp else 7.dp)
                                    .clip(CircleShape)
                                    .background(dotCol),
                            )
                        }
                    }
                    Text(
                        stageLabels[stageIndex.coerceIn(0, stageLabels.lastIndex)],
                        color = if (isReady) PrismEmerald else ink,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.4.sp,
                    )
                }
            }

            // Bottom hairline progress pill & numeric percentage
            Column(
                modifier = Modifier.width(340.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(ink.copy(alpha = if (isDaylight) 0.12f else 0.14f)),
                ) {
                    // GPU-only scaleX fill — zero measure/layout pass per frame
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = progress.value.coerceIn(0f, 1f)
                                transformOrigin = TransformOrigin(0f, 0.5f)
                            }
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    if (isReady) listOf(PrismCyan, PrismEmerald)
                                    else listOf(accentColor, PrismCyan),
                                ),
                            ),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "TAP ANYWHERE TO SKIP",
                        color = subInk.copy(alpha = 0.72f),
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                    )
                    val pctInt by remember(progress) { derivedStateOf { (progress.value * 100f).toInt().coerceIn(0, 100) } }
                    Text(
                        "$pctInt%",
                        color = statusColor,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Black,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                }
            }
        }
    }
}

/* ──────────────────────────────────────────────────────────────────────────
 * 2) HORIZON BLUEPRINT OS — "Precision Avionics Drafting Boot"
 * ────────────────────────────────────────────────────────────────────────── */
@Composable
private fun HorizonAvionicsBoot(
    accentColor: Color,
    isDaylight: Boolean,
    stageIndex: Int,
    isReady: Boolean,
    entrance: State<Float>,
    shockwave: State<Float>,
    progress: State<Float>,
    exitFrac: State<Float>,
    spinState: State<Float>,
    waveState: State<Float>,
) {
    val bg = if (isDaylight) Color(0xFFEAF0F7) else Color(0xFF0A111A)
    val panel = if (isDaylight) Color(0xFFF6F9FC) else Color(0xFF101926)
    val ink = if (isDaylight) Color(0xFF0D1726) else Color(0xFFE6EEF7)
    val muted = ink.copy(alpha = 0.56f)
    val lineSoft = ink.copy(alpha = if (isDaylight) 0.24f else 0.28f)
    val lineDim = ink.copy(alpha = if (isDaylight) 0.08f else 0.09f)
    val amber = if (isDaylight) Color(0xFFB45309) else PrismAmber
    val activeAccent = if (isReady) PrismEmerald else accentColor.takeIf { it != Color.Unspecified } ?: amber

    val checks = remember {
        listOf(
            "SYS.CORE" to "BOOT_SEQ_OK",
            "IMU.GYRO" to "CAL_0.0_DEG",
            "GPS.SAT" to "LOCK_READY",
            "COM.AUD" to "BRIDGE_SYNC",
        )
    }

    // Dramatic vertical blueprint aperture shutter exit
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val e = exitFrac.value
                alpha = (1f - e * 1.15f).coerceIn(0f, 1f)
                scaleY = (1f - e * 0.14f).coerceAtLeast(0.8f)
            }
            .background(bg),
    ) {
        // Multi-scale CAD drafting grid + sweeping laser crosshair + corner calipers
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val minor = 26.dp.toPx()

            var x = 0f
            var i = 0
            while (x < w) {
                drawLine(if (i % 4 == 0) lineSoft.copy(alpha = lineSoft.alpha * 0.45f) else lineDim, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                x += minor; i++
            }
            var y = 0f
            var j = 0
            while (y < h) {
                drawLine(if (j % 4 == 0) lineSoft.copy(alpha = lineSoft.alpha * 0.45f) else lineDim, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                y += minor; j++
            }

            // Moving vertical blueprint scan laser
            val scanX = w * waveState.value
            drawLine(
                brush = Brush.verticalGradient(listOf(Color.Transparent, activeAccent.copy(alpha = 0.50f), Color.Transparent)),
                start = Offset(scanX, 0f),
                end = Offset(scanX, h),
                strokeWidth = 2.dp.toPx(),
            )

            // Outer technical frame & caliper ticks
            val pad = 18.dp.toPx()
            val arm = 22.dp.toPx()
            drawRoundRect(
                color = lineSoft,
                topLeft = Offset(pad, pad),
                size = Size(w - pad * 2, h - pad * 2),
                cornerRadius = CornerRadius(10.dp.toPx()),
                style = Stroke(1.dp.toPx()),
            )
            val tickStroke = 2.4.dp.toPx()
            val tickCol = activeAccent
            // 4 corners
            drawLine(tickCol, Offset(pad, pad), Offset(pad + arm, pad), tickStroke)
            drawLine(tickCol, Offset(pad, pad), Offset(pad, pad + arm), tickStroke)
            drawLine(tickCol, Offset(w - pad, pad), Offset(w - pad - arm, pad), tickStroke)
            drawLine(tickCol, Offset(w - pad, pad), Offset(w - pad, pad + arm), tickStroke)
            drawLine(tickCol, Offset(pad, h - pad), Offset(pad + arm, h - pad), tickStroke)
            drawLine(tickCol, Offset(pad, h - pad), Offset(pad, h - pad - arm), tickStroke)
            drawLine(tickCol, Offset(w - pad, h - pad), Offset(w - pad - arm, h - pad), tickStroke)
            drawLine(tickCol, Offset(w - pad, h - pad), Offset(w - pad, h - pad - arm), tickStroke)

            // Subtle expansion lock ring
            val sw = shockwave.value
            if (sw > 0f && sw < 1f) {
                drawCircle(
                    color = PrismEmerald.copy(alpha = (1f - sw) * 0.55f),
                    radius = size.minDimension * (0.14f + sw * 0.52f),
                    center = Offset(w * 0.5f, h * 0.5f),
                    style = Stroke(2.dp.toPx()),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp, vertical = 26.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top Revision Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "HORIZON_OS // AVIONICS_BOOT",
                    color = amber,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.6.sp,
                )
                Text(
                    "REV 4.2  •  ${if (isReady) "ARMED" else "INIT"}",
                    color = if (isReady) PrismEmerald else muted,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.2.sp,
                )
            }

            // Asymmetric Split Console
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 12.dp)
                    .graphicsLayer {
                        val e = entrance.value
                        alpha = e.coerceIn(0f, 1f)
                        translationY = (1f - e) * 16f
                    },
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // LEFT: Live Gyro Reticle + Oscilloscope Waveform
                Column(
                    modifier = Modifier
                        .weight(0.42f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(12.dp))
                        .background(panel.copy(alpha = 0.86f))
                        .border(1.dp, lineSoft, RoundedCornerShape(12.dp))
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    val azimuthStep by remember(spinState) { derivedStateOf { (spinState.value.toInt() / 15) * 15 } }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("RETICLE.01", color = muted, fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                        Text("$azimuthStep°", color = activeAccent, fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, style = TextStyle(fontFeatureSettings = "tnum"))
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Canvas(modifier = Modifier.size(132.dp)) {
                            val r = size.minDimension * 0.44f
                            val c = Offset(size.width * 0.5f, size.height * 0.5f)
                            drawCircle(lineDim, radius = r, center = c, style = Stroke(1.dp.toPx()))
                            drawCircle(
                                lineSoft,
                                radius = r * 0.72f,
                                center = c,
                                style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))),
                            )
                            drawLine(lineSoft, Offset(c.x - r * 1.12f, c.y), Offset(c.x + r * 1.12f, c.y), 1.dp.toPx())
                            drawLine(lineSoft, Offset(c.x, c.y - r * 1.12f), Offset(c.x, c.y + r * 1.12f), 1.dp.toPx())
                            rotate(spinState.value) {
                                drawArc(
                                    color = activeAccent,
                                    startAngle = -35f,
                                    sweepAngle = 70f,
                                    useCenter = false,
                                    topLeft = Offset(c.x - r, c.y - r),
                                    size = Size(r * 2f, r * 2f),
                                    style = Stroke(3.dp.toPx(), cap = StrokeCap.Butt),
                                )
                                drawArc(
                                    color = activeAccent.copy(alpha = 0.65f),
                                    startAngle = 145f,
                                    sweepAngle = 70f,
                                    useCenter = false,
                                    topLeft = Offset(c.x - r, c.y - r),
                                    size = Size(r * 2f, r * 2f),
                                    style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Butt),
                                )
                            }
                            drawCircle(if (isReady) PrismEmerald else amber, radius = 4.dp.toPx(), center = c)
                        }
                        Image(
                            painter = painterResource(id = R.drawable.ic_launcher_foreground),
                            contentDescription = "RedLine OS",
                            modifier = Modifier.size(46.dp).clip(CircleShape),
                            contentScale = ContentScale.Crop,
                        )
                    }

                    // Oscilloscope telemetry wave
                    Canvas(modifier = Modifier.fillMaxWidth().height(24.dp)) {
                        val path = Path()
                        val mid = size.height * 0.5f
                        val phase = waveState.value * 2f * PI.toFloat()
                        val steps = 40
                        for (s in 0..steps) {
                            val t = s.toFloat() / steps
                            val amp = if (isReady) 0.25f else 0.78f
                            val y = mid + sin(t * 14f + phase) * mid * amp * sin(t * PI.toFloat())
                            val x = t * size.width
                            if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(path, color = activeAccent, style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }

                // RIGHT: Masthead + 4-Row Diagnostic Matrix + 16-Block Power Bar
                Column(
                    modifier = Modifier
                        .weight(0.58f)
                        .fillMaxHeight()
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "REDLINE // HORIZON",
                            color = ink,
                            fontSize = 30.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 2.sp,
                        )
                        Text(
                            "[ SCHEMATIC HUD • TELEMETRY ENGINE ]",
                            color = muted,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp,
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(panel.copy(alpha = 0.86f))
                            .border(1.dp, lineSoft, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        checks.forEachIndexed { idx, (key, value) ->
                            val ok = stageIndex >= idx + 1 || isReady
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (ok) "[ OK ]  $key" else "[ .. ]  $key",
                                    color = if (ok) PrismEmerald else muted,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                )
                                Text(
                                    text = if (ok) value else "CHECKING",
                                    color = if (ok) ink else muted,
                                    fontSize = 10.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    // 16-block segmented power bar + status stamp
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            val totalBlocks = 16
                            val litBlocks = (progress.value * totalBlocks).toInt().coerceIn(0, totalBlocks)
                            repeat(totalBlocks) { b ->
                                val lit = b < litBlocks
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(
                                            when {
                                                isReady -> PrismEmerald
                                                lit -> if (b >= 12) amber else activeAccent
                                                else -> lineDim
                                            },
                                        ),
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (isReady) "STATUS // ALL SYSTEMS NOMINAL" else "STATUS // INITIALIZING MODULES...",
                                color = if (isReady) PrismEmerald else amber,
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.sp,
                            )
                            val horizonPctInt by remember(progress) { derivedStateOf { (progress.value * 100f).toInt().coerceIn(0, 100) } }
                            Text(
                                text = "$horizonPctInt%",
                                color = ink,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                            )
                        }
                    }
                }
            }

            // Bottom subtle skip strip
            Text(
                "[ TAP ANYWHERE TO SKIP ]",
                color = muted,
                fontSize = 8.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
