package com.ahmedabad.noisemeter.assessment

import com.ahmedabad.noisemeter.assessment.HealthRisk.ANNOYANCE
import com.ahmedabad.noisemeter.assessment.HealthRisk.HEARING
import com.ahmedabad.noisemeter.assessment.HealthRisk.HEART
import com.ahmedabad.noisemeter.assessment.HealthRisk.SLEEP
import org.junit.Assert.assertEquals
import org.junit.Test

class HealthRisksTest {
    @Test
    fun day_followsTheWhoLevels() {
        assertEquals(emptyList<HealthRisk>(), healthRisks(53.04, LimitPeriod.DAY)) // shown as 53.0
        assertEquals(listOf(ANNOYANCE), healthRisks(53.1, LimitPeriod.DAY))
        assertEquals(listOf(ANNOYANCE), healthRisks(59.2, LimitPeriod.DAY))
        assertEquals(listOf(HEART, ANNOYANCE), healthRisks(59.3, LimitPeriod.DAY))
        assertEquals(listOf(HEARING, HEART, ANNOYANCE), healthRisks(80.0, LimitPeriod.DAY))
    }

    @Test
    fun night_followsTheWhoLevels() {
        assertEquals(emptyList<HealthRisk>(), healthRisks(45.0, LimitPeriod.NIGHT))
        assertEquals(listOf(SLEEP), healthRisks(45.1, LimitPeriod.NIGHT))
        assertEquals(listOf(SLEEP), healthRisks(55.0, LimitPeriod.NIGHT))
        assertEquals(listOf(HEART, SLEEP), healthRisks(55.1, LimitPeriod.NIGHT))
    }

    /** Compared with the rounded times in WHO's published table. */
    @Test
    fun safeTime_matchesTheWhoTable() {
        assertEquals(40 * 60.0, safeMinutesPerWeek(80.0), 1e-9)
        assertEquals(12.5 * 60, safeMinutesPerWeek(85.0), 10.0)
        assertEquals(4 * 60.0, safeMinutesPerWeek(90.0), 3.0)
        assertEquals(75.0, safeMinutesPerWeek(95.0), 1.0)
        assertEquals(20.0, safeMinutesPerWeek(100.0), 4.0)
    }
}
