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
import androidx.compose.ui.unit.lerp as lerpDp

/**
 * Shared zero-allocation surface modifiers reading cached [LocalRedLineBrushes] & [LocalRedLineUiTokens].
 * Morphs seamlessly across BOTH Dark ↔ Daylight AND Liquid Glass ↔ Horizon Blueprint CAD styles
 * so every screen, card, pill, chip, button, and overlay stays 100% cohesive automatically.
 */
@Composable
fun Modifier.redLineGlassCard(
    cornerOverride: Dp? = null,
    accentRim: Color? = null,
): Modifier {
    val ui = LocalRedLineUiTokens.current
    val brushes = LocalRedLineBrushes.current
    val corner = when {
        cornerOverride == null -> ui.cardCorner
        cornerOverride >= 999.dp -> 999.dp
        else -> lerpDp(cornerOverride, ui.cardCorner, brushes.horizonProgress)
    }
    val shape = RoundedCornerShape(corner)
    val base = this
        .clip(shape)
        .background(brushes.cardFill)
    return if (accentRim != null) {
        val w = lerpDp(1.4.dp, 1.15.dp, brushes.horizonProgress)
        base.border(w, accentRim.copy(alpha = if (brushes.isHorizon) 0.85f else 0.78f), shape)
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
    val corner = when {
        cornerOverride == null -> ui.controlCorner
        cornerOverride >= 999.dp -> 999.dp
        else -> lerpDp(cornerOverride, ui.controlCorner, brushes.horizonProgress)
    }
    val shape = RoundedCornerShape(corner)
    val base = this
        .clip(shape)
        .background(brushes.insetCardFill)
    return if (accentRim != null) {
        base.border(ui.borderWidth, accentRim.copy(alpha = if (brushes.isHorizon) 0.78f else 0.58f), shape)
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
    val corner = when {
        cornerOverride == null -> ui.controlCorner
        cornerOverride >= 999.dp -> lerpDp(22.dp, 10.dp, brushes.horizonProgress)
        else -> lerpDp(cornerOverride, ui.controlCorner, brushes.horizonProgress)
    }
    val shape = RoundedCornerShape(corner)
    val base = this
        .clip(shape)
        .background(brushes.hudPillFill)
    return if (borderAccent != null) {
        val w = lerpDp(1.4.dp, 1.15.dp, brushes.horizonProgress)
        base.border(w, borderAccent.copy(alpha = 0.85f), shape)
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
    val corner = when {
        cornerOverride == null -> ui.controlCorner
        cornerOverride >= 999.dp -> lerpDp(22.dp, 8.dp, brushes.horizonProgress)
        else -> lerpDp(cornerOverride, ui.controlCorner, brushes.horizonProgress)
    }
    val shape = shapeOverride ?: RoundedCornerShape(corner)
    val base = this.clip(shape).let {
        when {
            active && accentColor != null -> it.background(accentColor.copy(alpha = if (brushes.isHorizon) 0.92f else 0.88f))
            active -> it.background(brushes.controlFillActive)
            else -> it.background(brushes.controlFill)
        }
    }
    val activeBorderColor = if (brushes.isHorizon && !brushes.isDaylight) {
        Color(0xFFE6EEF7).copy(alpha = 0.78f)
    } else if (brushes.isHorizon) {
        Color(0xFF18314A).copy(alpha = 0.72f)
    } else {
        Color.White.copy(alpha = 0.55f)
    }
    return when {
        active && accentColor != null -> base.border(lerpDp(1.3.dp, 1.1.dp, brushes.horizonProgress), activeBorderColor, shape)
        active -> base.border(lerpDp(1.3.dp, 1.1.dp, brushes.horizonProgress), activeBorderColor, shape)
        accentColor != null -> base.border(ui.borderWidth, accentColor.copy(alpha = if (brushes.isHorizon) 0.75f else 0.58f), shape)
        else -> base.border(ui.borderWidth, brushes.controlBorder, shape)
    }
}

@Composable
fun Modifier.redLineGlassChip(
    active: Boolean = false,
    accentColor: Color? = null,
): Modifier {
    val brushes = LocalRedLineBrushes.current
    // Capsules morph smoothly into crisp architectural 8.dp Blueprint CAD chips.
    val chipCorner = lerpDp(22.dp, 8.dp, brushes.horizonProgress)
    return this.redLineGlassControl(
        active = active,
        accentColor = accentColor,
        shapeOverride = RoundedCornerShape(chipCorner),
    )
}

@Composable
fun Modifier.redLineOverlayBackdrop(): Modifier {
    val c = LocalRedLineColors.current
    val brushes = LocalRedLineBrushes.current
    val backdropAlpha = (0.91f + (0.04f * brushes.daylightProgress) + (0.03f * brushes.horizonProgress)).coerceAtMost(0.97f)
    return this
        .background(c.bgCockpit.copy(alpha = backdropAlpha))
        .background(brushes.ambientBackdrop)
}

@Composable
fun GlassTopReflection() {
    val brushes = LocalRedLineBrushes.current
    if (brushes.horizonProgress >= 0.96f) return
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(brushes.topRim),
    )
}
