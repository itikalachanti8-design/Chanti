package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ChampionshipColorScheme = darkColorScheme(
    primary = ChampionshipGold,
    onPrimary = ArenaObsidian,
    primaryContainer = ArenaSurfaceElevated,
    onPrimaryContainer = ChampionshipGoldBright,
    secondary = ArenaCrimson,
    onSecondary = TextPrimary,
    secondaryContainer = ArenaCrimsonDark,
    onSecondaryContainer = TextPrimary,
    tertiary = ElectricCyan,
    onTertiary = ArenaObsidian,
    background = ArenaObsidian,
    onBackground = TextPrimary,
    surface = ArenaSurface,
    onSurface = TextPrimary,
    surfaceVariant = ArenaSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = OutlineSubtle
)

private val ChampionshipShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun AnimalWrestlingTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ChampionshipColorScheme,
        typography = AppTypography,
        shapes = ChampionshipShapes,
        content = content
    )
}
