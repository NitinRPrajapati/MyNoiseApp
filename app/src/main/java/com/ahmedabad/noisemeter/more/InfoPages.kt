package com.ahmedabad.noisemeter.more

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.ahmedabad.noisemeter.R
import com.ahmedabad.noisemeter.assessment.InterpretationTable
import com.ahmedabad.noisemeter.assessment.InterpretedIndex
import com.ahmedabad.noisemeter.assessment.AreaType
import com.ahmedabad.noisemeter.assessment.label
import com.ahmedabad.noisemeter.calibration.Calibration
import com.ahmedabad.noisemeter.measurement.InputPath
import com.ahmedabad.noisemeter.ui.BodyText
import com.ahmedabad.noisemeter.ui.EmptyState
import com.ahmedabad.noisemeter.ui.InfoRow
import com.ahmedabad.noisemeter.ui.Page
import com.ahmedabad.noisemeter.ui.Section
import com.ahmedabad.noisemeter.ui.formatDate
import com.ahmedabad.noisemeter.ui.formatGain
import com.ahmedabad.noisemeter.ui.inputPathName
import com.ahmedabad.noisemeter.ui.theme.MyNoiseAppTheme
import com.ahmedabad.noisemeter.ui.theme.ReadingSmall
import com.ahmedabad.noisemeter.ui.theme.appColors

/** The CPCB table, the formulas, the signal chain and what the readings can and cannot be used for. */
@Composable
fun MethodsAndLimitsScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    Page(stringResource(R.string.methods_title), onBack = onBack, modifier = modifier) {
        Section(title = stringResource(R.string.cpcb_table_title)) {
            TableRow(stringResource(R.string.area_type), stringResource(R.string.cpcb_day), stringResource(R.string.cpcb_night), header = true)
            for (area in AreaType.entries) {
                TableRow(stringResource(area.label()), area.dayLimitDb.toString(), area.nightLimitDb.toString())
            }
            Note(R.string.cpcb_table_note)
            Note(R.string.limit_note)
        }
        Section(title = stringResource(R.string.interpretation_title)) {
            Note(R.string.interpretation_note)
            for (index in InterpretedIndex.entries) {
                Text(stringResource(index.title), style = MaterialTheme.typography.titleSmall)
                InterpretationTable(index, current = null)
            }
        }
        Section(title = stringResource(R.string.formulas_title)) {
            Formula(R.string.formula_laeq_name, R.string.formula_laeq)
            Formula(R.string.formula_ln_name, R.string.formula_ln)
            Formula(R.string.formula_nc_name, R.string.formula_nc)
            Formula(R.string.formula_lnp_name, R.string.formula_lnp)
            Formula(R.string.formula_tni_name, R.string.formula_tni)
            Formula(R.string.formula_nei_name, R.string.formula_nei)
            Formula(R.string.formula_rne_name, R.string.formula_rne)
            Formula(R.string.formula_correction_name, R.string.formula_correction)
        }
        Section(title = stringResource(R.string.signal_chain_title)) {
            for (step in listOf(
                R.string.chain_microphone, R.string.chain_digital, R.string.chain_filters, R.string.chain_blocks,
                R.string.chain_samples, R.string.chain_offset, R.string.chain_display,
            )) {
                BodyText(stringResource(step))
            }
        }
        Section(title = stringResource(R.string.accuracy_title)) {
            BodyText(stringResource(R.string.accuracy_text))
            BodyText(stringResource(R.string.disclaimer))
        }
    }
}

@Composable
private fun Formula(@StringRes name: Int, @StringRes formula: Int) {
    Column {
        Text(stringResource(name), style = MaterialTheme.typography.titleSmall)
        Text(stringResource(formula), style = ReadingSmall)
    }
}

@Composable
private fun TableRow(a: String, b: String, c: String, header: Boolean = false) {
    val style = if (header) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyMedium
    val color = if (header) appColors.secondaryText else appColors.text
    Row(Modifier.fillMaxWidth()) {
        Text(a, Modifier.weight(1.4f), style = style, color = color)
        Text(b, Modifier.weight(1f), style = if (header) style else ReadingSmall, color = color, textAlign = TextAlign.End)
        Text(c, Modifier.weight(1f), style = if (header) style else ReadingSmall, color = color, textAlign = TextAlign.End)
    }
}

@Composable
private fun Note(@StringRes text: Int) {
    Text(stringResource(text), style = MaterialTheme.typography.bodySmall, color = appColors.secondaryText)
}

/**
 * @param device phone and sensor descriptions, as written to the info file.
 * @param calibration of [inputPath]; null if it has none.
 */
@Composable
fun ThisPhoneScreen(
    device: List<Pair<String, String>>,
    inputPath: InputPath,
    available: List<InputPath>,
    calibration: Calibration?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Page(stringResource(R.string.this_phone_title), onBack = onBack, modifier = modifier) {
        Section(title = stringResource(R.string.this_phone_device)) {
            for ((key, value) in device) InfoRow(deviceLabel(key), value)
        }
        Section(title = stringResource(R.string.microphone_source)) {
            InfoRow(stringResource(R.string.source_in_use), stringResource(inputPathName(inputPath)))
            InfoRow(
                stringResource(R.string.sources_available),
                available.joinToString(", ") { it.name },
            )
        }
        Section(title = stringResource(R.string.calibration_title)) {
            if (calibration == null) {
                EmptyState(stringResource(R.string.this_phone_not_calibrated))
            } else {
                InfoRow(stringResource(R.string.gain), formatGain(calibration.gainDb))
                InfoRow(stringResource(R.string.date), formatDate(calibration.epochMillis))
                InfoRow(stringResource(R.string.reference_method_short), calibration.method.name)
            }
        }
    }
}

@Composable
private fun deviceLabel(key: String): String = when (key) {
    "app_version" -> stringResource(R.string.device_app_version)
    "device_manufacturer" -> stringResource(R.string.device_manufacturer)
    "device_model" -> stringResource(R.string.device_model)
    "android_version" -> stringResource(R.string.device_android)
    "microphone_hardware" -> stringResource(R.string.device_microphone)
    "gps_hardware" -> stringResource(R.string.device_gps)
    "gyroscope_hardware" -> stringResource(R.string.device_gyroscope)
    "compass_hardware" -> stringResource(R.string.device_compass)
    else -> key
}

/** What the app stores, where, and what leaves the phone. */
@Composable
fun PrivacyScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    Page(stringResource(R.string.privacy_title), onBack = onBack, modifier = modifier) {
        for ((title, text) in listOf(
            R.string.privacy_sound_title to R.string.privacy_sound,
            R.string.privacy_location_title to R.string.privacy_location,
            R.string.privacy_storage_title to R.string.privacy_storage,
            R.string.privacy_network_title to R.string.privacy_network,
            R.string.privacy_sharing_title to R.string.privacy_sharing,
        )) {
            Section(title = stringResource(title)) { BodyText(stringResource(text)) }
        }
    }
}

@Preview(name = "Methods and limits, light", heightDp = 1800)
@Composable
private fun MethodsLightPreview() = MyNoiseAppTheme(dark = false) { MethodsAndLimitsScreen(onBack = {}, modifier = Modifier.fillMaxSize()) }

@Preview(name = "Methods and limits, dark", heightDp = 1800)
@Composable
private fun MethodsDarkPreview() = MyNoiseAppTheme(dark = true) { MethodsAndLimitsScreen(onBack = {}, modifier = Modifier.fillMaxSize()) }

private val previewDevice = listOf(
    "app_version" to "1.0",
    "device_manufacturer" to "Example",
    "device_model" to "Phone 1",
    "android_version" to "16",
    "microphone_hardware" to "Bottom microphone (id 1)",
    "gps_hardware" to "not reported",
    "gyroscope_hardware" to "Gyroscope (Vendor)",
    "compass_hardware" to "Magnetometer (Vendor)",
)

@Preview(name = "This phone, light", heightDp = 1000)
@Composable
private fun ThisPhoneLightPreview() = MyNoiseAppTheme(dark = false) {
    ThisPhoneScreen(previewDevice, InputPath.UNPROCESSED, InputPath.entries, null, onBack = {}, modifier = Modifier.fillMaxSize())
}

@Preview(name = "This phone, dark", heightDp = 1000)
@Composable
private fun ThisPhoneDarkPreview() = MyNoiseAppTheme(dark = true) {
    ThisPhoneScreen(previewDevice, InputPath.VOICE_RECOGNITION, listOf(InputPath.VOICE_RECOGNITION), null, onBack = {}, modifier = Modifier.fillMaxSize())
}

@Preview(name = "Privacy, light", heightDp = 1200)
@Composable
private fun PrivacyLightPreview() = MyNoiseAppTheme(dark = false) { PrivacyScreen(onBack = {}, modifier = Modifier.fillMaxSize()) }

@Preview(name = "Privacy, dark", heightDp = 1200)
@Composable
private fun PrivacyDarkPreview() = MyNoiseAppTheme(dark = true) { PrivacyScreen(onBack = {}, modifier = Modifier.fillMaxSize()) }
