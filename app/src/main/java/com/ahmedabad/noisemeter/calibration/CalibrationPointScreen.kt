package com.ahmedabad.noisemeter.calibration

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ahmedabad.noisemeter.R
import com.ahmedabad.noisemeter.measurement.InputPath
import com.ahmedabad.noisemeter.measurement.LiveReading
import com.ahmedabad.noisemeter.ui.BodyText
import com.ahmedabad.noisemeter.ui.KeepScreenOn
import com.ahmedabad.noisemeter.ui.Page
import com.ahmedabad.noisemeter.ui.PermissionDeniedNotice
import com.ahmedabad.noisemeter.ui.ReadingRow
import com.ahmedabad.noisemeter.ui.Section
import com.ahmedabad.noisemeter.ui.WarningBand
import com.ahmedabad.noisemeter.ui.formatDb
import com.ahmedabad.noisemeter.ui.formatDuration
import com.ahmedabad.noisemeter.ui.formatGain
import com.ahmedabad.noisemeter.ui.inputPathName
import com.ahmedabad.noisemeter.ui.rememberMicrophonePermission
import com.ahmedabad.noisemeter.ui.theme.MyNoiseAppTheme
import com.ahmedabad.noisemeter.ui.theme.ReadingLarge
import com.ahmedabad.noisemeter.ui.theme.appColors
import kotlin.math.abs

private const val UNUSUAL_GAIN_DB = 15.0

/** The levels usually measured, one point each. */
private val SUGGESTED_LEVELS = listOf(50, 60, 70, 80, 90)

/**
 * One calibration point after another: set up, measure the phone's raw LAeq, type the meter's LAeq.
 * Leaving discards the unsaved points, after asking if there are any.
 */
@Composable
fun CalibrationPointScreen(viewModel: CalibrationViewModel, onSaved: () -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsState()
    val permission = rememberMicrophonePermission()
    var method by rememberSaveable { mutableStateOf(CalibrationMethod.CLASS_1_METER) }
    var referenceText by rememberSaveable { mutableStateOf("") }
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    KeepScreenOn(state.recording)

    val leave = {
        viewModel.discard()
        onBack()
    }
    val back = { if (state.points.isNotEmpty() || state.deviceDb != null || state.recording) confirmLeave = true else leave() }
    BackHandler(onBack = back)
    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text(stringResource(R.string.discard_calibration_title)) },
            text = { Text(stringResource(R.string.discard_calibration_text)) },
            confirmButton = {
                TextButton({
                    confirmLeave = false
                    leave()
                }) { Text(stringResource(R.string.discard), color = appColors.overLimit) }
            },
            dismissButton = { TextButton({ confirmLeave = false }) { Text(stringResource(R.string.keep_calibrating)) } },
        )
    }

    CalibrationPointContent(
        state = state,
        method = method,
        referenceText = referenceText,
        permissionDenied = permission.denied,
        onSelectMethod = { method = it },
        onReferenceChange = { referenceText = it },
        onStart = { permission.runWithPermission(viewModel::startComparison) },
        onStop = viewModel::finishComparison,
        onRemovePoint = viewModel::removePoint,
        onSavePoint = { reference ->
            viewModel.addPoint(reference)
            referenceText = ""
        },
        onFinish = { reference ->
            viewModel.save(method, reference)
            referenceText = ""
            onSaved()
        },
        onBack = back,
        modifier = modifier,
    )
}

@Composable
internal fun CalibrationPointContent(
    state: CalibrationUiState,
    method: CalibrationMethod,
    referenceText: String,
    permissionDenied: Boolean,
    onSelectMethod: (CalibrationMethod) -> Unit,
    onReferenceChange: (String) -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onRemovePoint: (Int) -> Unit,
    onSavePoint: (Double) -> Unit,
    onFinish: (Double?) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val deviceDb = state.deviceDb
    val reference = parseReferenceLevel(referenceText).takeIf { deviceDb != null }
    val finishCount = state.points.size + if (reference != null) 1 else 0
    Page(
        title = stringResource(R.string.calibration_point_title, state.points.size + 1),
        onBack = onBack,
        modifier = modifier,
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    { onFinish(reference) },
                    Modifier.weight(1f).heightIn(min = 48.dp),
                    enabled = finishCount > 0 && !state.recording,
                ) { Text(pluralFinish(finishCount)) }
                Button(
                    { reference?.let(onSavePoint) },
                    Modifier.weight(1f).heightIn(min = 48.dp),
                    enabled = reference != null,
                ) { Text(stringResource(R.string.save_point_and_continue)) }
            }
        },
    ) {
        if (state.points.isNotEmpty()) {
            Section(title = stringResource(R.string.points_so_far)) {
                PointTable(state.points, null)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    state.points.indices.forEach { i ->
                        TextButton({ onRemovePoint(i) }, Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.remove_point, i + 1))
                        }
                    }
                }
                SpreadText(state.points)
            }
        }

        Section(title = stringResource(R.string.step_set_up)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (option in CalibrationMethod.entries) {
                    FilterChip(
                        selected = option == method,
                        onClick = { onSelectMethod(option) },
                        label = { Text(methodName(option)) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
            BodyText(stringResource(R.string.calibration_instructions, CalibrationViewModel.MIN_SECONDS))
            val next = SUGGESTED_LEVELS.getOrNull(state.points.size)
            BodyText(
                if (next != null) {
                    stringResource(R.string.suggested_levels_next, SUGGESTED_LEVELS.joinToString(", "), next)
                } else {
                    stringResource(R.string.suggested_levels_done)
                },
            )
            Text(
                stringResource(R.string.calibrating_source, stringResource(inputPathName(state.inputPath))),
                style = MaterialTheme.typography.bodySmall,
                color = appColors.secondaryText,
            )
        }

        Section(title = stringResource(R.string.step_measure)) {
            val elapsed = state.reading?.elapsedMillis ?: 0
            LinearProgressIndicator(
                progress = { (elapsed / (CalibrationViewModel.MIN_SECONDS * 1000f)).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
            )
            ReadingRow(stringResource(R.string.duration), formatDuration(elapsed))
            ReadingRow(stringResource(R.string.phone_laeq), formatDb(if (state.recording) state.reading?.laeqDb else deviceDb))
            if (state.clipped) {
                WarningBand(stringResource(R.string.clipping_detected), Icons.Filled.Warning)
            } else if (state.recording || deviceDb != null) {
                Text(stringResource(R.string.no_clipping), style = MaterialTheme.typography.bodyMedium)
            }
            if (state.unsteady) WarningBand(stringResource(R.string.calibration_unsteady), Icons.Filled.Warning)
            if (state.recording) {
                Button(onStop, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.stop)) }
            } else {
                OutlinedButton(onStart, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(stringResource(if (deviceDb != null) R.string.measure_again else R.string.start))
                }
            }
            if (permissionDenied) PermissionDeniedNotice()
            state.message?.let { Text(stringResource(it), color = appColors.overLimit, style = MaterialTheme.typography.bodyMedium) }
        }

        Section(title = stringResource(R.string.step_meter)) {
            if (deviceDb == null) {
                BodyText(stringResource(R.string.step_meter_wait))
            } else {
                OutlinedTextField(
                    value = referenceText,
                    onValueChange = onReferenceChange,
                    label = { Text(stringResource(R.string.meter_laeq)) },
                    supportingText = { Text(stringResource(R.string.meter_range)) },
                    isError = referenceText.isNotBlank() && reference == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (reference != null) {
                    val difference = reference - deviceDb
                    Column(horizontalAlignment = Alignment.Start) {
                        Text(stringResource(R.string.meter_minus_phone), style = MaterialTheme.typography.labelMedium, color = appColors.secondaryText)
                        Text(formatGain(difference), style = ReadingLarge)
                    }
                    if (abs(difference) > UNUSUAL_GAIN_DB) WarningBand(stringResource(R.string.gain_unusual), Icons.Filled.Warning)
                }
            }
        }
    }
}

@Composable
private fun pluralFinish(count: Int): String =
    androidx.compose.ui.res.pluralStringResource(R.plurals.finish_with_points, count, count)

// Previews: sample data only lives here.

@Composable
private fun PointPreview(dark: Boolean, state: CalibrationUiState, reference: String) {
    MyNoiseAppTheme(dark) {
        CalibrationPointContent(
            state = state,
            method = CalibrationMethod.CLASS_1_METER,
            referenceText = reference,
            permissionDenied = false,
            onSelectMethod = {}, onReferenceChange = {}, onStart = {}, onStop = {}, onRemovePoint = {},
            onSavePoint = {}, onFinish = {}, onBack = {},
            modifier = Modifier.fillMaxSize(),
        )
    }
}

private val previewPoints = listOf(CalibrationPoint(50.2, 45.9), CalibrationPoint(60.1, 55.6))

@Preview(name = "Calibration point, light", heightDp = 1400)
@Composable
private fun PointLightPreview() = PointPreview(
    dark = false,
    state = CalibrationUiState(InputPath.UNPROCESSED, points = previewPoints, deviceDb = 65.7),
    reference = "70.0",
)

@Preview(name = "Calibration point measuring, dark", heightDp = 1400)
@Composable
private fun PointDarkPreview() = PointPreview(
    dark = true,
    state = CalibrationUiState(
        InputPath.UNPROCESSED,
        points = previewPoints,
        recording = true,
        reading = LiveReading(75.9, 75.8, 6_500),
        clipped = true,
    ),
    reference = "",
)
