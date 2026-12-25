package com.redline.os.core.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shared zero-allocation Liquid Glass surface modifiers reading cached [LocalRedLineBrushes].
 * Ensures every screen, card, pill, chip, button, and overlay shares unified frosted depth
 * and crisp specular rims across both Dark and Daylight modes.
 */
@Composable
fun Modifier.redLineGlassCard(
    cornerOverride: Dp? = null,
    accentRim: Color? = null,
): Modifier {
    val ui = LocalRedLineUiTokens.current
    val brushes = LocalRedLineBrushes.current
    val shape = RoundedCornerShape(cornerOverride ?: ui.cardCorner)
    val base = this
        .clip(shape)
        .background(brushes.cardFill)
    return if (accentRim != null) {
        base.border(1.4.dp, accentRim.copy(alpha = 0.78f), shape)
    } else {
        base.border(ui.borderWidth, brushes.cardBorder, shape)
    }
}

@Composable
fun Modifier.redLineInsetCard(
    cornerOverride: Dp? = null,
    accentRim: Color? = null,
): Modifier {
    val ui = LocalRedLineUiTokens.current
    val brushes = LocalRedLineBrushes.current
    val shape = RoundedCornerShape(cornerOverride ?: ui.controlCorner)
    val base = this
        .clip(shape)
        .background(brushes.insetCardFill)
    return if (accentRim != null) {
        base.border(ui.borderWidth, accentRim.copy(alpha = 0.58f), shape)
    } else {
        base.border(ui.borderWidth, brushes.insetCardBorder, shape)
    }
}

@Composable
fun Modifier.redLineHudPill(
    cornerOverride: Dp? = null,
    borderAccent: Color? = null,
): Modifier {
    val ui = LocalRedLineUiTokens.current
    val brushes = LocalRedLineBrushes.current
    val shape = RoundedCornerShape(cornerOverride ?: ui.controlCorner)
    val base = this
        .clip(shape)
        .background(brushes.hudPillFill)
    return if (borderAccent != null) {
        base.border(1.4.dp, borderAccent.copy(alpha = 0.85f), shape)
    } else {
        base.border(ui.borderWidth, brushes.hudPillBorder, shape)
    }
}

@Composable
fun Modifier.redLineGlassControl(
    active: Boolean = false,
    accentColor: Color? = null,
    cornerOverride: Dp? = null,
    shapeOverride: Shape? = null,
): Modifier {
    val ui = LocalRedLineUiTokens.current
    val brushes = LocalRedLineBrushes.current
    val shape = shapeOverride ?: RoundedCornerShape(cornerOverride ?: ui.controlCorner)
    val bg = when {
        active && accentColor != null -> accentColor.copy(alpha = 0.88f)
        active -> null
        else -> null
    }
    val base = this.clip(shape).let {
        when {
            bg != null -> it.background(bg)
            active -> it.background(brushes.controlFillActive)
            else -> it.background(brushes.controlFill)
        }
    }
    return when {
        active && accentColor != null -> base.border(1.3.dp, Color.White.copy(alpha = 0.55f), shape)
        active -> base.border(1.3.dp, Color.White.copy(alpha = 0.50f), shape)
        accentColor != null -> base.border(ui.borderWidth, accentColor.copy(alpha = 0.58f), shape)
        else -> base.border(ui.borderWidth, brushes.controlBorder, shape)
    }
}

@Composable
fun Modifier.redLineGlassChip(
    active: Boolean = false,
    accentColor: Color? = null,
): Modifier = this.redLineGlassControl(
    active = active,
    accentColor = accentColor,
    shapeOverride = RoundedCornerShape(999.dp),
)

@Composable
fun Modifier.redLineOverlayBackdrop(): Modifier {
    val c = LocalRedLineColors.current
    val brushes = LocalRedLineBrushes.current
    val backdropAlpha = 0.91f + (0.04f * brushes.daylightProgress)
    return this
        .background(c.bgCockpit.copy(alpha = backdropAlpha))
        .background(brushes.ambientBackdrop)
}

@Composable
fun GlassTopReflection() {
    val brushes = LocalRedLineBrushes.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(brushes.topRim),
    )
}
