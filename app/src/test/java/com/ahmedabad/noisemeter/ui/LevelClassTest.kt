package com.ahmedabad.noisemeter.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class LevelClassTest {
    @Test
    fun classes_startAtTheirLowerBoundAsDisplayed() {
        assertEquals(LevelClass.QUIET, LevelClass.of(20.0))
        assertEquals(LevelClass.QUIET, LevelClass.of(44.94)) // shown as 44.9
        assertEquals(LevelClass.MODERATE, LevelClass.of(44.96)) // shown as 45.0
        assertEquals(LevelClass.MODERATE, LevelClass.of(54.9))
        assertEquals(LevelClass.LOUD, LevelClass.of(55.0))
        assertEquals(LevelClass.VERY_LOUD, LevelClass.of(65.0))
        assertEquals(LevelClass.VERY_LOUD, LevelClass.of(74.9))
        assertEquals(LevelClass.EXTREME, LevelClass.of(75.0))
        assertEquals(LevelClass.EXTREME, LevelClass.of(120.0))
    }

    @Test
    fun counts_samplesPerClass() {
        val counts = LevelClass.counts(doubleArrayOf(40.0, 50.0, 50.0, 80.0))
        assertEquals(listOf(1, 2, 0, 0, 1), LevelClass.entries.map { counts.getValue(it) })
    }

    @Test
    fun counts_ofNothingAreZero() {
        assertEquals(0, LevelClass.counts(DoubleArray(0)).values.sum())
    }
}
