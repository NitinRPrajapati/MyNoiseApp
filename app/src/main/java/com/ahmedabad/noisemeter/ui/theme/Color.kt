package com.ahmedabad.noisemeter.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Colours that Material's scheme has no slot for. Contrast ratios (WCAG) are noted beside each text
 * colour; every text pair is 4.5:1 or better.
 */
@Immutable
data class AppColors(
    val background: Color,
    val surface: Color,
    /** On surface 13.4:1 or better. */
    val text: Color,
    /** On surface 6.9:1 or better. */
    val secondaryText: Color,
    val divider: Color,
    val primary: Color,
    val primaryTint: Color,
    /** Lines in charts: the live level. */
    val trace: Color,
    /** Text and marks above a limit; on [overLimitBackground] 5.5:1 or better. */
    val overLimit: Color,
    val overLimitBackground: Color,
)

val LightAppColors = AppColors(
    background = Color(0xFFF3F6F7),
    surface = Color(0xFFFFFFFF),
    text = Color(0xFF10202B), // 15.3:1 on background
    secondaryText = Color(0xFF4A5C68), // 6.9:1 on surface
    divider = Color(0xFFD3DBE0),
    primary = Color(0xFF0A5570), // 8.3:1 on surface
    primaryTint = Color(0xFFE1EEF2),
    trace = Color(0xFF1784A8),
    overLimit = Color(0xFFA63A12), // 5.5:1 on its background
    overLimitBackground = Color(0xFFFBE9E1),
)

val DarkAppColors = AppColors(
    background = Color(0xFF0F181D),
    surface = Color(0xFF172329),
    text = Color(0xFFE3ECF0), // 13.4:1 on surface
    secondaryText = Color(0xFFA7B8C2), // 7.9:1 on surface
    divider = Color(0xFF2C3B44),
    primary = Color(0xFF7FC4DE), // 8.3:1 on surface
    primaryTint = Color(0xFF173B48),
    trace = Color(0xFF4FB3D6),
    overLimit = Color(0xFFFFA785), // 8.1:1 on its background
    overLimitBackground = Color(0xFF3E1C10),
)

/** Text on the light primary tint in dark mode: 7.9:1. */
internal val DarkOnPrimaryTint = Color(0xFFA9DAEC)

/** Text on the dark-mode primary button: 7.2:1. */
internal val DarkOnPrimary = Color(0xFF06303F)

val LocalAppColors = staticCompositionLocalOf { LightAppColors }
