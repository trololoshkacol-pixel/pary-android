package com.pary.app.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Kept for compatibility with the existing appearance settings UI.
val AccentHex = listOf(0xFFF0A9C2, 0xFFFFC9A3, 0xFFD9B6EA, 0xFFB6D8CE, 0xFFEBA2B2)
val AccentNames = listOf("Роза", "Персик", "Лаванда", "Шалфей", "Малина")

internal const val LightSuccessArgb = 0xFF095E43
internal const val LightWarningArgb = 0xFF804300
internal const val LightDangerArgb = 0xFFA01F37
// Dark foregrounds for text/icons on light surfaces; the pastel swatches remain unchanged.
internal val LightAccentArgb = listOf(
    0xFF9A355B, // rose
    0xFF8A4B1D, // peach
    0xFF6D438E, // lavender
    0xFF2F6254, // sage
    0xFF8B3450, // raspberry
)

data class ExtraColors(
    val success: Color,
    val warning: Color,
    val danger: Color,
    val cardAlt: Color,
    val accentSoft: Color,
    val isLight: Boolean,
    val heroEnd: Color,
    val animationsEnabled: Boolean,
)

val LocalExtra = staticCompositionLocalOf {
    ExtraColors(
        success = Color(0xFF8CDCC4),
        warning = Color(0xFFF2C07A),
        danger = Color(0xFFF2A3AC),
        cardAlt = Color(0xFF43363B),
        accentSoft = Color(0x3DF0A9C2),
        isLight = false,
        heroEnd = Color(0xFF33282C),
        animationsEnabled = true,
    )
}

private val ParyTypography = Typography(
    displayLarge = TextStyle(fontSize = 38.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.2).sp, lineHeight = 44.sp),
    displayMedium = TextStyle(fontSize = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.9).sp, lineHeight = 40.sp),
    displaySmall = TextStyle(fontSize = 31.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp, lineHeight = 37.sp),
    headlineLarge = TextStyle(fontSize = 29.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.7).sp, lineHeight = 35.sp),
    headlineMedium = TextStyle(fontSize = 25.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp, lineHeight = 31.sp),
    headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp, lineHeight = 28.sp),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold),
    titleSmall = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.1.sp),
    labelSmall = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.25.sp),
)

private val ParyShapes = Shapes(
    extraSmall = RoundedCornerShape(14.dp),
    small = RoundedCornerShape(22.dp),
    medium = RoundedCornerShape(26.dp),
    large = RoundedCornerShape(30.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun ParyTheme(theme: String, accentIndex: Int, animationsEnabled: Boolean = true, content: @Composable () -> Unit) {
    val isLight = theme == "light"
    val amoled = theme == "amoled"
    val safeAccentIndex = accentIndex.coerceIn(0, AccentHex.lastIndex)
    val accent = Color(AccentHex[safeAccentIndex])
    val primary = if (isLight) Color(LightAccentArgb[safeAccentIndex]) else accent
    val accentInk = accent.copy(red = accent.red * 0.52f, green = accent.green * 0.52f, blue = accent.blue * 0.52f)

    val scheme = if (isLight) {
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = accent.copy(alpha = 0.24f),
            onPrimaryContainer = Color(0xFF5A3A47),
            secondary = Color(0xFF8A6F79),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFF0E4E9),
            onSecondaryContainer = Color(0xFF2A1C21),
            tertiary = Color(0xFF8A6F79),
            background = Color(0xFFF7F1F3),
            onBackground = Color(0xFF2A1C21),
            surface = Color(0xFFFDF8FA),
            onSurface = Color(0xFF2A1C21),
            surfaceVariant = Color(0xFFF0E4E9),
            onSurfaceVariant = Color(0xFF6E5A63),
            outline = Color(0xFFDAC8D0),
            outlineVariant = Color(0xFFEADDE2),
            error = Color(LightDangerArgb),
            onError = Color.White,
            errorContainer = Color(0xFFFBE1E5),
            onErrorContainer = Color(0xFF7A1F30),
        )
    } else {
        val background = if (amoled) Color(0xFF000000) else Color(0xFF1E1518)
        val surface = if (amoled) Color(0xFF160F12) else Color(0xFF33282C)
        val surfaceVariant = if (amoled) Color(0xFF241A1E) else Color(0xFF43363B)
        darkColorScheme(
            primary = primary,
            onPrimary = Color(0xFF2A1C21),
            primaryContainer = accent.copy(alpha = 0.30f),
            onPrimaryContainer = Color(0xFFFFE1EC),
            secondary = Color(0xFFCDBAC2),
            onSecondary = Color(0xFF2A1C21),
            secondaryContainer = surfaceVariant,
            onSecondaryContainer = Color(0xFFFFF6F9),
            tertiary = accentInk,
            background = background,
            onBackground = Color(0xFFFFF6F9),
            surface = surface,
            onSurface = Color(0xFFFFF6F9),
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = Color(0xFFCDBAC2),
            outline = Color(0xFF6B555E),
            outlineVariant = Color(0xFF523F46),
            error = Color(0xFFF2A3AC),
            onError = Color(0xFF2A1016),
            errorContainer = Color(0xFF4A232B),
            onErrorContainer = Color(0xFFFFDCE2),
        )
    }

    val extra = ExtraColors(
        success = if (isLight) Color(LightSuccessArgb) else Color(0xFF8CDCC4),
        warning = if (isLight) Color(LightWarningArgb) else Color(0xFFF2C07A),
        danger = if (isLight) Color(LightDangerArgb) else Color(0xFFF2A3AC),
        cardAlt = scheme.surfaceVariant,
        accentSoft = accent.copy(alpha = if (isLight) 0.16f else 0.24f),
        isLight = isLight,
        heroEnd = scheme.surface,
        animationsEnabled = animationsEnabled,
    )

    CompositionLocalProvider(LocalExtra provides extra) {
        MaterialTheme(colorScheme = scheme, typography = ParyTypography, shapes = ParyShapes, content = content)
    }
}
