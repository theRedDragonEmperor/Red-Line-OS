package com.redline.os.core.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp as lerpDp
import androidx.compose.ui.unit.sp
import com.redline.os.core.model.BrandAccent

@Immutable
data class RedLineColors(
    val bgVoid: Color,
    val bgCockpit: Color,
    val bgPanel: Color,
    val surfaceCard: Color,
    val surfaceElevated: Color,
    val borderHairline: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val secondaryGlow: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
)

/**
 * Shared shape & translucency tokens morphing smoothly between Liquid Glass and Horizon Blueprint.
 */
@Immutable
data class RedLineUiTokens(
    val cardCorner: Dp,
    val controlCorner: Dp,
    val overlayCorner: Dp,
    val borderWidth: Dp,
    val overlayAlpha: Float,
) {
    /** Backward-compatible helper (prefer [LocalRedLineBrushes] for zero-allocation draws). */
    fun cardBorderBrush(colors: RedLineColors): Brush = buildCardBorderBrush(
        c = colors,
        daylightT = if (colors.bgCockpit.red > 0.5f) 1f else 0f,
        horizonT = 0f,
    )
}

/**
 * Precomputed, remembered surface gradients for the active [RedLineColors].
 * Every stop interpolates continuously across BOTH [daylightProgress] (Dark ↔ Daylight)
 * and [horizonProgress] (Liquid Glass ↔ Horizon Blueprint) so every window, tab, card,
 * pill, dialog, and button adapts seamlessly with zero snapping or flicker.
 */
@Immutable
data class RedLineBrushes(
    val cardBorder: Brush,
    val cardFill: Brush,
    val controlFill: Brush,
    val controlFillActive: Brush,
    val controlRim: Color,
    val controlBorder: Brush,
    val insetCardFill: Brush,
    val insetCardBorder: Brush,
    val hudPillFill: Brush,
    val hudPillBorder: Brush,
    val topRim: Brush,
    val ambientBackdrop: Brush,
    val daylightProgress: Float,
    val horizonProgress: Float = 0f,
) {
    val isDaylight: Boolean get() = daylightProgress >= 0.5f
    val isHorizon: Boolean get() = horizonProgress >= 0.5f
}

/** Apple-style fluid ease-out deceleration curve for silky theme crossfades. */
val RedLineThemeTransitionEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private const val THEME_TRANSITION_MS = 520

private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun lerpFloat(a: Float, b: Float, t: Float): Float = a + (b - a) * t

private fun buildCardBorderBrush(
    c: RedLineColors,
    daylightT: Float,
    horizonT: Float,
    glareScale: Float = 1f,
): Brush {
    val wireColor = lerp(Color(0xFFE6EEF7).copy(alpha = 0.72f), Color(0xFF18314A).copy(alpha = 0.76f), daylightT)
    return Brush.linearGradient(
        colors = listOf(
            lerp(
                lerp(Color.White.copy(alpha = 0.72f * glareScale), Color.White.copy(alpha = 0.96f), daylightT),
                wireColor,
                horizonT,
            ),
            lerp(
                lerp(c.borderHairline.copy(alpha = 0.22f * glareScale), Color(0xFF94A3B8).copy(alpha = 0.34f), daylightT),
                wireColor.copy(alpha = 0.58f),
                horizonT,
            ),
            lerp(
                lerp(c.secondaryGlow.copy(alpha = 0.42f * glareScale), c.secondaryGlow.copy(alpha = 0.32f), daylightT),
                wireColor.copy(alpha = 0.66f),
                horizonT,
            ),
            lerp(
                lerp(Color.White.copy(alpha = 0.26f * glareScale), Color.White.copy(alpha = 0.80f), daylightT),
                wireColor,
                horizonT,
            ),
        ),
    )
}

private fun buildInsetBorderBrush(
    c: RedLineColors,
    daylightT: Float,
    horizonT: Float,
    glareScale: Float = 1f,
): Brush {
    val wireSoft = lerp(Color(0xFFE6EEF7).copy(alpha = 0.44f), Color(0xFF18314A).copy(alpha = 0.46f), daylightT)
    return Brush.linearGradient(
        colors = listOf(
            lerp(
                lerp(Color.White.copy(alpha = 0.46f * glareScale), Color.White.copy(alpha = 0.86f), daylightT),
                wireSoft,
                horizonT,
            ),
            lerp(
                lerp(c.borderHairline.copy(alpha = 0.14f * glareScale), Color(0xFF94A3B8).copy(alpha = 0.26f), daylightT),
                wireSoft.copy(alpha = 0.36f),
                horizonT,
            ),
            lerp(
                lerp(c.secondaryGlow.copy(alpha = 0.24f * glareScale), c.secondaryGlow.copy(alpha = 0.22f), daylightT),
                wireSoft,
                horizonT,
            ),
        ),
    )
}

private fun buildCardFillBrush(c: RedLineColors, daylightT: Float, horizonT: Float): Brush {
    val flatHorizon = lerp(Color(0xEC101821), Color(0xF0F5F9FD), daylightT)
    return Brush.verticalGradient(
        colors = listOf(
            lerp(lerp(Color.White.copy(alpha = 0.20f), Color.White.copy(alpha = 0.84f), daylightT), flatHorizon, horizonT),
            lerp(lerp(c.surfaceCard.copy(alpha = 0.56f), c.surfaceCard.copy(alpha = 0.70f), daylightT), flatHorizon, horizonT),
            lerp(lerp(c.bgPanel.copy(alpha = 0.72f), Color(0xFFEAF2FC).copy(alpha = 0.78f), daylightT), flatHorizon, horizonT),
        ),
    )
}

private fun buildInsetCardFillBrush(c: RedLineColors, daylightT: Float, horizonT: Float): Brush {
    val flatHorizon = lerp(Color(0xD60D151D), Color(0xE8EAF2FA), daylightT)
    return Brush.verticalGradient(
        colors = listOf(
            lerp(lerp(Color.White.copy(alpha = 0.13f), Color.White.copy(alpha = 0.72f), daylightT), flatHorizon, horizonT),
            lerp(lerp(c.surfaceCard.copy(alpha = 0.46f), Color(0xFFF1F6FD).copy(alpha = 0.62f), daylightT), flatHorizon, horizonT),
            lerp(lerp(c.bgPanel.copy(alpha = 0.58f), Color(0xFFE2ECF8).copy(alpha = 0.68f), daylightT), flatHorizon, horizonT),
        ),
    )
}

private fun buildControlFillBrush(
    c: RedLineColors,
    highlighted: Boolean,
    daylightT: Float,
    horizonT: Float,
): Brush = if (highlighted) {
    val top = lerp(c.accent.copy(alpha = 0.92f), c.accent.copy(alpha = 0.94f), horizonT)
    val bot = lerp(c.accent.copy(alpha = 0.76f), c.accent.copy(alpha = 0.90f), horizonT)
    Brush.verticalGradient(colors = listOf(top, bot))
} else {
    val flatHorizon = lerp(Color(0xCC16222E), Color(0xEAF2F7FD), daylightT)
    Brush.verticalGradient(
        colors = listOf(
            lerp(lerp(Color.White.copy(alpha = 0.20f), Color.White.copy(alpha = 0.90f), daylightT), flatHorizon, horizonT),
            lerp(lerp(c.surfaceElevated.copy(alpha = 0.52f), Color(0xFFEEF4FC).copy(alpha = 0.76f), daylightT), flatHorizon, horizonT),
            lerp(lerp(Color.White.copy(alpha = 0.06f), Color(0xFFE4EEF9).copy(alpha = 0.68f), daylightT), flatHorizon, horizonT),
        ),
    )
}

private fun buildHudPillFillBrush(c: RedLineColors, daylightT: Float, horizonT: Float): Brush {
    val flatHorizon = lerp(Color(0xE8101821), Color(0xF2F5F9FD), daylightT)
    return Brush.verticalGradient(
        colors = listOf(
            lerp(lerp(Color.White.copy(alpha = 0.19f), Color.White.copy(alpha = 0.88f), daylightT), flatHorizon, horizonT),
            lerp(lerp(c.bgCockpit.copy(alpha = 0.70f), Color(0xFFEFF5FC).copy(alpha = 0.80f), daylightT), flatHorizon, horizonT),
            lerp(lerp(c.bgPanel.copy(alpha = 0.78f), Color(0xFFE7F0FA).copy(alpha = 0.84f), daylightT), flatHorizon, horizonT),
        ),
    )
}

private fun buildTopRimBrush(daylightT: Float, horizonT: Float, glareScale: Float = 1f): Brush {
    val rimScale = 1f - horizonT
    return Brush.horizontalGradient(
        colors = listOf(
            Color.Transparent,
            lerp(Color.White.copy(alpha = 0.72f * glareScale), Color.White.copy(alpha = 0.96f), daylightT).let { it.copy(alpha = it.alpha * rimScale) },
            lerp(Color.White.copy(alpha = 0.30f * glareScale), Color.White.copy(alpha = 0.65f), daylightT).let { it.copy(alpha = it.alpha * rimScale) },
            lerp(Color.White.copy(alpha = 0.56f * glareScale), Color.White.copy(alpha = 0.90f), daylightT).let { it.copy(alpha = it.alpha * rimScale) },
            Color.Transparent,
        ),
    )
}

private fun buildAmbientBackdropBrush(c: RedLineColors, daylightT: Float, horizonT: Float): Brush {
    val hTop = lerp(Color(0xFF141D26), Color(0xFFE7EFF7), daylightT)
    val hBot = lerp(Color(0xFF0E151D), Color(0xFFDCE7F3), daylightT)
    return Brush.linearGradient(
        colors = listOf(
            lerp(lerp(c.secondaryGlow.copy(alpha = 0.28f), c.secondaryGlow.copy(alpha = 0.18f), daylightT), hTop, horizonT),
            lerp(c.bgCockpit, hTop, horizonT),
            lerp(lerp(Color(0xFF4C1D95).copy(alpha = 0.24f), Color(0xFF93C5FD).copy(alpha = 0.20f), daylightT), lerp(hTop, hBot, 0.55f), horizonT),
            lerp(lerp(c.accent.copy(alpha = 0.16f), c.accent.copy(alpha = 0.08f), daylightT), hBot, horizonT),
        ),
    )
}

private fun buildBrushes(
    c: RedLineColors,
    daylightT: Float,
    horizonT: Float = 0f,
    lowGlareNight: Boolean = false,
): RedLineBrushes {
    // Softer rim alphas after sunset prevent peripheral glare on unlit highways
    val glareScale = if (lowGlareNight) 0.58f else 1f
    val border = buildCardBorderBrush(c, daylightT, horizonT, glareScale)
    val insetBorder = buildInsetBorderBrush(c, daylightT, horizonT, glareScale)
    val wirePill = lerp(Color(0xFFE6EEF7).copy(alpha = 0.68f), Color(0xFF18314A).copy(alpha = 0.72f), daylightT)
    return RedLineBrushes(
        cardBorder = border,
        cardFill = buildCardFillBrush(c, daylightT, horizonT),
        controlFill = buildControlFillBrush(c, highlighted = false, daylightT = daylightT, horizonT = horizonT),
        controlFillActive = buildControlFillBrush(c, highlighted = true, daylightT = daylightT, horizonT = horizonT),
        controlRim = lerp(
            lerp(Color.White.copy(alpha = 0.34f * glareScale), Color(0x9994A3B8), daylightT),
            wirePill,
            horizonT,
        ),
        controlBorder = insetBorder,
        insetCardFill = buildInsetCardFillBrush(c, daylightT, horizonT),
        insetCardBorder = insetBorder,
        hudPillFill = buildHudPillFillBrush(c, daylightT, horizonT),
        hudPillBorder = Brush.linearGradient(
            listOf(
                lerp(lerp(Color.White.copy(alpha = 0.56f * glareScale), Color.White.copy(alpha = 0.92f), daylightT), wirePill, horizonT),
                lerp(lerp(c.secondaryGlow.copy(alpha = 0.32f * glareScale), Color(0xFF94A3B8).copy(alpha = 0.36f), daylightT), wirePill.copy(alpha = 0.56f), horizonT),
            ),
        ),
        topRim = buildTopRimBrush(daylightT, horizonT, glareScale),
        ambientBackdrop = buildAmbientBackdropBrush(c, daylightT, horizonT),
        daylightProgress = daylightT,
        horizonProgress = horizonT,
    )
}

private fun lerpPalette(a: RedLineColors, b: RedLineColors, t: Float): RedLineColors =
    RedLineColors(
        bgVoid = lerp(a.bgVoid, b.bgVoid, t),
        bgCockpit = lerp(a.bgCockpit, b.bgCockpit, t),
        bgPanel = lerp(a.bgPanel, b.bgPanel, t),
        surfaceCard = lerp(a.surfaceCard, b.surfaceCard, t),
        surfaceElevated = lerp(a.surfaceElevated, b.surfaceElevated, t),
        borderHairline = lerp(a.borderHairline, b.borderHairline, t),
        textPrimary = lerp(a.textPrimary, b.textPrimary, t),
        textSecondary = lerp(a.textSecondary, b.textSecondary, t),
        accent = lerp(a.accent, b.accent, t),
        secondaryGlow = lerp(a.secondaryGlow, b.secondaryGlow, t),
        success = lerp(a.success, b.success, t),
        warning = lerp(a.warning, b.warning, t),
        danger = lerp(a.danger, b.danger, t),
    )

private fun lerpPaletteWithText(
    dark: RedLineColors,
    light: RedLineColors,
    surfaceT: Float,
    textT: Float,
    accent: Color,
): RedLineColors =
    RedLineColors(
        bgVoid = lerp(dark.bgVoid, light.bgVoid, surfaceT),
        bgCockpit = lerp(dark.bgCockpit, light.bgCockpit, surfaceT),
        bgPanel = lerp(dark.bgPanel, light.bgPanel, surfaceT),
        surfaceCard = lerp(dark.surfaceCard, light.surfaceCard, surfaceT),
        surfaceElevated = lerp(dark.surfaceElevated, light.surfaceElevated, surfaceT),
        borderHairline = lerp(dark.borderHairline, light.borderHairline, surfaceT),
        textPrimary = lerp(dark.textPrimary, light.textPrimary, textT),
        textSecondary = lerp(dark.textSecondary, light.textSecondary, textT),
        accent = accent,
        secondaryGlow = lerp(dark.secondaryGlow, light.secondaryGlow, surfaceT),
        success = lerp(dark.success, light.success, surfaceT),
        warning = lerp(dark.warning, light.warning, surfaceT),
        danger = lerp(dark.danger, light.danger, surfaceT),
    )

// Apple Liquid Glass Dark: translucent crystal surfaces + crisp white specular rims
private val LiquidGlassDark = RedLineColors(
    bgVoid = Color(0xFF040710),
    bgCockpit = Color(0xFF070C18),
    bgPanel = Color(0x66121F38),          // ~40% translucent frosted glass
    surfaceCard = Color(0x5A162642),      // ~35% crystal glass card
    surfaceElevated = Color(0x6E334B72),  // ~43% raised glass pill
    borderHairline = Color(0x78FFFFFF),   // bright crisp white glass edge
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFFCBD5E1),
    accent = Color(0xFFFF2A2A),
    secondaryGlow = Color(0xFF38BDF8),
    success = Color(0xFF34D399),
    warning = Color(0xFFFBBF24),
    danger = Color(0xFFFB7185),
)

// Apple Liquid Glass Daylight: airy crystal white frost with crisp sunlight legibility
private val LiquidGlassDaylight = RedLineColors(
    bgVoid = Color(0xFF000000),
    bgCockpit = Color(0xFFDCE8F7),
    bgPanel = Color(0xB8FFFFFF),          // ~72% frosted white glass for sunlight contrast
    surfaceCard = Color(0xB0FFFFFF),      // ~69% crisp frosted card
    surfaceElevated = Color(0xD4FFFFFF),  // ~83% raised glossy pill
    borderHairline = Color(0xEB94A3B8),   // legible cool-slate glass edge in bright light
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF1E293B),
    accent = Color(0xFFDC2626),
    secondaryGlow = Color(0xFF0284C7),
    success = Color(0xFF059669),
    warning = Color(0xFFD97706),
    danger = Color(0xFFE11D48),
)

// Horizon Blueprint Dark: matte architectural slate + crisp monochrome wireframe rims
private val HorizonDark = RedLineColors(
    bgVoid = Color(0xFF000000),
    bgCockpit = Color(0xFF141D26),
    bgPanel = Color(0xEB101821),
    surfaceCard = Color(0xE00E161F),
    surfaceElevated = Color(0xE61A2633),
    borderHairline = Color(0xB8E6EEF7),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFFB5C4D4),
    accent = Color(0xFF2563EB),
    secondaryGlow = Color(0xFF93C5FD),
    success = Color(0xFF34D399),
    warning = Color(0xFFF59E0B),
    danger = Color(0xFFEF4444),
)

// Horizon Blueprint Daylight: crisp drafting paper + deep blueprint navy ink
private val HorizonDaylight = RedLineColors(
    bgVoid = Color(0xFF000000),
    bgCockpit = Color(0xFFE7EFF7),
    bgPanel = Color(0xF0F5F9FD),
    surfaceCard = Color(0xE8EEF5FC),
    surfaceElevated = Color(0xF0E2ECF7),
    borderHairline = Color(0xC218314A),
    textPrimary = Color(0xFF0F1E2E),
    textSecondary = Color(0xFF334B63),
    accent = Color(0xFF18314A),
    secondaryGlow = Color(0xFF2563EB),
    success = Color(0xFF059669),
    warning = Color(0xFFD97706),
    danger = Color(0xFFDC2626),
)

private val LiquidGlassTokens = RedLineUiTokens(
    cardCorner = 22.dp,
    controlCorner = 16.dp,
    overlayCorner = 26.dp,
    borderWidth = 1.15.dp,
    overlayAlpha = 0.72f,
)

private val HorizonTokens = RedLineUiTokens(
    cardCorner = 12.dp,
    controlCorner = 8.dp,
    overlayCorner = 14.dp,
    borderWidth = 1.0.dp,
    overlayAlpha = 0.92f,
)

val LocalRedLineColors = staticCompositionLocalOf { LiquidGlassDark }
val LocalRedLineUiTokens = staticCompositionLocalOf { LiquidGlassTokens }
val LocalRedLineBrushes = staticCompositionLocalOf { buildBrushes(LiquidGlassDark, daylightT = 0f, horizonT = 0f) }

private val RedLineTypography = Typography(
    displayLarge = TextStyle(fontSize = 48.sp, fontWeight = FontWeight.Black, fontFeatureSettings = "tnum"),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold),
    bodyMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
)

private fun buildInterpolatedColorScheme(palette: RedLineColors, daylightT: Float): ColorScheme {
    val onSurfaceVar = palette.textSecondary
    val outline = lerp(Color.White.copy(alpha = 0.34f), Color(0xFF64748B).copy(alpha = 0.48f), daylightT)
    val outlineVar = lerp(Color.White.copy(alpha = 0.16f), Color(0xFF94A3B8).copy(alpha = 0.30f), daylightT)
    val base = if (daylightT >= 0.5f) lightColorScheme() else darkColorScheme()
    return base.copy(
        primary = palette.accent,
        onPrimary = Color.White,
        primaryContainer = palette.accent.copy(alpha = 0.20f),
        onPrimaryContainer = palette.textPrimary,
        secondary = palette.secondaryGlow,
        onSecondary = Color.White,
        secondaryContainer = palette.secondaryGlow.copy(alpha = 0.18f),
        onSecondaryContainer = palette.textPrimary,
        background = palette.bgCockpit,
        onBackground = palette.textPrimary,
        surface = palette.surfaceCard,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.surfaceElevated,
        onSurfaceVariant = onSurfaceVar,
        outline = outline,
        outlineVariant = outlineVar,
        error = palette.danger,
        onError = Color.White,
    )
}

@Composable
fun RedLineTheme(
    isDaylight: Boolean = false,
    brandAccent: BrandAccent = BrandAccent.REDLINE,
    isHorizonStyle: Boolean = false,
    content: @Composable () -> Unit,
) {
    val transitionSpec = remember { tween<Float>(durationMillis = THEME_TRANSITION_MS, easing = RedLineThemeTransitionEasing) }
    val colorSpec = remember { tween<Color>(durationMillis = THEME_TRANSITION_MS, easing = RedLineThemeTransitionEasing) }

    // Synchronized optical clocks drive every color, rim, corner radius, and Material3 surface.
    val lightT by animateFloatAsState(
        targetValue = if (isDaylight) 1f else 0f,
        animationSpec = transitionSpec,
        label = "liquidGlassDaylightProgress",
    )
    val horizonT by animateFloatAsState(
        targetValue = if (isHorizonStyle) 1f else 0f,
        animationSpec = transitionSpec,
        label = "horizonBlueprintProgress",
    )
    // Gentle delayed S-curve keeps foreground text crisp through the midpoint of the morph.
    val textT = smoothStep(0.14f, 0.86f, lightT)

    val brandAccentAnim by animateColorAsState(
        targetValue = Color(brandAccent.hex),
        animationSpec = colorSpec,
        label = "themeAccent",
    )

    val palette = remember(lightT, textT, horizonT, brandAccentAnim) {
        val liquid = lerpPaletteWithText(
            dark = LiquidGlassDark,
            light = LiquidGlassDaylight,
            surfaceT = lightT,
            textT = textT,
            accent = brandAccentAnim,
        )
        val horizonAccent = lerp(HorizonDark.accent, HorizonDaylight.accent, lightT)
        val horizon = lerpPaletteWithText(
            dark = HorizonDark,
            light = HorizonDaylight,
            surfaceT = lightT,
            textT = textT,
            accent = horizonAccent,
        )
        lerpPalette(liquid, horizon, horizonT)
    }

    val tokens = remember(horizonT) {
        RedLineUiTokens(
            cardCorner = lerpDp(LiquidGlassTokens.cardCorner, HorizonTokens.cardCorner, horizonT),
            controlCorner = lerpDp(LiquidGlassTokens.controlCorner, HorizonTokens.controlCorner, horizonT),
            overlayCorner = lerpDp(LiquidGlassTokens.overlayCorner, HorizonTokens.overlayCorner, horizonT),
            borderWidth = lerpDp(LiquidGlassTokens.borderWidth, HorizonTokens.borderWidth, horizonT),
            overlayAlpha = lerpFloat(LiquidGlassTokens.overlayAlpha, HorizonTokens.overlayAlpha, horizonT),
        )
    }

    val shapes = remember(tokens) {
        Shapes(
            small = RoundedCornerShape(tokens.controlCorner),
            medium = RoundedCornerShape(tokens.cardCorner),
            large = RoundedCornerShape(tokens.overlayCorner),
        )
    }

    val lowGlareNight = remember(isDaylight) {
        !isDaylight && java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) !in 6..17
    }
    val brushes = remember(palette, lightT, horizonT, lowGlareNight) {
        buildBrushes(palette, daylightT = lightT, horizonT = horizonT, lowGlareNight = lowGlareNight)
    }
    val scheme = remember(palette, lightT) { buildInterpolatedColorScheme(palette, daylightT = lightT) }

    CompositionLocalProvider(
        LocalRedLineColors provides palette,
        LocalRedLineUiTokens provides tokens,
        LocalRedLineBrushes provides brushes,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = RedLineTypography,
            shapes = shapes,
            content = content,
        )
    }
}
