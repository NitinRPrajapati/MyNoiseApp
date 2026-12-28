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

/**
 * The golden files in test resources were written by the app before export options existed. Since
 * then the info file has only gained the NEI, RNE and interpretation rows, which [ADDED_INFO_ROWS] lists,
 * and lost the health effects row, [REMOVED_INFO_ROW].
 */
class ExportOptionsTest {
    private val started = 1_766_000_000_000L
    private val bands = ThirdOctaveBand.forSampleRate(48_000)

    private fun sample(n: Int, speed: Float?, located: Boolean = true) = RecordedSample(
        LevelSample(60.04 + n, DoubleArray(bands.size) { 30.0 + it }),
        SampleTag(started + n * 1000L, if (located) GeoFix(23.0225, 72.5714, 4.2f, speed, 53.0, 0) else null, 90, n != 2),
    )

    /** The same record the golden files were written from. */
    private val record = record(AreaType.RESIDENTIAL)

    private fun record(area: AreaType?) = MeasurementRecord(
        listOf(sample(1, 1f), sample(2, 2f), sample(3, null, false)), bands, SamplingMode.SLOW, InputPath.UNPROCESSED,
        Calibration(
            CalibrationMethod.CLASS_2_METER,
            listOf(CalibrationPoint(70.0, 66.5), CalibrationPoint(85.0, 81.0)),
            InputPath.UNPROCESSED,
            started - 5000,
        ),
        1.5, started, area, listOf("device_model" to "Model \"X\", 5G"), ZoneId.of("Asia/Kolkata"),
    )

    private fun golden(name: String) = javaClass.getResource("/golden/$name")!!.readText()

    private fun written(write: (Appendable) -> Unit) = StringBuilder().also(write).toString()

    @Test
    fun defaults_writeExactlyTheFilesOfEarlierVersions() {
        assertEquals(golden("golden.csv"), written { record.writeCsv(it, ExportOptions()) })
        assertEquals(golden("golden.geojson"), written { record.writeGeoJson(it, ExportOptions()) })
        val info = written { record.writeInfo(it, ExportOptions()) }
        val expected = golden("golden_info.csv").split("\r\n").filterNot { it.substringBefore(',') == REMOVED_INFO_ROW }
        assertEquals(expected.joinToString("\r\n"), info.split("\r\n").filterNot { it.substringBefore(',') in ADDED_INFO_ROWS }.joinToString("\r\n"))
    }

    private fun infoRows(record: MeasurementRecord) =
        written { record.writeInfo(it) }.lines().filter { it.isNotEmpty() }.associate { it.substringBefore(',') to it.substringAfter(',').trimEnd('\r') }

    @Test
    fun info_hasNeiAndRne() {
        val rows = infoRows(record)
        assertEquals("1.380", rows["noise_exposure_index"]) // 62.1 dB(A) / 45 dB(A), the residential night limit
        assertEquals("3", rows["rne_seconds"])
        assertEquals(listOf("0.0", "0.0", "100.0", "0.0", "0.0"), RNE_ROWS.map { rows[it] }) // 61, 62, 63 dB(A)
        // The rows follow the limit difference, in this order.
        val names = rows.keys.toList()
        assertEquals(ADDED_INFO_ROWS, names.subList(names.indexOf(ABOVE_LIMIT_DB) + 1, names.indexOf(ABOVE_LIMIT_DB) + 1 + ADDED_INFO_ROWS.size))
    }

    @Test
    fun info_hasInterpretationClasses() {
        // NC 1.6 dB, TNI 37.6, NPL 63.7 dB, LAeq 62.1 dB(A) is 38 % above the 45 dB(A) limit, all at 55-65 dB(A).
        assertEquals(
            listOf("PURE_RESIDENTIAL_SILENCE", "ACCEPTABLE_LOW_ANNOYANCE", "ACCEPTABLE", "5 to 15", "HIGH", "MODERATE_URBAN_COMMERCIAL"),
            CLASS_ROWS.map { infoRows(record)[it] },
        )
    }

    @Test
    fun info_withoutArea_leavesNeiEmpty() {
        val rows = infoRows(record(area = null))
        assertEquals("", rows["noise_exposure_index"])
        assertEquals("", rows["nei_class"])
        assertEquals("MODERATE_URBAN_COMMERCIAL", rows["rne_class"])
        assertEquals("100.0", rows["rne_55_65_pct"]) // RNE needs no limit
    }

    private companion object {
        val RNE_ROWS = listOf("rne_under_45_pct", "rne_45_55_pct", "rne_55_65_pct", "rne_65_75_pct", "rne_75_plus_pct")
        val CLASS_ROWS = listOf("nc_class", "tni_class", "npl_class", "npl_annoyed", "nei_class", "rne_class")
        const val REMOVED_INFO_ROW = "who_long_term_risks"
        val ADDED_INFO_ROWS = listOf("noise_exposure_index", "rne_seconds") + RNE_ROWS + CLASS_ROWS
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
