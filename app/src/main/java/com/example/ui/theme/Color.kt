package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Core RISKX Institutional Dark Palette
val ObsidianBg = Color(0xFF080B12)
val MidnightSurface = Color(0xFF101725)
val GlassCardSurface = Color(0xFF141E2D)
val ElevatedCardSurface = Color(0xFF1B273A)
val PrimaryBlue = Color(0xFF1677FF)
val ElectricBlue = Color(0xFF00A3FF)
val SuccessGreen = Color(0xFF16C784)
val WarningYellow = Color(0xFFF0B90B)
val DangerRed = Color(0xFFEA3943)
val PrimaryTextDark = Color(0xFFFFFFFF)
val SecondaryTextDark = Color(0xFF9CA9BA)
val GlassBorderDark = Color(0xFF25344A)

// Institutional Light Mode Palette
val LightCanvasBg = Color(0xFFF3F6FB)
val LightSecondarySurface = Color(0xFFE9EFF7)
val LightCardSurface = Color(0xFFFFFFFF)
val LightElevatedSurface = Color(0xFFF7FAFF)
val PrimaryTextLight = Color(0xFF0A111D)
val SecondaryTextLight = Color(0xFF52627A)
val GlassBorderLight = Color(0xFFD5E0EE)

@Immutable
data class RiskXSemanticColors(
    val isDark: Boolean,
    val background: Color,
    val secondaryBackground: Color,
    val cardBackground: Color,
    val elevatedBackground: Color,
    val primaryBlue: Color,
    val electricBlue: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val borderSubtle: Color,
)

val DarkRiskXColors = RiskXSemanticColors(
    isDark = true,
    background = ObsidianBg,
    secondaryBackground = MidnightSurface,
    cardBackground = GlassCardSurface,
    elevatedBackground = ElevatedCardSurface,
    primaryBlue = PrimaryBlue,
    electricBlue = ElectricBlue,
    success = SuccessGreen,
    warning = WarningYellow,
    danger = DangerRed,
    textPrimary = PrimaryTextDark,
    textSecondary = SecondaryTextDark,
    borderSubtle = GlassBorderDark,
)

val LightRiskXColors = RiskXSemanticColors(
    isDark = false,
    background = LightCanvasBg,
    secondaryBackground = LightSecondarySurface,
    cardBackground = LightCardSurface,
    elevatedBackground = LightElevatedSurface,
    primaryBlue = PrimaryBlue,
    electricBlue = ElectricBlue,
    success = Color(0xFF0FA96E),
    warning = Color(0xFFC99400),
    danger = Color(0xFFD92D38),
    textPrimary = PrimaryTextLight,
    textSecondary = SecondaryTextLight,
    borderSubtle = GlassBorderLight,
)

val LocalRiskXColors = staticCompositionLocalOf { DarkRiskXColors }
