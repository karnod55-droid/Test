package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val GapirDarkColorScheme = darkColorScheme(
    primary = LuminousTurquoise,
    onPrimary = OnLuminousTurquoise,
    primaryContainer = TealContainerDark,
    onPrimaryContainer = OnTealContainerDark,
    secondary = GlowingCoral,
    onSecondary = OnGlowingCoral,
    secondaryContainer = CoralContainerDark,
    onSecondaryContainer = OnCoralContainerDark,
    tertiary = SoftSkyNavy,
    onTertiary = OnSoftSkyNavy,
    tertiaryContainer = NavyContainerDark,
    onTertiaryContainer = OnNavyContainerDark,
    background = BoothObsidianBackground,
    onBackground = MistInk,
    surface = BoothCardSurface,
    onSurface = MistInk,
    surfaceVariant = BoothElevatedSurface,
    onSurfaceVariant = MutedMistInk,
    surfaceContainerLowest = BoothObsidianBackground,
    surfaceContainerLow = BoothCardSurface,
    surfaceContainer = BoothElevatedSurface,
    surfaceContainerHigh = BoothHighSurface,
    outline = SubtleOutlineDark,
    outlineVariant = SubtleOutlineDark
)

private val GapirLightColorScheme = lightColorScheme(
    primary = SamarkandTeal,
    onPrimary = OnSamarkandTeal,
    primaryContainer = TealContainerLight,
    onPrimaryContainer = OnTealContainerLight,
    secondary = StudioCoral,
    onSecondary = OnStudioCoral,
    secondaryContainer = CoralContainerLight,
    onSecondaryContainer = OnCoralContainerLight,
    tertiary = SamarkandNavy,
    onTertiary = OnSamarkandNavy,
    tertiaryContainer = NavyContainerLight,
    onTertiaryContainer = OnNavyContainerLight,
    background = WarmIvoryBackground,
    onBackground = ObsidianInk,
    surface = StudioPaperSurface,
    onSurface = ObsidianInk,
    surfaceVariant = StudioStoneVariant,
    onSurfaceVariant = MutedSlateInk,
    surfaceContainerLowest = StudioPaperSurface,
    surfaceContainerLow = WarmIvoryBackground,
    surfaceContainer = StudioStoneVariant,
    surfaceContainerHigh = StudioStoneHigh,
    outline = SubtleOutlineLight,
    outlineVariant = SubtleOutlineLight
)

val GapirShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun GapirTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) GapirDarkColorScheme else GapirLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = GapirTypography,
        shapes = GapirShapes,
        content = content
    )
}
