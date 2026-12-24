package com.ahmedabad.noisemeter.assessment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class NoiseInterpretationTest {
    @Test
    fun nc_boundaries() {
        assertEquals(NcClass.PURE_RESIDENTIAL_SILENCE, ncClass(0.0))
        assertEquals(NcClass.PURE_RESIDENTIAL_SILENCE, ncClass(4.999))
        assertEquals(NcClass.MODERATE_SUBURBAN_ROADS, ncClass(5.0)) // boundary goes up
        assertEquals(NcClass.MODERATE_SUBURBAN_ROADS, ncClass(15.0)) // 15 included
        assertEquals(NcClass.HIGH_TRAFFIC_NEARBY, ncClass(15.001))
        assertEquals(NcClass.HIGH_TRAFFIC_NEARBY, ncClass(40.0))
    }

    @Test
    fun ncClass_usesTheUnroundedValue() {
        // Shown as 15.0 dB, but above 15.
        assertEquals(NcClass.HIGH_TRAFFIC_NEARBY, ncClass(15.04))
    }

    @Test
    fun tni_boundaries() {
        assertEquals(TniClass.ACCEPTABLE_LOW_ANNOYANCE, tniClass(-12.0)) // negative values included
        assertEquals(TniClass.ACCEPTABLE_LOW_ANNOYANCE, tniClass(73.999))
        assertEquals(TniClass.MODERATE_ANNOYANCE, tniClass(74.0))
        assertEquals(TniClass.MODERATE_ANNOYANCE, tniClass(85.0)) // 85 included
        assertEquals(TniClass.HIGH_SEVERE_DISSATISFACTION, tniClass(85.001))
    }

    @Test
    fun npl_boundaries() {
        assertEquals(NplClass.CALM, nplClass(59.999))
        assertEquals(NplClass.ACCEPTABLE, nplClass(60.0))
        assertEquals(NplClass.ACCEPTABLE, nplClass(74.999))
        assertEquals(NplClass.MODERATE, nplClass(75.0))
        assertEquals(NplClass.MODERATE, nplClass(84.999))
        assertEquals(NplClass.CRITICAL, nplClass(85.0))
        assertEquals(NplClass.CRITICAL, nplClass(100.0)) // 100 included
        assertEquals(NplClass.EXTREME, nplClass(100.001))
    }

    @Test
    fun npl_annoyedShares() {
        assertEquals(
            listOf("under 5", "5 to 15", "15 to 35", "35 to 70", "over 70"),
            NplClass.entries.map { it.annoyedCode },
        )
    }

    @Test
    fun nei_boundaries() {
        assertEquals(NeiClass.NO_ANNOYANCE, neiClass(-30.0)) // below the limit
        assertEquals(NeiClass.NO_ANNOYANCE, neiClass(1.999))
        assertEquals(NeiClass.TOLERABLE, neiClass(2.0))
        assertEquals(NeiClass.TOLERABLE, neiClass(9.999))
        assertEquals(NeiClass.NOTICEABLE, neiClass(10.0))
        assertEquals(NeiClass.NOTICEABLE, neiClass(24.999))
        assertEquals(NeiClass.HIGH, neiClass(25.0))
        assertEquals(NeiClass.HIGH, neiClass(55.0)) // 55 included
        assertEquals(NeiClass.SEVERE_CRITICAL, neiClass(55.001))
    }

    @Test
    fun nei_percentAboveLimit_isExactOnBoundaries() {
        assertEquals(0.0, neiPercentAboveLimit(55.0, 55), 0.0)
        assertEquals(2.0, neiPercentAboveLimit(51.0, 50), 0.0)
        assertEquals(10.0, neiPercentAboveLimit(60.5, 55), 0.0)
        assertEquals(55.0, neiPercentAboveLimit(62.0, 40), 0.0)
        // It is (NEI - 1) x 100 for the same LAeq and limit.
        assertEquals((noiseExposureIndex(74.8, 55) - 1) * 100, neiPercentAboveLimit(74.8, 55), 1e-9)

        assertEquals(NeiClass.NO_ANNOYANCE, neiClass(50.9, 50)) // 1.8 %
        assertEquals(NeiClass.TOLERABLE, neiClass(51.0, 50)) // exactly 2 %
        assertEquals(NeiClass.NOTICEABLE, neiClass(60.5, 55)) // exactly 10 %
        assertEquals(NeiClass.HIGH, neiClass(68.75, 55)) // shown as 68.8: 25.1 %
        assertEquals(NeiClass.HIGH, neiClass(62.0, 40)) // exactly 55 %
        assertEquals(NeiClass.SEVERE_CRITICAL, neiClass(62.1, 40))
        assertEquals(NeiClass.NO_ANNOYANCE, neiClass(40.0, 55)) // below the limit
    }

    /** Seconds in each band: under 45, 45-55, 55-65, 65-75, 75 or more; 100 in all, so counts are %. */
    private fun rne(vararg seconds: Int) = rneClass(seconds)

    @Test
    fun rne_eachClass() {
        assertEquals(RneClass.CRITICAL_NOISE_EXPOSURE, rne(0, 49, 25, 0, 26))
        assertEquals(RneClass.BUSY_URBAN_HIGH_TRAFFIC, rne(0, 0, 59, 41, 0))
        assertEquals(RneClass.MODERATE_URBAN_COMMERCIAL, rne(0, 49, 51, 0, 0))
        assertEquals(RneClass.CALM_RESIDENTIAL, rne(0, 51, 49, 0, 0))
        assertEquals(RneClass.QUIET, rne(51, 49, 0, 0, 0))
    }

    @Test
    fun rne_thresholdsAreStrict() {
        assertEquals(RneClass.MIXED, rne(0, 50, 25, 0, 25)) // exactly 25 %, 50 %: no match
        assertEquals(RneClass.MODERATE_URBAN_COMMERCIAL, rne(0, 0, 60, 40, 0)) // exactly 40 % is not busy
        assertEquals(RneClass.MIXED, rne(0, 0, 50, 40, 10)) // 50 % is not over 50 %, 40 % not over 40 %
        assertEquals(RneClass.MIXED, rne(50, 50, 0, 0, 0))
        assertEquals(RneClass.MIXED, rne(0, 0, 0, 0, 0))
    }

    @Test
    fun rne_firstMatchWins() {
        // 26 % at 75 or more is critical although 45-55 dominates; 41 % at 65-75 is busy before 59 % at 55-65.
        assertEquals(RneClass.CRITICAL_NOISE_EXPOSURE, rne(0, 74, 0, 0, 26))
        assertEquals(RneClass.BUSY_URBAN_HIGH_TRAFFIC, rne(0, 0, 59, 41, 0))
        assertEquals(RneClass.CRITICAL_NOISE_EXPOSURE, rne(0, 0, 0, 74, 26))
    }

    @Test
    fun rne_comparesSharesExactlyForAnyTotal() {
        assertEquals(RneClass.BUSY_URBAN_HIGH_TRAFFIC, rne(0, 0, 0, 3, 1)) // 1 of 4 is exactly 25 %: not critical
        assertEquals(RneClass.CRITICAL_NOISE_EXPOSURE, rne(0, 0, 0, 2, 1)) // 1 of 3 is 33 %
        assertEquals(RneClass.MIXED, rne(1, 1, 1, 0, 0)) // a third each
    }

    @Test
    fun rne_needsFiveBands() {
        assertThrows(IllegalArgumentException::class.java) { rneClass(IntArray(4)) }
    }

    @Test
    fun severities_runFromLowToSevere() {
        assertEquals(listOf(0, 2, 4), NcClass.entries.map { it.severity })
        assertEquals(listOf(0, 2, 4), TniClass.entries.map { it.severity })
        assertEquals(listOf(0, 1, 2, 3, 4), NplClass.entries.map { it.severity })
        assertEquals(listOf(0, 1, 2, 3, 4), NeiClass.entries.map { it.severity })
        assertEquals(listOf(4, 3, 2, 1, 0, null), RneClass.entries.map { it.severity })
    }
}
