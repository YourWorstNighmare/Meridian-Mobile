package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Meridian Core Brand Palette: Black, White, and Precision Crimson
val MeridianPureBlack = Color(0xFF000000)
val MeridianObsidianBg = Color(0xFF0B0B0E)
val MeridianObsidianSurface = Color(0xFF131318)
val MeridianObsidianElevated = Color(0xFF1B1B22)
val MeridianObsidianBorder = Color(0xFF292933)

val MeridianVoidBg = Color(0xFF000000)
val MeridianVoidSurface = Color(0xFF0A0A0D)
val MeridianVoidElevated = Color(0xFF141419)
val MeridianVoidBorder = Color(0xFF23232C)

val MeridianPaperBg = Color(0xFFF6F6F8)
val MeridianPaperSurface = Color(0xFFFFFFFF)
val MeridianPaperElevated = Color(0xFFEEEEF2)
val MeridianPaperBorder = Color(0xFFD6D6DF)

val MeridianWhite = Color(0xFFF5F5F7)
val MeridianMutedLight = Color(0xFFA0A0AE)
val MeridianInk = Color(0xFF111116)
val MeridianMutedDark = Color(0xFF5A5A68)

val MeridianCrimson = Color(0xFFE11D2E)
val MeridianCrimsonBright = Color(0xFFFF3344)
val MeridianCrimsonDeep = Color(0xFFB31220)
val MeridianCrimsonSoftDark = Color(0x2AE11D2E)
val MeridianCrimsonSoftLight = Color(0x1AC81020)

val MeridianSecureEmerald = Color(0xFF22C55E)
val MeridianWarningAmber = Color(0xFFF59E0B)

@Immutable
data class MeridianExtendedColors(
    val borderSubtle: Color,
    val borderStrong: Color,
    val surfaceElevated: Color,
    val surfaceChip: Color,
    val crimsonSoft: Color,
    val secureGreen: Color,
    val warningAmber: Color,
    val isDark: Boolean,
)

val ObsidianExtendedColors = MeridianExtendedColors(
    borderSubtle = MeridianObsidianBorder,
    borderStrong = Color(0xFF3A3A47),
    surfaceElevated = MeridianObsidianElevated,
    surfaceChip = Color(0xFF202028),
    crimsonSoft = MeridianCrimsonSoftDark,
    secureGreen = MeridianSecureEmerald,
    warningAmber = MeridianWarningAmber,
    isDark = true,
)

val VoidExtendedColors = MeridianExtendedColors(
    borderSubtle = MeridianVoidBorder,
    borderStrong = Color(0xFF33333F),
    surfaceElevated = MeridianVoidElevated,
    surfaceChip = Color(0xFF191920),
    crimsonSoft = MeridianCrimsonSoftDark,
    secureGreen = MeridianSecureEmerald,
    warningAmber = MeridianWarningAmber,
    isDark = true,
)

val PaperExtendedColors = MeridianExtendedColors(
    borderSubtle = MeridianPaperBorder,
    borderStrong = Color(0xFFB8B8C6),
    surfaceElevated = MeridianPaperElevated,
    surfaceChip = Color(0xFFE5E5EC),
    crimsonSoft = MeridianCrimsonSoftLight,
    secureGreen = Color(0xFF15803D),
    warningAmber = Color(0xFFB45309),
    isDark = false,
)

val LocalMeridianColors = staticCompositionLocalOf { ObsidianExtendedColors }
