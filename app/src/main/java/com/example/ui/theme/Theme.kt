package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

private val RangeFinderColorScheme = darkColorScheme(
    primary = LaserEmerald,
    onPrimary = ObsidianSurface,
    primaryContainer = LaserEmeraldTint,
    onPrimaryContainer = LaserEmerald,
    secondary = SlopeAmber,
    onSecondary = ObsidianSurface,
    secondaryContainer = SlopeAmberTint,
    onSecondaryContainer = SlopeAmber,
    tertiary = HydroCyan,
    onTertiary = ObsidianSurface,
    tertiaryContainer = HydroCyanTint,
    onTertiaryContainer = HydroCyan,
    background = ObsidianSurface,
    onBackground = InkPrimary,
    surface = ObsidianSurface,
    onSurface = InkPrimary,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    outline = GlassStroke,
    outlineVariant = GlassStrokeStrong,
    error = DangerCoral,
    onError = InkPrimary,
    errorContainer = DangerCoralTint,
    onErrorContainer = DangerCoral,
)

private val RangeFinderShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun RangeFinderTheme(
    content: @Composable () -> Unit,
) {
    // Always use dark cartographic chrome so floating HUD panels remain legible over satellite maps
    MaterialTheme(
        colorScheme = RangeFinderColorScheme,
        typography = Typography,
        shapes = RangeFinderShapes,
        content = content,
    )
}
