package com.redline.os.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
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
    val success: Color,
    val warning: Color,
    val danger: Color
)

private val DarkBase = RedLineColors(
    bgVoid = Color(0xFF000000),
    bgCockpit = Color(0xFF070709),
    bgPanel = Color(0xFF0C0C10),
    surfaceCard = Color(0xFF121217),
    surfaceElevated = Color(0xFF1A1A22),
    borderHairline = Color(0xFF26262F),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFF9CA3AF),
    accent = Color(0xFFFF2A2A),
    success = Color(0xFF22C55E),
    warning = Color(0xFFF59E0B),
    danger = Color(0xFFEF4444)
)

private val DaylightBase = RedLineColors(
    bgVoid = Color(0xFF000000),
    bgCockpit = Color(0xFFF4F4F6),
    bgPanel = Color(0xFFEAEAEF),
    surfaceCard = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFE4E4EA),
    borderHairline = Color(0xFFD1D5DB),
    textPrimary = Color(0xFF09090B),
    textSecondary = Color(0xFF52525B),
    accent = Color(0xFFDC2626),
    success = Color(0xFF16A34A),
    warning = Color(0xFFD97706),
    danger = Color(0xFFDC2626)
)

val LocalRedLineColors = staticCompositionLocalOf { DarkBase }

private val RedLineTypography = Typography(
    displayLarge = TextStyle(fontSize = 48.sp, fontWeight = FontWeight.Black, fontFeatureSettings = "tnum"),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold),
    bodyMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum")
)

@Composable
fun RedLineTheme(
    isDaylight: Boolean = false,
    brandAccent: BrandAccent = BrandAccent.REDLINE,
    content: @Composable () -> Unit
) {
    val accentColor = Color(brandAccent.hex)
    val palette = (if (isDaylight) DaylightBase else DarkBase).copy(accent = accentColor)
    val scheme = if (isDaylight) {
        lightColorScheme(
            primary = accentColor,
            background = palette.bgCockpit,
            surface = palette.surfaceCard,
            onPrimary = Color.White,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary
        )
    } else {
        darkColorScheme(
            primary = accentColor,
            background = palette.bgCockpit,
            surface = palette.surfaceCard,
            onPrimary = Color.White,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary
        )
    }
    CompositionLocalProvider(LocalRedLineColors provides palette) {
        MaterialTheme(colorScheme = scheme, typography = RedLineTypography, content = content)
    }
}
