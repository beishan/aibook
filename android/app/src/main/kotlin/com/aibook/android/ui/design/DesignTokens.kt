package com.aibook.android.ui.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

internal val LocalColdWhiteTheme = staticCompositionLocalOf { false }

@Composable
@ReadOnlyComposable
internal fun themeColor(warm: Long, cold: Long): Color =
    Color(if (LocalColdWhiteTheme.current) cold else warm)

object DesignTokens {
    val AppBackground: Color
        @Composable @ReadOnlyComposable get() = themeColor(0xFFFFF9F2, 0xFFF5F8FC)
    val CardBackground: Color
        @Composable @ReadOnlyComposable get() = themeColor(0xFFFFFDF9, 0xFFFFFFFF)
    val WarmCard: Color
        @Composable @ReadOnlyComposable get() = themeColor(0xFFF7EFE6, 0xFFEBF1F9)
    val Accent: Color
        @Composable @ReadOnlyComposable get() = themeColor(0xFF9B5E24, 0xFF265DA8)
    val AccentDark: Color
        @Composable @ReadOnlyComposable get() = themeColor(0xFF784415, 0xFF1A437F)
    val AccentContainer: Color
        @Composable @ReadOnlyComposable get() = themeColor(0xFFEED9C1, 0xFFD9E7FC)
    val TextPrimary: Color
        @Composable @ReadOnlyComposable get() = themeColor(0xFF2B2118, 0xFF172538)
    val SoftText: Color
        @Composable @ReadOnlyComposable get() = themeColor(0xFF8A7A6A, 0xFF52647B)
    val Hairline: Color
        @Composable @ReadOnlyComposable get() = themeColor(0xFFEEE3D7, 0xFFD8E2EF)
    val Success = Color(0xFF4E8A52)
    val Warning = Color(0xFFC7872D)
    val Danger = Color(0xFFC94A45)
    val OpdsGreen = Success

    val Space4 = 4.dp
    val Space8 = 8.dp
    val Space12 = 12.dp
    val Space16 = 16.dp
    val Space24 = 24.dp
    val Space32 = 32.dp
    val PagePadding = Space16

    val RadiusSmall = 8.dp
    val RadiusMedium = 12.dp
    val CardRadius = 16.dp
    val RadiusLarge = 24.dp
    val SoftShadow = 1.dp
    val FloatingShadow = 3.dp
    val BottomNavigationHeight = 72.dp

    val WarmGradient: Brush
        @Composable get() = Brush.horizontalGradient(
            colors = listOf(CardBackground, AccentContainer.copy(alpha = 0.72f))
        )
}
