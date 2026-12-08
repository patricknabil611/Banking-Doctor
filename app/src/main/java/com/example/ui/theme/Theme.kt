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
data class DiagnosticColors(
    val pass: Color,
    val passContainer: Color,
    val onPassContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val fail: Color,
    val failContainer: Color,
    val onFailContainer: Color,
    val unknown: Color,
    val unknownContainer: Color,
    val onUnknownContainer: Color,
    val heroGradientStart: Color,
    val heroGradientEnd: Color
)

private val LightDiagnosticColors = DiagnosticColors(
    pass = StatusPassLight,
    passContainer = StatusPassContainerLight,
    onPassContainer = StatusOnPassContainerLight,
    warning = StatusWarningLight,
    warningContainer = StatusWarningContainerLight,
    onWarningContainer = StatusOnWarningContainerLight,
    fail = StatusFailLight,
    failContainer = StatusFailContainerLight,
    onFailContainer = StatusOnFailContainerLight,
    unknown = StatusUnknownLight,
    unknownContainer = StatusUnknownContainerLight,
    onUnknownContainer = StatusOnUnknownContainerLight,
    heroGradientStart = HeroGradStartLight,
    heroGradientEnd = HeroGradEndLight
)

private val DarkDiagnosticColors = DiagnosticColors(
    pass = StatusPassDark,
    passContainer = StatusPassContainerDark,
    onPassContainer = StatusOnPassContainerDark,
    warning = StatusWarningDark,
    warningContainer = StatusWarningContainerDark,
    onWarningContainer = StatusOnWarningContainerDark,
    fail = StatusFailDark,
    failContainer = StatusFailContainerDark,
    onFailContainer = StatusOnFailContainerDark,
    unknown = StatusUnknownDark,
    unknownContainer = StatusUnknownContainerDark,
    onUnknownContainer = StatusOnUnknownContainerDark,
    heroGradientStart = HeroGradStartDark,
    heroGradientEnd = HeroGradEndDark
)

val LocalDiagnosticColors = staticCompositionLocalOf { LightDiagnosticColors }

private val BankingDoctorLightColorScheme = lightColorScheme(
    primary = TealPrimaryLight,
    onPrimary = TealOnPrimaryLight,
    primaryContainer = TealPrimaryContainerLight,
    onPrimaryContainer = TealOnPrimaryContainerLight,
    secondary = SlateSecondaryLight,
    onSecondary = SlateOnSecondaryLight,
    secondaryContainer = SlateSecondaryContainerLight,
    onSecondaryContainer = SlateOnSecondaryContainerLight,
    tertiary = CobaltTertiaryLight,
    onTertiary = CobaltOnTertiaryLight,
    tertiaryContainer = CobaltTertiaryContainerLight,
    onTertiaryContainer = CobaltOnTertiaryContainerLight,
    background = BackgroundLight,
    onBackground = OnBackgroundLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    error = StatusFailLight,
    onError = Color.White,
    errorContainer = StatusFailContainerLight,
    onErrorContainer = StatusOnFailContainerLight
)

private val BankingDoctorDarkColorScheme = darkColorScheme(
    primary = MintPrimaryDark,
    onPrimary = MintOnPrimaryDark,
    primaryContainer = MintPrimaryContainerDark,
    onPrimaryContainer = MintOnPrimaryContainerDark,
    secondary = CyanSecondaryDark,
    onSecondary = CyanOnSecondaryDark,
    secondaryContainer = CyanSecondaryContainerDark,
    onSecondaryContainer = CyanOnSecondaryContainerDark,
    tertiary = SkyTertiaryDark,
    onTertiary = SkyOnTertiaryDark,
    tertiaryContainer = SkyTertiaryContainerDark,
    onTertiaryContainer = SkyOnTertiaryContainerDark,
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    error = StatusFailDark,
    onError = StatusOnFailContainerDark,
    errorContainer = StatusFailContainerDark,
    onErrorContainer = StatusOnFailContainerDark
)

val BankingDoctorShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun BankingDoctorTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) BankingDoctorDarkColorScheme else BankingDoctorLightColorScheme
    val diagnosticColors = if (darkTheme) DarkDiagnosticColors else LightDiagnosticColors

    CompositionLocalProvider(LocalDiagnosticColors provides diagnosticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = BankingDoctorTypography,
            shapes = BankingDoctorShapes,
            content = content
        )
    }
}
