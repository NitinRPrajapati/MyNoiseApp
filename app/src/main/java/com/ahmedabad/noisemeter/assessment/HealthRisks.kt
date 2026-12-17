package com.ahmedabad.noisemeter.assessment

import kotlin.math.pow
import kotlin.math.roundToInt

/** Health effects of noise that WHO gives levels for, most severe first. */
enum class HealthRisk { HEARING, HEART, SLEEP, ANNOYANCE }

/** WHO safe listening advice: 80 dB for 40 hours a week, and hearing damage is unlikely below that. */
private const val HEARING_DB = 80.0
private const val HEARING_WEEKLY_MINUTES = 40 * 60

/** Road traffic, WHO Environmental Noise Guidelines 2018: heart disease risk is 5 % higher at this Lden. */
private const val HEART_DAY_DB = 59.3

/** WHO Night Noise Guidelines 2009: the risk of cardiovascular disease increases above this. */
private const val HEART_NIGHT_DB = 55.0

/** Road traffic, WHO 2018 recommendations: Lnight and Lden. */
private const val SLEEP_DB = 45.0
private const val ANNOYANCE_DB = 53.0

/**
 * Effects to expect if [laeqDb] were the usual level at a place for years. WHO's daytime levels are
 * Lden, a yearly average over day, evening and night; a short measurement can only stand in for it.
 */
fun healthRisks(laeqDb: Double, period: LimitPeriod): List<HealthRisk> {
    val shownDb = (laeqDb * 10).roundToInt() / 10.0 // agrees with the level on screen
    val night = period == LimitPeriod.NIGHT
    return HealthRisk.entries.filter {
        when (it) {
            HealthRisk.HEARING -> shownDb >= HEARING_DB
            HealthRisk.HEART -> if (night) shownDb > HEART_NIGHT_DB else shownDb >= HEART_DAY_DB
            HealthRisk.SLEEP -> night && shownDb > SLEEP_DB
            HealthRisk.ANNOYANCE -> !night && shownDb > ANNOYANCE_DB
        }
    }
}

/** Minutes a week that are safe for hearing at this level; every 3 dB more halves the time. */
fun safeMinutesPerWeek(laeqDb: Double): Double = HEARING_WEEKLY_MINUTES * 2.0.pow((HEARING_DB - laeqDb) / 3)
