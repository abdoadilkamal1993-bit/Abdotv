package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val AbdotvDarkColorScheme = darkColorScheme(
    primary = CrimsonPrimary,
    onPrimary = Color.White,
    primaryContainer = CrimsonContainer,
    onPrimaryContainer = OnCrimsonContainer,
    secondary = AmberGold,
    onSecondary = Color(0xFF1F1600),
    secondaryContainer = AmberGoldContainer,
    onSecondaryContainer = OnAmberGoldContainer,
    tertiary = CyanAccent,
    onTertiary = Color(0xFF002026),
    tertiaryContainer = CyanContainer,
    onTertiaryContainer = Color(0xFFB3F7FF),
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    outline = ObsidianBorder,
    outlineVariant = Color(0xFF1E2636),
    error = ErrorRed,
    onError = Color.White,
)

val AbdotvShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun AbdotvTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = AbdotvDarkColorScheme,
        typography = Typography,
        shapes = AbdotvShapes,
        content = content,
    )
}
