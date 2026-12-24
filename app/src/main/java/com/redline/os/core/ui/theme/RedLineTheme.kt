package com.redline.os.core.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.redline.os.core.model.AppUiStyle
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
 * Dynamic shape, translucency & specular glass tokens driven by the rider's selected AppUiStyle.
 */
@Immutable
data class RedLineUiTokens(
    val style: AppUiStyle,
    val cardCorner: Dp,
    val controlCorner: Dp,
    val overlayCorner: Dp,
    val borderWidth: Dp,
    val glassSheen: Boolean,
    val cyberGrid: Boolean,
    val overlayAlpha: Float,
) {
    val isGlass: Boolean get() = style == AppUiStyle.LIQUID_GLASS
    val isCyber: Boolean get() = style == AppUiStyle.RETRO_CYBER

    /** Backward-compatible helpers (prefer [LocalRedLineBrushes] for zero-allocation draws). */
    fun cardBorderBrush(colors: RedLineColors): Brush = buildCardBorderBrush(style, colors)
    fun glassCardBrush(colors: RedLineColors): Brush = buildCardFillBrush(style, colors)
    fun glassControlBrush(colors: RedLineColors, highlighted: Boolean = false): Brush =
        buildControlFillBrush(style, colors, highlighted)
    fun glassTopRimBrush(): Brush = buildTopRimBrush(style)
    fun ambientBackdropBrush(colors: RedLineColors): Brush = buildAmbientBackdropBrush(style, colors)
}

/**
 * Precomputed, remembered gradients for the active [RedLineColors] + [AppUiStyle].
 * Eliminates per-recomposition Brush & List allocations across cards, HUD pills, chips & overlays.
 */
@Immutable
data class RedLineBrushes(
    val cardBorder: Brush,
    val cardFill: Brush,
    val controlFill: Brush,
    val controlFillActive: Brush,
    val controlRim: Color,
    val insetCardFill: Brush,
    val insetCardBorder: Brush,
    val hudPillFill: Brush,
    val hudPillBorder: Brush,
    val topRim: Brush,
    val ambientBackdrop: Brush,
)

private fun buildCardBorderBrush(style: AppUiStyle, c: RedLineColors): Brush = when (style) {
    AppUiStyle.LIQUID_GLASS -> Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.68f),
            c.borderHairline.copy(alpha = 0.24f),
            c.secondaryGlow.copy(alpha = 0.40f),
            Color.White.copy(alpha = 0.24f),
        ),
    )
    AppUiStyle.RETRO_CYBER -> Brush.linearGradient(
        colors = listOf(
            Color(0xFF00F0FF).copy(alpha = 0.72f),
            Color(0xFF8B5CF6).copy(alpha = 0.56f),
            Color(0xFFFF2BD6).copy(alpha = 0.64f),
        ),
    )
    AppUiStyle.TACTICAL_CARBON -> Brush.verticalGradient(
        colors = listOf(
            c.borderHairline.copy(alpha = 0.95f),
            c.borderHairline.copy(alpha = 0.55f),
        ),
    )
}

private fun buildCardFillBrush(style: AppUiStyle, c: RedLineColors): Brush = when (style) {
    AppUiStyle.LIQUID_GLASS -> Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.22f),
            c.surfaceCard,
            c.surfaceCard.copy(alpha = (c.surfaceCard.alpha * 0.78f).coerceAtLeast(0.22f)),
        ),
    )
    AppUiStyle.RETRO_CYBER -> Brush.verticalGradient(
        colors = listOf(
            c.surfaceElevated.copy(alpha = 0.92f),
            c.surfaceCard.copy(alpha = 0.96f),
            c.bgPanel.copy(alpha = 0.98f),
        ),
    )
    AppUiStyle.TACTICAL_CARBON -> Brush.verticalGradient(
        colors = listOf(
            c.surfaceCard.copy(alpha = 1f),
            c.bgPanel.copy(alpha = 1f),
        ),
    )
}

private fun buildInsetCardFillBrush(style: AppUiStyle, c: RedLineColors): Brush = when (style) {
    AppUiStyle.LIQUID_GLASS -> Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.16f),
            c.surfaceCard.copy(alpha = (c.surfaceCard.alpha * 0.92f).coerceAtLeast(0.26f)),
            c.bgPanel.copy(alpha = (c.bgPanel.alpha * 0.85f).coerceAtLeast(0.24f)),
        ),
    )
    AppUiStyle.RETRO_CYBER -> Brush.verticalGradient(
        colors = listOf(
            c.surfaceCard.copy(alpha = 0.95f),
            c.bgPanel.copy(alpha = 0.98f),
        ),
    )
    AppUiStyle.TACTICAL_CARBON -> Brush.verticalGradient(
        colors = listOf(c.surfaceCard, c.surfaceCard),
    )
}

private fun buildControlFillBrush(style: AppUiStyle, c: RedLineColors, highlighted: Boolean): Brush = when (style) {
    AppUiStyle.LIQUID_GLASS -> if (highlighted) {
        Brush.verticalGradient(
            colors = listOf(
                c.accent.copy(alpha = 0.42f),
                c.accent.copy(alpha = 0.20f),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.20f),
                c.surfaceElevated,
                Color.White.copy(alpha = 0.06f),
            ),
        )
    }
    AppUiStyle.RETRO_CYBER -> if (highlighted) {
        Brush.linearGradient(
            colors = listOf(
                c.accent.copy(alpha = 0.30f),
                c.secondaryGlow.copy(alpha = 0.20f),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(c.surfaceElevated, c.surfaceCard),
        )
    }
    AppUiStyle.TACTICAL_CARBON -> {
        val base = if (highlighted) c.accent.copy(alpha = 0.18f) else c.surfaceElevated
        Brush.verticalGradient(listOf(base, base))
    }
}

private fun buildHudPillFillBrush(style: AppUiStyle, c: RedLineColors): Brush = when (style) {
    AppUiStyle.LIQUID_GLASS -> Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.18f),
            c.bgCockpit.copy(alpha = 0.72f),
            c.bgPanel.copy(alpha = 0.78f),
        ),
    )
    AppUiStyle.RETRO_CYBER -> Brush.verticalGradient(
        colors = listOf(
            c.surfaceCard.copy(alpha = 0.90f),
            c.bgCockpit.copy(alpha = 0.94f),
        ),
    )
    AppUiStyle.TACTICAL_CARBON -> Brush.verticalGradient(
        colors = listOf(
            c.surfaceCard.copy(alpha = 0.94f),
            c.bgCockpit.copy(alpha = 0.95f),
        ),
    )
}

private fun buildTopRimBrush(style: AppUiStyle): Brush = when (style) {
    AppUiStyle.LIQUID_GLASS -> Brush.horizontalGradient(
        colors = listOf(
            Color.Transparent,
            Color.White.copy(alpha = 0.68f),
            Color.White.copy(alpha = 0.26f),
            Color.White.copy(alpha = 0.52f),
            Color.Transparent,
        ),
    )
    AppUiStyle.RETRO_CYBER -> Brush.horizontalGradient(
        colors = listOf(
            Color.Transparent,
            Color(0xFF00F0FF).copy(alpha = 0.85f),
            Color(0xFFFF2BD6).copy(alpha = 0.85f),
            Color.Transparent,
        ),
    )
    AppUiStyle.TACTICAL_CARBON -> Brush.horizontalGradient(
        colors = listOf(
            Color.Transparent,
            Color.White.copy(alpha = 0.18f),
            Color.Transparent,
        ),
    )
}

private fun buildAmbientBackdropBrush(style: AppUiStyle, c: RedLineColors): Brush = when (style) {
    AppUiStyle.LIQUID_GLASS -> Brush.linearGradient(
        colors = listOf(
            c.secondaryGlow.copy(alpha = 0.26f),
            c.bgCockpit,
            Color(0xFF4C1D95).copy(alpha = 0.22f),
            c.accent.copy(alpha = 0.16f),
        ),
    )
    AppUiStyle.RETRO_CYBER -> Brush.linearGradient(
        colors = listOf(
            Color(0xFF00F0FF).copy(alpha = 0.10f),
            c.bgCockpit,
            Color(0xFF1A093E),
            Color(0xFFFF2BD6).copy(alpha = 0.10f),
        ),
    )
    AppUiStyle.TACTICAL_CARBON -> Brush.verticalGradient(
        colors = listOf(c.bgCockpit, c.bgVoid),
    )
}

private fun buildBrushes(style: AppUiStyle, c: RedLineColors): RedLineBrushes {
    val border = buildCardBorderBrush(style, c)
    return RedLineBrushes(
        cardBorder = border,
        cardFill = buildCardFillBrush(style, c),
        controlFill = buildControlFillBrush(style, c, highlighted = false),
        controlFillActive = buildControlFillBrush(style, c, highlighted = true),
        controlRim = when (style) {
            AppUiStyle.LIQUID_GLASS -> Color.White.copy(alpha = 0.36f)
            AppUiStyle.RETRO_CYBER -> Color(0xFF00F0FF).copy(alpha = 0.45f)
            AppUiStyle.TACTICAL_CARBON -> c.borderHairline
        },
        insetCardFill = buildInsetCardFillBrush(style, c),
        insetCardBorder = border,
        hudPillFill = buildHudPillFillBrush(style, c),
        hudPillBorder = when (style) {
            AppUiStyle.LIQUID_GLASS -> Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.52f), c.secondaryGlow.copy(alpha = 0.30f)),
            )
            AppUiStyle.RETRO_CYBER -> border
            AppUiStyle.TACTICAL_CARBON -> Brush.verticalGradient(
                listOf(c.borderHairline, c.borderHairline.copy(alpha = 0.7f)),
            )
        },
        topRim = buildTopRimBrush(style),
        ambientBackdrop = buildAmbientBackdropBrush(style, c),
    )
}

// True Apple Liquid Glass Dark: translucent crystal surfaces + crisp white specular rims
private val LiquidGlassDark = RedLineColors(
    bgVoid = Color(0xFF040710),
    bgCockpit = Color(0xFF070C18),
    bgPanel = Color(0x5C121F38),          // ~36% translucent frosted glass
    surfaceCard = Color(0x52162642),      // ~32% crystal glass card (improved contrast)
    surfaceElevated = Color(0x66334B72),  // ~40% raised glass pill
    borderHairline = Color(0x78FFFFFF),   // bright crisp white glass edge
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFFCBD5E1),
    accent = Color(0xFFFF2A2A),
    secondaryGlow = Color(0xFF38BDF8),
    success = Color(0xFF34D399),
    warning = Color(0xFFFBBF24),
    danger = Color(0xFFFB7185),
)

// True Apple Liquid Glass Daylight: airy crystal white frost with crisp sunlight legibility
private val LiquidGlassDaylight = RedLineColors(
    bgVoid = Color(0xFF000000),
    bgCockpit = Color(0xFFDCE8F7),
    bgPanel = Color(0x88FFFFFF),          // ~53% translucent white glass
    surfaceCard = Color(0x80FFFFFF),      // ~50% frosted white glass
    surfaceElevated = Color(0xA6FFFFFF),  // ~65% raised glossy pill
    borderHairline = Color(0xD9FFFFFF),   // glossy white specular border
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF28354A),
    accent = Color(0xFFDC2626),
    secondaryGlow = Color(0xFF0EA5E9),
    success = Color(0xFF059669),
    warning = Color(0xFFD97706),
    danger = Color(0xFFE11D48),
)

// Tactical Carbon Dark: stepped motorsport stealth hierarchy with machined metallic hairlines
private val TacticalCarbonDark = RedLineColors(
    bgVoid = Color(0xFF000000),
    bgCockpit = Color(0xFF070709),
    bgPanel = Color(0xFF0D0E12),
    surfaceCard = Color(0xFF15161D),
    surfaceElevated = Color(0xFF1E2029),
    borderHairline = Color(0xFF2F3240),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFFA1A8B6),
    accent = Color(0xFFFF2A2A),
    secondaryGlow = Color(0xFF94A3B8),
    success = Color(0xFF22C55E),
    warning = Color(0xFFF59E0B),
    danger = Color(0xFFEF4444),
)

// Tactical Carbon Daylight: high-contrast anodized aluminum motorsport theme
private val TacticalCarbonDaylight = RedLineColors(
    bgVoid = Color(0xFF000000),
    bgCockpit = Color(0xFFF4F5F8),
    bgPanel = Color(0xFFE9EBF0),
    surfaceCard = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFE2E5EC),
    borderHairline = Color(0xFFCBD5E1),
    textPrimary = Color(0xFF09090B),
    textSecondary = Color(0xFF475569),
    accent = Color(0xFFDC2626),
    secondaryGlow = Color(0xFF475569),
    success = Color(0xFF16A34A),
    warning = Color(0xFFD97706),
    danger = Color(0xFFDC2626),
)

// Retro Cyber Dark: deep synthwave indigo with electric cyan + hot magenta neon rims
private val RetroCyberDark = RedLineColors(
    bgVoid = Color(0xFF04020B),
    bgCockpit = Color(0xFF080414),
    bgPanel = Color(0xFF110929),
    surfaceCard = Color(0xFF1B0F3D),
    surfaceElevated = Color(0xFF261654),
    borderHairline = Color(0x8000F0FF),
    textPrimary = Color(0xFFF5F3FF),
    textSecondary = Color(0xFFB3A4E0),
    accent = Color(0xFFFF2BD6),
    secondaryGlow = Color(0xFF00F0FF),
    success = Color(0xFF00FFA3),
    warning = Color(0xFFFFC400),
    danger = Color(0xFFFF2E63),
)

// Retro Cyber Daylight: crisp lavender-neon studio palette
private val RetroCyberDaylight = RedLineColors(
    bgVoid = Color(0xFF04020B),
    bgCockpit = Color(0xFFEFE9FF),
    bgPanel = Color(0xFFE5DBFF),
    surfaceCard = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFDFD3FF),
    borderHairline = Color(0x997C3AED),
    textPrimary = Color(0xFF1E1042),
    textSecondary = Color(0xFF534085),
    accent = Color(0xFFD946EF),
    secondaryGlow = Color(0xFF06B6D4),
    success = Color(0xFF059669),
    warning = Color(0xFFD97706),
    danger = Color(0xFFE11D48),
)

val LocalRedLineColors = staticCompositionLocalOf { LiquidGlassDark }

val LocalRedLineUiTokens = staticCompositionLocalOf {
    RedLineUiTokens(
        style = AppUiStyle.LIQUID_GLASS,
        cardCorner = 20.dp,
        controlCorner = 16.dp,
        overlayCorner = 24.dp,
        borderWidth = 1.25.dp,
        glassSheen = true,
        cyberGrid = false,
        overlayAlpha = 0.72f,
    )
}

val LocalRedLineBrushes = staticCompositionLocalOf {
    buildBrushes(AppUiStyle.LIQUID_GLASS, LiquidGlassDark)
}

private val RedLineTypography = Typography(
    displayLarge = TextStyle(fontSize = 48.sp, fontWeight = FontWeight.Black, fontFeatureSettings = "tnum"),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold),
    bodyMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
)

private val LiquidGlassTokens = RedLineUiTokens(
    style = AppUiStyle.LIQUID_GLASS,
    cardCorner = 20.dp,
    controlCorner = 16.dp,
    overlayCorner = 24.dp,
    borderWidth = 1.25.dp,
    glassSheen = true,
    cyberGrid = false,
    overlayAlpha = 0.72f,
)

private val TacticalCarbonTokens = RedLineUiTokens(
    style = AppUiStyle.TACTICAL_CARBON,
    cardCorner = 12.dp,
    controlCorner = 10.dp,
    overlayCorner = 16.dp,
    borderWidth = 1.dp,
    glassSheen = false,
    cyberGrid = false,
    overlayAlpha = 0.98f,
)

private val RetroCyberTokens = RedLineUiTokens(
    style = AppUiStyle.RETRO_CYBER,
    cardCorner = 8.dp,
    controlCorner = 6.dp,
    overlayCorner = 12.dp,
    borderWidth = 1.25.dp,
    glassSheen = false,
    cyberGrid = true,
    overlayAlpha = 0.96f,
)

private fun tokensFor(style: AppUiStyle): RedLineUiTokens = when (style) {
    AppUiStyle.LIQUID_GLASS -> LiquidGlassTokens
    AppUiStyle.TACTICAL_CARBON -> TacticalCarbonTokens
    AppUiStyle.RETRO_CYBER -> RetroCyberTokens
}

@Composable
fun RedLineTheme(
    isDaylight: Boolean = false,
    brandAccent: BrandAccent = BrandAccent.REDLINE,
    uiStyle: AppUiStyle = AppUiStyle.LIQUID_GLASS,
    content: @Composable () -> Unit,
) {
    val accentColor = Color(brandAccent.hex)
    val base = when (uiStyle) {
        AppUiStyle.LIQUID_GLASS -> if (isDaylight) LiquidGlassDaylight else LiquidGlassDark
        AppUiStyle.TACTICAL_CARBON -> if (isDaylight) TacticalCarbonDaylight else TacticalCarbonDark
        AppUiStyle.RETRO_CYBER -> if (isDaylight) RetroCyberDaylight else RetroCyberDark
    }
    val target = remember(base, accentColor) { base.copy(accent = accentColor) }
    val animSpec = remember { tween<Color>(durationMillis = 280, easing = FastOutSlowInEasing) }

    val bgCockpit by animateColorAsState(target.bgCockpit, animSpec, label = "themeBgCockpit")
    val bgPanel by animateColorAsState(target.bgPanel, animSpec, label = "themeBgPanel")
    val surfaceCard by animateColorAsState(target.surfaceCard, animSpec, label = "themeSurfaceCard")
    val surfaceElevated by animateColorAsState(target.surfaceElevated, animSpec, label = "themeSurfaceElev")
    val borderHairline by animateColorAsState(target.borderHairline, animSpec, label = "themeBorder")
    val textPrimary by animateColorAsState(target.textPrimary, animSpec, label = "themeTextPrimary")
    val textSecondary by animateColorAsState(target.textSecondary, animSpec, label = "themeTextSecondary")
    val accent by animateColorAsState(target.accent, animSpec, label = "themeAccent")
    val secondaryGlow by animateColorAsState(target.secondaryGlow, animSpec, label = "themeSecondary")

    val palette = remember(
        target,
        bgCockpit,
        bgPanel,
        surfaceCard,
        surfaceElevated,
        borderHairline,
        textPrimary,
        textSecondary,
        accent,
        secondaryGlow,
    ) {
        target.copy(
            bgCockpit = bgCockpit,
            bgPanel = bgPanel,
            surfaceCard = surfaceCard,
            surfaceElevated = surfaceElevated,
            borderHairline = borderHairline,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            accent = accent,
            secondaryGlow = secondaryGlow,
        )
    }
    val tokens = tokensFor(uiStyle)
    val brushes = remember(uiStyle, palette) { buildBrushes(uiStyle, palette) }
    val shapes = remember(tokens) {
        Shapes(
            small = RoundedCornerShape(tokens.controlCorner),
            medium = RoundedCornerShape(tokens.cardCorner),
            large = RoundedCornerShape(tokens.overlayCorner),
        )
    }
    val scheme = remember(isDaylight, accent, secondaryGlow, bgCockpit, surfaceCard, textPrimary) {
        if (isDaylight) {
            lightColorScheme(
                primary = accent,
                secondary = secondaryGlow,
                background = bgCockpit,
                surface = surfaceCard,
                onPrimary = Color.White,
                onBackground = textPrimary,
                onSurface = textPrimary,
            )
        } else {
            darkColorScheme(
                primary = accent,
                secondary = secondaryGlow,
                background = bgCockpit,
                surface = surfaceCard,
                onPrimary = Color.White,
                onBackground = textPrimary,
                onSurface = textPrimary,
            )
        }
    }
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
