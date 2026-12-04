package com.iptv.player.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val DarkColorScheme = darkColorScheme(
    primary = OttColors.AccentTeal,
    onPrimary = OttColors.OnAccentTeal,
    primaryContainer = OttColors.AccentTealContainer,
    onPrimaryContainer = OttColors.OnAccentTealContainer,
    background = OttColors.CharcoalBackground,
    onBackground = OttColors.TextPrimaryDark,
    surface = OttColors.CharcoalSurface,
    onSurface = OttColors.TextPrimaryDark,
    surfaceVariant = OttColors.CharcoalSurfaceElevated,
    onSurfaceVariant = OttColors.TextSecondaryDark,
    outline = OttColors.CharcoalOutline,
    error = OttColors.ErrorRed,
)

private val LightColorScheme = lightColorScheme(
    primary = OttColors.LightPrimary,
    onPrimary = OttColors.LightSurface,
    background = OttColors.LightBackground,
    onBackground = OttColors.TextPrimaryLight,
    surface = OttColors.LightSurface,
    onSurface = OttColors.TextPrimaryLight,
    surfaceVariant = OttColors.LightSurfaceVariant,
    onSurfaceVariant = OttColors.TextSecondaryLight,
    outline = OttColors.LightOutline,
    error = OttColors.ErrorRed,
)

private val OttTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 24.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Medium,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
    ),
)

@Composable
fun IptvPlayerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = OttTypography,
        content = content,
    )
}
