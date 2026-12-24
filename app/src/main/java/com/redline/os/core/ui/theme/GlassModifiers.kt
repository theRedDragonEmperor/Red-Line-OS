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
import androidx.compose.ui.unit.dp

/**
 * Shared surface modifiers so every screen & overlay automatically stays
 * 100% cohesive across Liquid Glass, Tactical Carbon, and Neon Cyber styles.
 */
@Composable
fun Modifier.redLineGlassCard(): Modifier {
    val c = LocalRedLineColors.current
    val ui = LocalRedLineUiTokens.current
    val shape = RoundedCornerShape(ui.cardCorner)
    return this
        .clip(shape)
        .background(ui.glassCardBrush(c))
        .border(ui.borderWidth, ui.cardBorderBrush(c), shape)
}

@Composable
fun Modifier.redLineGlassControl(highlighted: Boolean = false): Modifier {
    val c = LocalRedLineColors.current
    val ui = LocalRedLineUiTokens.current
    val shape = RoundedCornerShape(ui.controlCorner)
    val rimColor = when {
        highlighted -> c.accent.copy(alpha = 0.72f)
        ui.isGlass -> Color.White.copy(alpha = 0.36f)
        else -> c.borderHairline
    }
    return this
        .clip(shape)
        .background(ui.glassControlBrush(c, highlighted = highlighted))
        .border(ui.borderWidth, rimColor, shape)
}

@Composable
fun Modifier.redLineOverlayBackdrop(): Modifier {
    val c = LocalRedLineColors.current
    val ui = LocalRedLineUiTokens.current
    return if (ui.isGlass) {
        this
            .background(c.bgCockpit.copy(alpha = 0.56f))
            .background(ui.ambientBackdropBrush(c))
    } else {
        this.background(c.bgCockpit.copy(alpha = ui.overlayAlpha))
    }
}

@Composable
fun GlassTopReflection() {
    val ui = LocalRedLineUiTokens.current
    if (ui.isGlass) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(ui.glassTopRimBrush())
        )
    }
}
