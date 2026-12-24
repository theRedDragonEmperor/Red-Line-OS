package com.redline.os.feature.cockpit

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.redline.os.core.ui.theme.LocalRedLineBrushes
import com.redline.os.core.ui.theme.LocalRedLineColors
import com.redline.os.core.ui.theme.LocalRedLineUiTokens

/**
 * Reusable cockpit HUD chrome widgets extracted from CockpitScreen.kt:
 * - [TelemetryChip] for live numeric telemetry badges (cached theme brushes + tnum)
 * - [DockTab] for floating bottom taskbar navigation tabs
 * - [MiniPillButton] / [MiniIconButton] for compact tactile controls
 * - [TacticalSlider] for media seek & volume scrubbing
 */
@Composable
internal fun TelemetryChip(label: String, value: String, valueColor: Color) {
    val c = LocalRedLineColors.current
    val ui = LocalRedLineUiTokens.current
    val brushes = LocalRedLineBrushes.current
    val shape = remember(ui.controlCorner) { RoundedCornerShape(ui.controlCorner * 0.75f) }
    Row(
        modifier = Modifier
            .background(brushes.controlFill, shape)
            .border(ui.borderWidth, brushes.controlRim, shape)
            .padding(horizontal = 7.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = c.textSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Text(
            value,
            color = valueColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
    }
}

@Composable
internal fun DockTab(label: String, icon: ImageVector, active: Boolean, onClick: () -> Unit) {
    val c = LocalRedLineColors.current
    val ui = LocalRedLineUiTokens.current
    val brushes = LocalRedLineBrushes.current
    val shape = remember(ui.controlCorner) { RoundedCornerShape(ui.controlCorner) }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "dockPress",
    )
    val bgColor by animateColorAsState(
        targetValue = if (active) c.accent else c.surfaceElevated,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "dockBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (active) c.accent else brushes.controlRim,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "dockBorder",
    )
    val fgColor by animateColorAsState(
        targetValue = if (active) Color.White else c.textPrimary,
        animationSpec = tween(180),
        label = "dockFg",
    )
    Row(
        modifier = Modifier
            .height(34.dp)
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            }
            .clip(shape)
            .background(bgColor)
            .border(ui.borderWidth, borderColor, shape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(icon, contentDescription = label, tint = fgColor, modifier = Modifier.size(14.dp))
        Text(label, color = fgColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun MiniPillButton(label: String, onClick: () -> Unit) {
    val c = LocalRedLineColors.current
    val ui = LocalRedLineUiTokens.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(ui.controlCorner * 0.6f))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Text(label, color = c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun MiniIconButton(icon: ImageVector, onClick: () -> Unit) {
    val c = LocalRedLineColors.current
    val ui = LocalRedLineUiTokens.current
    val brushes = LocalRedLineBrushes.current
    val shape = remember(ui.controlCorner) { RoundedCornerShape(ui.controlCorner * 0.7f) }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (pressed) 0.9f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "miniPress",
    )
    Box(
        modifier = Modifier
            .size(34.dp)
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            }
            .clip(shape)
            .background(brushes.controlFill)
            .border(ui.borderWidth, brushes.controlRim, shape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = c.textPrimary, modifier = Modifier.size(15.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TacticalSlider(
    value: Float,
    accentColor: Color,
    trackColor: Color,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val clamped = value.coerceIn(0f, 1f)
    Slider(
        value = clamped,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        modifier = modifier.height(22.dp),
        colors = SliderDefaults.colors(
            thumbColor = accentColor,
            activeTrackColor = accentColor,
            inactiveTrackColor = trackColor,
        ),
        thumb = {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .background(Color.White, CircleShape)
                    .border(2.5.dp, accentColor, CircleShape),
            )
        },
        track = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(trackColor),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(0f, 0.5f)
                            scaleX = clamped
                        }
                        .clip(RoundedCornerShape(2.dp))
                        .background(accentColor),
                )
            }
        },
    )
}
