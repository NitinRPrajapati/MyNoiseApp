package com.ahmedabad.noisemeter.measurement

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ahmedabad.noisemeter.R
import com.ahmedabad.noisemeter.assessment.AreaType
import com.ahmedabad.noisemeter.assessment.LimitPeriod
import com.ahmedabad.noisemeter.assessment.label
import com.ahmedabad.noisemeter.calibration.Calibration
import com.ahmedabad.noisemeter.location.LOCATION_PERMISSIONS
import com.ahmedabad.noisemeter.location.LocationNotice
import com.ahmedabad.noisemeter.location.LocationState
import com.ahmedabad.noisemeter.ui.BodyText
import com.ahmedabad.noisemeter.ui.InfoRow
import com.ahmedabad.noisemeter.ui.Page
import com.ahmedabad.noisemeter.ui.PermissionDeniedNotice
import com.ahmedabad.noisemeter.ui.Section
import com.ahmedabad.noisemeter.ui.formatDate
import com.ahmedabad.noisemeter.ui.formatDb
import com.ahmedabad.noisemeter.ui.formatGain
import com.ahmedabad.noisemeter.ui.inputPathName
import com.ahmedabad.noisemeter.ui.rememberMicrophonePermission
import com.ahmedabad.noisemeter.ui.theme.MyNoiseAppTheme
import com.ahmedabad.noisemeter.ui.theme.ReadingSmall
import com.ahmedabad.noisemeter.ui.theme.appColors

/** Recommended phone height; outside it the user is advised, not stopped. */
private val ADVISED_HEIGHT_M = 1.2..1.5

/** The field rules checked before each start; How to measure in More has all nine. */
private val FIELD_CHECKS = listOf(
    R.string.check_outdoors,
    R.string.check_hand,
    R.string.check_quiet,
    R.string.check_duration,
)

@Composable
fun NewMeasurementScreen(
    viewModel: MeasurementViewModel,
    calibration: Calibration?,
    fieldCheck: Boolean,
    onStarted: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsState()
    val location by viewModel.location.collectAsState()
    val permission = rememberMicrophonePermission(LOCATION_PERMISSIONS, viewModel::onAppShown)
    val checked = rememberSaveable(saver = checkedSaver) { mutableStateListOf<Int>() }
    NewMeasurementContent(
        state = state,
        location = location,
        calibration = calibration,
        fieldCheck = fieldCheck,
        checked = checked,
        nowMillis = System.currentTimeMillis(),
        permissionDenied = permission.denied,
        onSelectArea = viewModel::selectArea,
        onHeightChange = viewModel::setHeight,
        onLocationPermissionResult = viewModel::onAppShown,
        onStart = {
            permission.runWithPermission {
                viewModel.start(calibration)
                onStarted()
            }
        },
        onBack = onBack,
        modifier = modifier,
    )
}

private val checkedSaver = androidx.compose.runtime.saveable.listSaver<SnapshotStateList<Int>, Int>(
    save = { it.toList() },
    restore = { mutableStateListOf(*it.toTypedArray()) },
)

@Composable
internal fun NewMeasurementContent(
    state: MeasurementUiState,
    location: LocationState,
    calibration: Calibration?,
    fieldCheck: Boolean,
    checked: SnapshotStateList<Int>,
    nowMillis: Long,
    permissionDenied: Boolean,
    onSelectArea: (AreaType) -> Unit,
    onHeightChange: (String) -> Unit,
    onLocationPermissionResult: () -> Unit,
    onStart: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val period = LimitPeriod.at(nowMillis)
    val ready = state.area != null && state.heightM != null
    Page(
        title = stringResource(R.string.new_measurement_title),
        onBack = onBack,
        modifier = modifier,
        bottomBar = {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                if (!ready) {
                    Text(
                        stringResource(if (state.area == null) R.string.choose_area_first else R.string.height_range),
                        style = MaterialTheme.typography.bodySmall,
                        color = appColors.secondaryText,
                    )
                }
                Button(onStart, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = ready) {
                    Text(stringResource(R.string.start_measurement))
                }
            }
        },
    ) {
        Section(title = stringResource(R.string.area_type)) {
            Text(
                stringResource(
                    if (period == LimitPeriod.DAY) R.string.period_now_day else R.string.period_now_night,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = appColors.secondaryText,
            )
            Column(Modifier.selectableGroup()) {
                for (area in AreaType.entries) AreaOption(area, area == state.area, period) { onSelectArea(area) }
            }
            if (state.area == AreaType.SILENCE) BodyText(stringResource(R.string.area_silence_hint))
        }

        Section(title = stringResource(R.string.phone_height)) {
            OutlinedTextField(
                value = state.heightText,
                onValueChange = onHeightChange,
                label = { Text(stringResource(R.string.height)) },
                supportingText = {
                    val height = state.heightM
                    when {
                        height == null -> Text(stringResource(R.string.height_range))
                        height !in ADVISED_HEIGHT_M -> Text(stringResource(R.string.height_advice), color = appColors.overLimit)
                        else -> Text(stringResource(R.string.height_ok))
                    }
                },
                isError = state.heightM == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (fieldCheck) {
            Section(title = stringResource(R.string.field_check)) {
                for (item in FIELD_CHECKS) CheckItem(item, item in checked) { if (it) checked += item else checked -= item }
                Text(stringResource(R.string.field_check_more), style = MaterialTheme.typography.bodySmall, color = appColors.secondaryText)
            }
        }

        Section(title = stringResource(R.string.instrument_status)) {
            InfoRow(
                stringResource(R.string.calibration_title),
                if (calibration == null) {
                    stringResource(R.string.chip_not_calibrated)
                } else {
                    stringResource(R.string.calibrated_on, formatGain(calibration.gainDb), formatDate(calibration.epochMillis))
                },
            )
            InfoRow(stringResource(R.string.microphone_source), stringResource(inputPathName(state.inputPath)))
            InfoRow(
                stringResource(R.string.gps_accuracy),
                location.fix?.accuracyM?.let { stringResource(R.string.accuracy_value, formatDb(it.toDouble())) }
                    ?: stringResource(R.string.gps_no_fix),
            )
            LocationNotice(location, onLocationPermissionResult)
            if (permissionDenied) PermissionDeniedNotice()
        }
    }
}

@Composable
private fun AreaOption(area: AreaType, selected: Boolean, period: LimitPeriod, onSelect: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(selected, onClick = onSelect, role = Role.RadioButton),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RadioButton(selected, onClick = null)
        Column(Modifier.weight(1f)) {
            Text(stringResource(area.label()), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(R.string.limits_day_night, area.dayLimitDb, area.nightLimitDb),
                style = MaterialTheme.typography.bodySmall,
                color = appColors.secondaryText,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(stringResource(R.string.limit_value, area.limitDb(period)), style = ReadingSmall, fontWeight = FontWeight.Medium)
            Text(
                stringResource(if (period == LimitPeriod.DAY) R.string.now_day else R.string.now_night),
                style = MaterialTheme.typography.labelSmall,
                color = appColors.secondaryText,
            )
        }
    }
}

@Composable
private fun CheckItem(@StringRes text: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(checked, onValueChange = onChange, role = Role.Checkbox),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Checkbox(checked, onCheckedChange = null)
        Text(stringResource(text), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun NewMeasurementPreview(dark: Boolean, state: MeasurementUiState, calibration: Calibration?) {
    MyNoiseAppTheme(dark) {
        NewMeasurementContent(
            state = state,
            location = PreviewSamples.location,
            calibration = calibration,
            fieldCheck = true,
            checked = remember { mutableStateListOf(R.string.check_outdoors) },
            nowMillis = PreviewSamples.NOW,
            permissionDenied = false,
            onSelectArea = {}, onHeightChange = {}, onLocationPermissionResult = {}, onStart = {}, onBack = {},
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Preview(name = "New measurement, light", heightDp = 1200)
@Composable
private fun NewMeasurementLightPreview() = NewMeasurementPreview(
    dark = false,
    state = MeasurementUiState(InputPath.UNPROCESSED, area = AreaType.RESIDENTIAL),
    calibration = PreviewSamples.calibration,
)

@Preview(name = "New measurement, dark", heightDp = 1200)
@Composable
private fun NewMeasurementDarkPreview() = NewMeasurementPreview(
    dark = true,
    state = MeasurementUiState(InputPath.VOICE_RECOGNITION, heightText = "1.8"),
    calibration = null,
)
