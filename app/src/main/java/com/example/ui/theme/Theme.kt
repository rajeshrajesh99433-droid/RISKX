package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.unit.dp

private val RiskXDarkColorScheme = darkColorScheme(
    primary = PrimaryBlue,
    onPrimary = PrimaryTextDark,
    primaryContainer = ColorTokenPrimaryContainerDark,
    onPrimaryContainer = ElectricBlue,
    secondary = ElectricBlue,
    onSecondary = ObsidianBg,
    secondaryContainer = ElevatedCardSurface,
    onSecondaryContainer = PrimaryTextDark,
    tertiary = SuccessGreen,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = PrimaryTextDark,
    surface = MidnightSurface,
    onSurface = PrimaryTextDark,
    surfaceVariant = GlassCardSurface,
    onSurfaceVariant = SecondaryTextDark,
    surfaceContainer = GlassCardSurface,
    surfaceContainerHigh = ElevatedCardSurface,
    outline = GlassBorderDark,
    outlineVariant = GlassBorderDark.copy(alpha = 0.6f),
    error = DangerRed,
    onError = PrimaryTextDark,
)

private val ColorTokenPrimaryContainerDark
    get() = androidx.compose.ui.graphics.Color(0xFF0E294D)

private val ColorTokenPrimaryContainerLight
    get() = androidx.compose.ui.graphics.Color(0xFFDCEBFF)

private val RiskXLightColorScheme = lightColorScheme(
    primary = PrimaryBlue,
    onPrimary = PrimaryTextDark,
    primaryContainer = ColorTokenPrimaryContainerLight,
    onPrimaryContainer = PrimaryBlue,
    secondary = ElectricBlue,
    onSecondary = PrimaryTextDark,
    secondaryContainer = LightSecondarySurface,
    onSecondaryContainer = PrimaryTextLight,
    tertiary = ColorTokenTertiaryLight,
    onTertiary = PrimaryTextDark,
    background = LightCanvasBg,
    onBackground = PrimaryTextLight,
    surface = LightCardSurface,
    onSurface = PrimaryTextLight,
    surfaceVariant = LightSecondarySurface,
    onSurfaceVariant = SecondaryTextLight,
    surfaceContainer = LightCardSurface,
    surfaceContainerHigh = LightElevatedSurface,
    outline = GlassBorderLight,
    outlineVariant = GlassBorderLight.copy(alpha = 0.7f),
    error = ColorTokenErrorLight,
    onError = PrimaryTextDark,
)

private val ColorTokenTertiaryLight
    get() = androidx.compose.ui.graphics.Color(0xFF0FA96E)

private val ColorTokenErrorLight
    get() = androidx.compose.ui.graphics.Color(0xFFD92D38)

val RiskXShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

object RiskXTheme {
    val colors: RiskXSemanticColors
        @Composable
        @ReadOnlyComposable
        get() = LocalRiskXColors.current
}

@Composable
fun RiskXTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) RiskXDarkColorScheme else RiskXLightColorScheme
    val semanticColors = if (darkTheme) DarkRiskXColors else LightRiskXColors

    CompositionLocalProvider(LocalRiskXColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = RiskXShapes,
            content = content,
        )
    }
}
