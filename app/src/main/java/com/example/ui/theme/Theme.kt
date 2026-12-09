package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.MeridianThemeMode

private val ObsidianColorScheme = darkColorScheme(
    primary = MeridianCrimson,
    onPrimary = MeridianWhite,
    primaryContainer = MeridianCrimsonSoftDark,
    onPrimaryContainer = Color(0xFFFFB3B8),
    secondary = MeridianWhite,
    onSecondary = MeridianPureBlack,
    secondaryContainer = MeridianObsidianElevated,
    onSecondaryContainer = MeridianWhite,
    tertiary = MeridianMutedLight,
    onTertiary = MeridianPureBlack,
    background = MeridianObsidianBg,
    onBackground = MeridianWhite,
    surface = MeridianObsidianSurface,
    onSurface = MeridianWhite,
    surfaceVariant = MeridianObsidianElevated,
    onSurfaceVariant = MeridianMutedLight,
    outline = MeridianObsidianBorder,
    outlineVariant = Color(0xFF1E1E26),
    error = MeridianCrimsonBright,
    onError = MeridianPureBlack,
)

private val VoidColorScheme = darkColorScheme(
    primary = MeridianCrimson,
    onPrimary = MeridianWhite,
    primaryContainer = MeridianCrimsonSoftDark,
    onPrimaryContainer = Color(0xFFFFB3B8),
    secondary = Color.White,
    onSecondary = MeridianPureBlack,
    secondaryContainer = MeridianVoidElevated,
    onSecondaryContainer = Color.White,
    tertiary = MeridianMutedLight,
    onTertiary = MeridianPureBlack,
    background = MeridianVoidBg,
    onBackground = Color.White,
    surface = MeridianVoidSurface,
    onSurface = Color.White,
    surfaceVariant = MeridianVoidElevated,
    onSurfaceVariant = MeridianMutedLight,
    outline = MeridianVoidBorder,
    outlineVariant = Color(0xFF18181F),
    error = MeridianCrimsonBright,
    onError = MeridianPureBlack,
)

private val PaperColorScheme = lightColorScheme(
    primary = Color(0xFFC81020),
    onPrimary = Color.White,
    primaryContainer = MeridianCrimsonSoftLight,
    onPrimaryContainer = Color(0xFF8C0915),
    secondary = MeridianInk,
    onSecondary = Color.White,
    secondaryContainer = MeridianPaperElevated,
    onSecondaryContainer = MeridianInk,
    tertiary = MeridianMutedDark,
    onTertiary = Color.White,
    background = MeridianPaperBg,
    onBackground = MeridianInk,
    surface = MeridianPaperSurface,
    onSurface = MeridianInk,
    surfaceVariant = MeridianPaperElevated,
    onSurfaceVariant = MeridianMutedDark,
    outline = MeridianPaperBorder,
    outlineVariant = Color(0xFFE4E4EC),
    error = Color(0xFFC81020),
    onError = Color.White,
)

private val MeridianShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun MeridianTheme(
    themeMode: MeridianThemeMode = MeridianThemeMode.OBSIDIAN,
    content: @Composable () -> Unit,
) {
    val (colorScheme, extended) = when (themeMode) {
        MeridianThemeMode.OBSIDIAN -> ObsidianColorScheme to ObsidianExtendedColors
        MeridianThemeMode.VOID -> VoidColorScheme to VoidExtendedColors
        MeridianThemeMode.PAPER -> PaperColorScheme to PaperExtendedColors
    }

    CompositionLocalProvider(LocalMeridianColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MeridianTypography,
            shapes = MeridianShapes,
            content = content,
        )
    }
}
