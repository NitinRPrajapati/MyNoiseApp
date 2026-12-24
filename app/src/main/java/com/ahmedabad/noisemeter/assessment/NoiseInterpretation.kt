package com.ahmedabad.noisemeter.assessment

import kotlin.math.roundToInt

/*
 * Interpretation classes for the noise indices, with the thresholds the developer chose. They are the
 * app's own reading of the indices, not part of the CPCB rules, and change no index or limit.
 *
 * Each index is classified from its unrounded value. A value on a boundary goes to the higher class,
 * except where a table says ">" (the boundary stays below) or "included" (the boundary stays in the
 * lower class). Labels are in strings.xml; the names here are the codes written to `_info.csv`.
 */

/** Severity from 0 (lowest) to [MAX_SEVERITY], for colour; tables with three classes use 0, 2 and 4. */
const val MAX_SEVERITY = 4

/** A class of one index. */
sealed interface IndexClass {
    /** 0 (lowest) to [MAX_SEVERITY]; null for a class that has no severity, such as a mixed RNE. */
    val severity: Int?

    /** Code written to the files, stable across languages. */
    val code: String
}

/** Noise climate NC = L10 − L90, in dB. */
enum class NcClass(override val severity: Int) : IndexClass {
    PURE_RESIDENTIAL_SILENCE(0), // 0 to 5
    MODERATE_SUBURBAN_ROADS(2), // 5 to 15, 15 included
    HIGH_TRAFFIC_NEARBY(4); // over 15

    override val code: String get() = name
}

const val NC_MODERATE_FROM_DB = 5.0
const val NC_HIGH_ABOVE_DB = 15.0

fun ncClass(ncDb: Double): NcClass = when {
    ncDb < NC_MODERATE_FROM_DB -> NcClass.PURE_RESIDENTIAL_SILENCE
    ncDb <= NC_HIGH_ABOVE_DB -> NcClass.MODERATE_SUBURBAN_ROADS
    else -> NcClass.HIGH_TRAFFIC_NEARBY
}

/** Traffic noise index TNI = 4 (L10 − L90) + L90 − 30. */
enum class TniClass(override val severity: Int) : IndexClass {
    ACCEPTABLE_LOW_ANNOYANCE(0), // below 74, negative values included
    MODERATE_ANNOYANCE(2), // 74 to 85, 85 included
    HIGH_SEVERE_DISSATISFACTION(4); // over 85

    override val code: String get() = name
}

const val TNI_MODERATE_FROM = 74.0
const val TNI_HIGH_ABOVE = 85.0

fun tniClass(tni: Double): TniClass = when {
    tni < TNI_MODERATE_FROM -> TniClass.ACCEPTABLE_LOW_ANNOYANCE
    tni <= TNI_HIGH_ABOVE -> TniClass.MODERATE_ANNOYANCE
    else -> TniClass.HIGH_SEVERE_DISSATISFACTION
}

/**
 * Noise pollution level LNP (NPL) = LAeq + (L10 − L90), in dB, with the share of people annoyed.
 *
 * @property annoyedCode the percentage annoyed, as written to the files; words, not "5-15", which
 *   Excel would read as a date.
 */
enum class NplClass(override val severity: Int, val annoyedCode: String) : IndexClass {
    CALM(0, "under 5"), // below 60
    ACCEPTABLE(1, "5 to 15"), // 60 to 75
    MODERATE(2, "15 to 35"), // 75 to 85
    CRITICAL(3, "35 to 70"), // 85 to 100, 100 included
    EXTREME(4, "over 70"); // over 100

    override val code: String get() = name
}

const val NPL_ACCEPTABLE_FROM_DB = 60.0
const val NPL_MODERATE_FROM_DB = 75.0
const val NPL_CRITICAL_FROM_DB = 85.0
const val NPL_EXTREME_ABOVE_DB = 100.0

fun nplClass(nplDb: Double): NplClass = when {
    nplDb < NPL_ACCEPTABLE_FROM_DB -> NplClass.CALM
    nplDb < NPL_MODERATE_FROM_DB -> NplClass.ACCEPTABLE
    nplDb < NPL_CRITICAL_FROM_DB -> NplClass.MODERATE
    nplDb <= NPL_EXTREME_ABOVE_DB -> NplClass.CRITICAL
    else -> NplClass.EXTREME
}

/**
 * Noise exposure index, classified by how far LAeq is above the CPCB limit in per cent:
 * (NEI − 1) × 100. At or below the limit this is zero or negative, so "no annoyance".
 */
enum class NeiClass(override val severity: Int) : IndexClass {
    NO_ANNOYANCE(0), // below 2 %
    TOLERABLE(1), // 2 to 10 %
    NOTICEABLE(2), // 10 to 25 %
    HIGH(3), // 25 to 55 %, 55 included
    SEVERE_CRITICAL(4); // over 55 %

    override val code: String get() = name
}

const val NEI_TOLERABLE_FROM_PCT = 2.0
const val NEI_NOTICEABLE_FROM_PCT = 10.0
const val NEI_HIGH_FROM_PCT = 25.0
const val NEI_SEVERE_ABOVE_PCT = 55.0

/**
 * (NEI − 1) × 100 for the same LAeq and limit as [noiseExposureIndex], worked out in tenths of a dB so
 * that a level exactly on a boundary is not moved off it by floating-point error.
 */
fun neiPercentAboveLimit(laeqDb: Double, limitDb: Int): Double =
    ((laeqDb * 10).roundToInt() - limitDb * 10) * 10.0 / limitDb

fun neiClass(percentAboveLimit: Double): NeiClass = when {
    percentAboveLimit < NEI_TOLERABLE_FROM_PCT -> NeiClass.NO_ANNOYANCE
    percentAboveLimit < NEI_NOTICEABLE_FROM_PCT -> NeiClass.TOLERABLE
    percentAboveLimit < NEI_HIGH_FROM_PCT -> NeiClass.NOTICEABLE
    percentAboveLimit <= NEI_SEVERE_ABOVE_PCT -> NeiClass.HIGH
    else -> NeiClass.SEVERE_CRITICAL
}

fun neiClass(laeqDb: Double, limitDb: Int): NeiClass = neiClass(neiPercentAboveLimit(laeqDb, limitDb))

/** Repartition of noise exposure: the band that dominates the time, checked in this order. */
enum class RneClass(override val severity: Int?) : IndexClass {
    CRITICAL_NOISE_EXPOSURE(4), // 75 dB or more for over 25 % of the time
    BUSY_URBAN_HIGH_TRAFFIC(3), // 65 to 75 dB for over 40 %
    MODERATE_URBAN_COMMERCIAL(2), // 55 to 65 dB for over 50 %
    CALM_RESIDENTIAL(1), // 45 to 55 dB for over 50 %
    QUIET(0), // under 45 dB for over 50 %
    MIXED(null); // no band dominates

    override val code: String get() = name
}

const val RNE_CRITICAL_ABOVE_PCT = 25
const val RNE_BUSY_ABOVE_PCT = 40
const val RNE_DOMINANT_ABOVE_PCT = 50

/**
 * Classifies RNE from [seconds], the number of one-second values in each band in the app's order:
 * under 45, 45 to 55, 55 to 65, 65 to 75, and 75 dB(A) or more (75.0 included, as everywhere in the
 * app). Shares are compared exactly, in whole seconds: "over 25 %" excludes exactly 25 %.
 */
fun rneClass(seconds: IntArray): RneClass {
    require(seconds.size == 5) { "Five bands are required" }
    val total = seconds.sum()
    if (total == 0) return RneClass.MIXED
    fun over(band: Int, percent: Int) = seconds[band] * 100L > percent.toLong() * total
    return when {
        over(4, RNE_CRITICAL_ABOVE_PCT) -> RneClass.CRITICAL_NOISE_EXPOSURE
        over(3, RNE_BUSY_ABOVE_PCT) -> RneClass.BUSY_URBAN_HIGH_TRAFFIC
        over(2, RNE_DOMINANT_ABOVE_PCT) -> RneClass.MODERATE_URBAN_COMMERCIAL
        over(1, RNE_DOMINANT_ABOVE_PCT) -> RneClass.CALM_RESIDENTIAL
        over(0, RNE_DOMINANT_ABOVE_PCT) -> RneClass.QUIET
        else -> RneClass.MIXED
    }
}
