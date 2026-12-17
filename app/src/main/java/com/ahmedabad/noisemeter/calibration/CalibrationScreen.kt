package com.ahmedabad.noisemeter.calibration

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ahmedabad.noisemeter.R
import com.ahmedabad.noisemeter.ui.KeepScreenOn
import com.ahmedabad.noisemeter.ui.PermissionDeniedNotice
import com.ahmedabad.noisemeter.ui.ValueRow
import com.ahmedabad.noisemeter.ui.formatDb
import com.ahmedabad.noisemeter.ui.formatDuration
import com.ahmedabad.noisemeter.ui.formatGain
import com.ahmedabad.noisemeter.ui.rememberMicrophonePermission
import java.text.DateFormat
import java.util.Date
import kotlin.math.abs

private const val UNUSUAL_GAIN_DB = 15.0

@Composable
fun CalibrationScreen(
    viewModel: CalibrationViewModel,
    onSaved: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsState()
    val permission = rememberMicrophonePermission()
    var method by rememberSaveable { mutableStateOf(CalibrationMethod.CLASS_1_METER) }
    var referenceText by rememberSaveable { mutableStateOf("") }
    val close = {
        viewModel.discard()
        onClose()
    }
    BackHandler(onBack = close)
    KeepScreenOn(state.recording)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.calibration_title), style = MaterialTheme.typography.headlineSmall)
        state.saved?.let { SavedCalibration(it) }

        Text(stringResource(R.string.calibration_step_meter), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (option in CalibrationMethod.entries) {
                FilterChip(
                    selected = option == method,
                    onClick = { method = option },
                    label = { Text(methodName(option)) },
                )
            }
        }

        Text(stringResource(R.string.calibration_step_measure), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.calibration_instructions, CalibrationViewModel.MIN_SECONDS))
        if (state.recording) {
            ValueRow(stringResource(R.string.duration), formatDuration(state.reading?.elapsedMillis ?: 0))
            ValueRow(stringResource(R.string.phone_laeq), formatDb(state.reading?.laeqDb))
            Button(viewModel::finishComparison) { Text(stringResource(R.string.stop)) }
        } else {
            Button({ permission.runWithPermission(viewModel::startComparison) }) {
                Text(stringResource(if (state.deviceDb == null) R.string.start else R.string.measure_again))
            }
        }
        if (permission.denied) PermissionDeniedNotice()
        state.message?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }

        state.deviceDb?.let { deviceDb ->
            if (state.unsteady) {
                Text(stringResource(R.string.calibration_unsteady), color = MaterialTheme.colorScheme.error)
            }
            Text(stringResource(R.string.calibration_step_reading), style = MaterialTheme.typography.titleMedium)
            ValueRow(stringResource(R.string.phone_laeq), formatDb(deviceDb))
            val reference = parseReferenceLevel(referenceText)
            OutlinedTextField(
                value = referenceText,
                onValueChange = { referenceText = it },
                label = { Text(stringResource(R.string.meter_laeq)) },
                supportingText = { Text(stringResource(R.string.meter_range)) },
                isError = referenceText.isNotBlank() && reference == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (reference != null) {
                val gain = reference - deviceDb
                ValueRow(stringResource(R.string.gain), formatGain(gain))
                if (abs(gain) > UNUSUAL_GAIN_DB) {
                    Text(stringResource(R.string.gain_unusual), color = MaterialTheme.colorScheme.error)
                }
            }
            Button(
                onClick = {
                    reference?.let {
                        viewModel.save(method, it)
                        onSaved()
                    }
                },
                enabled = reference != null,
            ) { Text(stringResource(R.string.save_calibration)) }
        }

        TextButton(close) { Text(stringResource(R.string.back)) }
    }
}

@Composable
private fun SavedCalibration(calibration: Calibration) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.current_calibration), style = MaterialTheme.typography.titleMedium)
            ValueRow(stringResource(R.string.gain), formatGain(calibration.gainDb))
            ValueRow(stringResource(R.string.reference), methodName(calibration.method))
            ValueRow(
                stringResource(R.string.date),
                DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                    .format(Date(calibration.epochMillis)),
            )
        }
    }
}

@Composable
private fun methodName(method: CalibrationMethod) = stringResource(
    when (method) {
        CalibrationMethod.CLASS_1_METER -> R.string.class_1_meter
        CalibrationMethod.CLASS_2_METER -> R.string.class_2_meter
    },
)
