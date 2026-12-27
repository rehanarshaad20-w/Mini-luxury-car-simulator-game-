package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LuxuryDarkScheme = darkColorScheme(
    primary = ChampagneGold,
    onPrimary = ObsidianDeep,
    primaryContainer = ChampagneMuted,
    onPrimaryContainer = Alabaster,
    secondary = ElectricCyan,
    onSecondary = ObsidianDeep,
    secondaryContainer = ElectricCyanDim,
    onSecondaryContainer = Alabaster,
    tertiary = RacingCrimson,
    onTertiary = Alabaster,
    background = ObsidianDeep,
    onBackground = Alabaster,
    surface = ObsidianSurface,
    onSurface = Alabaster,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = MistGrey,
    outline = SlateBorder,
    error = RacingCrimson,
    onError = Alabaster
)

val LuxuryShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LuxuryDarkScheme,
        typography = LuxuryTypography,
        shapes = LuxuryShapes,
        content = content
    )
}
