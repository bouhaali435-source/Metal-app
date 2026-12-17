package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val BasiraDarkColorScheme = darkColorScheme(
    primary = WarmGoldPrimary,
    onPrimary = DeepGoldOnPrimary,
    primaryContainer = Color(0xFF3A2B00),
    onPrimaryContainer = Color(0xFFFFE08A),
    secondary = CopperSecondary,
    onSecondary = CopperOnSecondary,
    secondaryContainer = Color(0xFF3B1B0C),
    onSecondaryContainer = Color(0xFFFFD6C2),
    tertiary = SteelTertiary,
    onTertiary = Color(0xFF0A1F33),
    background = ObsidianBg,
    onBackground = HighContrastText,
    surface = SlateSurface,
    onSurface = HighContrastText,
    surfaceVariant = SlateSurfaceElevated,
    onSurfaceVariant = MutedText,
    error = ErrorCrimson,
    onError = Color(0xFF2D0005),
    errorContainer = ErrorContainerDark,
    onErrorContainer = Color(0xFFFFDAD9),
    outline = OutlineSubtle
)

private val BasiraLightColorScheme = lightColorScheme(
    primary = DeepBronzePrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE6B0),
    onPrimaryContainer = Color(0xFF291800),
    secondary = DeepCopperSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDBCC),
    onSecondaryContainer = Color(0xFF351000),
    tertiary = DeepSteelTertiary,
    onTertiary = Color.White,
    background = IvoryLightBg,
    onBackground = CharcoalOnLight,
    surface = CardLightSurface,
    onSurface = CharcoalOnLight,
    surfaceVariant = CardLightVariant,
    onSurfaceVariant = MutedOnLight,
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    outline = Color(0xFF94A3B8)
)

private val BasiraShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun BasiraTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) BasiraDarkColorScheme else BasiraLightColorScheme

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = BasiraTypography,
            shapes = BasiraShapes,
            content = content
        )
    }
}
