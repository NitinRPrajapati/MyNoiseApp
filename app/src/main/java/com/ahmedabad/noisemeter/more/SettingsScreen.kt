package com.ahmedabad.noisemeter.more

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ahmedabad.noisemeter.R
import com.ahmedabad.noisemeter.acoustics.SamplingMode
import com.ahmedabad.noisemeter.assessment.AreaType
import com.ahmedabad.noisemeter.assessment.label
import com.ahmedabad.noisemeter.measurement.InputPath
import com.ahmedabad.noisemeter.settings.Settings
import com.ahmedabad.noisemeter.storage.TimestampFormat
import com.ahmedabad.noisemeter.ui.Page
import com.ahmedabad.noisemeter.ui.Section
import com.ahmedabad.noisemeter.ui.SectionTitle
import com.ahmedabad.noisemeter.ui.inputPathName
import com.ahmedabad.noisemeter.ui.theme.MyNoiseAppTheme
import com.ahmedabad.noisemeter.ui.theme.ThemeMode
import com.ahmedabad.noisemeter.ui.theme.appColors

/**
 * @param available the microphone sources this phone offers.
 * @param measuring source changes wait until the measurement in progress has ended.
 */
@Composable
fun SettingsScreen(
    settings: Settings,
    available: List<InputPath>,
    measuring: Boolean,
    onChange: ((Settings) -> Settings) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Page(stringResource(R.string.settings_title), onBack = onBack, modifier = modifier) {
        Section(title = stringResource(R.string.settings_measuring)) {
            SectionTitle(stringResource(R.string.setting_time_weighting))
            Segmented(
                options = listOf(SamplingMode.FAST to R.string.mode_fast, SamplingMode.SLOW to R.string.mode_slow),
                selected = settings.mode,
                onSelect = { mode -> onChange { it.copy(mode = mode) } },
            )
            SectionTitle(stringResource(R.string.setting_default_area))
            Column(Modifier.selectableGroup()) {
                RadioRow(stringResource(R.string.area_not_chosen), settings.area == null) { onChange { it.copy(area = null) } }
                for (area in AreaType.entries) {
                    RadioRow(stringResource(area.label()), settings.area == area) { onChange { it.copy(area = area) } }
                }
            }
            SectionTitle(stringResource(R.string.microphone_source))
            Column(Modifier.selectableGroup()) {
                RadioRow(stringResource(R.string.source_best), settings.inputPath == null, enabled = !measuring) {
                    onChange { it.copy(inputPath = null) }
                }
                for (path in InputPath.entries) {
                    RadioRow(
                        stringResource(inputPathName(path)) +
                            if (path in available) "" else " · " + stringResource(R.string.source_not_available),
                        settings.inputPath == path,
                        enabled = path in available && !measuring,
                    ) { onChange { it.copy(inputPath = path) } }
                }
            }
            Hint(stringResource(if (measuring) R.string.source_wait else R.string.source_hint))
            SwitchRow(R.string.setting_field_check, R.string.setting_field_check_hint, settings.fieldCheck) { on ->
                onChange { it.copy(fieldCheck = on) }
            }
            SwitchRow(R.string.setting_keep_screen_on, R.string.setting_keep_screen_on_hint, settings.keepScreenOn) { on ->
                onChange { it.copy(keepScreenOn = on) }
            }
        }

        Section(title = stringResource(R.string.settings_files)) {
            SectionTitle(stringResource(R.string.setting_timestamps))
            Column(Modifier.selectableGroup()) {
                for ((format, label) in listOf(
                    TimestampFormat.BOTH to R.string.timestamps_both,
                    TimestampFormat.UTC to R.string.timestamps_utc,
                    TimestampFormat.LOCAL to R.string.timestamps_local,
                )) {
                    RadioRow(stringResource(label), settings.export.timestamps == format) {
                        onChange { it.copy(export = it.export.copy(timestamps = format)) }
                    }
                }
            }
            SwitchRow(R.string.setting_high_speed, R.string.setting_high_speed_hint, settings.export.tagHighSpeed) { on ->
                onChange { it.copy(export = it.export.copy(tagHighSpeed = on)) }
            }
            SwitchRow(R.string.setting_device_details, R.string.setting_device_details_hint, settings.export.deviceDetails) { on ->
                onChange { it.copy(export = it.export.copy(deviceDetails = on)) }
            }
            Hint(stringResource(R.string.settings_files_hint))
        }

        Section(title = stringResource(R.string.setting_theme)) {
            Column(Modifier.selectableGroup()) {
                for ((mode, label) in listOf(
                    ThemeMode.LIGHT to R.string.theme_light,
                    ThemeMode.DARK to R.string.theme_dark,
                    ThemeMode.SYSTEM to R.string.theme_system,
                )) {
                    RadioRow(stringResource(label), settings.theme == mode) { onChange { it.copy(theme = mode) } }
                }
            }
        }
    }
}

@Composable
private fun <T> Segmented(options: List<Pair<T, Int>>, selected: T, onSelect: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { i, (value, label) ->
            SegmentedButton(
                selected = value == selected,
                onClick = { onSelect(value) },
                shape = SegmentedButtonDefaults.itemShape(i, options.size),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(label)) }
        }
    }
}

@Composable
private fun RadioRow(text: String, selected: Boolean, enabled: Boolean = true, onSelect: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected, enabled = enabled, onClick = onSelect, role = Role.RadioButton),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RadioButton(selected, onClick = null, enabled = enabled)
        Text(text, style = MaterialTheme.typography.bodyLarge, color = if (enabled) appColors.text else appColors.secondaryText)
    }
}

@Composable
private fun SwitchRow(@StringRes title: Int, @StringRes hint: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(checked, onValueChange = onChange, role = Role.Switch),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(hint), style = MaterialTheme.typography.bodySmall, color = appColors.secondaryText)
        }
        Switch(checked, onCheckedChange = null)
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = appColors.secondaryText)
}

@Preview(name = "Settings, light", heightDp = 1700)
@Composable
private fun SettingsLightPreview() = MyNoiseAppTheme(dark = false) {
    SettingsScreen(Settings(area = AreaType.RESIDENTIAL), InputPath.entries, measuring = false, onChange = {}, onBack = {}, modifier = Modifier.fillMaxSize())
}

@Preview(name = "Settings, dark", heightDp = 1700)
@Composable
private fun SettingsDarkPreview() = MyNoiseAppTheme(dark = true) {
    SettingsScreen(Settings(theme = ThemeMode.DARK), listOf(InputPath.VOICE_RECOGNITION), measuring = true, onChange = {}, onBack = {}, modifier = Modifier.fillMaxSize())
}
