package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SonicPsycheDarkColorScheme = darkColorScheme(
    primary = Lavender,
    onPrimary = MidnightBlack,
    primaryContainer = LavenderSubtle,
    onPrimaryContainer = Lavender,
    secondary = DustyPink,
    onSecondary = MidnightBlack,
    secondaryContainer = DustyPinkSubtle,
    onSecondaryContainer = DustyPink,
    tertiary = SilverAccent,
    onTertiary = MidnightBlack,
    tertiaryContainer = PlumElevated,
    onTertiaryContainer = SilverMist,
    background = MidnightBlack,
    onBackground = SilverMist,
    surface = ObsidianDepth,
    onSurface = SilverMist,
    surfaceVariant = DeepPlum,
    onSurfaceVariant = SilverAccent,
    surfaceContainerLowest = MidnightBlack,
    surfaceContainerLow = ObsidianDepth,
    surfaceContainer = DeepPlum,
    surfaceContainerHigh = PlumElevated,
    surfaceContainerHighest = PlumBorder,
    outline = PlumBorder,
    outlineVariant = HairlineSilver,
    error = CrimsonError,
    onError = MidnightBlack,
    errorContainer = CrimsonContainer,
    onErrorContainer = CrimsonError
)

// Restrained architectural corners (editorial magazine / research laboratory feel — avoids overly puffy SaaS cards)
val SonicPsycheShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

@Composable
fun SonicPsycheTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SonicPsycheDarkColorScheme,
        typography = SonicPsycheTypography,
        shapes = SonicPsycheShapes,
        content = content
    )
}
