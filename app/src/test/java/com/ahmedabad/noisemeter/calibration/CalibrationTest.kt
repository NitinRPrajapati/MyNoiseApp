package com.ahmedabad.noisemeter.calibration

import com.ahmedabad.noisemeter.measurement.InputPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalibrationTest {
    private fun calibration(vararg points: Pair<Double, Double>) = Calibration(
        CalibrationMethod.CLASS_1_METER,
        points.map { (reference, device) -> CalibrationPoint(reference, device) },
        InputPath.UNPROCESSED,
        0,
    )

    private fun gain(reference: Double, device: Double) = calibration(reference to device).gainDb

    @Test
    fun gain_addedToTheDeviceLevel_givesTheReferenceLevel() {
        assertEquals(3.5, gain(reference = 74.0, device = 70.5), 1e-9)
        // More sensitive phone: adding the negative gain lowers the reading.
        assertEquals(-4.0, gain(reference = 70.0, device = 74.0), 1e-9)
    }

    @Test
    fun severalLevels_useTheMeanGain() {
        val calibration = calibration(55.0 to 51.0, 70.0 to 66.5, 85.0 to 81.5)
        assertEquals(3.667, calibration.gainDb, 1e-3)
        assertEquals(0.5, calibration.gainSpreadDb, 1e-9)
        assertEquals(30.0, calibration.levelRangeDb, 1e-9)
    }

    @Test
    fun linearity_needsLevelsFarEnoughApart() {
        assertEquals(Linearity.NOT_CHECKED, calibration(70.0 to 67.0).linearity)
        assertEquals(Linearity.NOT_CHECKED, calibration(70.0 to 67.0, 84.9 to 81.9).linearity)
        assertEquals(Linearity.LINEAR, calibration(70.0 to 67.0, 85.0 to 82.0).linearity)
    }

    @Test
    fun linearity_failsWhenGainsDifferByMoreThanTwoDb() {
        // Automatic gain control: loud sound is held down, so the phone needs more gain there.
        assertEquals(Linearity.NOT_LINEAR, calibration(55.0 to 52.0, 85.0 to 79.9).linearity)
        assertEquals(Linearity.LINEAR, calibration(55.0 to 52.0, 85.0 to 80.0).linearity)
        // Close levels cannot prove linearity, but can disprove it.
        assertEquals(Linearity.NOT_LINEAR, calibration(70.0 to 67.0, 72.0 to 66.0).linearity)
    }

    @Test
    fun points_surviveEncoding() {
        val points = listOf(CalibrationPoint(55.25, 51.0), CalibrationPoint(85.0, 81.125))
        assertEquals(points, decodePoints(encodePoints(points)))
        for (text in listOf("", "55", "55:51:1", "55:x", "55:51;")) {
            assertNull(text, decodePoints(text))
        }
    }

    @Test
    fun referenceLevel_acceptsPointAndComma() {
        assertEquals(74.2, parseReferenceLevel(" 74.2 ")!!, 1e-9)
        assertEquals(74.2, parseReferenceLevel("74,2")!!, 1e-9)
    }

    @Test
    fun referenceLevel_rejectsImplausibleInput() {
        for (text in listOf("", "abc", "742", "7.4", "-74", "NaN", "7,4,2")) {
            assertNull(text, parseReferenceLevel(text))
        }
    }
}
