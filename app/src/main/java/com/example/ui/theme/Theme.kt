package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val FileRingColorScheme = lightColorScheme(
    primary = CobaltPrimary,
    onPrimary = SurfaceCard,
    primaryContainer = CobaltSoft,
    onPrimaryContainer = CobaltDark,
    secondary = TextPrimary,
    onSecondary = SurfaceCard,
    secondaryContainer = SurfaceSubtle,
    onSecondaryContainer = TextPrimary,
    tertiary = GreenText,
    onTertiary = SurfaceCard,
    tertiaryContainer = GreenSoft,
    onTertiaryContainer = GreenText,
    background = SurfaceCanvas,
    onBackground = TextPrimary,
    surface = SurfaceCard,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceSubtle,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = SurfaceCard,
    surfaceContainerLow = SurfaceCanvas,
    surfaceContainer = SurfaceSubtle,
    outline = BorderLight,
    outlineVariant = DividerLight,
    error = RedError,
    onError = SurfaceCard
)

val FileRingShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun FileRingTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = FileRingColorScheme,
        typography = AppTypography,
        shapes = FileRingShapes,
        content = content
    )
}
