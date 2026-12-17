package com.ahmedabad.noisemeter.measurement

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryScrollableTabRow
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmedabad.noisemeter.R
import com.ahmedabad.noisemeter.acoustics.NoiseIndices
import com.ahmedabad.noisemeter.acoustics.SamplingMode
import com.ahmedabad.noisemeter.acoustics.ThirdOctaveBand
import com.ahmedabad.noisemeter.assessment.AreaSelector
import com.ahmedabad.noisemeter.assessment.AreaType
import com.ahmedabad.noisemeter.assessment.HealthCard
import com.ahmedabad.noisemeter.assessment.LimitCard
import com.ahmedabad.noisemeter.assessment.QualityCard
import com.ahmedabad.noisemeter.calibration.Calibration
import com.ahmedabad.noisemeter.charts.LevelChart
import com.ahmedabad.noisemeter.charts.SpectrogramChart
import com.ahmedabad.noisemeter.charts.SpectrumChart
import com.ahmedabad.noisemeter.location.LOCATION_PERMISSIONS
import com.ahmedabad.noisemeter.location.LocationState
import com.ahmedabad.noisemeter.location.LocationStatus
import com.ahmedabad.noisemeter.location.NoiseMap
import com.ahmedabad.noisemeter.ui.KeepScreenOn
import com.ahmedabad.noisemeter.ui.PermissionDeniedNotice
import com.ahmedabad.noisemeter.ui.ValueRow
import com.ahmedabad.noisemeter.ui.formatDb
import com.ahmedabad.noisemeter.ui.formatDuration
import com.ahmedabad.noisemeter.ui.formatGain
import com.ahmedabad.noisemeter.ui.rememberMicrophonePermission
import com.ahmedabad.noisemeter.ui.theme.MyNoiseAppTheme

@Composable
fun MeasurementScreen(
    viewModel: MeasurementViewModel,
    calibration: Calibration?,
    onCalibrate: () -> Unit,
    onOpenSaved: () -> Unit,
    onOpenGuidance: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsState()
    val location by viewModel.location.collectAsState()
    val permission = rememberMicrophonePermission(LOCATION_PERMISSIONS, viewModel::onAppShown)
    var showReminder by rememberSaveable { mutableStateOf(false) }
    val start = { permission.runWithPermission { viewModel.start(calibration) } }
    KeepScreenOn(state.phase == Phase.RUNNING)

    if (showReminder) {
        CalibrationReminder(
            onCalibrate = {
                showReminder = false
                onCalibrate()
            },
            onContinue = {
                showReminder = false
                start()
            },
            onDismiss = { showReminder = false },
        )
    }

    ViewsAndContent(
        modifier = modifier,
        views = { Views(state, location, it) },
    ) { contentModifier ->
        MeasurementContent(
            state = state,
            location = location,
            gainDb = calibration?.gainDb,
            permissionDenied = permission.denied,
            onLocationPermissionResult = viewModel::onAppShown,
            onSelectMode = viewModel::selectMode,
            onHeightChange = viewModel::setHeight,
            onSelectArea = viewModel::selectArea,
            onStart = {
                if (calibration == null && viewModel.takeCalibrationReminder()) showReminder = true else start()
            },
            onPause = { viewModel.pause() },
            onResume = viewModel::resume,
            onStop = viewModel::stop,
            onCalibrate = onCalibrate,
            onOpenSaved = onOpenSaved,
            onOpenGuidance = onOpenGuidance,
            modifier = contentModifier,
        )
    }
}

private enum class ViewTab(@param:StringRes val label: Int) {
    MAP(R.string.tab_map),
    LEVEL(R.string.tab_level),
    SPECTRUM(R.string.tab_spectrum),
    SPECTROGRAM(R.string.tab_spectrogram),
}

private val BANDS = ThirdOctaveBand.forSampleRate(Microphone.SAMPLE_RATE)

/** The map and the charts, one at a time. */
@Composable
private fun Views(state: MeasurementUiState, location: LocationState, modifier: Modifier) {
    var selected by rememberSaveable { mutableStateOf(ViewTab.MAP) }
    Column(modifier) {
        SecondaryScrollableTabRow(selected.ordinal, edgePadding = 0.dp) {
            for (tab in ViewTab.entries) {
                Tab(tab == selected, { selected = tab }, text = { Text(stringResource(tab.label), maxLines = 1) })
            }
        }
        val fill = Modifier.fillMaxSize()
        when (selected) {
            ViewTab.MAP -> NoiseMap(location, state.track, fill)
            ViewTab.LEVEL -> LevelChart(state.chart, fill)
            ViewTab.SPECTRUM -> SpectrumChart(state.chart, BANDS, fill)
            ViewTab.SPECTROGRAM -> SpectrogramChart(state.chart, BANDS, fill)
        }
    }
}

/** Map and charts above the readings, or beside them when the screen is wide. */
@Composable
private fun ViewsAndContent(
    modifier: Modifier,
    views: @Composable (Modifier) -> Unit,
    content: @Composable (Modifier) -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        if (maxWidth > maxHeight) {
            Row {
                views(Modifier.weight(1f).fillMaxHeight())
                content(Modifier.weight(1f))
            }
        } else {
            Column {
                views(Modifier.fillMaxWidth().weight(0.4f))
                content(Modifier.weight(0.6f))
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

@Composable
private fun MeasurementContent(
    state: MeasurementUiState,
    location: LocationState,
    gainDb: Double?,
    permissionDenied: Boolean,
    onLocationPermissionResult: () -> Unit,
    onSelectMode: (SamplingMode) -> Unit,
    onHeightChange: (String) -> Unit,
    onSelectArea: (AreaType) -> Unit,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onCalibrate: () -> Unit,
    onOpenSaved: () -> Unit,
    onOpenGuidance: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val active = state.phase == Phase.RUNNING || state.phase == Phase.PAUSED
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.leq_label), style = MaterialTheme.typography.titleLarge)
        Text(formatDb(state.reading?.leqDb), fontSize = 88.sp, lineHeight = 96.sp)
        if (gainDb == null) {
            Text(
                stringResource(R.string.not_calibrated),
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
        } else {
            Text(stringResource(R.string.calibrated, formatGain(gainDb)), textAlign = TextAlign.Center)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            when (state.phase) {
                Phase.IDLE, Phase.FINISHED -> Button(onStart, enabled = state.heightM != null) {
                    Text(stringResource(R.string.start))
                }
                Phase.RUNNING -> OutlinedButton(onPause) { Text(stringResource(R.string.pause)) }
                Phase.PAUSED -> Button(onResume) { Text(stringResource(R.string.resume)) }
            }
            if (active) Button(onStop) { Text(stringResource(R.string.stop)) }
        }

        if (!active) TextButton(onOpenGuidance) { Text(stringResource(R.string.guide_title)) }

        if (permissionDenied) PermissionDeniedNotice()
        state.message?.let { Text(stringResource(it), textAlign = TextAlign.Center) }

        val laeqDb = state.result?.laeq ?: state.reading?.laeqDb
        if (laeqDb != null && state.area != null) LimitCard(laeqDb, state.area, state.period)
        state.quality?.let { QualityCard(it) }
        state.result?.let { HealthCard(it.laeq, state.period) }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModeChip(SamplingMode.FAST, R.string.mode_fast, state.mode, !active, onSelectMode)
            ModeChip(SamplingMode.SLOW, R.string.mode_slow, state.mode, !active, onSelectMode)
        }

        if (!active) {
            AreaSelector(state.area, onSelectArea)
            HeightField(state.heightText, state.heightM == null, onHeightChange)
        }

        if (!active) {
            TextButton(onCalibrate) {
                Text(stringResource(if (gainDb == null) R.string.calibrate else R.string.recalibrate))
            }
            TextButton(onOpenSaved) { Text(stringResource(R.string.saved_title)) }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ValueRow(stringResource(R.string.duration), formatDuration(state.reading?.elapsedMillis ?: 0))
                ValueRow(stringResource(R.string.laeq), formatDb(laeqDb))
                state.result?.let { ResultRows(it) }
            }
        }

        LocationStatus(location, onLocationPermissionResult)

        Text(
            stringResource(
                when (state.inputPath) {
                    InputPath.UNPROCESSED -> R.string.input_unprocessed
                    InputPath.VOICE_RECOGNITION -> R.string.input_voice_recognition
                },
            ),
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.developed_by),
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun HeightField(text: String, invalid: Boolean, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = text,
        onValueChange = onChange,
        label = { Text(stringResource(R.string.height)) },
        supportingText = if (invalid) ({ Text(stringResource(R.string.height_range)) }) else null,
        isError = invalid,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ModeChip(
    mode: SamplingMode,
    label: Int,
    selected: SamplingMode,
    enabled: Boolean,
    onSelect: (SamplingMode) -> Unit,
) {
    FilterChip(
        selected = mode == selected,
        onClick = { onSelect(mode) },
        label = { Text(stringResource(label)) },
        enabled = enabled,
    )
}

@Composable
private fun ResultRows(result: NoiseIndices) {
    ValueRow(stringResource(R.string.minimum), formatDb(result.min))
    ValueRow(stringResource(R.string.maximum), formatDb(result.max))
    ValueRow("L10", formatDb(result.l10))
    ValueRow("L50", formatDb(result.l50))
    ValueRow("L90", formatDb(result.l90))
    ValueRow(stringResource(R.string.noise_climate), formatDb(result.noiseClimate))
    ValueRow(stringResource(R.string.noise_pollution_level), formatDb(result.noisePollutionLevel))
    ValueRow(stringResource(R.string.traffic_noise_index), formatDb(result.trafficNoiseIndex))
}

@Preview(showBackground = true)
@Composable
private fun FinishedPreview() {
    MyNoiseAppTheme {
        MeasurementContent(
            state = MeasurementUiState(
                inputPath = InputPath.UNPROCESSED,
                phase = Phase.FINISHED,
                reading = LiveReading(64.2, 66.1, 45_000),
                result = NoiseIndices(66.1, 52.3, 81.0, 69.4, 63.0, 55.8),
            ),
            location = LocationState(permitted = true, headingDeg = 120),
            gainDb = 3.5,
            permissionDenied = false,
            onHeightChange = {}, onSelectArea = {}, onOpenSaved = {}, onOpenGuidance = {},
            onSelectMode = {}, onStart = {}, onPause = {}, onResume = {}, onStop = {}, onCalibrate = {}, onLocationPermissionResult = {},
        )
    }
}
