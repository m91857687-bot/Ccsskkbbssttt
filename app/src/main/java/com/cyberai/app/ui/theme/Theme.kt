package com.cyberai.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cyberai.app.model.AppThemeMode

@Immutable
data class CyberExtendedColors(
    val backgroundDeep: Color,
    val surfaceElevated: Color,
    val surfaceHighlight: Color,
    val borderSubtle: Color,
    val textMuted: Color,
    val userBubble: Color,
    val userBubbleBorder: Color,
    val assistantBubble: Color,
    val codeBackground: Color,
    val codeHeaderBackground: Color,
    val codeText: Color,
    val inlineCodeBackground: Color,
    val accentGlow: Color,
    val dangerContainer: Color,
    val googleButtonBg: Color,
    val googleButtonFg: Color
)

val DefaultCyberExtendedColors = CyberExtendedColors(
    backgroundDeep = Color(0xFF070B14),
    surfaceElevated = Color(0xFF131B2E),
    surfaceHighlight = Color(0xFF1C2944),
    borderSubtle = Color(0xFF23304A),
    textMuted = Color(0xFF8EA0BC),
    userBubble = Color(0xFF103B34),
    userBubbleBorder = Color(0xFF1E5C50),
    assistantBubble = Color(0xFF111829),
    codeBackground = Color(0xFF050811),
    codeHeaderBackground = Color(0xFF0D1424),
    codeText = Color(0xFFD6E7FF),
    inlineCodeBackground = Color(0xFF1B2740),
    accentGlow = Color(0xFF35C6A5),
    dangerContainer = Color(0xFF3A1520),
    googleButtonBg = Color(0xFFFFFFFF),
    googleButtonFg = Color(0xFF1F2328)
)

val LightCyberExtendedColors = CyberExtendedColors(
    backgroundDeep = Color(0xFFF3F6FB),
    surfaceElevated = Color(0xFFFFFFFF),
    surfaceHighlight = Color(0xFFE6EEF8),
    borderSubtle = Color(0xFFD0DCEB),
    textMuted = Color(0xFF53647D),
    userBubble = Color(0xFFDDF5EE),
    userBubbleBorder = Color(0xFF8CD1BE),
    assistantBubble = Color(0xFFFFFFFF),
    codeBackground = Color(0xFF0F172A),
    codeHeaderBackground = Color(0xFF1E293B),
    codeText = Color(0xFFE2ECFF),
    inlineCodeBackground = Color(0xFFE2EBF6),
    accentGlow = Color(0xFF0E8A6E),
    dangerContainer = Color(0xFFFEE4E7),
    googleButtonBg = Color(0xFFFFFFFF),
    googleButtonFg = Color(0xFF1F2328)
)

val LocalCyberColors = staticCompositionLocalOf { DefaultCyberExtendedColors }

private val CyberDarkColorScheme = darkColorScheme(
    primary = Color(0xFF35C6A5),
    onPrimary = Color(0xFF05201A),
    primaryContainer = Color(0xFF123D36),
    onPrimaryContainer = Color(0xFFA7F3E0),
    secondary = Color(0xFF56B4E9),
    onSecondary = Color(0xFF061E2E),
    secondaryContainer = Color(0xFF16324A),
    onSecondaryContainer = Color(0xFFCDEAFF),
    background = Color(0xFF070B14),
    onBackground = Color(0xFFEAF0FA),
    surface = Color(0xFF0E1525),
    onSurface = Color(0xFFEAF0FA),
    surfaceVariant = Color(0xFF151F35),
    onSurfaceVariant = Color(0xFF9FB0CA),
    outline = Color(0xFF293856),
    outlineVariant = Color(0xFF1E2940),
    error = Color(0xFFFF7A85),
    onError = Color(0xFF3C0810),
    errorContainer = Color(0xFF3A1520),
    onErrorContainer = Color(0xFFFFDADF)
)

private val CyberLightColorScheme = lightColorScheme(
    primary = Color(0xFF0E8A6E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD2F4EA),
    onPrimaryContainer = Color(0xFF073B2E),
    secondary = Color(0xFF1677B5),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD8EEFC),
    onSecondaryContainer = Color(0xFF083554),
    background = Color(0xFFF3F6FB),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE9EFF7),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFC3D1E4),
    outlineVariant = Color(0xFFDCE5F2),
    error = Color(0xFFC6283B),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE4E7),
    onErrorContainer = Color(0xFF690E1C)
)

private val CyberTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 25.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

private val CyberShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun CyberAiTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (useDark) CyberDarkColorScheme else CyberLightColorScheme
    val extendedColors = if (useDark) DefaultCyberExtendedColors else LightCyberExtendedColors

    androidx.compose.runtime.CompositionLocalProvider(
        LocalCyberColors provides extendedColors
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CyberTypography,
            shapes = CyberShapes,
            content = content
        )
    }
}
