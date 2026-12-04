package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorContainerCyan = androidx.compose.ui.graphics.Color(0xFF0A2E44)
private val ColorContainerViolet = androidx.compose.ui.graphics.Color(0xFF23184A)

private val AetherDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = ObsidianBlack,
    primaryContainer = ColorContainerCyan,
    onPrimaryContainer = TextPrimary,
    secondary = SovereignViolet,
    onSecondary = TextPrimary,
    secondaryContainer = ColorContainerViolet,
    onSecondaryContainer = TextPrimary,
    tertiary = EmeraldVerified,
    onTertiary = ObsidianBlack,
    background = ObsidianBlack,
    onBackground = TextPrimary,
    surface = MidnightNavy,
    onSurface = TextPrimary,
    surfaceVariant = DeepSlate,
    onSurfaceVariant = TextSecondary,
    surfaceContainer = DeepSlate,
    surfaceContainerHigh = ElevatedSurface,
    outline = BorderGlow,
    outlineVariant = BorderGlow.copy(alpha = 0.5f),
    error = CrimsonAlert,
    onError = ObsidianBlack
)

val AetherShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AetherTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AetherDarkColorScheme,
        typography = AetherTypography,
        shapes = AetherShapes,
        content = content
    )
}
