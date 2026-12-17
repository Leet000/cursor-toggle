package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val VoxDarkColorScheme = darkColorScheme(
    primary = CyanPulse,
    onPrimary = CyanDeep,
    primaryContainer = CyanContainer,
    onPrimaryContainer = FrostWhite,
    secondary = MintSignal,
    onSecondary = MintDeep,
    secondaryContainer = MintContainer,
    onSecondaryContainer = FrostWhite,
    tertiary = AmberGesture,
    onTertiary = AmberDeep,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = FrostWhite,
    background = ObsidianNight,
    onBackground = FrostWhite,
    surface = ObsidianSurface,
    onSurface = FrostWhite,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = SlateMuted,
    surfaceContainerLowest = ObsidianNight,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = SlateBorder,
    outline = SlateBorder,
    outlineVariant = ObsidianSurfaceHigh,
    error = CoralAlert,
    onError = CoralContainer,
    errorContainer = CoralContainer,
    onErrorContainer = FrostWhite
)

private val VoxLightColorScheme = lightColorScheme(
    primary = TealPrimary,
    onPrimary = MistSurface,
    primaryContainer = TealPrimaryContainer,
    onPrimaryContainer = InkDark,
    secondary = EmeraldSecondary,
    onSecondary = MistSurface,
    secondaryContainer = EmeraldContainer,
    onSecondaryContainer = InkDark,
    tertiary = AmberLight,
    onTertiary = MistSurface,
    tertiaryContainer = AmberLightContainer,
    onTertiaryContainer = InkDark,
    background = MistBackground,
    onBackground = InkDark,
    surface = MistSurface,
    onSurface = InkDark,
    surfaceVariant = MistSurfaceElevated,
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = MistSurface,
    surfaceContainerLow = MistBackground,
    surfaceContainer = MistSurfaceElevated,
    surfaceContainerHigh = MistSurfaceHigh,
    surfaceContainerHighest = MistBorder,
    outline = MistBorder,
    outlineVariant = MistSurfaceHigh
)

val VoxCursorShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun VoxCursorTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) VoxDarkColorScheme else VoxLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = VoxCursorTypography,
        shapes = VoxCursorShapes,
        content = content
    )
}
