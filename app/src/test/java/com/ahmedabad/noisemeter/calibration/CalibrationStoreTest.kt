package com.ahmedabad.noisemeter.calibration

import android.content.SharedPreferences
import com.ahmedabad.noisemeter.measurement.InputPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalibrationStoreTest {
    private val preferences = FakePreferences()

    private fun calibration(path: InputPath, gain: Double) =
        Calibration(CalibrationMethod.CLASS_1_METER, listOf(CalibrationPoint(70.0 + gain, 70.0)), path, 1_000)

    @Test
    fun eachSource_keepsItsOwnCalibration() {
        val store = CalibrationStore(preferences)
        store.save(calibration(InputPath.UNPROCESSED, 4.4))
        store.save(calibration(InputPath.VOICE_RECOGNITION, -2.0))
        store.save(calibration(InputPath.UNPROCESSED, 3.0)) // replaces only its own source

        val reopened = CalibrationStore(preferences)
        assertEquals(3.0, reopened.load(InputPath.UNPROCESSED)!!.gainDb, 1e-9)
        assertEquals(-2.0, reopened.load(InputPath.VOICE_RECOGNITION)!!.gainDb, 1e-9)
        assertEquals(setOf(InputPath.UNPROCESSED, InputPath.VOICE_RECOGNITION), reopened.loadAll().keys)
    }

    @Test
    fun singleCalibration_ofEarlierVersions_movesToItsSource() {
        preferences.values += mapOf(
            "method" to "CLASS_2_METER",
            "points" to "74.0:70.5;85.0:81.0",
            "input_path" to "VOICE_RECOGNITION",
            "time" to 1234L,
        )
        val store = CalibrationStore(preferences)
        val moved = store.load(InputPath.VOICE_RECOGNITION)!!
        assertEquals(CalibrationMethod.CLASS_2_METER, moved.method)
        assertEquals(2, moved.points.size)
        assertEquals(1234L, moved.epochMillis)
        assertNull(store.load(InputPath.UNPROCESSED))
        assertTrue(preferences.values.keys.none { it in setOf("method", "points", "input_path", "time") })
    }

    @Test
    fun singleLevelCalibration_ofTheFirstVersion_isKept() {
        preferences.values += mapOf(
            "method" to "CLASS_1_METER",
            "reference_db" to "74.0",
            "device_db" to "70.5",
            "input_path" to "UNPROCESSED",
            "time" to 99L,
        )
        assertEquals(3.5, CalibrationStore(preferences).load(InputPath.UNPROCESSED)!!.gainDb, 1e-9)
    }

    @Test
    fun migration_neverOverwritesANewerCalibration() {
        val store = CalibrationStore(preferences)
        store.save(calibration(InputPath.UNPROCESSED, 1.0))
        preferences.values += mapOf("method" to "CLASS_1_METER", "points" to "80.0:70.0", "input_path" to "UNPROCESSED")
        assertEquals(1.0, CalibrationStore(preferences).load(InputPath.UNPROCESSED)!!.gainDb, 1e-9)
    }

    @Test
    fun nothingSaved_givesNoCalibration() {
        assertTrue(CalibrationStore(preferences).loadAll().isEmpty())
    }
}

/** SharedPreferences in memory, enough for CalibrationStore. Edits apply at once. */
private class FakePreferences : SharedPreferences {
    val values = mutableMapOf<String, Any?>()

    override fun getAll(): Map<String, *> = values.toMap()
    override fun getString(key: String, defValue: String?) = values[key] as String? ?: defValue
    override fun getStringSet(key: String, defValues: Set<String>?): Set<String>? = defValues
    override fun getInt(key: String, defValue: Int) = values[key] as Int? ?: defValue
    override fun getLong(key: String, defValue: Long) = values[key] as Long? ?: defValue
    override fun getFloat(key: String, defValue: Float) = values[key] as Float? ?: defValue
    override fun getBoolean(key: String, defValue: Boolean) = values[key] as Boolean? ?: defValue
    override fun contains(key: String) = key in values
    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) = Unit

    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        override fun putString(key: String, value: String?) = apply { values[key] = value }
        override fun putStringSet(key: String, values: Set<String>?) = this
        override fun putInt(key: String, value: Int) = apply { this@FakePreferences.values[key] = value }
        override fun putLong(key: String, value: Long) = apply { this@FakePreferences.values[key] = value }
        override fun putFloat(key: String, value: Float) = apply { this@FakePreferences.values[key] = value }
        override fun putBoolean(key: String, value: Boolean) = apply { this@FakePreferences.values[key] = value }
        override fun remove(key: String) = apply { this@FakePreferences.values.remove(key) }
        override fun clear() = apply { this@FakePreferences.values.clear() }
        override fun commit() = true
        override fun apply() = Unit
    }
}
