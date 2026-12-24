package com.ahmedabad.noisemeter.assessment

import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class NoiseLimitsTest {
    @Test
    fun noiseExposureIndex_isLaeqOverTheLimit() {
        assertEquals(1.0, noiseExposureIndex(55.0, 55), 1e-12)
        assertEquals(62.7 / 55, noiseExposureIndex(62.66, 55), 1e-12) // from LAeq as displayed
        assertEquals(40.0 / 50, noiseExposureIndex(40.0, 50), 1e-12)
    }

    private val india = ZoneId.of("Asia/Kolkata")

    private fun periodAt(hour: Int, minute: Int) = LimitPeriod.at(
        LocalDateTime.of(2026, 12, 17, hour, minute).atZone(india).toInstant().toEpochMilli(),
        india,
    )

    @Test
    fun day_isFromSixToTwentyTwo() {
        assertEquals(LimitPeriod.NIGHT, periodAt(5, 59))
        assertEquals(LimitPeriod.DAY, periodAt(6, 0))
        assertEquals(LimitPeriod.DAY, periodAt(21, 59))
        assertEquals(LimitPeriod.NIGHT, periodAt(22, 0))
        assertEquals(LimitPeriod.NIGHT, periodAt(0, 0))
    }

    @Test
    fun limits_matchTheSchedule() {
        val limits = AreaType.entries.map { it.limitDb(LimitPeriod.DAY) to it.limitDb(LimitPeriod.NIGHT) }
        assertEquals(listOf(75 to 70, 65 to 55, 55 to 45, 50 to 40), limits)
    }

    @Test
    fun difference_agreesWithTheDisplayedLevel() {
        assertEquals(7.3, differenceFromLimit(62.31, 55), 1e-9)
        assertEquals(-4.9, differenceFromLimit(50.1, 55), 1e-9)
        assertEquals(0.0, differenceFromLimit(55.04, 55), 0.0) // shown as 55.0
        assertEquals(0.1, differenceFromLimit(55.06, 55), 1e-9) // shown as 55.1
    }
}
