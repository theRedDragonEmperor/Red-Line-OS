package com.redline.os.feature.cockpit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * Redesigned Liquid Glass Tactical Overspeed Flash:
 * - Translucent crimson strobe vignette around edges so the ROAD & MAP stay fully readable!
 * - Sleek frosted glass center warning card (Dark & Daylight adaptive) with pulsing halo,
 *   giant tabular live speed, +OVER delta badge, overage progress bar & live roast caption.
 * - Never intercepts touch events so cockpit buttons stay 100% responsive.
 */
@Composable
fun LiquidGlassOverspeedFlash(
    speedKmh: Float,
    limitKmh: Int,
    roastCaption: String,
    isDaylight: Boolean,
) {
    val flashPulse = remember { Animatable(0f) }
    LaunchedEffect(limitKmh) {
        while (true) {
            flashPulse.snapTo(1f)
            flashPulse.animateTo(0.28f, tween(durationMillis = 820, easing = FastOutSlowInEasing))
            delay(4180L)
        }
    }
    val edgeInf = rememberInfiniteTransition(label = "glassOverspeedEdge")
    val strobeState = edgeInf.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(tween(460, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "glassStrobe",
    )

    val overKmh = (speedKmh - limitKmh).toInt().coerceAtLeast(1)
    val overFrac = (overKmh / 40f).coerceIn(0.12f, 1f)
    val danger = Color(0xFFEF4444)
    val amber = Color(0xFFF59E0B)
    val cardBg = if (isDaylight) Color(0xE8FFF5F5) else Color(0xD612090C)
    val ink = if (isDaylight) Color(0xFF2B0A0D) else Color.White
    val subInk = if (isDaylight) Color(0xFF7F1D1D) else Color(0xFFFECACA)

    Box(modifier = Modifier.fillMaxSize()) {
        // Road-readable crimson edge strobe vignette (never blacks out the map center)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val s = strobeState.value
            val p = flashPulse.value
            val edgeA = (0.18f + s * 0.24f + p * 0.16f).coerceIn(0f, 0.58f)
            val edgeW = size.width * 0.16f
            val edgeH = size.height * 0.18f
            drawRect(Brush.horizontalGradient(listOf(danger.copy(alpha = edgeA), Color.Transparent), 0f, edgeW))
            drawRect(Brush.horizontalGradient(listOf(Color.Transparent, danger.copy(alpha = edgeA)), size.width - edgeW, size.width))
            drawRect(Brush.verticalGradient(listOf(danger.copy(alpha = edgeA * 0.85f), Color.Transparent), 0f, edgeH))
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, danger.copy(alpha = edgeA * 0.85f)), size.height - edgeH, size.height))
            drawRect(color = danger.copy(alpha = (0.45f + s * 0.45f)), style = Stroke(width = 5.dp.toPx()))
        }

        // Sleek frosted tactical warning pill floating calmly at center-top
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp)
                .widthIn(min = 340.dp, max = 460.dp)
                .graphicsLayer {
                    val p = flashPulse.value
                    val sc = 0.96f + p * 0.04f
                    scaleX = sc
                    scaleY = sc
                }
                .clip(RoundedCornerShape(26.dp))
                .background(cardBg)
                .border(
                    width = 1.8.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = if (isDaylight) 0.90f else 0.48f),
                            danger,
                            amber.copy(alpha = 0.85f),
                        ),
                    ),
                    shape = RoundedCornerShape(26.dp),
                )
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Header pill
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(danger.copy(alpha = 0.20f))
                            .border(1.2.dp, danger.copy(alpha = 0.85f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = danger, modifier = Modifier.size(16.dp))
                    }
                    Text(
                        text = "OVERSPEED • SLOW DOWN",
                        color = danger,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.8.sp,
                    )
                }

                // Giant live speed + +OVER delta badge
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "${speedKmh.toInt()}",
                            color = ink,
                            fontSize = 58.sp,
                            fontWeight = FontWeight.Black,
                            lineHeight = 58.sp,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                        Text(
                            text = "km/h",
                            color = subInk,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(bottom = 10.dp),
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "+$overKmh OVER",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(danger)
                                .padding(horizontal = 9.dp, vertical = 3.dp),
                        )
                        Text(
                            text = "Limit $limitKmh km/h",
                            color = subInk,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                // Overage intensity bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(ink.copy(alpha = 0.14f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(overFrac)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Brush.horizontalGradient(listOf(amber, danger))),
                    )
                }

                // Spoken roast caption strip
                if (roastCaption.isNotBlank()) {
                    Text(
                        text = "\"$roastCaption\"",
                        color = ink.copy(alpha = 0.90f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Redesigned Horizon Blueprint OS CAD Red-Alert Flash:
 * - Scrolling diagonal hazard chevron ribbons along top & bottom edges
 * - Crisp monospace [ ALERT // SPEED EXCEEDED ] tactical frame with L-corner registration ticks
 * - Giant tabular speed beside blinking LIMIT box + segmented overage bar + roast caption
 * - Supports both Dark & Daylight drafting palettes and never blocks touches!
 */
@Composable
fun HorizonOverspeedFlash(
    speedKmh: Float,
    limitKmh: Int,
    roastCaption: String,
    isDaylight: Boolean,
) {
    val inf = rememberInfiniteTransition(label = "horizonOverspeed")
    val blinkState = inf.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "horizonRedBlink",
    )
    val stripeShiftState = inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "horizonStripeShift",
    )

    val overKmh = (speedKmh - limitKmh).toInt().coerceAtLeast(1)
    val overBlocks = ((overKmh / 40f) * 10f).toInt().coerceIn(2, 10)
    val red = if (isDaylight) Color(0xFFDC2626) else Color(0xFFEF4444)
    val amber = if (isDaylight) Color(0xFFB45309) else Color(0xFFF59E0B)
    val panelBg = if (isDaylight) Color(0xF2FFF4F4) else Color(0xEC140A0D)
    val ink = if (isDaylight) Color(0xFF200709) else Color(0xFFFFF5F5)
    val subInk = if (isDaylight) Color(0xFF7F1D1D) else Color(0xFFFCA5A5)

    Box(modifier = Modifier.fillMaxSize()) {
        // Translucent perimeter alert wash + top/bottom diagonal hazard chevron bars
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val blink = blinkState.value
            val shift = stripeShiftState.value
            val barH = 14.dp.toPx()
            val stripeW = 22.dp.toPx()
            val period = stripeW * 2f
            val offsetX = -shift * period

            // Soft translucent red edge border frame
            drawRect(
                color = red.copy(alpha = 0.38f + blink * 0.50f),
                style = Stroke(width = 5.dp.toPx()),
            )

            // Diagonal hazard chevron stripes top & bottom
            val path = Path()
            var x = offsetX - period
            while (x < w + period) {
                // Top bar stripe
                path.reset()
                path.moveTo(x, barH)
                path.lineTo(x + stripeW, barH)
                path.lineTo(x + stripeW + barH, 0f)
                path.lineTo(x + barH, 0f)
                path.close()
                drawPath(path, red.copy(alpha = 0.78f))

                // Bottom bar stripe
                path.reset()
                path.moveTo(x, h)
                path.lineTo(x + stripeW, h)
                path.lineTo(x + stripeW + barH, h - barH)
                path.lineTo(x + barH, h - barH)
                path.close()
                drawPath(path, red.copy(alpha = 0.78f))

                x += period
            }
            // Faint translucent danger haze behind center box
            drawRect(
                brush = Brush.radialGradient(
                    listOf(Color.Transparent, red.copy(alpha = 0.14f + blink * 0.16f)),
                    center = Offset(w * 0.5f, h * 0.5f),
                    radius = size.maxDimension * 0.65f,
                ),
            )
        }

        // Center CAD Red-Alert Tactical Box with L-shaped corner registration ticks
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp)
                .widthIn(min = 380.dp, max = 520.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(panelBg)
                .border(1.4.dp, red.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                .drawBehind {
                    val pad = 5.dp.toPx()
                    val len = 14.dp.toPx()
                    val sw = 2.4.dp.toPx()
                    val tickCol = amber.copy(alpha = 0.90f)
                    drawLine(tickCol, Offset(pad, pad), Offset(pad + len, pad), sw)
                    drawLine(tickCol, Offset(pad, pad), Offset(pad, pad + len), sw)
                    drawLine(tickCol, Offset(size.width - pad, pad), Offset(size.width - pad - len, pad), sw)
                    drawLine(tickCol, Offset(size.width - pad, pad), Offset(size.width - pad, pad + len), sw)
                    drawLine(tickCol, Offset(pad, size.height - pad), Offset(pad + len, size.height - pad), sw)
                    drawLine(tickCol, Offset(pad, size.height - pad), Offset(pad, size.height - pad - len), sw)
                    drawLine(tickCol, Offset(size.width - pad, size.height - pad), Offset(size.width - pad - len, size.height - pad), sw)
                    drawLine(tickCol, Offset(size.width - pad, size.height - pad), Offset(size.width - pad, size.height - pad - len), sw)
                },
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(red.copy(alpha = 0.16f))
                        .padding(horizontal = 18.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .graphicsLayer { alpha = blinkState.value }
                                .background(red, CircleShape),
                        )
                        Text(
                            text = "ALERT // TARGET EXCEEDED",
                            color = red,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.4.sp,
                        )
                    }
                    Text(
                        text = "+$overKmh KM/H",
                        color = red,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(red.copy(alpha = 0.45f)))

                // Main Readout Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            text = "${speedKmh.toInt()}",
                            color = ink,
                            fontSize = 58.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            lineHeight = 58.sp,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                        Text(
                            text = "KM/H",
                            color = subInk,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }

                    // Blinking LIMIT box
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .border(1.4.dp, red.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                            .background(red.copy(alpha = 0.10f))
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "LIMIT",
                            color = subInk,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.sp,
                        )
                        Text(
                            text = "$limitKmh",
                            color = red,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                    }
                }

                // Segmented 10-block Overage Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    for (b in 0 until 10) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(1.5.dp))
                                .background(
                                    if (b < overBlocks) (if (b >= 6) red else amber)
                                    else ink.copy(alpha = 0.12f),
                                ),
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Monospace Roast Caption Strip
                if (roastCaption.isNotBlank()) {
                    Text(
                        text = "[ $roastCaption ]",
                        color = ink.copy(alpha = 0.92f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                            .padding(bottom = 12.dp),
                    )
                } else {
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}
