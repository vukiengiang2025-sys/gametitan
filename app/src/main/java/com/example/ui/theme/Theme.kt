package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TitanDarkColorScheme = darkColorScheme(
    primary = AmberPrimary,
    onPrimary = OnAmber,
    primaryContainer = AmberContainer,
    onPrimaryContainer = AmberPrimary,
    secondary = CyanSecondary,
    onSecondary = OnCyan,
    secondaryContainer = CyanContainer,
    onSecondaryContainer = CyanSecondary,
    tertiary = PlasmaPurple,
    onTertiary = TextPrimary,
    tertiaryContainer = PlasmaContainer,
    onTertiaryContainer = PlasmaPurple,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = SteelSurface,
    onSurface = TextPrimary,
    surfaceVariant = SteelSurfaceHigh,
    onSurfaceVariant = TextSecondary,
    outline = SteelBorder,
    error = CriticalRed,
    onError = TextPrimary,
    errorContainer = CriticalContainer,
    onErrorContainer = CriticalRed
)

val TitanShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

@Composable
fun TitanLastPilotTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = TitanDarkColorScheme,
        typography = TitanTypography,
        shapes = TitanShapes,
        content = content
    )
}
