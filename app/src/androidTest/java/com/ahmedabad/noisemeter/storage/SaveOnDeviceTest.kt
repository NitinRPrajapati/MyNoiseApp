package com.ahmedabad.noisemeter.storage

import androidx.core.content.FileProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ahmedabad.noisemeter.acoustics.LevelSample
import com.ahmedabad.noisemeter.acoustics.SamplingMode
import com.ahmedabad.noisemeter.acoustics.ThirdOctaveBand
import com.ahmedabad.noisemeter.measurement.InputPath
import com.ahmedabad.noisemeter.measurement.RecordedSample
import com.ahmedabad.noisemeter.measurement.SampleTag
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SaveOnDeviceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun savedFiles_describeThisPhoneAndCanBeShared() {
        val started = 1_000_000_000_000L // 2001, so it cannot collide with a real measurement
        val bands = ThirdOctaveBand.forSampleRate(48_000)
        val record = MeasurementRecord(
            samples = listOf(RecordedSample(LevelSample(60.0, DoubleArray(bands.size)), SampleTag(started))),
            bands = bands,
            mode = SamplingMode.FAST,
            inputPath = InputPath.UNPROCESSED,
            calibration = null,
            heightM = 1.5,
            startedMillis = started,
            area = null,
            device = deviceDetails(context),
        )
        val store = MeasurementStore(context)
        assertTrue(runBlocking { store.save(record).await() })
        val saved = store.list().single { it.startedMillis == started }
        try {
            val info = saved.info.readLines().associate { it.substringBefore(',') to it.substringAfter(',') }
            for (field in listOf("device_model", "microphone_hardware", "gps_hardware", "gyroscope_hardware")) {
                assertTrue(field, !info[field].isNullOrBlank())
            }
            for (file in listOf(saved.csv, saved.geoJson, saved.info)) {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                val shared = context.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
                assertEquals(file.length(), shared.size.toLong())
            }
        } finally {
            store.delete(saved)
        }
    }
}
