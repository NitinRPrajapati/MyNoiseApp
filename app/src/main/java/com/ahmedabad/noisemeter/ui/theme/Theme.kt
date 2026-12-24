package com.ahmedabad.noisemeter.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Light is the default, because the app is used outdoors in sunlight. */
enum class ThemeMode { LIGHT, DARK, SYSTEM }

/** Material's scheme filled from [colors]. Containers are all the surface colour: sections are flat. */
private fun scheme(colors: AppColors, dark: Boolean) = if (dark) {
    darkColorScheme(
        primary = colors.primary,
        onPrimary = DarkOnPrimary,
        primaryContainer = colors.primaryTint,
        onPrimaryContainer = DarkOnPrimaryTint,
        secondary = colors.primary,
        onSecondary = DarkOnPrimary,
        secondaryContainer = colors.primaryTint,
        onSecondaryContainer = DarkOnPrimaryTint,
        tertiary = colors.trace,
        background = colors.background,
        onBackground = colors.text,
        surface = colors.surface,
        onSurface = colors.text,
        surfaceVariant = colors.surface,
        onSurfaceVariant = colors.secondaryText,
        surfaceContainerLowest = colors.surface,
        surfaceContainerLow = colors.surface,
        surfaceContainer = colors.surface,
        surfaceContainerHigh = colors.surface,
        surfaceContainerHighest = colors.surface,
        outline = colors.secondaryText,
        outlineVariant = colors.divider,
        error = colors.overLimit,
        onError = colors.overLimitBackground,
        errorContainer = colors.overLimitBackground,
        onErrorContainer = colors.overLimit,
        surfaceTint = Color.Transparent,
    )
} else {
    lightColorScheme(
        primary = colors.primary,
        onPrimary = Color.White,
        primaryContainer = colors.primaryTint,
        onPrimaryContainer = colors.primary,
        secondary = colors.primary,
        onSecondary = Color.White,
        secondaryContainer = colors.primaryTint,
        onSecondaryContainer = colors.primary,
        tertiary = colors.trace,
        background = colors.background,
        onBackground = colors.text,
        surface = colors.surface,
        onSurface = colors.text,
        surfaceVariant = colors.surface,
        onSurfaceVariant = colors.secondaryText,
        surfaceContainerLowest = colors.surface,
        surfaceContainerLow = colors.surface,
        surfaceContainer = colors.surface,
        surfaceContainerHigh = colors.surface,
        surfaceContainerHighest = colors.surface,
        outline = colors.secondaryText,
        outlineVariant = colors.divider,
        error = colors.overLimit,
        onError = Color.White,
        errorContainer = colors.overLimitBackground,
        onErrorContainer = colors.overLimit,
        surfaceTint = Color.Transparent,
    )
}

private val AppShapes = RoundedCornerShape(6.dp).let { Shapes(it, it, it, it, it) }

/** Dynamic colour is deliberately not used: the level colours must look the same on every phone. */
@Composable
fun MyNoiseAppTheme(mode: ThemeMode = ThemeMode.LIGHT, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    MyNoiseAppTheme(dark, content)
}

@Composable
fun MyNoiseAppTheme(dark: Boolean, content: @Composable () -> Unit) {
    val colors = if (dark) DarkAppColors else LightAppColors
    CompositionLocalProvider(LocalAppColors provides colors) {
        MaterialTheme(colorScheme = scheme(colors, dark), typography = Typography, shapes = AppShapes, content = content)
    }
}

/** The app's own colours, beside MaterialTheme's. */
val appColors: AppColors @Composable get() = LocalAppColors.current
