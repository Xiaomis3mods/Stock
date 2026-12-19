package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class MarketExtendedColors(
    val cardSurface: Color,
    val cardBorder: Color,
    val positive: Color,
    val positiveContainer: Color,
    val onPositiveContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val merma: Color,
    val mermaContainer: Color,
    val onMermaContainer: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val mutedText: Color
)

private val LightExtendedColors = MarketExtendedColors(
    cardSurface = PureWhite,
    cardBorder = NavyHairline,
    positive = ProfitBlueTeal,
    positiveContainer = ProfitBlueTealSoft,
    onPositiveContainer = OnProfitBlueTealSoft,
    warning = AmberWarning,
    warningContainer = AmberSoft,
    onWarningContainer = OnAmberSoft,
    merma = CrimsonMerma,
    mermaContainer = CrimsonSoft,
    onMermaContainer = OnCrimsonSoft,
    heroStart = NavyDeep,
    heroEnd = NavyPrimary,
    mutedText = InkMutedBlue
)

private val DarkExtendedColors = MarketExtendedColors(
    cardSurface = DarkSurfaceContainer,
    cardBorder = DarkHairline,
    positive = DarkTertiary,
    positiveContainer = DarkTertiaryContainer,
    onPositiveContainer = DarkOnTertiaryContainer,
    warning = DarkAmber,
    warningContainer = DarkAmberSoft,
    onWarningContainer = DarkAmber,
    merma = DarkError,
    mermaContainer = DarkErrorContainer,
    onMermaContainer = DarkOnErrorContainer,
    heroStart = Color(0xFF07152B),
    heroEnd = Color(0xFF143666),
    mutedText = DarkInkMuted
)

val LocalMarketColors = staticCompositionLocalOf { LightExtendedColors }

private val LightColorScheme = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = OnNavyPrimary,
    primaryContainer = NavyContainer,
    onPrimaryContainer = OnNavyContainer,
    secondary = SlateBlue,
    onSecondary = OnSlateBlue,
    secondaryContainer = SlateBlueSoft,
    onSecondaryContainer = OnSlateBlueSoft,
    tertiary = ProfitBlueTeal,
    onTertiary = OnProfitBlueTeal,
    tertiaryContainer = ProfitBlueTealSoft,
    onTertiaryContainer = OnProfitBlueTealSoft,
    background = SoftCoolWhite,
    onBackground = InkNavy,
    surface = PureWhite,
    onSurface = InkNavy,
    surfaceVariant = SurfaceContainerBlue,
    onSurfaceVariant = InkMutedBlue,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = SurfaceLowBlue,
    surfaceContainer = SurfaceContainerBlue,
    surfaceContainerHigh = SurfaceHighBlue,
    outline = NavyHairline,
    outlineVariant = NavyHairline,
    error = CrimsonMerma,
    onError = Color.White,
    errorContainer = CrimsonSoft,
    onErrorContainer = OnCrimsonSoft
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = Color(0xFF00363A),
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    background = DarkBg,
    onBackground = DarkInk,
    surface = DarkBg,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceContainer,
    onSurfaceVariant = DarkInkMuted,
    surfaceContainerLowest = DarkSurface,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceHigh,
    outline = DarkHairline,
    outlineVariant = DarkHairline,
    error = DarkError,
    onError = Color(0xFF4F0E07),
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer
)

private val MercaditoShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MercaditoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalMarketColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MercaditoTypography,
            shapes = MercaditoShapes,
            content = content
        )
    }
}

object MercaditoTokens {
    val colors: MarketExtendedColors
        @Composable get() = LocalMarketColors.current
}
