package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.domain.model.AppThemeMode

private val LiquidGlassDarkScheme = darkColorScheme(
    primary = ChampagneGold,
    onPrimary = DeepObsidian,
    primaryContainer = ChampagneGoldGlow,
    onPrimaryContainer = ChampagneGoldBright,
    secondary = ChampagneGoldBright,
    onSecondary = DeepObsidian,
    secondaryContainer = Color(0x26FFFFFF),
    onSecondaryContainer = PrimaryWhite,
    tertiary = EmeraldSuccess,
    onTertiary = DeepObsidian,
    background = DeepObsidian,
    onBackground = PrimaryWhite,
    surface = GlassBlackElevated,
    onSurface = PrimaryWhite,
    surfaceVariant = Color(0xCC161820),
    onSurfaceVariant = SecondarySilver,
    outline = GlassBorderWhite,
    error = CrimsonDestructive,
    onError = PrimaryWhite
)

private val LiquidGlassSlateScheme = darkColorScheme(
    primary = ChampagneGold,
    onPrimary = DeepObsidian,
    primaryContainer = ChampagneGoldGlow,
    onPrimaryContainer = ChampagneGoldBright,
    secondary = Color(0xFFDDE2EC),
    onSecondary = DeepObsidian,
    secondaryContainer = Color(0x24FFFFFF),
    onSecondaryContainer = PrimaryWhite,
    tertiary = EmeraldSuccess,
    onTertiary = DeepObsidian,
    background = Color(0xFF0B0E14),
    onBackground = PrimaryWhite,
    surface = Color(0xB8141822),
    onSurface = PrimaryWhite,
    surfaceVariant = Color(0xCC1B202C),
    onSurfaceVariant = SecondarySilver,
    outline = GlassBorderWhite,
    error = CrimsonDestructive,
    onError = PrimaryWhite
)

val OpticShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

@Composable
fun OpticAiTheme(
    themeMode: AppThemeMode = AppThemeMode.LIQUID_OBSIDIAN,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        AppThemeMode.LIQUID_OBSIDIAN -> LiquidGlassDarkScheme
        AppThemeMode.FROSTED_GRAPHITE -> LiquidGlassSlateScheme
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = OpticTypography,
        shapes = OpticShapes,
        content = content
    )
}
