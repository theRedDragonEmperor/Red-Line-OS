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
 * Single unified Liquid Glass shape & translucency tokens across the entire cockpit.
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
    )
}

/**
 * Precomputed, remembered Liquid Glass gradients for the active [RedLineColors].
 * Every stop interpolates continuously via [daylightProgress] (0f = Dark → 1f = Daylight)
 * so toggling Dark/Light mode never snaps or flickers a single border, pill, or backdrop.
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
) {
    val isDaylight: Boolean get() = daylightProgress >= 0.5f
}

/** Apple-style fluid ease-out deceleration curve for silky theme crossfades. */
val RedLineThemeTransitionEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private const val THEME_TRANSITION_MS = 560

private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun buildCardBorderBrush(c: RedLineColors, daylightT: Float, glareScale: Float = 1f): Brush = Brush.linearGradient(
    colors = listOf(
        lerp(Color.White.copy(alpha = 0.72f * glareScale), Color.White.copy(alpha = 0.96f), daylightT),
        lerp(c.borderHairline.copy(alpha = 0.22f * glareScale), Color(0xFF94A3B8).copy(alpha = 0.34f), daylightT),
        lerp(c.secondaryGlow.copy(alpha = 0.42f * glareScale), c.secondaryGlow.copy(alpha = 0.32f), daylightT),
        lerp(Color.White.copy(alpha = 0.26f * glareScale), Color.White.copy(alpha = 0.80f), daylightT),
    ),
)

private fun buildInsetBorderBrush(c: RedLineColors, daylightT: Float, glareScale: Float = 1f): Brush = Brush.linearGradient(
    colors = listOf(
        lerp(Color.White.copy(alpha = 0.46f * glareScale), Color.White.copy(alpha = 0.86f), daylightT),
        lerp(c.borderHairline.copy(alpha = 0.14f * glareScale), Color(0xFF94A3B8).copy(alpha = 0.26f), daylightT),
        lerp(c.secondaryGlow.copy(alpha = 0.24f * glareScale), c.secondaryGlow.copy(alpha = 0.22f), daylightT),
    ),
)

private fun buildCardFillBrush(c: RedLineColors, daylightT: Float): Brush = Brush.verticalGradient(
    colors = listOf(
        lerp(Color.White.copy(alpha = 0.20f), Color.White.copy(alpha = 0.84f), daylightT),
        lerp(c.surfaceCard.copy(alpha = 0.56f), c.surfaceCard.copy(alpha = 0.70f), daylightT),
        lerp(c.bgPanel.copy(alpha = 0.72f), Color(0xFFEAF2FC).copy(alpha = 0.78f), daylightT),
    ),
)

private fun buildInsetCardFillBrush(c: RedLineColors, daylightT: Float): Brush = Brush.verticalGradient(
    colors = listOf(
        lerp(Color.White.copy(alpha = 0.13f), Color.White.copy(alpha = 0.72f), daylightT),
        lerp(c.surfaceCard.copy(alpha = 0.46f), Color(0xFFF1F6FD).copy(alpha = 0.62f), daylightT),
        lerp(c.bgPanel.copy(alpha = 0.58f), Color(0xFFE2ECF8).copy(alpha = 0.68f), daylightT),
    ),
)

private fun buildControlFillBrush(c: RedLineColors, highlighted: Boolean, daylightT: Float): Brush = if (highlighted) {
    Brush.verticalGradient(
        colors = listOf(
            c.accent.copy(alpha = 0.92f),
            c.accent.copy(alpha = 0.76f),
        ),
    )
} else {
    Brush.verticalGradient(
        colors = listOf(
            lerp(Color.White.copy(alpha = 0.20f), Color.White.copy(alpha = 0.90f), daylightT),
            lerp(c.surfaceElevated.copy(alpha = 0.52f), Color(0xFFEEF4FC).copy(alpha = 0.76f), daylightT),
            lerp(Color.White.copy(alpha = 0.06f), Color(0xFFE4EEF9).copy(alpha = 0.68f), daylightT),
        ),
    )
}

private fun buildHudPillFillBrush(c: RedLineColors, daylightT: Float): Brush = Brush.verticalGradient(
    colors = listOf(
        lerp(Color.White.copy(alpha = 0.19f), Color.White.copy(alpha = 0.88f), daylightT),
        lerp(c.bgCockpit.copy(alpha = 0.70f), Color(0xFFEFF5FC).copy(alpha = 0.80f), daylightT),
        lerp(c.bgPanel.copy(alpha = 0.78f), Color(0xFFE7F0FA).copy(alpha = 0.84f), daylightT),
    ),
)

private fun buildTopRimBrush(daylightT: Float, glareScale: Float = 1f): Brush = Brush.horizontalGradient(
    colors = listOf(
        Color.Transparent,
        lerp(Color.White.copy(alpha = 0.72f * glareScale), Color.White.copy(alpha = 0.96f), daylightT),
        lerp(Color.White.copy(alpha = 0.30f * glareScale), Color.White.copy(alpha = 0.65f), daylightT),
        lerp(Color.White.copy(alpha = 0.56f * glareScale), Color.White.copy(alpha = 0.90f), daylightT),
        Color.Transparent,
    ),
)

private fun buildAmbientBackdropBrush(c: RedLineColors, daylightT: Float): Brush = Brush.linearGradient(
    colors = listOf(
        lerp(c.secondaryGlow.copy(alpha = 0.28f), c.secondaryGlow.copy(alpha = 0.18f), daylightT),
        c.bgCockpit,
        lerp(Color(0xFF4C1D95).copy(alpha = 0.24f), Color(0xFF93C5FD).copy(alpha = 0.20f), daylightT),
        lerp(c.accent.copy(alpha = 0.16f), c.accent.copy(alpha = 0.08f), daylightT),
    ),
)

private fun buildBrushes(c: RedLineColors, daylightT: Float, lowGlareNight: Boolean = false): RedLineBrushes {
    // Softer rim alphas after sunset prevent peripheral glare on unlit highways
    val glareScale = if (lowGlareNight) 0.58f else 1f
    val border = buildCardBorderBrush(c, daylightT, glareScale)
    val insetBorder = buildInsetBorderBrush(c, daylightT, glareScale)
    return RedLineBrushes(
        cardBorder = border,
        cardFill = buildCardFillBrush(c, daylightT),
        controlFill = buildControlFillBrush(c, highlighted = false, daylightT = daylightT),
        controlFillActive = buildControlFillBrush(c, highlighted = true, daylightT = daylightT),
        controlRim = lerp(Color.White.copy(alpha = 0.34f * glareScale), Color(0x9994A3B8), daylightT),
        controlBorder = insetBorder,
        insetCardFill = buildInsetCardFillBrush(c, daylightT),
        insetCardBorder = insetBorder,
        hudPillFill = buildHudPillFillBrush(c, daylightT),
        hudPillBorder = Brush.linearGradient(
            listOf(
                lerp(Color.White.copy(alpha = 0.56f * glareScale), Color.White.copy(alpha = 0.92f), daylightT),
                lerp(c.secondaryGlow.copy(alpha = 0.32f * glareScale), Color(0xFF94A3B8).copy(alpha = 0.36f), daylightT),
            ),
        ),
        topRim = buildTopRimBrush(daylightT, glareScale),
        ambientBackdrop = buildAmbientBackdropBrush(c, daylightT),
        daylightProgress = daylightT,
    )
}

private fun lerpPalette(dark: RedLineColors, light: RedLineColors, surfaceT: Float, textT: Float, accent: Color): RedLineColors =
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
    bgPanel = Color(0x94FFFFFF),          // ~58% translucent white glass
    surfaceCard = Color(0x8AFFFFFF),      // ~54% frosted white glass
    surfaceElevated = Color(0xB8FFFFFF),  // ~72% raised glossy pill
    borderHairline = Color(0xE0FFFFFF),   // glossy white specular border
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF28354A),
    accent = Color(0xFFDC2626),
    secondaryGlow = Color(0xFF0284C7),
    success = Color(0xFF059669),
    warning = Color(0xFFD97706),
    danger = Color(0xFFE11D48),
)

private val LiquidGlassTokens = RedLineUiTokens(
    cardCorner = 22.dp,
    controlCorner = 16.dp,
    overlayCorner = 26.dp,
    borderWidth = 1.15.dp,
    overlayAlpha = 0.72f,
)

private val LiquidGlassShapes = Shapes(
    small = RoundedCornerShape(LiquidGlassTokens.controlCorner),
    medium = RoundedCornerShape(LiquidGlassTokens.cardCorner),
    large = RoundedCornerShape(LiquidGlassTokens.overlayCorner),
)

val LocalRedLineColors = staticCompositionLocalOf { LiquidGlassDark }
val LocalRedLineUiTokens = staticCompositionLocalOf { LiquidGlassTokens }
val LocalRedLineBrushes = staticCompositionLocalOf { buildBrushes(LiquidGlassDark, daylightT = 0f) }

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
    content: @Composable () -> Unit,
) {
    val transitionSpec = remember { tween<Float>(durationMillis = THEME_TRANSITION_MS, easing = RedLineThemeTransitionEasing) }
    val colorSpec = remember { tween<Color>(durationMillis = THEME_TRANSITION_MS, easing = RedLineThemeTransitionEasing) }

    // One synchronized optical clock drives every color, glass gradient, rim, and Material3 surface.
    val lightT by animateFloatAsState(
        targetValue = if (isDaylight) 1f else 0f,
        animationSpec = transitionSpec,
        label = "liquidGlassDaylightProgress",
    )
    // Gentle delayed S-curve keeps foreground text crisp through the midpoint of the frost morph.
    val textT = smoothStep(0.14f, 0.86f, lightT)

    val accent by animateColorAsState(
        targetValue = Color(brandAccent.hex),
        animationSpec = colorSpec,
        label = "themeAccent",
    )

    val palette = remember(lightT, textT, accent) {
        lerpPalette(
            dark = LiquidGlassDark,
            light = LiquidGlassDaylight,
            surfaceT = lightT,
            textT = textT,
            accent = accent,
        )
    }
    val lowGlareNight = remember(isDaylight) {
        !isDaylight && java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) !in 6..17
    }
    val brushes = remember(palette, lightT, lowGlareNight) {
        buildBrushes(palette, daylightT = lightT, lowGlareNight = lowGlareNight)
    }
    val scheme = remember(palette, lightT) { buildInterpolatedColorScheme(palette, daylightT = lightT) }

    CompositionLocalProvider(
        LocalRedLineColors provides palette,
        LocalRedLineUiTokens provides LiquidGlassTokens,
        LocalRedLineBrushes provides brushes,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = RedLineTypography,
            shapes = LiquidGlassShapes,
            content = content,
        )
    }
}
