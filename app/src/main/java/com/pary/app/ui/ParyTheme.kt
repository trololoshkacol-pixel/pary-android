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
val AccentHex = listOf(0xFFE19CB1, 0xFFF0BE96, 0xFFC8A7D8, 0xFF9FC5BE, 0xFFD98F9F)
val AccentNames = listOf("Роза", "Персик", "Лаванда", "Шалфей", "Малина")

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
        cardAlt = Color(0xFF3B3235),
        accentSoft = Color(0x33E19CB1),
        isLight = false,
        heroEnd = Color(0xFF2E2528),
        animationsEnabled = true,
    )
}

private val ParyTypography = Typography(
    displayLarge = TextStyle(fontSize = 36.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.1).sp, lineHeight = 42.sp),
    displayMedium = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp, lineHeight = 38.sp),
    displaySmall = TextStyle(fontSize = 29.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.7).sp, lineHeight = 35.sp),
    headlineLarge = TextStyle(fontSize = 27.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.65).sp, lineHeight = 33.sp),
    headlineMedium = TextStyle(fontSize = 23.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.45).sp, lineHeight = 29.sp),
    headlineSmall = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp, lineHeight = 26.sp),
    titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.15).sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold),
    titleSmall = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.1.sp),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.25.sp),
)

private val ParyShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(20.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun ParyTheme(theme: String, accentIndex: Int, animationsEnabled: Boolean = true, content: @Composable () -> Unit) {
    val isLight = theme == "light"
    val amoled = theme == "amoled"
    val accent = Color(AccentHex[accentIndex.coerceIn(0, AccentHex.lastIndex)])
    val accentInk = accent.copy(red = accent.red * 0.52f, green = accent.green * 0.52f, blue = accent.blue * 0.52f)

    val scheme = if (isLight) {
        lightColorScheme(
            primary = accent,
            onPrimary = Color(0xFF2A1C21),
            primaryContainer = accent.copy(alpha = 0.18f),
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
            error = Color(0xFFC64255),
            onError = Color.White,
            errorContainer = Color(0xFFFBE1E5),
            onErrorContainer = Color(0xFF7A1F30),
        )
    } else {
        val background = if (amoled) Color(0xFF000000) else Color(0xFF1E1518)
        val surface = if (amoled) Color(0xFF120C0F) else Color(0xFF2E2528)
        val surfaceVariant = if (amoled) Color(0xFF1F171A) else Color(0xFF3B3235)
        darkColorScheme(
            primary = accent,
            onPrimary = Color(0xFF2A1C21),
            primaryContainer = accent.copy(alpha = 0.22f),
            onPrimaryContainer = Color(0xFFF3CBD9),
            secondary = Color(0xFFBBAAB1),
            onSecondary = Color(0xFF2A1C21),
            secondaryContainer = surfaceVariant,
            onSecondaryContainer = Color(0xFFF0E7EA),
            tertiary = accentInk,
            background = background,
            onBackground = Color(0xFFF0E7EA),
            surface = surface,
            onSurface = Color(0xFFF0E7EA),
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = Color(0xFFBBAAB1),
            outline = Color(0xFF55464C),
            outlineVariant = Color(0xFF40363A),
            error = Color(0xFFF2A3AC),
            onError = Color(0xFF2A1016),
            errorContainer = Color(0xFF4A232B),
            onErrorContainer = Color(0xFFFFDCE2),
        )
    }

    val extra = ExtraColors(
        success = if (isLight) Color(0xFF12805D) else Color(0xFF8CDCC4),
        warning = if (isLight) Color(0xFFA86A16) else Color(0xFFF2C07A),
        danger = if (isLight) Color(0xFFC64255) else Color(0xFFF2A3AC),
        cardAlt = scheme.surfaceVariant,
        accentSoft = accent.copy(alpha = if (isLight) 0.13f else 0.20f),
        isLight = isLight,
        heroEnd = scheme.surface,
        animationsEnabled = animationsEnabled,
    )

    CompositionLocalProvider(LocalExtra provides extra) {
        MaterialTheme(colorScheme = scheme, typography = ParyTypography, shapes = ParyShapes, content = content)
    }
}
