package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val C4C4DarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = ObsidianBg,
    primaryContainer = CyanGlowSurface,
    onPrimaryContainer = ElectricCyan,
    secondary = CobaltAccent,
    onSecondary = IceWhite,
    secondaryContainer = SlateCardElevated,
    onSecondaryContainer = IceWhite,
    tertiary = CatchUpEmerald,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = IceWhite,
    surface = MidnightSurface,
    onSurface = IceWhite,
    surfaceVariant = SlateCard,
    onSurfaceVariant = SilverText,
    surfaceContainerLow = MidnightSurface,
    surfaceContainer = SlateCard,
    surfaceContainerHigh = SlateCardElevated,
    outline = SlateBorder,
    outlineVariant = SlateBorder.copy(alpha = 0.55f),
    error = LiveCrimson,
    onError = IceWhite
)

val C4C4Shapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun C4C4TvTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = C4C4DarkColorScheme,
        typography = C4C4Typography,
        shapes = C4C4Shapes,
        content = content
    )
}
