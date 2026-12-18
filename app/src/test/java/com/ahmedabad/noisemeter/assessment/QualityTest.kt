package com.ahmedabad.noisemeter.assessment

import com.ahmedabad.noisemeter.assessment.QualityFinding.*
import com.ahmedabad.noisemeter.calibration.Calibration
import com.ahmedabad.noisemeter.calibration.CalibrationMethod
import com.ahmedabad.noisemeter.calibration.CalibrationPoint
import com.ahmedabad.noisemeter.location.GeoFix
import com.ahmedabad.noisemeter.measurement.InputPath
import com.ahmedabad.noisemeter.measurement.SampleTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QualityTest {
    private val day = 24L * 60 * 60 * 1000
    private val now = 1_000 * day

    private fun calibrated(ageDays: Int) =
        Calibration(CalibrationMethod.CLASS_1_METER, listOf(CalibrationPoint(70.0, 68.0)), InputPath.UNPROCESSED, now - ageDays * day)

    private fun tags(
        count: Int,
        accuracyM: Float? = 5f,
        speedMps: Float? = 1f,
        held: Boolean? = true,
        located: Boolean = true,
    ) = List(count) {
        SampleTag(
            now,
            if (located) GeoFix(23.0, 72.5, accuracyM, speedMps, null, 0) else null,
            headingDeg = 0,
            heldCorrectly = held,
        )
    }

    private fun findings(samples: List<SampleTag>) = assessQuality(samples, 60_000, calibrated(1)).findings

    @Test
    fun perfectMeasurement_scoresTen() {
        val quality = assessQuality(tags(60), 60_000, calibrated(1))
        assertEquals(10, quality.score)
        assertEquals(QualityRating.EXCELLENT, quality.rating)
        assertEquals(QualityFactor.entries, quality.findings.map { it.factor })
    }

    @Test
    fun worstMeasurement_scoresOne() {
        val quality = assessQuality(tags(10, accuracyM = 50f, speedMps = 5f, held = false), 2_000, null)
        assertEquals(1, quality.score)
        assertEquals(QualityRating.VERY_POOR, quality.rating)
    }

    @Test
    fun calibration_costsMostWhenMissing() {
        assertEquals(6, assessQuality(tags(60), 60_000, null).score)
        assertEquals(9, assessQuality(tags(60), 60_000, calibrated(400)).score)
        val notLinear = Calibration(
            CalibrationMethod.CLASS_1_METER,
            listOf(CalibrationPoint(55.0, 50.0), CalibrationPoint(85.0, 83.0)),
            InputPath.VOICE_RECOGNITION,
            now,
        )
        assertEquals(CALIBRATION_NOT_LINEAR, assessQuality(tags(60), 60_000, notLinear).findings.first())
        assertEquals(8, assessQuality(tags(60), 60_000, notLinear).score)
    }

    @Test
    fun gps_isJudgedByAccuracyAndGaps() {
        assertTrue(GPS_GOOD in findings(tags(10, accuracyM = 10f)))
        assertTrue(GPS_FAIR in findings(tags(10, accuracyM = 15f)))
        assertTrue(GPS_POOR in findings(tags(10, accuracyM = 30f)))
        assertTrue(GPS_INTERRUPTED in findings(tags(8) + tags(2, located = false)))
        val missing = findings(tags(10, located = false))
        assertTrue(GPS_MISSING in missing && SPEED_UNKNOWN in missing)
    }

    @Test
    fun speedAndPosition_areJudgedByTheirShareOfTheMeasurement() {
        assertTrue(SPEED_BRIEFLY_HIGH in findings(tags(95) + tags(5, speedMps = 2f)))
        assertTrue(SPEED_OFTEN_HIGH in findings(tags(70) + tags(30, speedMps = 2f)))
        assertTrue(SPEED_MOSTLY_HIGH in findings(tags(40) + tags(60, speedMps = 2f)))
        assertTrue(POSITION_OK in findings(tags(96) + tags(4, held = false)))
        assertTrue(POSITION_SOMETIMES_WRONG in findings(tags(80) + tags(20, held = false)))
        assertTrue(POSITION_MOSTLY_WRONG in findings(tags(40) + tags(60, held = false)))
        assertTrue(POSITION_UNKNOWN in findings(tags(10, held = null)))
    }

    @Test
    fun duration_shouldBeThirtySeconds() {
        fun at(millis: Long) = assessQuality(tags(10), millis, calibrated(1)).findings.last()
        assertEquals(DURATION_OK, at(30_000))
        assertEquals(DURATION_SHORT, at(29_000))
        assertEquals(DURATION_VERY_SHORT, at(9_000))
    }
}
