package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val PulseDeckDarkScheme = darkColorScheme(
    primary = DeckACyan,
    onPrimary = ConsoleBackground,
    primaryContainer = DeckACyanDim,
    onPrimaryContainer = TextPrimary,
    secondary = DeckBAmber,
    onSecondary = ConsoleBackground,
    secondaryContainer = DeckBAmberDim,
    onSecondaryContainer = TextPrimary,
    tertiary = SyncLime,
    onTertiary = ConsoleBackground,
    tertiaryContainer = SyncLimeDim,
    onTertiaryContainer = TextPrimary,
    background = ConsoleBackground,
    onBackground = TextPrimary,
    surface = ConsoleSurface,
    onSurface = TextPrimary,
    surfaceVariant = ConsoleSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    outline = ConsoleBorderStrong,
    outlineVariant = ConsoleBorder,
    error = CueCrimson,
    onError = TextPrimary,
)

private val PulseDeckShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp),
)

@Composable
fun PulseDeckTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PulseDeckDarkScheme,
        typography = AppTypography,
        shapes = PulseDeckShapes,
        content = content,
    )
}
