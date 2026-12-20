package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = DeepNavy,
    onPrimary = PureWhite,
    primaryContainer = RoyalBlue,
    onPrimaryContainer = PureWhite,
    secondary = ChampagneGold,
    onSecondary = DeepNavy,
    secondaryContainer = ChampagneGoldSoft,
    onSecondaryContainer = DeepNavy,
    tertiary = UnitSmpColor,
    onTertiary = PureWhite,
    tertiaryContainer = UnitSmpSoft,
    onTertiaryContainer = DeepNavy,
    background = SoftGray,
    onBackground = TextPrimary,
    surface = PureWhite,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceMuted,
    onSurfaceVariant = TextSecondary,
    outline = SoftGrayBorder,
    outlineVariant = SurfaceMuted,
    error = DangerRed,
    onError = PureWhite,
    errorContainer = DangerRedSoft,
    onErrorContainer = DangerRed
)

private val DarkColorScheme = darkColorScheme(
    primary = ChampagneGold,
    onPrimary = DeepNavy,
    primaryContainer = RoyalBlue,
    onPrimaryContainer = PureWhite,
    secondary = ChampagneGold,
    onSecondary = DeepNavy,
    secondaryContainer = DeepNavyLight,
    onSecondaryContainer = ChampagneGold,
    tertiary = ColorTokens.SmpDark,
    onTertiary = DarkBackground,
    tertiaryContainer = DarkSurfaceVariant,
    onTertiaryContainer = DarkTextPrimary,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkOutline,
    outlineVariant = DarkSurfaceVariant,
    error = ColorTokens.ErrorDark,
    onError = DarkBackground,
    errorContainer = ColorTokens.ErrorContainerDark,
    onErrorContainer = ColorTokens.ErrorDark
)

private object ColorTokens {
    val SmpDark = androidx.compose.ui.graphics.Color(0xFF4CC4C7)
    val ErrorDark = androidx.compose.ui.graphics.Color(0xFFFF7A87)
    val ErrorContainerDark = androidx.compose.ui.graphics.Color(0xFF3E1920)
}

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SchoolScheduleProTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
