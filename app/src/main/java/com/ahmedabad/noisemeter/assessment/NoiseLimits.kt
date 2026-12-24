package com.ahmedabad.noisemeter.assessment

import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

/** Periods of the Noise Pollution (Regulation and Control) Rules, 2000: day is 6 am to 10 pm. */
enum class LimitPeriod {
    DAY,
    NIGHT;

    companion object {
        fun at(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): LimitPeriod =
            if (Instant.ofEpochMilli(epochMillis).atZone(zone).hour in 6..21) DAY else NIGHT
    }
}

/**
 * Area categories with their ambient noise limits in dB(A) Leq, from the schedule of the same rules.
 * Airports have separate limits, which are not covered here.
 */
enum class AreaType(val dayLimitDb: Int, val nightLimitDb: Int) {
    INDUSTRIAL(75, 70),
    COMMERCIAL(65, 55),
    RESIDENTIAL(55, 45),
    SILENCE(50, 40);

    fun limitDb(period: LimitPeriod): Int = when (period) {
        LimitPeriod.DAY -> dayLimitDb
        LimitPeriod.NIGHT -> nightLimitDb
    }
}

/**
 * Noise Exposure Index, NEI = LAeq,T / Llimit, with Llimit the CPCB limit of the area for the period.
 * Above 1 means above the limit. From the level as displayed, to 0.1 dB, like [differenceFromLimit].
 */
fun noiseExposureIndex(laeqDb: Double, limitDb: Int): Double = (laeqDb * 10).roundToInt() / 10.0 / limitDb

/** How far a level is above (positive) or below its limit, from the level as displayed, to 0.1 dB. */
fun differenceFromLimit(laeqDb: Double, limitDb: Int): Double = ((laeqDb * 10).roundToInt() - limitDb * 10) / 10.0
