package com.ahmedabad.noisemeter.storage

import com.ahmedabad.noisemeter.acoustics.LevelSample
import com.ahmedabad.noisemeter.acoustics.SamplingMode
import com.ahmedabad.noisemeter.acoustics.ThirdOctaveBand
import com.ahmedabad.noisemeter.assessment.AreaType
import com.ahmedabad.noisemeter.calibration.Calibration
import com.ahmedabad.noisemeter.calibration.CalibrationMethod
import com.ahmedabad.noisemeter.calibration.CalibrationPoint
import com.ahmedabad.noisemeter.location.GeoFix
import com.ahmedabad.noisemeter.measurement.InputPath
import com.ahmedabad.noisemeter.measurement.RecordedSample
import com.ahmedabad.noisemeter.measurement.SampleTag
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The golden files in test resources were written by the app before export options existed. */
class ExportOptionsTest {
    private val started = 1_766_000_000_000L
    private val bands = ThirdOctaveBand.forSampleRate(48_000)

    private fun sample(n: Int, speed: Float?, located: Boolean = true) = RecordedSample(
        LevelSample(60.04 + n, DoubleArray(bands.size) { 30.0 + it }),
        SampleTag(started + n * 1000L, if (located) GeoFix(23.0225, 72.5714, 4.2f, speed, 53.0, 0) else null, 90, n != 2),
    )

    /** The same record the golden files were written from. */
    private val record = MeasurementRecord(
        listOf(sample(1, 1f), sample(2, 2f), sample(3, null, false)), bands, SamplingMode.SLOW, InputPath.UNPROCESSED,
        Calibration(
            CalibrationMethod.CLASS_2_METER,
            listOf(CalibrationPoint(70.0, 66.5), CalibrationPoint(85.0, 81.0)),
            InputPath.UNPROCESSED,
            started - 5000,
        ),
        1.5, started, AreaType.RESIDENTIAL, listOf("device_model" to "Model \"X\", 5G"), ZoneId.of("Asia/Kolkata"),
    )

    private fun golden(name: String) = javaClass.getResource("/golden/$name")!!.readText()

    private fun written(write: (Appendable) -> Unit) = StringBuilder().also(write).toString()

    @Test
    fun defaults_writeExactlyTheFilesOfEarlierVersions() {
        assertEquals(golden("golden.csv"), written { record.writeCsv(it, ExportOptions()) })
        assertEquals(golden("golden.geojson"), written { record.writeGeoJson(it, ExportOptions()) })
        assertEquals(golden("golden_info.csv"), written { record.writeInfo(it, ExportOptions()) })
    }

    private fun header(options: ExportOptions) = written { record.writeCsv(it, options) }.lineSequence().first().split(",")

    private fun infoNames(options: ExportOptions) =
        written { record.writeInfo(it, options) }.lines().filter { it.isNotEmpty() }.map { it.substringBefore(',') }

    @Test
    fun timestampFormat_keepsOnlyTheChosenColumn() {
        val defaults = header(ExportOptions())
        assertEquals(defaults - "time_local", header(ExportOptions(timestamps = TimestampFormat.UTC)))
        assertEquals(defaults - "time_utc", header(ExportOptions(timestamps = TimestampFormat.LOCAL)))
    }

    @Test
    fun highSpeedTagging_canBeLeftOut() {
        val options = ExportOptions(tagHighSpeed = false)
        assertEquals(header(ExportOptions()) - "high_speed", header(options))
        assertEquals(infoNames(ExportOptions()) - "samples_high_speed", infoNames(options))
        val json = written { record.writeGeoJson(it, options) }
        assertFalse("high_speed" in json)
    }

    @Test
    fun deviceDetails_canBeLeftOut() {
        val names = infoNames(ExportOptions(deviceDetails = false))
        assertFalse("device_model" in names)
        assertTrue("audio_input" in names)
        assertEquals(infoNames(ExportOptions()) - "device_model", names)
    }
}
