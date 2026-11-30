package com.shunyx.os.core.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class ShunyxColors(
    val backgroundPrimary: Color = ShunyxPalette.BackgroundPrimary,
    val backgroundSecondary: Color = ShunyxPalette.BackgroundSecondary,
    val surface: Color = ShunyxPalette.Surface,
    val surfaceElevated: Color = ShunyxPalette.SurfaceElevated,
    val cyberGreen: Color = ShunyxPalette.CyberGreen,
    val cyberGreenDim: Color = ShunyxPalette.CyberGreenDim,
    val cyberGreenMuted: Color = ShunyxPalette.CyberGreenMuted,
    val textPrimary: Color = ShunyxPalette.TextPrimary,
    val textSecondary: Color = ShunyxPalette.TextSecondary,
    val warning: Color = ShunyxPalette.Warning,
    val error: Color = ShunyxPalette.Error,
    val border: Color = ShunyxPalette.Border
)

val LocalShunyxColors = staticCompositionLocalOf { ShunyxColors() }

private val ShunyxMaterialColorScheme = darkColorScheme(
    primary = ShunyxPalette.CyberGreen,
    onPrimary = ShunyxPalette.BackgroundPrimary,
    primaryContainer = ShunyxPalette.CyberGreenMuted,
    onPrimaryContainer = ShunyxPalette.TextPrimary,
    secondary = ShunyxPalette.CyberGreenDim,
    onSecondary = ShunyxPalette.TextPrimary,
    secondaryContainer = ShunyxPalette.SurfaceElevated,
    onSecondaryContainer = ShunyxPalette.TextPrimary,
    background = ShunyxPalette.BackgroundPrimary,
    onBackground = ShunyxPalette.TextPrimary,
    surface = ShunyxPalette.Surface,
    onSurface = ShunyxPalette.TextPrimary,
    surfaceVariant = ShunyxPalette.BackgroundSecondary,
    onSurfaceVariant = ShunyxPalette.TextSecondary,
    outline = ShunyxPalette.Border,
    outlineVariant = ShunyxPalette.CyberGreenDim,
    error = ShunyxPalette.Error,
    onError = ShunyxPalette.BackgroundPrimary
)

object ShunyxTheme {
    val colors: ShunyxColors
        @Composable
        @ReadOnlyComposable
        get() = LocalShunyxColors.current
}

@Composable
fun ShunyxOSTheme(
    content: @Composable () -> Unit
) {
    val cyberColors = ShunyxColors()
    CompositionLocalProvider(LocalShunyxColors provides cyberColors) {
        MaterialTheme(
            colorScheme = ShunyxMaterialColorScheme,
            typography = ShunyxTypography,
            content = content
        )
    }
}
