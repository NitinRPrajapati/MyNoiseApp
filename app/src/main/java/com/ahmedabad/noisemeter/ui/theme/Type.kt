package com.ahmedabad.noisemeter.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ahmedabad.noisemeter.R

/** IBM Plex Sans (OFL 1.1), bundled in res/font. */
val PlexSans = FontFamily(
    Font(R.font.plex_sans_regular, FontWeight.Normal),
    Font(R.font.plex_sans_medium, FontWeight.Medium),
    Font(R.font.plex_sans_semibold, FontWeight.SemiBold),
)

/** IBM Plex Mono (OFL 1.1), for readings, so that digits do not jump as values change. */
val PlexMono = FontFamily(
    Font(R.font.plex_mono_regular, FontWeight.Normal),
    Font(R.font.plex_mono_medium, FontWeight.Medium),
)

private val Base = Typography()

private fun TextStyle.sans(weight: FontWeight? = null) = copy(fontFamily = PlexSans, fontWeight = weight ?: fontWeight)

val Typography = Typography(
    displayLarge = Base.displayLarge.sans(),
    displayMedium = Base.displayMedium.sans(),
    displaySmall = Base.displaySmall.sans(),
    headlineLarge = Base.headlineLarge.sans(FontWeight.SemiBold),
    headlineMedium = Base.headlineMedium.sans(FontWeight.SemiBold),
    headlineSmall = Base.headlineSmall.sans(FontWeight.SemiBold),
    titleLarge = Base.titleLarge.sans(FontWeight.SemiBold),
    titleMedium = Base.titleMedium.sans(FontWeight.SemiBold),
    titleSmall = Base.titleSmall.sans(FontWeight.Medium),
    bodyLarge = Base.bodyLarge.sans(),
    bodyMedium = Base.bodyMedium.sans(),
    bodySmall = Base.bodySmall.sans(),
    labelLarge = Base.labelLarge.sans(FontWeight.Medium),
    labelMedium = Base.labelMedium.sans(FontWeight.Medium),
    labelSmall = Base.labelSmall.sans(FontWeight.Medium),
)

/** The live Leq: about 84 sp. */
val ReadingHero = TextStyle(fontFamily = PlexMono, fontWeight = FontWeight.Medium, fontSize = 84.sp, lineHeight = 92.sp)

/** Large results, such as a measurement's LAeq. */
val ReadingLarge = TextStyle(fontFamily = PlexMono, fontWeight = FontWeight.Medium, fontSize = 48.sp, lineHeight = 56.sp)

/** Readings in rows and tables. */
val ReadingMedium = TextStyle(fontFamily = PlexMono, fontWeight = FontWeight.Medium, fontSize = 20.sp, lineHeight = 26.sp)

val ReadingSmall = TextStyle(fontFamily = PlexMono, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 20.sp)
