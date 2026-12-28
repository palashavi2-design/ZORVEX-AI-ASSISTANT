package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ZorvexDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = VoidBlack,
    primaryContainer = DeepSapphire,
    onPrimaryContainer = BrightCyan,
    secondary = CobaltBlue,
    onSecondary = IceWhite,
    secondaryContainer = ElevatedNavy,
    onSecondaryContainer = BrightCyan,
    tertiary = PlasmaViolet,
    onTertiary = IceWhite,
    tertiaryContainer = Color(0xFF281D52),
    onTertiaryContainer = Color(0xFFDCD0FF),
    background = VoidBlack,
    onBackground = IceWhite,
    surface = DeepNavy,
    onSurface = IceWhite,
    surfaceVariant = SurfaceNavy,
    onSurfaceVariant = MistBlue,
    surfaceContainerLowest = VoidBlack,
    surfaceContainerLow = DeepNavy,
    surfaceContainer = SurfaceNavy,
    surfaceContainerHigh = ElevatedNavy,
    surfaceContainerHighest = Color(0xFF1A2D54),
    outline = GlassBorder,
    outlineVariant = SubtleDivider,
    error = CrimsonAlert,
    onError = IceWhite,
    errorContainer = Color(0xFF420D1F),
    onErrorContainer = Color(0xFFFFB3C6)
)

private val ZorvexLightColorScheme = lightColorScheme(
    primary = Color(0xFF00668B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC2E8FF),
    onPrimaryContainer = Color(0xFF001E2C),
    secondary = CobaltBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD8E2FF),
    onSecondaryContainer = Color(0xFF001A41),
    tertiary = PlasmaViolet,
    onTertiary = Color.White,
    background = Color(0xFFF3F7FC),
    onBackground = Color(0xFF0A1424),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0A1424),
    surfaceVariant = Color(0xFFE3ECF7),
    onSurfaceVariant = Color(0xFF3E526B),
    outline = Color(0xFF7B93B0),
    error = CrimsonAlert,
    onError = Color.White
)

val ZorvexShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun ZorvexAiTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) ZorvexDarkColorScheme else ZorvexLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ZorvexTypography,
        shapes = ZorvexShapes,
        content = content
    )
}
