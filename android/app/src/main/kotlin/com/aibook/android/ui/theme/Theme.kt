package com.aibook.android.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import com.aibook.android.core.model.AccentColor
import com.aibook.android.core.model.AppThemeMode
import com.aibook.android.ui.design.DesignTokens
import com.aibook.android.ui.design.LocalColdWhiteTheme

@Composable
private fun lightColors(accent: AccentColor) = lightColorScheme(
    primary = if (accent == AccentColor.ORANGE) DesignTokens.Accent else Color(accent.colorValue),
    onPrimary = Color.White,
    primaryContainer = DesignTokens.AccentContainer,
    onPrimaryContainer = DesignTokens.TextPrimary,
    secondary = Color(0xFF8A6F55),
    tertiary = DesignTokens.Success,
    background = DesignTokens.AppBackground,
    onBackground = DesignTokens.TextPrimary,
    surface = DesignTokens.CardBackground,
    onSurface = DesignTokens.TextPrimary,
    surfaceVariant = DesignTokens.WarmCard,
    onSurfaceVariant = DesignTokens.SoftText,
    surfaceContainerHighest = DesignTokens.WarmCard,
    outline = DesignTokens.Hairline
)

@Composable
private fun coldWhiteColors() = lightColorScheme(
    primary = DesignTokens.Accent,
    onPrimary = Color.White,
    primaryContainer = DesignTokens.AccentContainer,
    onPrimaryContainer = Color(0xFF22598E),
    secondary = DesignTokens.SoftText,
    secondaryContainer = Color(0xFFE8EAED),
    onSecondaryContainer = DesignTokens.TextPrimary,
    tertiary = Color(0xFF287477),
    tertiaryContainer = Color(0xFFD1EEF0),
    onTertiaryContainer = Color(0xFF103638),
    background = DesignTokens.AppBackground,
    onBackground = DesignTokens.TextPrimary,
    surface = DesignTokens.CardBackground,
    onSurface = DesignTokens.TextPrimary,
    surfaceVariant = DesignTokens.WarmCard,
    onSurfaceVariant = DesignTokens.SoftText,
    surfaceTint = DesignTokens.Accent,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF7F7F8),
    surfaceContainer = Color(0xFFF1F2F4),
    surfaceContainerHigh = Color(0xFFEAEBEE),
    surfaceContainerHighest = Color(0xFFE3E5E9),
    outline = Color(0xFF6F737B),
    outlineVariant = DesignTokens.Hairline
)

private fun darkColors(accent: AccentColor) = darkColorScheme(
    primary = Color(accent.colorValue),
    onPrimary = Color.White,
    secondary = Color(0xFFD5C4B2),
    tertiary = Color(0xFFA9C388),
    background = Color(0xFF11140F),
    onBackground = Color(0xFFF3EFE9),
    surface = Color(0xFF171A15),
    onSurface = Color(0xFFF3EFE9),
    surfaceVariant = Color(0xFF23271F),
    onSurfaceVariant = Color(0xFFC8C1B8),
    surfaceContainerHighest = Color(0xFF252920),
    outline = Color(0xFF5F6558)
)

private val AppTypography = Typography(
    displayLarge = TextStyle(fontSize = 32.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif),
    displayMedium = TextStyle(fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif),
    displaySmall = TextStyle(fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif),
    headlineLarge = TextStyle(fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif),
    headlineMedium = TextStyle(fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Serif),
    headlineSmall = TextStyle(fontSize = 18.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Serif),
    titleLarge = TextStyle(fontSize = 18.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium)
)

private val ColdWhiteTypography = AppTypography.copy(
    displayLarge = AppTypography.displayLarge.copy(fontFamily = FontFamily.SansSerif),
    displayMedium = AppTypography.displayMedium.copy(fontFamily = FontFamily.SansSerif),
    displaySmall = AppTypography.displaySmall.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold),
    headlineLarge = AppTypography.headlineLarge.copy(fontFamily = FontFamily.SansSerif),
    headlineMedium = AppTypography.headlineMedium.copy(fontFamily = FontFamily.SansSerif),
    headlineSmall = AppTypography.headlineSmall.copy(fontFamily = FontFamily.SansSerif)
)

@Composable
fun AiBookTheme(
    appThemeMode: AppThemeMode = AppThemeMode.SYSTEM,
    accentColor: AccentColor = AccentColor.ORANGE,
    content: @Composable () -> Unit
) {
    val darkTheme = when (appThemeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT, AppThemeMode.COLD_WHITE -> false
        AppThemeMode.DARK -> true
    }

    val coldWhite = appThemeMode == AppThemeMode.COLD_WHITE
    CompositionLocalProvider(LocalColdWhiteTheme provides coldWhite) {
        MaterialTheme(
            colorScheme = when {
                coldWhite -> coldWhiteColors()
                darkTheme -> darkColors(accentColor)
                else -> lightColors(accentColor)
            },
            typography = if (coldWhite) ColdWhiteTypography else AppTypography,
            content = content
        )
    }
}
