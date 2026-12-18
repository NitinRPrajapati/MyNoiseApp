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
import java.io.File
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

class MeasurementStoreTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val started = 1_766_000_000_000L // 2025-12-17T19:33:20Z
    private val bands = ThirdOctaveBand.forSampleRate(48_000)

    private fun sample(number: Int, speedMps: Float?, located: Boolean = true) = RecordedSample(
        LevelSample(60.04, DoubleArray(bands.size) { 30.0 + it }),
        SampleTag(
            started + number * 1000L,
            if (located) GeoFix(23.0225, 72.5714, 4.2f, speedMps, 53.0, 0) else null,
            headingDeg = 90,
        ),
    )

    private fun record(startedMillis: Long = started, calibration: Calibration? = null) = MeasurementRecord(
        samples = listOf(sample(1, 1f), sample(2, 2f), sample(3, null, located = false)),
        bands = bands,
        mode = SamplingMode.SLOW,
        inputPath = InputPath.UNPROCESSED,
        calibration = calibration,
        heightM = 1.5,
        startedMillis = startedMillis,
        area = AreaType.RESIDENTIAL,
        device = listOf("device_model" to "Model \"X\", 5G"),
        zone = ZoneId.of("Asia/Kolkata"),
    )

    private fun rows(write: (Appendable) -> Unit) =
        StringBuilder().also(write).toString().removeSuffix("\r\n").split("\r\n")

    @Test
    fun csv_hasEveryFieldForEverySample() {
        val rows = rows(record()::writeCsv).map { it.split(",") }
        assertEquals(4, rows.size)
        assertTrue(rows.all { it.size == 13 + bands.size })
        val first = rows[0].zip(rows[1]).toMap()
        assertEquals("2025-12-17T19:33:21.000Z", first["time_utc"])
        assertEquals("01:03:21:000", first["time_local"])
        assertEquals("60.0", first["laeq_db"])
        assertEquals("72.5714000", first["x_longitude"])
        assertEquals("23.0225000", first["y_latitude"])
        assertEquals("1.50", first["height_above_ground_m"])
        assertEquals("false", first["high_speed"])
        assertEquals("32.0", first["leq_31.5hz_db"])
        assertEquals("47.0", first["leq_1000hz_db"])
        assertEquals("true", rows[0].zip(rows[2]).toMap()["high_speed"])
        val unlocated = rows[0].zip(rows[3]).toMap()
        assertEquals("", unlocated["x_longitude"])
        assertEquals("", unlocated["high_speed"])
    }

    @Test
    fun numbers_useADecimalPointInEveryLanguage() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            assertEquals("60.0", rows(record()::writeCsv)[1].split(",")[3])
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test
    fun geoJson_isValidAndKeepsSamplesWithoutLocation() {
        val json = StringBuilder().also(record()::writeGeoJson).toString()
        val features = FeatureCollection.fromJson(json).features()!!
        assertEquals(3, features.size)
        val point = features[0].geometry() as Point
        assertEquals(72.5714, point.longitude(), 1e-9)
        assertEquals(23.0225, point.latitude(), 1e-9)
        assertEquals(60.0, features[0].getNumberProperty("laeq_db").toDouble(), 1e-9)
        assertTrue(features[1].getBooleanProperty("high_speed"))
        assertNull(features[2].geometry())
    }

    @Test
    fun info_describesTheSession() {
        val calibration = Calibration(CalibrationMethod.CLASS_1_METER, listOf(CalibrationPoint(70.0, 73.5)), InputPath.UNPROCESSED, started)
        val info = rows(record(calibration = calibration)::writeInfo)
        assertTrue("duration_s,3.000" in info)
        assertTrue("average_speed_mps,1.50" in info)
        assertTrue("samples_without_gps,1" in info)
        assertTrue("samples_high_speed,1" in info)
        assertTrue("cpcb_period,NIGHT" in info) // 01:03 in India
        assertTrue("cpcb_limit_db,45" in info)
        // GPS lost for 1 of 3 samples, half of the known speeds high, no position, 3 s long
        assertTrue("quality_score,4" in info)
        assertTrue("who_long_term_risks,HEART SLEEP" in info)
        assertTrue("above_cpcb_limit_db,15.0" in info)
        assertTrue("calibration_method,CLASS_1_METER" in info)
        assertTrue("calibration_gain_db,-3.5" in info)
        assertTrue("calibration_reference_db,70.0" in info)
        assertTrue("calibration_linearity,NOT_CHECKED" in info)
        assertTrue("device_model,\"Model \"\"X\"\", 5G\"" in info)
    }

    @Test
    fun savedMeasurements_areListedNewestFirstAndCanBeDeleted() {
        val store = MeasurementStore(temporary.newFolder())
        assertTrue(store.list().isEmpty())
        assertTrue(runBlocking { store.save(record()).await() })
        assertTrue(runBlocking { store.save(record(started + 60_000)).await() })

        val (newest, oldest) = store.list()
        assertEquals(started + 60_000, newest.startedMillis)
        assertEquals(3000L, oldest.durationMillis)
        assertEquals(60.0, oldest.laeqDb!!, 1e-9)
        assertTrue(oldest.csv.isFile && oldest.geoJson.isFile && oldest.info.isFile)

        assertTrue(store.delete(newest))
        assertEquals(listOf(oldest), store.list())
    }

    @Test
    fun updateInfo_changesTheAreaButDoesNotBringBackADeletedMeasurement() {
        val store = MeasurementStore(temporary.newFolder())
        val changed = record().withArea(AreaType.SILENCE)
        runBlocking { store.save(record()).await() }
        assertTrue(runBlocking { store.updateInfo(changed).await() })
        val saved = store.list().single()
        assertTrue("area_type,SILENCE" in saved.info.readLines())
        assertEquals(3, saved.folder.list()!!.size)

        store.delete(saved)
        assertTrue(runBlocking { store.updateInfo(changed).await() })
        assertTrue(store.list().isEmpty())
    }

    /** Writes [record]'s journal, and copies it to a new folder as if the app had been restarted there. */
    private fun interrupted(record: MeasurementRecord): File {
        val running = temporary.newFolder()
        var available = 1
        val journal = MeasurementStore(running).openJournal(
            record.startedMillis, { record.samples.subList(it, available) },
        ) { record }
        journal.catchUp()
        available = record.samples.size
        journal.catchUp()
        journal.catchUp() // nothing new
        assertEquals(0, runBlocking { MeasurementStore(running).recover().await() }) // still running
        return temporary.newFolder().also { running.copyRecursively(it, overwrite = true) }
    }

    @Test
    fun interruptedMeasurement_isRecoveredWithIdenticalFiles() {
        val calibration = Calibration(
            CalibrationMethod.CLASS_1_METER,
            listOf(CalibrationPoint(55.0, 58.5), CalibrationPoint(85.0, 88.2)),
            InputPath.UNPROCESSED,
            started,
        )
        val record = record(calibration = calibration)
        val root = interrupted(record)
        val store = MeasurementStore(root)
        assertTrue(store.list().isEmpty())
        assertEquals(1, runBlocking { store.recover().await() })

        val saved = store.list().single()
        assertEquals(rows(record::writeCsv), saved.csv.readLines())
        assertEquals(rows(record::writeInfo), saved.info.readLines())
        assertEquals(listOf(saved.folder), root.listFiles()!!.toList())
        assertEquals(0, runBlocking { store.recover().await() })
    }

    @Test
    fun recovery_dropsACutOffSampleAndUnreadableJournals() {
        val root = interrupted(record())
        val journal = root.listFiles()!!.single()
        val bytes = journal.readBytes()
        journal.writeBytes(bytes.copyOf(bytes.size - 5))
        File(root, ".journal_1").writeBytes(bytes.copyOf(20))
        File(root, ".journal_2").writeBytes(ByteArray(0))
        val store = MeasurementStore(root)
        assertEquals(1, runBlocking { store.recover().await() })
        assertEquals(2000L, store.list().single().durationMillis)
        assertEquals(1, root.listFiles()!!.size)
    }

    @Test
    fun recovery_doesNotRepeatAMeasurementThatWasSaved() {
        val root = interrupted(record())
        val store = MeasurementStore(root)
        runBlocking { store.save(record()).await() }
        assertEquals(0, runBlocking { store.recover().await() })
        assertEquals(1, root.listFiles()!!.size)
    }

    @Test
    fun save_completesAndThenDeletesTheJournal() {
        val root = temporary.newFolder()
        val store = MeasurementStore(root)
        val record = record()
        val journal = store.openJournal(started, { record.samples.drop(it) }) { record }
        journal.catchUp()
        assertEquals(1, root.listFiles()!!.size)
        assertTrue(runBlocking { store.save(record, journal).await() })
        journal.catchUp() // a late call must not bring it back
        assertEquals(listOf(store.list().single().folder), root.listFiles()!!.toList())
    }

    @Test
    fun save_reportsFailure() {
        val notAFolder = temporary.newFile()
        assertFalse(runBlocking { MeasurementStore(notAFolder).save(record()).await() })
    }
}
