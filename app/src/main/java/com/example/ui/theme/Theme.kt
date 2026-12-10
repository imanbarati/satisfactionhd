package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ArchiveDarkColorScheme = darkColorScheme(
    primary = TapeAmber,
    onPrimary = ObsidianBackground,
    primaryContainer = TapeAmberDim,
    onPrimaryContainer = TapeAmberLight,
    secondary = SignalTeal,
    onSecondary = ObsidianBackground,
    secondaryContainer = SignalTealContainer,
    onSecondaryContainer = SignalTealOnContainer,
    tertiary = ArchivalCrimson,
    onTertiary = WarmParchment,
    tertiaryContainer = ArchivalCrimsonContainer,
    onTertiaryContainer = WarmParchment,
    background = ObsidianBackground,
    onBackground = WarmParchment,
    surface = SlateSurface,
    onSurface = WarmParchment,
    surfaceVariant = SlateSurfaceElevated,
    onSurfaceVariant = MutedArchiveSlate,
    surfaceContainerLowest = ObsidianBackground,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateSurfaceElevated,
    surfaceContainerHigh = SlateSurfaceHigh,
    outline = SubtleOutlineDark,
    outlineVariant = SlateSurfaceHigh,
)

private val ArchiveLightColorScheme = lightColorScheme(
    primary = BurntAmber,
    onPrimary = PaperBackground,
    primaryContainer = BurntAmberContainer,
    onPrimaryContainer = EspressoInk,
    secondary = DeepArchiveTeal,
    onSecondary = PaperBackground,
    secondaryContainer = DeepArchiveTealContainer,
    onSecondaryContainer = EspressoInk,
    tertiary = VintageCrimson,
    onTertiary = PaperBackground,
    background = PaperBackground,
    onBackground = EspressoInk,
    surface = LinenSurface,
    onSurface = EspressoInk,
    surfaceVariant = LinenSurfaceHigh,
    onSurfaceVariant = WarmStone,
    surfaceContainerLowest = PaperBackground,
    surfaceContainerLow = LinenSurface,
    surfaceContainer = LinenSurfaceHigh,
    surfaceContainerHigh = SubtleOutlineLight,
    outline = SubtleOutlineLight,
    outlineVariant = LinenSurfaceHigh,
)

val ArchiveShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ArchiveSoundTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) ArchiveDarkColorScheme else ArchiveLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ArchiveTypography,
        shapes = ArchiveShapes,
        content = content
    )
}
