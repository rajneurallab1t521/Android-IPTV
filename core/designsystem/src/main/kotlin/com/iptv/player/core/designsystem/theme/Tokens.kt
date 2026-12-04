package com.iptv.player.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object OttColors {
    // Dark-first OTT surfaces (deep charcoal, not pure black)
    val CharcoalBackground = Color(0xFF0E1117)
    val CharcoalSurface = Color(0xFF161B22)
    val CharcoalSurfaceElevated = Color(0xFF1F2630)
    val CharcoalOutline = Color(0xFF2E3744)

    // Accent
    val AccentTeal = Color(0xFF00D4AA)
    val OnAccentTeal = Color(0xFF00241C)
    val AccentTealContainer = Color(0xFF004D3E)
    val OnAccentTealContainer = Color(0xFFA6F7E2)

    // Text
    val TextPrimaryDark = Color(0xFFF0F4F8)
    val TextSecondaryDark = Color(0xFFA0AEC0)

    // Light surfaces
    val LightBackground = Color(0xFFF6F8FA)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceVariant = Color(0xFFE9EEF4)
    val LightOutline = Color(0xFFD0D7DE)
    val LightPrimary = Color(0xFF008B72)
    val TextPrimaryLight = Color(0xFF111827)
    val TextSecondaryLight = Color(0xFF4B5563)

    // Semantic
    val ErrorRed = Color(0xFFEF5350)
    val WarningAmber = Color(0xFFFFB74D)
    val SuccessGreen = Color(0xFF4CAF50)
}

object OttSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 32.dp
}

object OttRadius {
    val card = 12.dp
    val chip = 8.dp
    val sheet = 20.dp
}
