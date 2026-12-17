package com.ahmedabad.noisemeter.location

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoFixTest {
    private fun fix(speedMps: Float? = null, timeMillis: Long = 0) =
        GeoFix(23.03, 72.58, 4f, speedMps, null, timeMillis)

    @Test
    fun highSpeed_startsAboveFiveKmPerHour() {
        assertFalse(fix(speedMps = null).isHighSpeed)
        assertFalse(fix(speedMps = 1.38f).isHighSpeed) // 4.97 km/h
        assertTrue(fix(speedMps = 1.40f).isHighSpeed) // 5.04 km/h
    }

    @Test
    fun heading_worksFlatAndUpright() {
        val flatFacingNorth = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)
        val flatFacingEast = floatArrayOf(0f, 1f, 0f, -1f, 0f, 0f, 0f, 0f, 1f)
        val uprightCameraNorth = floatArrayOf(1f, 0f, 0f, 0f, 0f, -1f, 0f, 1f, 0f)
        assertEquals(0, headingDegrees(flatFacingNorth))
        assertEquals(90, headingDegrees(flatFacingEast))
        assertEquals(0, headingDegrees(uprightCameraNorth))
    }

    @Test
    fun position_isWrongFaceDownOrUpsideDown() {
        assertTrue(isHeldCorrectly(floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f))) // flat, screen up
        assertTrue(isHeldCorrectly(floatArrayOf(1f, 0f, 0f, 0f, 0f, -1f, 0f, 1f, 0f))) // upright
        assertTrue(isHeldCorrectly(floatArrayOf(0f, 0f, 1f, 0f, 1f, 0f, -1f, 0f, 0f))) // on its side
        assertFalse(isHeldCorrectly(floatArrayOf(-1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, -1f))) // face down
        assertFalse(isHeldCorrectly(floatArrayOf(1f, 0f, 0f, 0f, 0f, 1f, 0f, -1f, 0f))) // upside down
    }

    @Test
    fun heading_staysWithinRangeAfterDeclination() {
        val north = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)
        assertEquals(358, headingDegrees(north, declinationDeg = -2f))
        assertEquals(0, headingDegrees(north, declinationDeg = -0.4f))
    }

    @Test
    fun track_getsOnePointPerFix() {
        val first = fix(timeMillis = 1000)
        val second = fix(timeMillis = 2000)
        val track = emptyList<TrackPoint>()
            .extendedWith(null, 50.0)
            .extendedWith(first, 60.0)
            .extendedWith(first, 65.0)
            .extendedWith(second, 70.0)
        assertEquals(listOf(TrackPoint(first, 60.0), TrackPoint(second, 70.0)), track)
    }
}
