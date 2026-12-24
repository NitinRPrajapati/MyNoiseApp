package com.ahmedabad.noisemeter.results

import com.ahmedabad.noisemeter.assessment.AreaType
import com.ahmedabad.noisemeter.assessment.LimitPeriod
import com.ahmedabad.noisemeter.assessment.QualityFinding
import com.ahmedabad.noisemeter.storage.SavedMeasurement
import com.ahmedabad.noisemeter.storage.SavedPosition
import com.ahmedabad.noisemeter.storage.parseCsvLine
import com.ahmedabad.noisemeter.storage.readDetails
import java.io.File
import org.junit.Assert.assertEquals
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
}
