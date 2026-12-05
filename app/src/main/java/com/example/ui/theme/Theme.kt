package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val CockpitDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = OnElectricCyan,
    primaryContainer = ElectricCyanDim,
    onPrimaryContainer = Color(0xFFB5F4FF),
    secondary = EvEmerald,
    onSecondary = OnEvEmerald,
    secondaryContainer = EvEmeraldContainer,
    onSecondaryContainer = Color(0xFF8FFFD0),
    tertiary = AmberWarning,
    onTertiary = Color(0xFF2B1C00),
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = Color(0xFFFFDF8E),
    error = CrimsonAlert,
    onError = Color.White,
    errorContainer = CrimsonContainer,
    onErrorContainer = Color(0xFFFFB3BC),
    background = ObsidianVoid,
    onBackground = TitaniumText,
    surface = GraphiteSurface,
    onSurface = TitaniumText,
    surfaceVariant = GraphiteSurfaceHigh,
    onSurfaceVariant = SlateMuted,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = GraphiteSurface,
    surfaceContainer = GraphiteSurfaceHigh,
    surfaceContainerHigh = GraphiteSurfaceHighest,
    outline = GraphiteBorder,
    outlineVariant = Color(0xFF1E2A3D)
)

private val DaylightLightColorScheme = lightColorScheme(
    primary = DeepTealPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB2EBF2),
    onPrimaryContainer = Color(0xFF002026),
    secondary = DeepEmeraldSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFB9F6CA),
    onSecondaryContainer = Color(0xFF002110),
    tertiary = Color(0xFFB27B00),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFECB3),
    onTertiaryContainer = Color(0xFF2B1C00),
    error = Color(0xFFD32F2F),
    onError = Color.White,
    errorContainer = Color(0xFFFFCDD2),
    onErrorContainer = Color(0xFF410002),
    background = DaylightBg,
    onBackground = DeepSlateText,
    surface = DaylightSurface,
    onSurface = DeepSlateText,
    surfaceVariant = DaylightSurfaceVar,
    onSurfaceVariant = Color(0xFF4B5B73),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F9FC),
    surfaceContainer = Color(0xFFEEF3F9),
    surfaceContainerHigh = Color(0xFFE3EBF5),
    outline = Color(0xFFB6C4D8),
    outlineVariant = Color(0xFFD4DFEE)
)

val CockpitShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) CockpitDarkColorScheme else DaylightLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = CockpitShapes,
        content = content
    )
}
