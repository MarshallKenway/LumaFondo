package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.ThemeMode

private val DarkStudioColorScheme = darkColorScheme(
    primary = SolarAmber,
    onPrimary = SolarAmberDark,
    primaryContainer = SolarAmberContainer,
    onPrimaryContainer = SolarAmberSoft,
    secondary = TwilightBlue,
    onSecondary = TwilightBlueDark,
    secondaryContainer = TwilightBlueContainer,
    onSecondaryContainer = TwilightBlueSoft,
    tertiary = NightViolet,
    onTertiary = NightVioletDark,
    tertiaryContainer = NightVioletContainer,
    onTertiaryContainer = NightVioletSoft,
    background = ObsidianBg,
    onBackground = GalleryInk,
    surface = ObsidianSurface,
    onSurface = GalleryInk,
    surfaceVariant = ObsidianContainerHigh,
    onSurfaceVariant = GalleryInkMuted,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianContainerLow,
    surfaceContainer = ObsidianContainer,
    surfaceContainerHigh = ObsidianContainerHigh,
    surfaceContainerHighest = ObsidianContainerHighest,
    outline = GalleryOutline,
    outlineVariant = GalleryOutlineVariant,
    error = CoralError,
    onError = Color(0xFF3E0006)
)

private val LightStudioColorScheme = lightColorScheme(
    primary = LightAmberPrimary,
    onPrimary = Color.White,
    primaryContainer = LightAmberContainer,
    onPrimaryContainer = LightAmberOnContainer,
    secondary = LightBlueSecondary,
    onSecondary = Color.White,
    secondaryContainer = LightBlueContainer,
    onSecondaryContainer = LightBlueOnContainer,
    tertiary = LightVioletTertiary,
    onTertiary = Color.White,
    tertiaryContainer = LightVioletContainer,
    onTertiaryContainer = LightVioletOnContainer,
    background = PaperBg,
    onBackground = PaperInk,
    surface = PaperSurface,
    onSurface = PaperInk,
    surfaceVariant = PaperContainerHigh,
    onSurfaceVariant = PaperInkMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = PaperContainerLow,
    surfaceContainer = PaperContainer,
    surfaceContainerHigh = PaperContainerHigh,
    surfaceContainerHighest = PaperContainerHighest,
    outline = PaperOutline,
    outlineVariant = PaperOutlineVariant,
    error = Color(0xFFB3261E),
    onError = Color.White
)

private val LumaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun LumaFondoTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colors = if (useDark) DarkStudioColorScheme else LightStudioColorScheme

    MaterialTheme(
        colorScheme = colors,
        typography = LumaTypography,
        shapes = LumaShapes,
        content = content
    )
}
