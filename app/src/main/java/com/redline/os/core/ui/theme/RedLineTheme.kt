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
import androidx.compose.runtime.getValue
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
    val danger: Color
)

/**
 * Dynamic shape, translucency & specular glass tokens driven by the rider's selected AppUiStyle.
 */
data class RedLineUiTokens(
    val style: AppUiStyle,
    val cardCorner: Dp,
    val controlCorner: Dp,
    val overlayCorner: Dp,
    val borderWidth: Dp,
    val glassSheen: Boolean,
    val cyberGrid: Boolean,
    val overlayAlpha: Float
) {
    val isGlass: Boolean get() = style == AppUiStyle.LIQUID_GLASS

    /** Luminous directional rim stroke — Apple Liquid Glass white specular top-left fading into cool cyan/accent. */
    fun cardBorderBrush(colors: RedLineColors): Brush = when (style) {
        AppUiStyle.LIQUID_GLASS -> Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.62f),
                colors.borderHairline.copy(alpha = 0.28f),
                colors.secondaryGlow.copy(alpha = 0.34f),
                Color.White.copy(alpha = 0.20f)
            )
        )
        AppUiStyle.RETRO_CYBER -> Brush.linearGradient(
            listOf(
                Color(0xFF00F0FF).copy(alpha = 0.58f),
                Color(0xFFFF2BD6).copy(alpha = 0.45f)
            )
        )
        AppUiStyle.TACTICAL_CARBON -> Brush.linearGradient(
            listOf(colors.borderHairline, colors.borderHairline)
        )
    }

    /** Translucent frosted vertical specular fill for cards/panels (glossy highlight along top edge). */
    fun glassCardBrush(colors: RedLineColors): Brush = when (style) {
        AppUiStyle.LIQUID_GLASS -> Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.22f),
                colors.surfaceCard,
                colors.surfaceCard.copy(alpha = (colors.surfaceCard.alpha * 0.72f).coerceAtLeast(0.18f))
            )
        )
        AppUiStyle.RETRO_CYBER -> Brush.verticalGradient(
            colors = listOf(colors.surfaceCard.copy(alpha = 0.96f), colors.bgPanel.copy(alpha = 0.96f))
        )
        AppUiStyle.TACTICAL_CARBON -> Brush.verticalGradient(
            colors = listOf(colors.surfaceCard, colors.surfaceCard)
        )
    }

    /** Translucent glossy fill for interactive glass pills, buttons & toggles. */
    fun glassControlBrush(colors: RedLineColors, highlighted: Boolean = false): Brush = when (style) {
        AppUiStyle.LIQUID_GLASS -> if (highlighted) {
            Brush.verticalGradient(
                colors = listOf(
                    colors.accent.copy(alpha = 0.38f),
                    colors.accent.copy(alpha = 0.18f)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.20f),
                    colors.surfaceElevated,
                    Color.White.copy(alpha = 0.06f)
                )
            )
        }
        else -> {
            val base = if (highlighted) colors.accent.copy(alpha = 0.18f) else colors.surfaceElevated
            Brush.verticalGradient(listOf(base, base))
        }
    }

    /** Luminous top-edge inner reflection bar for Apple Liquid Glass sheets & taskbar. */
    fun glassTopRimBrush(): Brush = Brush.horizontalGradient(
        colors = listOf(
            Color.Transparent,
            Color.White.copy(alpha = 0.65f),
            Color.White.copy(alpha = 0.25f),
            Color.White.copy(alpha = 0.50f),
            Color.Transparent
        )
    )

    /** Rich layered atmospheric backdrop behind glass sheets so translucency visibly glows with depth. */
    fun ambientBackdropBrush(colors: RedLineColors): Brush = when (style) {
        AppUiStyle.LIQUID_GLASS -> Brush.linearGradient(
            colors = listOf(
                colors.secondaryGlow.copy(alpha = 0.28f),
                colors.bgCockpit,
                Color(0xFF4C1D95).copy(alpha = 0.22f),
                colors.accent.copy(alpha = 0.18f)
            )
        )
        AppUiStyle.RETRO_CYBER -> Brush.verticalGradient(
            colors = listOf(colors.bgCockpit, Color(0xFF140833))
        )
        AppUiStyle.TACTICAL_CARBON -> Brush.verticalGradient(
            colors = listOf(colors.bgCockpit, colors.bgCockpit)
        )
    }
}

// True Apple Liquid Glass Dark: translucent crystal surfaces + bright white specular rims
private val LiquidGlassDark = RedLineColors(
    bgVoid = Color(0xFF040710),
    bgCockpit = Color(0xFF070C18),
    bgPanel = Color(0x5413203A),          // ~33% translucent frosted glass
    surfaceCard = Color(0x471B2C4D),      // ~28% crystal glass card
    surfaceElevated = Color(0x5C334B72),  // ~36% raised glass pill
    borderHairline = Color(0x70FFFFFF),   // bright crisp white glass edge
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFFCBD5E1),
    accent = Color(0xFFFF2A2A),
    secondaryGlow = Color(0xFF38BDF8),
    success = Color(0xFF34D399),
    warning = Color(0xFFFBBF24),
    danger = Color(0xFFFB7185)
)

// True Apple Liquid Glass Daylight: airy crystal white frost over soft sky gradient
private val LiquidGlassDaylight = RedLineColors(
    bgVoid = Color(0xFF000000),
    bgCockpit = Color(0xFFDCE8F7),
    bgPanel = Color(0x73FFFFFF),          // ~45% translucent white glass
    surfaceCard = Color(0x66FFFFFF),      // ~40% frosted white glass
    surfaceElevated = Color(0x8FFFFFFF),  // ~56% raised glossy pill
    borderHairline = Color(0xCCFFFFFF),   // glossy white specular border
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF334155),
    accent = Color(0xFFDC2626),
    secondaryGlow = Color(0xFF0EA5E9),
    success = Color(0xFF059669),
    warning = Color(0xFFD97706),
    danger = Color(0xFFE11D48)
)

private val TacticalCarbonDark = RedLineColors(
    bgVoid = Color(0xFF000000),
    bgCockpit = Color(0xFF070709),
    bgPanel = Color(0xFF0C0C10),
    surfaceCard = Color(0xFF121217),
    surfaceElevated = Color(0xFF1A1A22),
    borderHairline = Color(0xFF26262F),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFF9CA3AF),
    accent = Color(0xFFFF2A2A),
    secondaryGlow = Color(0xFF6B7280),
    success = Color(0xFF22C55E),
    warning = Color(0xFFF59E0B),
    danger = Color(0xFFEF4444)
)

private val TacticalCarbonDaylight = RedLineColors(
    bgVoid = Color(0xFF000000),
    bgCockpit = Color(0xFFF4F4F6),
    bgPanel = Color(0xFFEAEAEF),
    surfaceCard = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFE4E4EA),
    borderHairline = Color(0xFFD1D5DB),
    textPrimary = Color(0xFF09090B),
    textSecondary = Color(0xFF52525B),
    accent = Color(0xFFDC2626),
    secondaryGlow = Color(0xFF52525B),
    success = Color(0xFF16A34A),
    warning = Color(0xFFD97706),
    danger = Color(0xFFDC2626)
)

private val RetroCyberDark = RedLineColors(
    bgVoid = Color(0xFF04020B),
    bgCockpit = Color(0xFF080414),
    bgPanel = Color(0xFF0E0822),
    surfaceCard = Color(0xFF150D30),
    surfaceElevated = Color(0xFF211446),
    borderHairline = Color(0x6600F0FF),
    textPrimary = Color(0xFFF5F3FF),
    textSecondary = Color(0xFFA799D6),
    accent = Color(0xFFFF2BD6),
    secondaryGlow = Color(0xFF00F0FF),
    success = Color(0xFF00FFA3),
    warning = Color(0xFFFFC400),
    danger = Color(0xFFFF2E63)
)

private val RetroCyberDaylight = RedLineColors(
    bgVoid = Color(0xFF04020B),
    bgCockpit = Color(0xFFF2EEFF),
    bgPanel = Color(0xFFE8E0FF),
    surfaceCard = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFE2D7FF),
    borderHairline = Color(0x807C3AED),
    textPrimary = Color(0xFF1E1042),
    textSecondary = Color(0xFF5B4A8A),
    accent = Color(0xFFD946EF),
    secondaryGlow = Color(0xFF06B6D4),
    success = Color(0xFF059669),
    warning = Color(0xFFD97706),
    danger = Color(0xFFE11D48)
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
        overlayAlpha = 0.72f
    )
}

private val RedLineTypography = Typography(
    displayLarge = TextStyle(fontSize = 48.sp, fontWeight = FontWeight.Black, fontFeatureSettings = "tnum"),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold),
    bodyMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum")
)

private fun tokensFor(style: AppUiStyle): RedLineUiTokens = when (style) {
    AppUiStyle.LIQUID_GLASS -> RedLineUiTokens(
        style = style,
        cardCorner = 20.dp,
        controlCorner = 16.dp,
        overlayCorner = 24.dp,
        borderWidth = 1.25.dp,
        glassSheen = true,
        cyberGrid = false,
        overlayAlpha = 0.72f
    )
    AppUiStyle.TACTICAL_CARBON -> RedLineUiTokens(
        style = style,
        cardCorner = 12.dp,
        controlCorner = 10.dp,
        overlayCorner = 16.dp,
        borderWidth = 1.dp,
        glassSheen = false,
        cyberGrid = false,
        overlayAlpha = 0.98f
    )
    AppUiStyle.RETRO_CYBER -> RedLineUiTokens(
        style = style,
        cardCorner = 8.dp,
        controlCorner = 6.dp,
        overlayCorner = 12.dp,
        borderWidth = 1.25.dp,
        glassSheen = false,
        cyberGrid = true,
        overlayAlpha = 0.96f
    )
}

@Composable
fun RedLineTheme(
    isDaylight: Boolean = false,
    brandAccent: BrandAccent = BrandAccent.REDLINE,
    uiStyle: AppUiStyle = AppUiStyle.LIQUID_GLASS,
    content: @Composable () -> Unit
) {
    val accentColor = Color(brandAccent.hex)
    val base = when (uiStyle) {
        AppUiStyle.LIQUID_GLASS -> if (isDaylight) LiquidGlassDaylight else LiquidGlassDark
        AppUiStyle.TACTICAL_CARBON -> if (isDaylight) TacticalCarbonDaylight else TacticalCarbonDark
        AppUiStyle.RETRO_CYBER -> if (isDaylight) RetroCyberDaylight else RetroCyberDark
    }
    val target = base.copy(accent = accentColor)
    val animSpec = tween<Color>(durationMillis = 320, easing = FastOutSlowInEasing)

    val bgCockpit by animateColorAsState(target.bgCockpit, animSpec, label = "themeBgCockpit")
    val bgPanel by animateColorAsState(target.bgPanel, animSpec, label = "themeBgPanel")
    val surfaceCard by animateColorAsState(target.surfaceCard, animSpec, label = "themeSurfaceCard")
    val surfaceElevated by animateColorAsState(target.surfaceElevated, animSpec, label = "themeSurfaceElev")
    val borderHairline by animateColorAsState(target.borderHairline, animSpec, label = "themeBorder")
    val textPrimary by animateColorAsState(target.textPrimary, animSpec, label = "themeTextPrimary")
    val textSecondary by animateColorAsState(target.textSecondary, animSpec, label = "themeTextSecondary")
    val accent by animateColorAsState(target.accent, animSpec, label = "themeAccent")
    val secondaryGlow by animateColorAsState(target.secondaryGlow, animSpec, label = "themeSecondary")

    val palette = target.copy(
        bgCockpit = bgCockpit,
        bgPanel = bgPanel,
        surfaceCard = surfaceCard,
        surfaceElevated = surfaceElevated,
        borderHairline = borderHairline,
        textPrimary = textPrimary,
        textSecondary = textSecondary,
        accent = accent,
        secondaryGlow = secondaryGlow
    )
    val tokens = tokensFor(uiStyle)
    val shapes = Shapes(
        small = RoundedCornerShape(tokens.controlCorner),
        medium = RoundedCornerShape(tokens.cardCorner),
        large = RoundedCornerShape(tokens.overlayCorner)
    )
    val scheme = if (isDaylight) {
        lightColorScheme(
            primary = accent,
            secondary = secondaryGlow,
            background = bgCockpit,
            surface = surfaceCard,
            onPrimary = Color.White,
            onBackground = textPrimary,
            onSurface = textPrimary
        )
    } else {
        darkColorScheme(
            primary = accent,
            secondary = secondaryGlow,
            background = bgCockpit,
            surface = surfaceCard,
            onPrimary = Color.White,
            onBackground = textPrimary,
            onSurface = textPrimary
        )
    }
    CompositionLocalProvider(
        LocalRedLineColors provides palette,
        LocalRedLineUiTokens provides tokens
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = RedLineTypography,
            shapes = shapes,
            content = content
        )
    }
}
