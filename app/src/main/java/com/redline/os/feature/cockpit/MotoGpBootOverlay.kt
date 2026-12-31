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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.redline.os.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

private val BootEmerald = Color(0xFF10B981)
private val BootCyan = Color(0xFF38BDF8)
private val BootEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/**
 * Dual-Style Cinematic Startup Sequence (~2.5s, 1-tap skip):
 * - Synced tightly to TtsEngine.playCinematicBootSound(isHorizonStyle):
 *   0.00s: Sub-swell / power relay thump + atmosphere ignition
 *   0.36s -> 0.96s: 4-note catchy rising arpeggio synced to 4 diagnostic stages
 *   1.20s: Bass drop + shimmer resolve chord -> shockwave burst + READY lock
 *   2.05s: Smooth cinematic exit (Glass bloom dissolve OR Horizon shutter aperture split)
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

    var stageIndex by remember { mutableIntStateOf(0) } // 0..4 (4 = READY/ONLINE!)
    var isReady by remember { mutableStateOf(false) }
    var isExiting by remember { mutableStateOf(false) }
    var finishedDispatched by remember { mutableStateOf(false) }

    val logoScale = remember { Animatable(0.58f) }
    val sheen = remember { Animatable(-0.5f) }
    val shockwave = remember { Animatable(0f) }
    val progress = remember { Animatable(0f) }
    val exitFrac = remember { Animatable(0f) }

    val inf = rememberInfiniteTransition(label = "bootAmbient")
    val orbitState = inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "bootOrbit",
    )
    val scanState = inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart),
        label = "bootScan",
    )

    val activeAccent by animateColorAsState(
        targetValue = if (isReady) BootEmerald else accentColor,
        animationSpec = tween(260, easing = BootEase),
        label = "bootActiveAccent",
    )

    fun triggerExit(fast: Boolean) {
        if (isExiting) return
        isExiting = true
        scope.launch {
            exitFrac.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = if (fast) 240 else 480, easing = BootEase),
            )
            if (!finishedDispatched) {
                finishedDispatched = true
                currentOnFinished()
            }
        }
    }

    LaunchedEffect(Unit) {
        // Kick off catchy dual-style PCM signature right at t=0
        currentOnBootSfx()

        // Animate emblem pop & smooth continuous progress bar synced to musical phrases
        launch {
            logoScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.66f, stiffness = Spring.StiffnessMediumLow),
            )
        }
        launch {
            progress.animateTo(1f, tween(durationMillis = 1240, easing = CubicBezierEasing(0.32f, 0.0f, 0.25f, 1f)))
        }
        launch {
            delay(300L)
            sheen.animateTo(1.5f, tween(durationMillis = 920, easing = BootEase))
        }

        // Synchronized 4-beat arpeggio stages (0.36s, 0.56s, 0.76s, 0.96s)
        delay(360L); stageIndex = 1
        delay(200L); stageIndex = 2
        delay(200L); stageIndex = 3
        delay(200L); stageIndex = 4

        // Dramatic bass drop & shimmer lock-on chord (t = 1.20s)
        delay(240L)
        isReady = true
        launch {
            shockwave.animateTo(1f, tween(durationMillis = 680, easing = BootEase))
        }
        delay(820L)
        triggerExit(fast = false)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { triggerExit(fast = true) },
            ),
    ) {
        if (isHorizonStyle) {
            HorizonBlueprintBootContent(
                accent = activeAccent,
                baseAccent = accentColor,
                isDaylight = isDaylight,
                stageIndex = stageIndex,
                isReady = isReady,
                logoScale = logoScale.value,
                progressState = progress.asState(),
                shockwaveState = shockwave.asState(),
                orbitState = orbitState,
                scanState = scanState,
                exitFrac = exitFrac.value,
            )
        } else {
            LiquidGlassBootContent(
                accent = activeAccent,
                baseAccent = accentColor,
                isDaylight = isDaylight,
                stageIndex = stageIndex,
                isReady = isReady,
                logoScale = logoScale.value,
                sheenFrac = sheen.value,
                progressState = progress.asState(),
                shockwaveState = shockwave.asState(),
                orbitState = orbitState,
                exitFrac = exitFrac.value,
            )
        }
    }
}

/**
 * 1. LIQUID GLASS CINEMATIC BOOT:
 * Aurora radial bloom, counter-rotating specular glass rings, liquid light-sheen logo reveal,
 * clean centered hero typography, smooth capsule progress bar, and radial bloom exit.
 */
@Composable
private fun LiquidGlassBootContent(
    accent: Color,
    baseAccent: Color,
    isDaylight: Boolean,
    stageIndex: Int,
    isReady: Boolean,
    logoScale: Float,
    sheenFrac: Float,
    progressState: State<Float>,
    shockwaveState: State<Float>,
    orbitState: State<Float>,
    exitFrac: Float,
) {
    val bgTop = if (isDaylight) Color(0xFFE7EFF8) else Color(0xFF05070D)
    val bgBottom = if (isDaylight) Color(0xFFD6E3F1) else Color(0xFF020307)
    val ink = if (isDaylight) Color(0xFF0F1E2E) else Color(0xFFF8FAFC)
    val subInk = if (isDaylight) Color(0xFF475569) else Color(0xFF94A3B8)
    val statusText = when {
        isReady -> "READY TO RIDE"
        stageIndex >= 3 -> "LOCKING GNSS SATELLITES"
        stageIndex == 2 -> "CALIBRATING LEAN & IMU"
        stageIndex == 1 -> "INITIALIZING COCKPIT CORE"
        else -> "IGNITING SYSTEM"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = (1f - exitFrac).coerceIn(0f, 1f)
                val sc = 1f + exitFrac * 0.09f
                scaleX = sc
                scaleY = sc
            }
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom))),
        contentAlignment = Alignment.Center,
    ) {
        // Draw-phase Aurora bloom, radial speed streaks, counter-rotating specular arcs & ignition shockwave
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.44f
            val minDim = size.minDimension
            val orbit = orbitState.value
            val sw = shockwaveState.value
            val p = progressState.value

            // Lush breathing radial aurora behind emblem
            val auraR = minDim * (0.42f + p * 0.24f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = if (isDaylight) 0.20f else 0.30f),
                        baseAccent.copy(alpha = 0.08f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = auraR,
                ),
                radius = auraR,
                center = Offset(cx, cy),
            )

            // Subtle radial light rays expanding on ignition
            val rayCount = 12
            val innerR = minDim * 0.20f
            val outerR = minDim * (0.48f + sw * 0.30f)
            val rayAlpha = (0.04f + p * 0.06f) * (1f - sw * 0.5f)
            for (i in 0 until rayCount) {
                val deg = (i * (360f / rayCount)) + orbit * 0.08f
                val rad = Math.toRadians(deg.toDouble())
                val cosA = cos(rad).toFloat()
                val sinA = sin(rad).toFloat()
                drawLine(
                    color = accent.copy(alpha = rayAlpha),
                    start = Offset(cx + cosA * innerR, cy + sinA * innerR),
                    end = Offset(cx + cosA * outerR, cy + sinA * outerR),
                    strokeWidth = 1.6.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // Counter-rotating frosted glass halo rings
            val rOuter = minDim * 0.255f
            val rInner = minDim * 0.215f
            drawCircle(
                color = ink.copy(alpha = if (isDaylight) 0.10f else 0.08f),
                radius = rOuter,
                center = Offset(cx, cy),
                style = Stroke(width = 1.2.dp.toPx()),
            )
            rotate(degrees = orbit, pivot = Offset(cx, cy)) {
                drawArc(
                    color = accent.copy(alpha = 0.85f),
                    startAngle = -90f,
                    sweepAngle = 72f,
                    useCenter = false,
                    topLeft = Offset(cx - rOuter, cy - rOuter),
                    size = Size(rOuter * 2f, rOuter * 2f),
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round),
                )
                drawArc(
                    color = ink.copy(alpha = 0.40f),
                    startAngle = 90f,
                    sweepAngle = 44f,
                    useCenter = false,
                    topLeft = Offset(cx - rOuter, cy - rOuter),
                    size = Size(rOuter * 2f, rOuter * 2f),
                    style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round),
                )
            }
            rotate(degrees = -orbit * 1.4f, pivot = Offset(cx, cy)) {
                drawArc(
                    color = baseAccent.copy(alpha = 0.65f),
                    startAngle = 20f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = Offset(cx - rInner, cy - rInner),
                    size = Size(rInner * 2f, rInner * 2f),
                    style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            // Ignition bass-drop shockwave burst ring
            if (sw in 0.001f..0.999f) {
                val sr = minDim * (0.16f + sw * 0.72f)
                val sa = ((1f - sw) * (1f - sw) * 0.78f).coerceIn(0f, 0.78f)
                drawCircle(
                    color = BootEmerald.copy(alpha = sa),
                    radius = sr,
                    center = Offset(cx, cy),
                    style = Stroke(width = (5.dp * (1f - sw * 0.7f)).toPx()),
                )
            }
        }

        // Centered razor-formatted hero stack
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // Frosted circular logo medallion with diagonal liquid light sheen
            Box(
                modifier = Modifier
                    .size(106.dp)
                    .graphicsLayer {
                        scaleX = logoScale * (1f + if (isReady) 0.06f else 0f)
                        scaleY = logoScale * (1f + if (isReady) 0.06f else 0f)
                    }
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                if (isDaylight) Color.White.copy(alpha = 0.90f) else Color(0xFF141A26),
                                if (isDaylight) Color(0xFFE2E8F0) else Color(0xFF0A0D14),
                            ),
                        ),
                    )
                    .border(
                        width = 1.8.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = if (isDaylight) 0.95f else 0.55f),
                                accent.copy(alpha = 0.90f),
                            ),
                        ),
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.redline_logo),
                    contentDescription = "RedLine OS",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape),
                )
                // Diagonal specular sheen sweep across medallion
                Canvas(modifier = Modifier.matchParentSize()) {
                    val x = size.width * sheenFrac
                    val w = size.width * 0.34f
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.36f),
                                Color.Transparent,
                            ),
                            start = Offset(x - w, 0f),
                            end = Offset(x + w, size.height),
                        ),
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            // Eyebrow Pill
            Text(
                text = "MOTORCYCLE COCKPIT OS",
                color = accent,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.6.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(accent.copy(alpha = if (isDaylight) 0.12f else 0.14f))
                    .border(1.dp, accent.copy(alpha = 0.40f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = "REDLINE OS",
                color = ink,
                fontSize = 34.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 6.sp,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(16.dp))

            // Smooth capsule progress rail + live stage text
            Box(
                modifier = Modifier
                    .width(260.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(ink.copy(alpha = if (isDaylight) 0.12f else 0.14f)),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val fillW = size.width * progressState.value.coerceIn(0f, 1f)
                    drawRect(
                        brush = Brush.horizontalGradient(listOf(baseAccent, accent)),
                        size = Size(fillW, size.height),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(if (isReady) BootEmerald else accent, CircleShape),
                )
                Text(
                    text = statusText,
                    color = if (isReady) BootEmerald else subInk,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp,
                )
            }

            Spacer(Modifier.height(14.dp))

            // Subtle 4-beat cadence indicator dots
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (i in 1..4) {
                    val lit = stageIndex >= i || isReady
                    Box(
                        modifier = Modifier
                            .width(if (lit) 22.dp else 10.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (isReady) BootEmerald
                                else if (lit) accent
                                else ink.copy(alpha = 0.18f),
                            ),
                    )
                }
            }
        }

        // Whisper-quiet skip hint
        Text(
            text = "TAP TO SKIP",
            color = subInk.copy(alpha = 0.55f),
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.8.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp),
        )
    }
}

/**
 * 2. HORIZON BLUEPRINT OS CINEMATIC BOOT:
 * Drafting grid + vertical laser scan-line, rotating CAD compass reticle, flanking monospace
 * diagnostic telemetry matrices lighting up to the 4-note synth arpeggio, segmented 12-block
 * power bar, and dramatic horizontal shutter aperture split exit!
 */
@Composable
private fun HorizonBlueprintBootContent(
    accent: Color,
    baseAccent: Color,
    isDaylight: Boolean,
    stageIndex: Int,
    isReady: Boolean,
    logoScale: Float,
    progressState: State<Float>,
    shockwaveState: State<Float>,
    orbitState: State<Float>,
    scanState: State<Float>,
    exitFrac: Float,
) {
    val bg = if (isDaylight) Color(0xFFE7EFF7) else Color(0xFF070E16)
    val panelBg = if (isDaylight) Color(0xF0F5F9FE) else Color(0xE80C1520)
    val ink = if (isDaylight) Color(0xFF0F1E2E) else Color(0xFFEAF2FA)
    val line = ink.copy(alpha = if (isDaylight) 0.16f else 0.11f)
    val cyan = if (isDaylight) Color(0xFF0284C7) else BootCyan
    val hlColor = if (isReady) BootEmerald else cyan

    val leftChecks = listOf(
        "SYS CORE" to (stageIndex >= 1 || isReady),
        "IMU GYRO" to (stageIndex >= 2 || isReady),
        "GNSS FIX" to (stageIndex >= 3 || isReady),
    )
    val rightChecks = listOf(
        "CAD HUD" to (stageIndex >= 1 || isReady),
        "MAP GL" to (stageIndex >= 3 || isReady),
        "SFX ARM" to (stageIndex >= 4 || isReady),
    )

    Box(modifier = Modifier.fillMaxSize()) {
        // Horizontal shutter-split exit panels
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = (1f - exitFrac * 0.92f).coerceIn(0f, 1f)
                    scaleX = 1f + exitFrac * 0.04f
                    scaleY = 1f - exitFrac * 0.12f
                }
                .background(bg),
        ) {
            // Animated CAD drafting grid, crosshair reticle, scan laser & lock shockwave
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val cx = w * 0.5f
                val cy = h * 0.45f
                val step = 32.dp.toPx()
                val orbit = orbitState.value
                val sw = shockwaveState.value
                val scanY = h * scanState.value

                // Blueprint grid lines
                var gx = 0f
                while (gx <= w) {
                    drawLine(line, Offset(gx, 0f), Offset(gx, h), strokeWidth = 1f)
                    gx += step
                }
                var gy = 0f
                while (gy <= h) {
                    drawLine(line, Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
                    gy += step
                }

                // Vertical laser scan-line sweep
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            hlColor.copy(alpha = 0.16f),
                            hlColor.copy(alpha = 0.48f),
                            Color.Transparent,
                        ),
                        startY = scanY - 26.dp.toPx(),
                        endY = scanY + 10.dp.toPx(),
                    ),
                    topLeft = Offset(0f, scanY - 26.dp.toPx()),
                    size = Size(w, 36.dp.toPx()),
                )

                // Outer frame crosshair ticks
                val pad = 18.dp.toPx()
                val tick = 22.dp.toPx()
                val frameColor = hlColor.copy(alpha = 0.85f)
                val swPx = 2.dp.toPx()
                // Top-left
                drawLine(frameColor, Offset(pad, pad), Offset(pad + tick, pad), swPx)
                drawLine(frameColor, Offset(pad, pad), Offset(pad, pad + tick), swPx)
                // Top-right
                drawLine(frameColor, Offset(w - pad, pad), Offset(w - pad - tick, pad), swPx)
                drawLine(frameColor, Offset(w - pad, pad), Offset(w - pad, pad + tick), swPx)
                // Bottom-left
                drawLine(frameColor, Offset(pad, h - pad), Offset(pad + tick, h - pad), swPx)
                drawLine(frameColor, Offset(pad, h - pad), Offset(pad, h - pad - tick), swPx)
                // Bottom-right
                drawLine(frameColor, Offset(w - pad, h - pad), Offset(w - pad - tick, h - pad), swPx)
                drawLine(frameColor, Offset(w - pad, h - pad), Offset(w - pad, h - pad - tick), swPx)

                // Dashed CAD crosshair axes
                val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                drawLine(line.copy(alpha = 0.35f), Offset(0f, cy), Offset(w, cy), 1.2f, pathEffect = dash)
                drawLine(line.copy(alpha = 0.35f), Offset(cx, 0f), Offset(cx, h), 1.2f, pathEffect = dash)

                // Rotating degree reticle rings
                val r1 = size.minDimension * 0.25f
                val r2 = size.minDimension * 0.31f
                drawCircle(hlColor.copy(alpha = 0.28f), radius = r1, center = Offset(cx, cy), style = Stroke(1.2.dp.toPx(), pathEffect = dash))
                rotate(degrees = orbit, pivot = Offset(cx, cy)) {
                    for (deg in 0 until 360 step 45) {
                        val a = Math.toRadians(deg.toDouble())
                        val inner = r2 - (if (deg % 90 == 0) 9.dp.toPx() else 5.dp.toPx())
                        drawLine(
                            color = hlColor.copy(alpha = if (deg % 90 == 0) 0.85f else 0.35f),
                            start = Offset(cx + (cos(a) * inner).toFloat(), cy + (sin(a) * inner).toFloat()),
                            end = Offset(cx + (cos(a) * r2).toFloat(), cy + (sin(a) * r2).toFloat()),
                            strokeWidth = if (deg % 90 == 0) 2.dp.toPx() else 1.2.dp.toPx(),
                        )
                    }
                }

                // Target lock shockwave square diamond on READY
                if (sw in 0.001f..0.999f) {
                    val rr = size.minDimension * (0.14f + sw * 0.56f)
                    val path = Path().apply {
                        moveTo(cx, cy - rr)
                        lineTo(cx + rr, cy)
                        lineTo(cx, cy + rr)
                        lineTo(cx - rr, cy)
                        close()
                    }
                    drawPath(
                        path = path,
                        color = BootEmerald.copy(alpha = ((1f - sw) * 0.85f).coerceIn(0f, 0.85f)),
                        style = Stroke(width = 2.6.dp.toPx()),
                    )
                }
            }

            // Top Technical Header Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 32.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "HORIZON OS // REV 01",
                    color = hlColor,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.6.sp,
                )
                Text(
                    text = if (isReady) "[ ONLINE ]" else "[ BOOTING... ]",
                    color = if (isReady) BootEmerald else ink.copy(alpha = 0.65f),
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.2.sp,
                )
            }

            // Main 3-Column Landscape CAD Stage: Left Matrix | Center Reticle Logo | Right Matrix
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
                    .padding(horizontal = 42.dp)
                    .padding(bottom = 26.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // Left Diagnostics Column
                Column(
                    modifier = Modifier.width(136.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    leftChecks.forEach { (label, ok) ->
                        HorizonBootCheckRow(label = label, ok = ok, ink = ink, accent = hlColor, panelBg = panelBg)
                    }
                }

                // Center Octagon/Rounded CAD Logo Target
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .graphicsLayer {
                                scaleX = logoScale * (1f + if (isReady) 0.06f else 0f)
                                scaleY = logoScale * (1f + if (isReady) 0.06f else 0f)
                            }
                            .clip(RoundedCornerShape(14.dp))
                            .background(panelBg)
                            .border(1.6.dp, hlColor.copy(alpha = 0.90f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.redline_logo),
                            contentDescription = "RedLine OS",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(62.dp)
                                .clip(RoundedCornerShape(10.dp)),
                        )
                    }

                    Text(
                        text = "REDLINE // OS",
                        color = ink,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 5.sp,
                    )
                }

                // Right Diagnostics Column
                Column(
                    modifier = Modifier.width(136.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rightChecks.forEach { (label, ok) ->
                        HorizonBootCheckRow(label = label, ok = ok, ink = ink, accent = hlColor, panelBg = panelBg)
                    }
                }
            }

            // Bottom Segmented 12-Block Power Bar + Status Readout
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    val litBlocks = (progressState.value * 12f).toInt().coerceIn(0, 12)
                    for (b in 0 until 12) {
                        val active = b < litBlocks || isReady
                        Box(
                            modifier = Modifier
                                .width(20.dp)
                                .height(6.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    when {
                                        isReady -> BootEmerald
                                        active -> if (b >= 9) accent else baseAccent
                                        else -> ink.copy(alpha = 0.14f)
                                    },
                                ),
                        )
                    }
                }
                Text(
                    text = if (isReady) "ALL SYSTEMS ONLINE // LAUNCHING HUD" else "DIAGNOSTICS ACTIVE • TAP TO SKIP",
                    color = if (isReady) BootEmerald else ink.copy(alpha = 0.62f),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.4.sp,
                )
            }
        }

        // Dramatic horizontal laser seam parting smoothly during exit
        if (exitFrac in 0.01f..0.98f) {
            val seamOffset = exitFrac * 0.5f
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.008f)
                    .align(Alignment.Center)
                    .alpha((1f - exitFrac).coerceIn(0f, 1f))
                    .background(hlColor),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .align(Alignment.Center)
                    .graphicsLayer { translationY = -size.height * seamOffset * 80f }
                    .background(hlColor.copy(alpha = 1f - exitFrac)),
            )
        }
    }
}

@Composable
private fun HorizonBootCheckRow(
    label: String,
    ok: Boolean,
    ink: Color,
    accent: Color,
    panelBg: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(panelBg)
            .border(1.dp, if (ok) BootEmerald.copy(alpha = 0.72f) else ink.copy(alpha = 0.18f), RoundedCornerShape(6.dp))
            .padding(horizontal = 9.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = ink.copy(alpha = if (ok) 0.96f else 0.48f),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 0.8.sp,
        )
        Text(
            text = if (ok) "OK" else "..",
            color = if (ok) BootEmerald else accent.copy(alpha = 0.55f),
            fontSize = 9.sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace,
        )
    }
}
