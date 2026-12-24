package com.ahmedabad.noisemeter.measurement

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ahmedabad.noisemeter.R
import com.ahmedabad.noisemeter.acoustics.LevelSample
import com.ahmedabad.noisemeter.acoustics.SamplingMode
import com.ahmedabad.noisemeter.acoustics.ThirdOctaveBand
import com.ahmedabad.noisemeter.assessment.AreaType
import com.ahmedabad.noisemeter.assessment.LimitPeriod
import com.ahmedabad.noisemeter.calibration.Calibration
import com.ahmedabad.noisemeter.calibration.CalibrationMethod
import com.ahmedabad.noisemeter.calibration.CalibrationPoint
import com.ahmedabad.noisemeter.charts.LevelChart
import com.ahmedabad.noisemeter.charts.SpectrogramChart
import com.ahmedabad.noisemeter.charts.SpectrumChart
import com.ahmedabad.noisemeter.charts.liveChart
import com.ahmedabad.noisemeter.location.GeoFix
import com.ahmedabad.noisemeter.location.LocationNotice
import com.ahmedabad.noisemeter.location.LocationReadings
import com.ahmedabad.noisemeter.location.LocationState
import com.ahmedabad.noisemeter.location.NoiseMap
import com.ahmedabad.noisemeter.ui.BodyText
import com.ahmedabad.noisemeter.ui.KeepScreenOn
import com.ahmedabad.noisemeter.ui.LevelBar
import com.ahmedabad.noisemeter.ui.Page
import com.ahmedabad.noisemeter.ui.PermissionDeniedNotice
import com.ahmedabad.noisemeter.ui.Section
import com.ahmedabad.noisemeter.ui.WarningBand
import com.ahmedabad.noisemeter.ui.formatDb
import com.ahmedabad.noisemeter.ui.formatDuration
import com.ahmedabad.noisemeter.ui.formatGain
import com.ahmedabad.noisemeter.ui.theme.MyNoiseAppTheme
import com.ahmedabad.noisemeter.ui.theme.ReadingHero
import com.ahmedabad.noisemeter.ui.theme.ReadingMedium
import com.ahmedabad.noisemeter.ui.theme.appColors

/** How long the clipping warning stays after the input last reached full scale. */
private const val CLIP_WARNING_MILLIS = 2_000

@Composable
fun MeasurementScreen(
    viewModel: MeasurementViewModel,
    calibration: Calibration?,
    keepScreenOn: Boolean,
    onCalibrate: () -> Unit,
    onNewMeasurement: () -> Unit,
    onResult: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsState()
    val location by viewModel.location.collectAsState()
    var showReminder by rememberSaveable { mutableStateOf(false) }
    KeepScreenOn(keepScreenOn && state.phase == Phase.RUNNING)

    if (showReminder) {
        CalibrationReminder(
            onCalibrate = {
                showReminder = false
                onCalibrate()
            },
            onContinue = {
                showReminder = false
                onNewMeasurement()
            },
            onDismiss = { showReminder = false },
        )
    }

    MeasurementContent(
        state = state,
        location = location,
        gainDb = calibration?.gainDb,
        nowMillis = System.currentTimeMillis(),
        onLocationPermissionResult = viewModel::onAppShown,
        onSelectMode = viewModel::selectMode,
        onStart = {
            if (calibration == null && viewModel.takeCalibrationReminder()) showReminder = true else onNewMeasurement()
        },
        onPause = { viewModel.pause() },
        onResume = viewModel::resume,
        onStop = {
            viewModel.stop()
            if (viewModel.state.value.record != null) onResult()
        },
        onCalibrate = onCalibrate,
        onOpenResult = onResult,
        modifier = modifier,
    )
}

private enum class ViewTab(@param:StringRes val label: Int) {
    TIME(R.string.tab_time),
    SPECTRUM(R.string.tab_spectrum),
    SPECTROGRAM(R.string.tab_spectrogram),
}

internal val BANDS = ThirdOctaveBand.forSampleRate(Microphone.SAMPLE_RATE)

/** The limit of the chosen area at [nowMillis]'s time of day; null without an area. */
private fun MeasurementUiState.limitDb(nowMillis: Long): Int? = area?.limitDb(LimitPeriod.at(nowMillis))

@Composable
internal fun MeasurementContent(
    state: MeasurementUiState,
    location: LocationState,
    gainDb: Double?,
    nowMillis: Long,
    onLocationPermissionResult: () -> Unit,
    onSelectMode: (SamplingMode) -> Unit,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onCalibrate: () -> Unit,
    onOpenResult: () -> Unit,
    modifier: Modifier = Modifier,
    permissionDenied: Boolean = false,
) {
    val active = state.phase == Phase.RUNNING || state.phase == Phase.PAUSED
    val limitDb = state.limitDb(nowMillis)
    Page(
        title = stringResource(R.string.nav_measure),
        onBack = null,
        modifier = modifier,
        actions = { CalibrationChip(gainDb, onCalibrate) },
        bottomBar = { ControlButtons(state.phase, onStart, onPause, onResume, onStop) },
    ) {
        Section {
            ModeAndState(state, active, onSelectMode)
            LiveLevel(state, limitDb)
        }

        Warnings(state, location, nowMillis)
        if (permissionDenied) Section { PermissionDeniedNotice() }
        state.message?.takeIf { it != R.string.message_mic_silent }?.let { Section { BodyText(stringResource(it)) } }
        if (!active && state.record != null) {
            Section {
                TextButton(onOpenResult, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.see_last_result)) }
            }
        }

        Section(title = stringResource(R.string.tab_map)) {
            NoiseMap(location, state.track, Modifier.fillMaxWidth().height(240.dp))
        }

        Charts(state, limitDb)

        Section {
            LocationReadings(location, state.heightM)
            LocationNotice(location, onLocationPermissionResult)
        }
    }
}

/** Fast / Slow, elapsed time and Ready, Measuring or Paused. */
@Composable
private fun ModeAndState(state: MeasurementUiState, active: Boolean, onSelectMode: (SamplingMode) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        val modes = listOf(SamplingMode.FAST to R.string.mode_fast, SamplingMode.SLOW to R.string.mode_slow)
        modes.forEachIndexed { i, (mode, label) ->
            SegmentedButton(
                selected = state.mode == mode,
                onClick = { onSelectMode(mode) },
                shape = SegmentedButtonDefaults.itemShape(i, modes.size),
                enabled = !active,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(label)) }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(
                when (state.phase) {
                    Phase.RUNNING -> R.string.state_measuring
                    Phase.PAUSED -> R.string.state_paused
                    Phase.IDLE, Phase.FINISHED -> R.string.state_ready
                },
            ),
            style = MaterialTheme.typography.titleMedium,
            color = if (state.phase == Phase.RUNNING) appColors.primary else appColors.secondaryText,
        )
        Text(formatDuration(state.reading?.elapsedMillis ?: 0), style = ReadingMedium)
    }
}

/** "Leq", the live value, the level bar and Lmin, LAeq so far and Lmax. */
@Composable
private fun LiveLevel(state: MeasurementUiState, limitDb: Int?) {
    val live = state.phase == Phase.RUNNING || state.phase == Phase.PAUSED
    val reading = state.reading.takeIf { live }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(R.string.leq), style = MaterialTheme.typography.titleLarge)
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(formatDb(reading?.leqDb), style = ReadingHero, maxLines = 1)
            Text(
                stringResource(R.string.unit_dba),
                Modifier.padding(bottom = 14.dp),
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
    LevelBar(reading?.leqDb, limitDb)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Statistic(stringResource(R.string.lmin), state.minDb.takeIf { live })
        Statistic(stringResource(R.string.laeq_so_far), reading?.laeqDb)
        Statistic(stringResource(R.string.lmax), state.maxDb.takeIf { live })
    }
}

@Composable
private fun Statistic(label: String, value: Double?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = appColors.secondaryText, textAlign = TextAlign.Center)
        Text(formatDb(value), style = ReadingMedium)
    }
}

@Composable
private fun Warnings(state: MeasurementUiState, location: LocationState, nowMillis: Long) {
    val running = state.phase == Phase.RUNNING
    val clipped = state.clippedAtMillis
    if (running && clipped != null && nowMillis - clipped < CLIP_WARNING_MILLIS) {
        WarningBand(stringResource(R.string.warning_clipping), Icons.Filled.Warning)
    }
    if (state.message == R.string.message_mic_silent) {
        WarningBand(stringResource(R.string.message_mic_silent), Icons.Filled.Warning)
    }
    if (state.phase != Phase.FINISHED && location.fix?.isHighSpeed == true) {
        WarningBand(stringResource(R.string.speed_too_high), Icons.Filled.Warning)
    }
    if (running && location.heldCorrectly == false) {
        WarningBand(stringResource(R.string.position_wrong), Icons.Filled.Warning)
    }
}

/** Time, Spectrum and Spectrogram, one at a time. */
@Composable
private fun Charts(state: MeasurementUiState, limitDb: Int?) {
    var selected by rememberSaveable { mutableStateOf(ViewTab.TIME) }
    Section {
        SecondaryScrollableTabRow(selected.ordinal, edgePadding = 0.dp, containerColor = appColors.surface) {
            for (tab in ViewTab.entries) {
                Tab(
                    tab == selected,
                    { selected = tab },
                    Modifier.heightIn(min = 48.dp),
                    text = { Text(stringResource(tab.label), maxLines = 1) },
                )
            }
        }
        // While measuring the charts show the last 30 s; after Stop the whole measurement is on Result.
        val chart = state.chart.takeIf { state.phase != Phase.FINISHED }
        val fill = Modifier.fillMaxWidth().height(260.dp)
        when (selected) {
            ViewTab.TIME -> LevelChart(chart, fill, limitDb = limitDb, laeqDb = state.reading?.laeqDb?.takeIf { chart != null })
            ViewTab.SPECTRUM -> SpectrumChart(chart, BANDS, fill)
            ViewTab.SPECTROGRAM -> SpectrogramChart(chart, BANDS, fill)
        }
    }
}

/** "Calibrated +4.4 dB" or "Not calibrated"; opens Calibrate. */
@Composable
internal fun CalibrationChip(gainDb: Double?, onClick: () -> Unit) {
    TextButton(onClick, Modifier.heightIn(min = 48.dp)) {
        Text(
            if (gainDb == null) stringResource(R.string.chip_not_calibrated) else stringResource(R.string.chip_calibrated, formatGain(gainDb)),
            color = if (gainDb == null) appColors.overLimit else appColors.primary,
        )
    }
}

/** Fixed above the bottom bar. */
@Composable
private fun ControlButtons(phase: Phase, onStart: () -> Unit, onPause: () -> Unit, onResume: () -> Unit, onStop: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val button = Modifier.weight(1f).heightIn(min = 48.dp)
        when (phase) {
            Phase.IDLE, Phase.FINISHED -> Button(onStart, button) { Text(stringResource(R.string.start)) }
            Phase.RUNNING -> {
                OutlinedButton(onPause, button) { Text(stringResource(R.string.pause)) }
                Button(onStop, button) { Text(stringResource(R.string.stop_and_see_results), textAlign = TextAlign.Center) }
            }
            Phase.PAUSED -> {
                OutlinedButton(onResume, button) { Text(stringResource(R.string.resume)) }
                Button(onStop, button) { Text(stringResource(R.string.stop_and_see_results), textAlign = TextAlign.Center) }
            }
        }
    }
}

@Composable
private fun CalibrationReminder(onCalibrate: () -> Unit, onContinue: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.reminder_title)) },
        text = { Text(stringResource(R.string.reminder_text)) },
        confirmButton = { TextButton(onCalibrate) { Text(stringResource(R.string.calibrate)) } },
        dismissButton = { TextButton(onContinue) { Text(stringResource(R.string.measure_anyway)) } },
    )
}

// Previews: sample data only lives here.

internal object PreviewSamples {
    const val NOW = 1_766_570_400_000L // 24 Dec 2025, 10:00 UTC

    val fix = GeoFix(23.0225, 72.5714, accuracyM = 4.2f, speedMps = 0.9f, altitudeM = 53.0, timeMillis = NOW)

    val location = LocationState(permitted = true, fix = fix, headingDeg = 128, heldCorrectly = true)

    val calibration = Calibration(
        CalibrationMethod.CLASS_1_METER,
        listOf(
            CalibrationPoint(50.2, 45.9), CalibrationPoint(60.1, 55.6), CalibrationPoint(70.0, 65.7),
            CalibrationPoint(80.3, 75.8), CalibrationPoint(90.1, 85.9),
        ),
        InputPath.UNPROCESSED,
        NOW - 40L * 24 * 3600 * 1000,
    )

    fun levels(count: Int): List<LevelSample> = List(count) { i ->
        val db = 58 + 7 * kotlin.math.sin(i / 9.0) + (i % 7) * 0.8
        LevelSample(db, DoubleArray(BANDS.size) { b -> db - 6 - kotlin.math.abs(b - 17) * 1.3 })
    }

    fun running(phase: Phase = Phase.RUNNING) = MeasurementUiState(
        inputPath = InputPath.UNPROCESSED,
        phase = phase,
        reading = LiveReading(leqDb = 63.4, laeqDb = 61.8, elapsedMillis = 47_000),
        minDb = 52.1,
        maxDb = 71.9,
        chart = liveChart(levels(240), firstIndex = 136, sampleMillis = 125),
        area = AreaType.RESIDENTIAL,
        clippedAtMillis = if (phase == Phase.RUNNING) NOW - 500 else null,
    )
}

@Composable
private fun MeasurementPreview(state: MeasurementUiState, dark: Boolean, gainDb: Double?) {
    MyNoiseAppTheme(dark) {
        MeasurementContent(
            state = state,
            location = PreviewSamples.location,
            gainDb = gainDb,
            nowMillis = PreviewSamples.NOW,
            onLocationPermissionResult = {}, onSelectMode = {}, onStart = {}, onPause = {}, onResume = {},
            onStop = {}, onCalibrate = {}, onOpenResult = {},
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Preview(name = "Measuring, light", heightDp = 1100)
@Composable
private fun MeasuringLightPreview() = MeasurementPreview(PreviewSamples.running(), dark = false, gainDb = 4.4)

@Preview(name = "Measuring, dark", heightDp = 1100)
@Composable
private fun MeasuringDarkPreview() = MeasurementPreview(PreviewSamples.running(), dark = true, gainDb = 4.4)

@Preview(name = "Ready, light")
@Composable
private fun ReadyLightPreview() =
    MeasurementPreview(MeasurementUiState(InputPath.UNPROCESSED, area = AreaType.COMMERCIAL), dark = false, gainDb = null)

@Preview(name = "Paused, dark")
@Composable
private fun PausedDarkPreview() = MeasurementPreview(PreviewSamples.running(Phase.PAUSED), dark = true, gainDb = null)
