package com.cardpulse.app.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Google Blue Material 3 Palette
val GoogleBlueLightPrimary = Color(0xFF0B57D0)
val GoogleBlueLightOnPrimary = Color(0xFFFFFFFF)
val GoogleBlueLightPrimaryContainer = Color(0xFFD3E3FD)
val GoogleBlueLightOnPrimaryContainer = Color(0xFF041E49)
val GoogleBlueLightSecondary = Color(0xFF00639B)
val GoogleBlueLightSecondaryContainer = Color(0xFFC2E7FF)
val GoogleBlueLightOnSecondaryContainer = Color(0xFF001D35)
val GoogleBlueLightTertiary = Color(0xFF146C2E)
val GoogleBlueLightTertiaryContainer = Color(0xFFC4EED0)
val GoogleBlueLightSurface = Color(0xFFF8FAFD)
val GoogleBlueLightSurfaceContainerLowest = Color(0xFFFFFFFF)
val GoogleBlueLightSurfaceContainerLow = Color(0xFFF0F4F9)
val GoogleBlueLightSurfaceContainer = Color(0xFFEAEFF6)
val GoogleBlueLightSurfaceContainerHigh = Color(0xFFE3E8F0)
val GoogleBlueLightOnSurface = Color(0xFF1F1F1F)
val GoogleBlueLightOnSurfaceVariant = Color(0xFF444746)
val GoogleBlueLightOutlineVariant = Color(0xFFC4C7C5)

val GoogleBlueDarkPrimary = Color(0xFFA8C7FA)
val GoogleBlueDarkOnPrimary = Color(0xFF062E6F)
val GoogleBlueDarkPrimaryContainer = Color(0xFF0842A0)
val GoogleBlueDarkOnPrimaryContainer = Color(0xFFD3E3FD)
val GoogleBlueDarkSecondary = Color(0xFF7FCFFF)
val GoogleBlueDarkSecondaryContainer = Color(0xFF004A77)
val GoogleBlueDarkOnSecondaryContainer = Color(0xFFC2E7FF)
val GoogleBlueDarkTertiary = Color(0xFF6DD58C)
val GoogleBlueDarkTertiaryContainer = Color(0xFF0F5223)
val GoogleBlueDarkSurface = Color(0xFF111318)
val GoogleBlueDarkSurfaceContainerLowest = Color(0xFF0C0E13)
val GoogleBlueDarkSurfaceContainerLow = Color(0xFF191C22)
val GoogleBlueDarkSurfaceContainer = Color(0xFF1D2026)
val GoogleBlueDarkSurfaceContainerHigh = Color(0xFF282B31)
val GoogleBlueDarkOnSurface = Color(0xFFE3E3E3)
val GoogleBlueDarkOnSurfaceVariant = Color(0xFFC4C7C5)
val GoogleBlueDarkOutlineVariant = Color(0xFF444746)

val GoogleLightColorScheme = lightColorScheme(
    primary = GoogleBlueLightPrimary,
    onPrimary = GoogleBlueLightOnPrimary,
    primaryContainer = GoogleBlueLightPrimaryContainer,
    onPrimaryContainer = GoogleBlueLightOnPrimaryContainer,
    secondary = GoogleBlueLightSecondary,
    secondaryContainer = GoogleBlueLightSecondaryContainer,
    onSecondaryContainer = GoogleBlueLightOnSecondaryContainer,
    tertiary = GoogleBlueLightTertiary,
    tertiaryContainer = GoogleBlueLightTertiaryContainer,
    background = GoogleBlueLightSurface,
    surface = GoogleBlueLightSurface,
    surfaceContainerLowest = GoogleBlueLightSurfaceContainerLowest,
    surfaceContainerLow = GoogleBlueLightSurfaceContainerLow,
    surfaceContainer = GoogleBlueLightSurfaceContainer,
    surfaceContainerHigh = GoogleBlueLightSurfaceContainerHigh,
    onBackground = GoogleBlueLightOnSurface,
    onSurface = GoogleBlueLightOnSurface,
    onSurfaceVariant = GoogleBlueLightOnSurfaceVariant,
    outlineVariant = GoogleBlueLightOutlineVariant
)

val GoogleDarkColorScheme = darkColorScheme(
    primary = GoogleBlueDarkPrimary,
    onPrimary = GoogleBlueDarkOnPrimary,
    primaryContainer = GoogleBlueDarkPrimaryContainer,
    onPrimaryContainer = GoogleBlueDarkOnPrimaryContainer,
    secondary = GoogleBlueDarkSecondary,
    secondaryContainer = GoogleBlueDarkSecondaryContainer,
    onSecondaryContainer = GoogleBlueDarkOnSecondaryContainer,
    tertiary = GoogleBlueDarkTertiary,
    tertiaryContainer = GoogleBlueDarkTertiaryContainer,
    background = GoogleBlueDarkSurface,
    surface = GoogleBlueDarkSurface,
    surfaceContainerLowest = GoogleBlueDarkSurfaceContainerLowest,
    surfaceContainerLow = GoogleBlueDarkSurfaceContainerLow,
    surfaceContainer = GoogleBlueDarkSurfaceContainer,
    surfaceContainerHigh = GoogleBlueDarkSurfaceContainerHigh,
    onBackground = GoogleBlueDarkOnSurface,
    onSurface = GoogleBlueDarkOnSurface,
    onSurfaceVariant = GoogleBlueDarkOnSurfaceVariant,
    outlineVariant = GoogleBlueDarkOutlineVariant
)

@Immutable
data class PulseSemanticColors(
    val safeContainer: Color,
    val onSafeContainer: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val urgentContainer: Color,
    val onUrgentContainer: Color,
    val graceContainer: Color,
    val onGraceContainer: Color,
    val expiredContainer: Color,
    val onExpiredContainer: Color
)

val LightPulseSemanticColors = PulseSemanticColors(
    safeContainer = Color(0xFFE6F4EA),
    onSafeContainer = Color(0xFF137333),
    warningContainer = Color(0xFFFEF7E0),
    onWarningContainer = Color(0xFFB06000),
    urgentContainer = Color(0xFFFCE8E6),
    onUrgentContainer = Color(0xFFC5221F),
    graceContainer = Color(0xFFF3E8FD),
    onGraceContainer = Color(0xFF681DA8),
    expiredContainer = Color(0xFFE8EAED),
    onExpiredContainer = Color(0xFF3C4043)
)

val DarkPulseSemanticColors = PulseSemanticColors(
    safeContainer = Color(0xFF0F381E),
    onSafeContainer = Color(0xFF81C995),
    warningContainer = Color(0xFF3F2E00),
    onWarningContainer = Color(0xFFFDD663),
    urgentContainer = Color(0xFF410E0B),
    onUrgentContainer = Color(0xFFF28B82),
    graceContainer = Color(0xFF3B1061),
    onGraceContainer = Color(0xFFD7AEFB),
    expiredContainer = Color(0xFF282A2D),
    onExpiredContainer = Color(0xFF9AA0A6)
)

val LocalPulseSemanticColors = staticCompositionLocalOf { LightPulseSemanticColors }
