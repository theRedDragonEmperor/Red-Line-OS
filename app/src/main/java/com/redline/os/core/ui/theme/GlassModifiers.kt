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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shared zero-allocation surface modifiers reading cached [LocalRedLineBrushes].
 * Keeps every screen, panel, HUD pill & overlay 100% cohesive across
 * Liquid Glass, Tactical Carbon, and Retro Cyber styles.
 */
@Composable
fun Modifier.redLineGlassCard(): Modifier {
    val ui = LocalRedLineUiTokens.current
    val brushes = LocalRedLineBrushes.current
    val shape = RoundedCornerShape(ui.cardCorner)
    return this
        .clip(shape)
        .background(brushes.cardFill)
        .border(ui.borderWidth, brushes.cardBorder, shape)
}

@Composable
fun Modifier.redLineInsetCard(cornerOverride: Dp? = null): Modifier {
    val ui = LocalRedLineUiTokens.current
    val brushes = LocalRedLineBrushes.current
    val shape = RoundedCornerShape(cornerOverride ?: ui.controlCorner)
    return this
        .clip(shape)
        .background(brushes.insetCardFill)
        .border(ui.borderWidth, brushes.insetCardBorder, shape)
}

@Composable
fun Modifier.redLineHudPill(
    cornerOverride: Dp? = null,
    borderAccent: Color? = null,
): Modifier {
    val ui = LocalRedLineUiTokens.current
    val brushes = LocalRedLineBrushes.current
    val shape = RoundedCornerShape(cornerOverride ?: ui.controlCorner)
    val base = this.clip(shape).background(brushes.hudPillFill)
    return if (borderAccent != null) {
        base.border(if (ui.isGlass) 1.5.dp else ui.borderWidth, borderAccent, shape)
    } else {
        base.border(ui.borderWidth, brushes.hudPillBorder, shape)
    }
}

@Composable
fun Modifier.redLineGlassControl(highlighted: Boolean = false): Modifier {
    val c = LocalRedLineColors.current
    val ui = LocalRedLineUiTokens.current
    val brushes = LocalRedLineBrushes.current
    val shape = RoundedCornerShape(ui.controlCorner)
    val rimColor = if (highlighted) c.accent.copy(alpha = 0.78f) else brushes.controlRim
    return this
        .clip(shape)
        .background(if (highlighted) brushes.controlFillActive else brushes.controlFill)
        .border(ui.borderWidth, rimColor, shape)
}

@Composable
fun Modifier.redLineOverlayBackdrop(): Modifier {
    val c = LocalRedLineColors.current
    val ui = LocalRedLineUiTokens.current
    val brushes = LocalRedLineBrushes.current
    return if (ui.isGlass || ui.isCyber) {
        this
            .background(c.bgCockpit.copy(alpha = if (ui.isGlass) 0.56f else 0.78f))
            .background(brushes.ambientBackdrop)
    } else {
        this.background(c.bgCockpit.copy(alpha = ui.overlayAlpha))
    }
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
