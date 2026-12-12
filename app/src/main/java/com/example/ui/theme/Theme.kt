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

private val DarkBotulinumScheme = darkColorScheme(
    primary = CyanPulse,
    onPrimary = CyanInk,
    primaryContainer = CyanMuted,
    onPrimaryContainer = TextPrimaryDark,
    secondary = EmeraldCore,
    onSecondary = EmeraldInk,
    secondaryContainer = EmeraldMuted,
    onSecondaryContainer = TextPrimaryDark,
    tertiary = AmberAlert,
    onTertiary = Color(0xFF1F1200),
    tertiaryContainer = AmberMuted,
    onTertiaryContainer = Color(0xFFFDE68A),
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = ObsidianSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    outline = ObsidianOutline,
    outlineVariant = Color(0xFF1E293B),
    error = CrimsonDanger,
    onError = Color.White,
    errorContainer = CrimsonMuted,
    onErrorContainer = Color(0xFFFECACA)
)

private val HighContrastDarkScheme = DarkBotulinumScheme.copy(
    background = Color.Black,
    surface = Color(0xFF0A0E17),
    surfaceVariant = Color(0xFF111827),
    onBackground = Color.White,
    onSurface = Color.White,
    outline = Color(0xFF67E8F9)
)

private val LightBotulinumScheme = lightColorScheme(
    primary = CyanDeep,
    onPrimary = Color.White,
    primaryContainer = CyanContainerLight,
    onPrimaryContainer = Color(0xFF002A36),
    secondary = EmeraldDeep,
    onSecondary = Color.White,
    secondaryContainer = EmeraldContainerLight,
    onSecondaryContainer = Color(0xFF022C22),
    tertiary = Color(0xFFB45309),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF451A03),
    background = DaylightBg,
    onBackground = TextPrimaryLight,
    surface = DaylightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = DaylightSurfaceElevated,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLow = DaylightSurface,
    surfaceContainer = DaylightSurfaceElevated,
    surfaceContainerHigh = Color(0xFFE2E8F0),
    outline = DaylightOutline,
    outlineVariant = Color(0xFFE2E8F0),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D)
)

private val HighContrastLightScheme = LightBotulinumScheme.copy(
    background = Color.White,
    surface = Color.White,
    onBackground = Color.Black,
    onSurface = Color.Black,
    outline = Color.Black
)

val BotulinumShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun BotulinumTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    highContrast: Boolean = false,
    textScale: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        darkTheme && highContrast -> HighContrastDarkScheme
        darkTheme -> DarkBotulinumScheme
        !darkTheme && highContrast -> HighContrastLightScheme
        else -> LightBotulinumScheme
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = createBotulinumTypography(textScale),
        shapes = BotulinumShapes,
        content = content
    )
}
