package com.ahmedabad.noisemeter.calibration

import com.ahmedabad.noisemeter.measurement.InputPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalibrationTest {
    private fun gain(reference: Double, device: Double) =
        Calibration(CalibrationMethod.CLASS_1_METER, reference, device, InputPath.UNPROCESSED, 0).gainDb

    @Test
    fun gain_addedToTheDeviceLevel_givesTheReferenceLevel() {
        assertEquals(3.5, gain(reference = 74.0, device = 70.5), 1e-9)
        // More sensitive phone: adding the negative gain lowers the reading.
        assertEquals(-4.0, gain(reference = 70.0, device = 74.0), 1e-9)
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
