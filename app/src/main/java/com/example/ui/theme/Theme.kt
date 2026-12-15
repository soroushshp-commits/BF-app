package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val FurnaceDarkColorScheme = darkColorScheme(
    primary = MoltenOrange,
    onPrimary = Color(0xFF1A0900),
    primaryContainer = Color(0xFF471E06),
    onPrimaryContainer = Color(0xFFFFD8C4),
    secondary = TelemetryCyan,
    onSecondary = Color(0xFF001E2B),
    secondaryContainer = Color(0xFF0B2E42),
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = MoltenAmber,
    onTertiary = Color(0xFF241600),
    tertiaryContainer = Color(0xFF3E2904),
    onTertiaryContainer = Color(0xFFFDE68A),
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = SlateSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = SlateSurfaceElevated,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainer = SlateSurfaceElevated,
    surfaceContainerHigh = SlateSurfaceHighest,
    outline = SteelBorder,
    error = HearthCrimson,
    onError = Color.White
)

private val FurnaceLightColorScheme = lightColorScheme(
    primary = LightMoltenPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE5D9),
    onPrimaryContainer = Color(0xFF4A1500),
    secondary = LightTelemetryCyan,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF075985),
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainer = LightSurfaceVariant,
    outline = Color(0xFFCBD5E1),
    error = Color(0xFFDC2626),
    onError = Color.White
)

val FurnaceShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun FurnaceSimTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) FurnaceDarkColorScheme else FurnaceLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = FurnaceShapes,
        content = content
    )
}
