package com.ahmedabad.noisemeter.calibration

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ahmedabad.noisemeter.R
import com.ahmedabad.noisemeter.acoustics.SamplingMode
import com.ahmedabad.noisemeter.measurement.LiveReading
import com.ahmedabad.noisemeter.measurement.MeasurementSession
import com.ahmedabad.noisemeter.measurement.Microphone
import com.ahmedabad.noisemeter.measurement.captureInto
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * @property saved the calibration currently applied to measurements.
 * @property points levels already compared in this calibration, not yet saved.
 * @property deviceDb the phone's uncorrected LAeq from the latest comparison, once it is complete and
 *   until its meter reading is added.
 * @property unsteady the sound varied too much during that comparison for a dependable gain.
 */
data class CalibrationUiState(
    val saved: Calibration? = null,
    val points: List<CalibrationPoint> = emptyList(),
    val recording: Boolean = false,
    val reading: LiveReading? = null,
    val deviceDb: Double? = null,
    val unsteady: Boolean = false,
    @param:StringRes val message: Int? = null,
)

class CalibrationViewModel(application: Application) : AndroidViewModel(application) {
    private val microphone = Microphone(application)
    private val store = CalibrationStore(application)
    private val _state = MutableStateFlow(CalibrationUiState(store.load(microphone.inputPath)))
    val state: StateFlow<CalibrationUiState> = _state.asStateFlow()

    private var session: MeasurementSession? = null
    private var captureJob: Job? = null

    /** The caller must hold the RECORD_AUDIO permission. */
    fun startComparison() {
        // Only the nominal offset: an earlier gain must not leak into the new one.
        val newSession = MeasurementSession(SamplingMode.SLOW, microphone.inputPath.nominalOffsetDb)
        session = newSession
        _state.update { CalibrationUiState(saved = it.saved, points = it.points, recording = true) }
        val previous = captureJob
        captureJob = viewModelScope.launch {
            previous?.cancelAndJoin()
            val failure = microphone.captureInto(newSession) { reading ->
                _state.update { if (it.recording) it.copy(reading = reading) else it }
            }
            cancelComparison(failure)
        }
    }

    fun finishComparison() {
        captureJob?.cancel()
        val finished = session
        session = null
        val result = finished?.result()
        if (result == null || finished.samples.size < MIN_SECONDS) {
            cancelComparison(R.string.calibration_too_short)
            return
        }
        _state.update {
            it.copy(
                recording = false,
                deviceDb = result.laeq,
                unsteady = result.noiseClimate > MAX_STEADY_CLIMATE_DB,
            )
        }
    }

    /** Keeps the latest comparison as one level, ready to measure the next. */
    fun addPoint(referenceDb: Double) {
        _state.update { state ->
            val deviceDb = state.deviceDb ?: return@update state
            CalibrationUiState(saved = state.saved, points = state.points + CalibrationPoint(referenceDb, deviceDb))
        }
    }

    fun removePoint(index: Int) {
        _state.update { it.copy(points = it.points.filterIndexed { i, _ -> i != index }) }
    }

    /** Ends the comparison in progress, keeping the levels already added. */
    private fun cancelComparison(@StringRes message: Int?) {
        captureJob?.cancel()
        session = null
        _state.update { CalibrationUiState(saved = it.saved, points = it.points, message = message) }
    }

    /** Abandons the unsaved calibration, for example when leaving the screen. */
    fun discard() {
        captureJob?.cancel()
        session = null
        _state.update { CalibrationUiState(saved = it.saved) }
    }

    /**
     * Saves the levels added so far, plus the latest comparison if [referenceDb] is its meter reading.
     * Does nothing if that leaves no level.
     */
    fun save(method: CalibrationMethod, referenceDb: Double?) {
        val state = _state.value
        val latest = state.deviceDb?.let { deviceDb -> referenceDb?.let { CalibrationPoint(it, deviceDb) } }
        val points = state.points + listOfNotNull(latest)
        if (points.isEmpty()) return
        val calibration = Calibration(method, points, microphone.inputPath, System.currentTimeMillis())
        store.save(calibration)
        _state.value = CalibrationUiState(saved = calibration)
    }

    fun onAppHidden() {
        if (_state.value.recording) cancelComparison(R.string.calibration_interrupted)
    }

    companion object {
        const val MIN_SECONDS = 10
        private const val MAX_STEADY_CLIMATE_DB = 3.0
    }
}
