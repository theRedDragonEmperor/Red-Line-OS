package com.redline.os.feature.cockpit

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.ui.graphics.Brush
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
import com.redline.os.core.ui.theme.redLineGlassChip
import com.redline.os.core.ui.theme.redLineGlassControl

/**
 * Reusable Liquid Glass cockpit HUD chrome widgets:
 * - [TelemetryChip] for live numeric telemetry capsules (cached theme brushes + tnum)
 * - [DockTab] for floating bottom taskbar navigation capsules
 * - [MiniPillButton] / [MiniIconButton] for compact tactile glass controls
 * - [TacticalSlider] for frosted capsule seek & volume scrubbing
 */
@Composable
internal fun TelemetryChip(label: String, value: String, valueColor: Color) {
    val c = LocalRedLineColors.current
    Row(
        modifier = Modifier
            .redLineGlassChip()
            .padding(horizontal = 9.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = c.textSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp)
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
    val brushes = LocalRedLineBrushes.current
    val pillShape = RoundedCornerShape(999.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "dockPress",
    )
    val fgColor by animateColorAsState(
        targetValue = if (active) Color.White else c.textPrimary,
        animationSpec = tween(180),
        label = "dockFg",
    )
    Row(
        modifier = Modifier
            .height(38.dp)
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            }
            .clip(pillShape)
            .background(if (active) brushes.controlFillActive else brushes.controlFill)
            .border(
                if (active) 1.3.dp else 1.15.dp,
                if (active) Color.White.copy(alpha = 0.56f) else brushes.controlRim,
                pillShape,
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = label, tint = fgColor, modifier = Modifier.size(16.dp))
        Text(label, color = fgColor, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun MiniPillButton(label: String, onClick: () -> Unit) {
    val c = LocalRedLineColors.current
    Box(
        modifier = Modifier
            .redLineGlassChip()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(label, color = c.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun MiniIconButton(icon: ImageVector, onClick: () -> Unit) {
    val c = LocalRedLineColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (pressed) 0.9f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "miniPress",
    )
    Box(
        modifier = Modifier
            .size(38.dp)
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            }
            .redLineGlassControl(shapeOverride = CircleShape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = c.textPrimary, modifier = Modifier.size(17.dp))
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
    val trackFill = remember(accentColor) {
        Brush.horizontalGradient(listOf(accentColor.copy(alpha = 0.72f), accentColor))
    }
    Slider(
        value = clamped,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        modifier = modifier.height(22.dp),
        colors = SliderDefaults.colors(
            thumbColor = Color.White,
            activeTrackColor = accentColor,
            inactiveTrackColor = trackColor,
        ),
        thumb = {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .background(Color.White, CircleShape)
                    .border(2.2.dp, accentColor, CircleShape),
            )
        },
        track = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(trackColor)
                    .border(0.75.dp, Color.White.copy(alpha = 0.24f), CircleShape),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(0f, 0.5f)
                            scaleX = clamped
                        }
                        .clip(CircleShape)
                        .background(trackFill),
                )
            }
        },
    )
}
