package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun ApexVelocityTheme(
    accentColor: Color = CyberCyan,
    secondaryColor: Color = CyberMagenta,
    content: @Composable () -> Unit
) {
    val scheme = darkColorScheme(
        primary = accentColor,
        secondary = secondaryColor,
        tertiary = SolarGold,
        background = VoidBlack,
        surface = PanelDark,
        surfaceVariant = PanelElevated,
        onPrimary = VoidBlack,
        onSecondary = TextPrimary,
        onBackground = TextPrimary,
        onSurface = TextPrimary,
        onSurfaceVariant = TextSecondary,
        error = DangerRed
    )

    MaterialTheme(
        colorScheme = scheme,
        typography = Typography,
        content = content
    )
}
