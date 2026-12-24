package com.ahmedabad.noisemeter.results

import com.ahmedabad.noisemeter.acoustics.ThirdOctaveBand
import com.ahmedabad.noisemeter.assessment.AreaType
import com.ahmedabad.noisemeter.assessment.LimitPeriod
import com.ahmedabad.noisemeter.assessment.NcClass
import com.ahmedabad.noisemeter.assessment.NeiClass
import com.ahmedabad.noisemeter.assessment.NplClass
import com.ahmedabad.noisemeter.assessment.QualityFinding
import com.ahmedabad.noisemeter.assessment.RneClass
import com.ahmedabad.noisemeter.assessment.TniClass
import com.ahmedabad.noisemeter.storage.SavedMeasurement
import com.ahmedabad.noisemeter.storage.SavedPoint
import com.ahmedabad.noisemeter.storage.SavedPosition
import com.ahmedabad.noisemeter.storage.parseCsvLine
import com.ahmedabad.noisemeter.storage.readDetails
import com.ahmedabad.noisemeter.ui.LevelClass
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SavedDetailsTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private fun golden(name: String) = javaClass.getResource("/golden/$name")!!.readText()

    /** A measurement folder laid out as MeasurementStore writes it. */
    private fun saved(info: String, csv: String? = golden("golden.csv")): SavedMeasurement {
        val folder = temporary.newFolder("noise_2025-12-18_01-03-20")
        val measurement = SavedMeasurement(folder)
        measurement.info.writeText(info)
        if (csv != null) measurement.csv.writeText(csv)
        return measurement
    }

    @Test
    fun csvLine_handlesQuotedCommasAndQuotes() {
        assertEquals(listOf("device_model", "Model \"X\", 5G"), parseCsvLine("device_model,\"Model \"\"X\"\", 5G\""))
        assertEquals(listOf("a", "", "c"), parseCsvLine("a,,c"))
    }

    @Test
    fun currentFiles_giveEveryResult() {
        val details = ResultDetails.of(readDetails(saved(golden("golden_info.csv")))!!)
        assertEquals(1_766_000_000_000L, details.startedMillis)
        assertEquals(AreaType.RESIDENTIAL, details.area)
        assertEquals(LimitPeriod.NIGHT, details.period) // 01:03 in Asia/Kolkata
        assertEquals(3, details.levels.size)
        assertEquals(61.0, details.levels[0], 0.05)
        assertNotNull(details.laeqDb)
        assertNotNull(details.trafficNoiseIndexDb)
        assertEquals(5, details.quality!!.findings.size)
        assertEquals(details.quality!!.score, details.qualityScore)
        assertEquals(details.limitDb, AreaType.RESIDENTIAL.limitDb(details.period!!))
        assertEquals(62.1 / 45, details.noiseExposureIndex!!, 1e-12)
        val repartition = details.repartition!!
        assertEquals(3, repartition.getValue(LevelClass.LOUD)) // 61, 62 and 63 dB(A), one per second
        assertEquals(3, repartition.values.sum())
        assertEquals(NcClass.PURE_RESIDENTIAL_SILENCE, details.ncInterpretation)
        assertEquals(NplClass.ACCEPTABLE, details.nplInterpretation)
        assertEquals(TniClass.ACCEPTABLE_LOW_ANNOYANCE, details.tniInterpretation)
        assertEquals(NeiClass.HIGH, details.neiInterpretation)
        assertEquals(RneClass.MODERATE_URBAN_COMMERCIAL, details.rneInterpretation)
    }

    @Test
    fun oldFiles_leaveMissingValuesUnknown() {
        val old = "field,value\r\nstarted_utc,2025-12-17T19:33:20.000Z\r\nduration_s,3.000\r\nlaeq_db,61.2\r\n"
        val details = ResultDetails.of(readDetails(saved(old, csv = null))!!)
        assertEquals(61.2, details.laeqDb!!, 1e-9)
        assertNull(details.l10Db)
        assertNull(details.area)
        assertNull(details.differenceDb)
        assertNull(details.quality)
        assertNull(details.qualityScore)
        assertEquals(0, details.levels.size)
        assertNull(details.noiseExposureIndex)
        assertNull(details.repartition)
        assertNull(details.ncInterpretation)
        assertNull(details.neiInterpretation)
        assertNull(details.rneInterpretation)
    }

    @Test
    fun quality_needsOneKnownFindingPerFactor() {
        val all = "CALIBRATED GPS_GOOD SPEED_OK POSITION_OK DURATION_SHORT"
        assertEquals(9, ResultDetails.parseQuality(all)!!.score)
        assertNull(ResultDetails.parseQuality("CALIBRATED GPS_GOOD SPEED_OK POSITION_OK")) // written before DURATION
        assertNull(ResultDetails.parseQuality("$all UNKNOWN_FINDING"))
        assertEquals(QualityFinding.DURATION_SHORT, ResultDetails.parseQuality(all)!!.findings.last())
    }

    @Test
    fun place_isTheMedianPosition() {
        val details = readDetails(saved(golden("golden_info.csv")))!!
        assertEquals(SavedPosition(23.0225, 72.5714), details.place)
    }

    @Test
    fun unreadableInfo_givesNothing() {
        assertNull(readDetails(SavedMeasurement(File(temporary.root, "missing"))))
    }

    @Test
    fun repartition_usesOneSecondLevelsInFastMode() {
        val fast = ResultDetails(
            null, null, null, AreaType.COMMERCIAL, LimitPeriod.DAY, 66.0, null, null, null, null, null, null, null, null, null,
            // Second 1 averages 40 and 50 dB(A) samples to 47.4: one value in 45-55, not four in each of two ranges.
            levels = DoubleArray(8) { if (it < 4) 40.0 else 50.0 } + DoubleArray(8) { 70.0 },
            saved = null,
            samplingIntervalMillis = 125,
        )
        val repartition = fast.repartition!!
        assertEquals(listOf(0, 1, 0, 1, 0), LevelClass.entries.map { repartition.getValue(it) })
        assertEquals(66.0 / 65, fast.noiseExposureIndex!!, 1e-12)
    }

    @Test
    fun savedSamples_giveEveryPlot() {
        val saved = readDetails(saved(golden("golden_info.csv")))!!
        // Two samples share one GPS fix; the third has none.
        assertEquals(listOf(SavedPoint(SavedPosition(23.0225, 72.5714), 61.0)), saved.points)
        assertEquals(ThirdOctaveBand.forSampleRate(48_000), saved.bands)
        assertEquals(3, saved.bandLevels.size)
        assertEquals(30.0, saved.bandLevels[0][0], 1e-9) // leq_20hz_db
        assertEquals(60.0, saved.bandLevels[0][30], 1e-9) // leq_20000hz_db

        val details = ResultDetails.of(saved)
        val chart = details.chart!!
        assertEquals(3, chart.columns.size)
        assertEquals(3000L, chart.spanMillis) // 1 s samples
        assertEquals(62.0, chart.columns[1].leqDb, 1e-9)
        assertEquals(saved.bands, details.bands)
        assertEquals(1, details.mapPoints.size)
        assertFalse(details.chartPending)
    }

    @Test
    fun missingBandColumns_leaveTheChartsEmpty() {
        val csv = "sample,laeq_db,x_longitude,y_latitude\r\n1,61.0,72.5,23.0\r\n2,62.0,72.6,23.1\r\n"
        val saved = readDetails(saved(golden("golden_info.csv"), csv))!!
        assertEquals(0, saved.bandLevels.size)
        val details = ResultDetails.of(saved)
        assertNull(details.chart)
        assertEquals(2, details.mapPoints.size) // the map does not need bands
    }

    @Test
    fun aBadBandCell_leavesTheChartsEmptyButKeepsTheLevels() {
        val lines = golden("golden.csv").split("\r\n").toMutableList()
        lines[2] = lines[2].replaceAfterLast(",", "x")
        val saved = readDetails(saved(golden("golden_info.csv"), lines.joinToString("\r\n")))!!
        assertEquals(3, saved.levels.size)
        assertEquals(0, saved.bandLevels.size)
        assertNull(ResultDetails.of(saved).chart)
    }
}
