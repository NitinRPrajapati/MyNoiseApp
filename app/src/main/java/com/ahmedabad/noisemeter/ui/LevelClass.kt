package com.ahmedabad.noisemeter.ui

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.ahmedabad.noisemeter.R
import com.ahmedabad.noisemeter.acoustics.NoiseIndices
import com.ahmedabad.noisemeter.assessment.RneClass
import com.ahmedabad.noisemeter.assessment.rneClass

/**
 * Bands of LAeq in dB(A) used for colour throughout the app: map, saved list, results. They are general
 * bands, not CPCB limits. Colour is never the only signal: the class name or the number is always shown.
 *
 * @property fromDb lowest level of the class, inclusive; the next class starts where this one ends.
 * @property onColor text colour on [color], 4.9:1 or better.
 */
enum class LevelClass(
    val fromDb: Double,
    val color: Color,
    val onColor: Color,
    @param:StringRes val label: Int,
    @param:StringRes val range: Int,
) {
    QUIET(Double.NEGATIVE_INFINITY, Color(0xFF8CCFC0), Color(0xFF10202B), R.string.class_quiet, R.string.class_quiet_range),
    MODERATE(45.0, Color(0xFFEFD36A), Color(0xFF10202B), R.string.class_moderate, R.string.class_moderate_range),
    LOUD(55.0, Color(0xFFEC9A4C), Color(0xFF10202B), R.string.class_loud, R.string.class_loud_range),
    VERY_LOUD(65.0, Color(0xFFC4453D), Color.White, R.string.class_very_loud, R.string.class_very_loud_range),
    EXTREME(75.0, Color(0xFF651C4B), Color.White, R.string.class_extreme, R.string.class_extreme_range),
    ;

    companion object {
        /** Judged on the value rounded to 0.1 dB, so that it agrees with the number on screen. */
        fun of(db: Double): LevelClass {
            val shown = Math.round(db * 10) / 10.0
            return entries.last { shown >= it.fromDb }
        }

        /** How many of [levels] fall in each class, in class order. */
        fun counts(levels: DoubleArray): Map<LevelClass, Int> {
            val counts = IntArray(entries.size)
            for (level in levels) counts[of(level).ordinal]++
            return entries.associateWith { counts[it.ordinal] }
        }

        /**
         * Repartition of Noise Exposure: n_k, the number of one-second LAeq values in each class k;
         * RNE_k = n_k / N × 100. [levels] are samples of [intervalMillis] each. Null without samples, or
         * if the interval is unknown or does not divide one second.
         */
        fun repartition(levels: DoubleArray, intervalMillis: Int?): Map<LevelClass, Int>? {
            if (levels.isEmpty() || intervalMillis == null || intervalMillis <= 0 || 1000 % intervalMillis != 0) return null
            return counts(NoiseIndices.oneSecondLevels(levels, 1000 / intervalMillis))
        }

        /** The RNE class of a [repartition]. */
        fun interpretRepartition(repartition: Map<LevelClass, Int>): RneClass =
            rneClass(IntArray(entries.size) { repartition.getValue(entries[it]) })
    }
}
