package com.ahmedabad.noisemeter.measurement

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ahmedabad.noisemeter.R
import com.ahmedabad.noisemeter.acoustics.NoiseIndices
import com.ahmedabad.noisemeter.acoustics.SamplingMode
import com.ahmedabad.noisemeter.acoustics.ThirdOctaveBand
import com.ahmedabad.noisemeter.assessment.AreaType
import com.ahmedabad.noisemeter.assessment.LimitPeriod
import com.ahmedabad.noisemeter.assessment.Quality
import com.ahmedabad.noisemeter.calibration.Calibration
import com.ahmedabad.noisemeter.charts.ChartData
import com.ahmedabad.noisemeter.charts.LIVE_SPAN_MILLIS
import com.ahmedabad.noisemeter.charts.liveChart
import com.ahmedabad.noisemeter.charts.wholeChart
import com.ahmedabad.noisemeter.location.LocationState
import com.ahmedabad.noisemeter.location.LocationTracker
import com.ahmedabad.noisemeter.location.TrackPoint
import com.ahmedabad.noisemeter.location.extendedWith
import com.ahmedabad.noisemeter.storage.MeasurementJournal
import com.ahmedabad.noisemeter.storage.MeasurementRecord
import com.ahmedabad.noisemeter.storage.MeasurementStore
import com.ahmedabad.noisemeter.storage.SavedMeasurement
import com.ahmedabad.noisemeter.settings.AppSettings
import com.ahmedabad.noisemeter.storage.deviceDetails
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Phase { IDLE, RUNNING, PAUSED, FINISHED }

/**
 * @property period whether the day or night limit applies to the levels shown.
 * @property minDb lowest completed sample of the measurement so far.
 * @property maxDb highest completed sample of the measurement so far.
 * @property clippedAtMillis when the input last reached full scale.
 * @property record the finished measurement, after Stop.
 * @property saved where [record] is stored, once it has been saved.
 */
data class MeasurementUiState(
    val inputPath: InputPath,
    val phase: Phase = Phase.IDLE,
    val mode: SamplingMode = SamplingMode.FAST,
    val reading: LiveReading? = null,
    val minDb: Double? = null,
    val maxDb: Double? = null,
    val clippedAtMillis: Long? = null,
    val record: MeasurementRecord? = null,
    val saved: SavedMeasurement? = null,
    val result: NoiseIndices? = null,
    val quality: Quality? = null,
    val track: List<TrackPoint> = emptyList(),
    val chart: ChartData? = null,
    val heightText: String = DEFAULT_HEIGHT,
    val area: AreaType? = null,
    val period: LimitPeriod = LimitPeriod.DAY,
    @param:StringRes val message: Int? = null,
) {
    /** Phone height above ground; null while the typed text is not a plausible height. */
    val heightM: Double? get() = parseHeight(heightText)
}

private const val DEFAULT_HEIGHT = "1.5"

/** Accepts a decimal comma; null unless the height is between 0 and 100 m. */
private fun parseHeight(text: String): Double? =
    text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.0..100.0 }

/** A measurement in progress, with the conditions it was started under. */
private class ActiveMeasurement(
    val microphone: Microphone,
    val session: MeasurementSession,
    val journal: MeasurementJournal,
    val recordOf: (List<RecordedSample>) -> MeasurementRecord,
)

class MeasurementViewModel(application: Application) : AndroidViewModel(application) {
    private val settings = AppSettings.get(application)
    private var microphone = Microphone(application, Microphone.resolveInputPath(application, settings.state.value.inputPath))
    private val store = MeasurementStore(application)
    private val _state = MutableStateFlow(
        MeasurementUiState(
            microphone.inputPath,
            mode = settings.state.value.mode,
            heightText = settings.heightText ?: DEFAULT_HEIGHT,
            area = settings.state.value.area,
        ),
    )
    val state: StateFlow<MeasurementUiState> = _state.asStateFlow()

    private val locationTracker = LocationTracker(application)
    val location: StateFlow<LocationState> = locationTracker.state

    private var active: ActiveMeasurement? = null
    private var captureJob: Job? = null

    /** The measurement whose results are on screen. */
    private var finished: MeasurementRecord? = null
    private var writeJob: Job? = null
    private var reminderPending = true

    init {
        viewModelScope.launch {
            var defaultMode = settings.state.value.mode
            settings.state.collect { chosen ->
                // A measurement in progress keeps the source, mode and area it started with.
                val idle = _state.value.phase.let { it == Phase.IDLE || it == Phase.FINISHED }
                if (chosen.mode != defaultMode) {
                    defaultMode = chosen.mode
                    if (idle) _state.update { it.copy(mode = chosen.mode) }
                }
                if (idle && chosen.area != null && chosen.area != _state.value.area && _state.value.record == null) {
                    _state.update { it.copy(area = chosen.area) }
                }
                val path = Microphone.resolveInputPath(getApplication(), chosen.inputPath)
                if (path == microphone.inputPath) return@collect
                microphone = Microphone(getApplication(), path)
                if (idle) _state.update { it.copy(inputPath = path) }
            }
        }
        viewModelScope.launch {
            if (store.recover().await() == 0) return@launch
            _state.update {
                if (it.phase == Phase.IDLE && it.message == null) it.copy(message = R.string.message_recovered) else it
            }
        }
    }

    fun selectMode(mode: SamplingMode) = _state.update { it.copy(mode = mode) }

    fun setHeight(text: String) {
        _state.update { it.copy(heightText = text) }
        if (parseHeight(text) != null) settings.heightText = text
    }

    /** Also corrects the measurement on screen and its info file, if there is one. */
    fun selectArea(area: AreaType) {
        _state.update { it.copy(area = area) }
        settings.update { it.copy(area = area) }
        val corrected = finished?.withArea(area) ?: return
        finished = corrected
        _state.update { if (it.record != null) it.copy(record = corrected) else it }
        write({ store.updateInfo(corrected) }) { saved ->
            if (!saved) _state.update { it.copy(message = R.string.message_save_failed) }
        }
    }

    /** Runs file operations one after another, so that the latest choice is the one that stays. */
    private fun write(operation: () -> Deferred<Boolean>, onDone: (Boolean) -> Unit) {
        val previous = writeJob
        writeJob = viewModelScope.launch {
            previous?.join()
            onDone(operation().await())
        }
    }

    /** True only the first time, so the calibration reminder appears once per app launch. */
    fun takeCalibrationReminder(): Boolean = reminderPending.also { reminderPending = false }

    /**
     * Starts with the calibration's gain, or none if uncalibrated. Needs a valid height.
     * The caller must hold the RECORD_AUDIO permission.
     */
    fun start(calibration: Calibration?) {
        val before = _state.value
        val heightM = before.heightM ?: return
        val mic = microphone
        // A calibration of another source does not apply.
        val gain = calibration?.takeIf { it.inputPath == mic.inputPath }
        val offsetDb = mic.inputPath.nominalOffsetDb + (gain?.gainDb ?: 0.0)
        val session = MeasurementSession(before.mode, offsetDb) {
            val here = location.value
            SampleTag(System.currentTimeMillis(), here.fix, here.headingDeg, here.heldCorrectly)
        }
        finished = null
        val startedMillis = System.currentTimeMillis()
        val recordOf = { samples: List<RecordedSample> ->
            MeasurementRecord(
                samples = samples,
                bands = ThirdOctaveBand.forSampleRate(Microphone.SAMPLE_RATE),
                mode = before.mode,
                inputPath = mic.inputPath,
                calibration = gain,
                heightM = heightM,
                startedMillis = startedMillis,
                area = before.area, // cannot be changed while measuring
                device = deviceDetails(getApplication()),
            )
        }
        val started = ActiveMeasurement(
            mic, session, store.openJournal(startedMillis, session::settledSamplesFrom, recordOf), recordOf,
        )
        active = started
        _state.value = cleared(before).copy(phase = Phase.RUNNING, inputPath = mic.inputPath)
        launchCapture(started)
    }

    fun resume() {
        val current = active ?: return
        _state.update { it.copy(phase = Phase.RUNNING, message = null) }
        launchCapture(current)
    }

    fun pause(@StringRes message: Int? = null) {
        if (_state.value.phase != Phase.RUNNING) return
        captureJob?.cancel()
        _state.update { it.copy(phase = Phase.PAUSED, message = message) }
    }

    fun stop() {
        val ended = active
        val record = finish()
        finished = record
        _state.update {
            it.copy(
                phase = Phase.FINISHED,
                record = record,
                result = record?.results,
                quality = record?.quality,
                period = record?.period ?: it.period,
                message = if (record == null) R.string.message_too_short else R.string.message_saving,
            )
        }
        if (record == null) return
        viewModelScope.launch {
            val chart = withContext(Dispatchers.Default) {
                wholeChart(record.samples.map { it.level }, record.mode.durationMillis)
            }
            _state.update { if (it.result === record.results) it.copy(chart = chart) else it }
        }
        write({ store.save(record, ended?.journal) }) { saved ->
            _state.update {
                // Another measurement may have been started in the meantime.
                if (it.result !== record.results) return@update it
                it.copy(
                    message = if (saved) R.string.message_saved else R.string.message_save_failed,
                    saved = if (saved) store.savedOf(record) else null,
                )
            }
        }
    }

    /** Ends the measurement; null if there was none or not a single sample was complete. */
    private fun finish(): MeasurementRecord? {
        captureJob?.cancel()
        val ended = active ?: return null
        active = null
        val samples = ended.session.samples
        return if (samples.isEmpty()) null else ended.recordOf(samples)
    }

    /** Removes the results of a finished measurement. */
    fun clear() {
        finished = null
        _state.update(::cleared)
    }

    private fun cleared(state: MeasurementUiState) =
        MeasurementUiState(microphone.inputPath, mode = state.mode, heightText = state.heightText, area = state.area)

    /** Follows the location while the app is visible; also call it when location permission changes. */
    fun onAppShown() = locationTracker.start()

    /** Android silences the microphone of apps in the background, so measuring cannot continue there. */
    fun onAppHidden() {
        pause(R.string.message_paused_in_background)
        locationTracker.stop()
    }

    override fun onCleared() {
        locationTracker.stop()
        val ended = active
        finish()?.let { store.save(it, ended?.journal) } // the app was closed without pressing Stop
    }

    private fun launchCapture(current: ActiveMeasurement) {
        val target = current.session
        val previous = captureJob
        val sampleMillis = _state.value.mode.durationMillis
        captureJob = viewModelScope.launch {
            previous?.cancelAndJoin() // the microphone must be released before it is reopened
            val failure = try {
                current.microphone.captureInto(
                    target,
                    onClipped = { _state.update { it.copy(clippedAtMillis = System.currentTimeMillis()) } },
                ) { reading ->
                    // Not on this thread, where a slow disk would hold up the microphone.
                    viewModelScope.launch(Dispatchers.IO) { current.journal.catchUp() }
                    val fix = location.value.fix
                    val chart = recentChart(target, sampleMillis)
                    val minDb = target.minDb
                    val maxDb = target.maxDb
                    _state.update {
                        if (it.phase != Phase.RUNNING) return@update it
                        it.copy(
                            reading = reading,
                            minDb = minDb,
                            maxDb = maxDb,
                            track = it.track.extendedWith(fix, reading.leqDb),
                            chart = chart,
                            period = LimitPeriod.at(System.currentTimeMillis()),
                        )
                    }
                }
            } finally {
                showPaused(current, sampleMillis) // also when paused by cancelling this job
            }
            pause(failure)
        }
    }

    /** Shows the samples since the last refresh too, so that a paused screen agrees with the results. */
    private fun showPaused(current: ActiveMeasurement, sampleMillis: Int) {
        if (active !== current) return // stopped: the results are on screen
        viewModelScope.launch(Dispatchers.IO) { current.journal.catchUp() }
        val session = current.session
        val chart = recentChart(session, sampleMillis)
        _state.update {
            it.copy(reading = session.pausedReading(), minDb = session.minDb, maxDb = session.maxDb, chart = chart)
        }
    }

    private fun recentChart(session: MeasurementSession, sampleMillis: Int): ChartData? {
        val (firstIndex, samples) = session.recent(LIVE_SPAN_MILLIS / sampleMillis)
        return liveChart(samples, firstIndex, sampleMillis)
    }
}
