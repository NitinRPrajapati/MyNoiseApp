package com.ahmedabad.noisemeter.calibration

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ahmedabad.noisemeter.R
import com.ahmedabad.noisemeter.measurement.InputPath
import com.ahmedabad.noisemeter.ui.BodyText
import com.ahmedabad.noisemeter.ui.EmptyState
import com.ahmedabad.noisemeter.ui.InfoRow
import com.ahmedabad.noisemeter.ui.Page
import com.ahmedabad.noisemeter.ui.Section
import com.ahmedabad.noisemeter.ui.formatDate
import com.ahmedabad.noisemeter.ui.formatDb
import com.ahmedabad.noisemeter.ui.formatGain
import com.ahmedabad.noisemeter.ui.inputPathName
import com.ahmedabad.noisemeter.ui.theme.MyNoiseAppTheme
import com.ahmedabad.noisemeter.ui.theme.ReadingLarge
import com.ahmedabad.noisemeter.ui.theme.ReadingSmall
import com.ahmedabad.noisemeter.ui.theme.appColors
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

/** Matches the quality score, which counts a calibration as old after a year. */
private const val RECALIBRATE_AFTER_MONTHS = 12L

@Composable
fun CalibrationScreen(viewModel: CalibrationViewModel, onRecalibrate: () -> Unit, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsState()
    CalibrationContent(
        state = state,
        onRecalibrate = {
            viewModel.discard()
            onRecalibrate()
        },
        modifier = modifier,
    )
}

@Composable
internal fun CalibrationContent(state: CalibrationUiState, onRecalibrate: () -> Unit, modifier: Modifier = Modifier) {
    val calibration = state.saved
    Page(
        title = stringResource(R.string.nav_calibrate),
        onBack = null,
        modifier = modifier,
        bottomBar = {
            Button(onRecalibrate, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).heightIn(min = 48.dp)) {
                Text(stringResource(if (calibration == null) R.string.calibrate else R.string.recalibrate))
            }
        },
    ) {
        Section(title = stringResource(R.string.correction_in_use, stringResource(inputPathName(state.inputPath)))) {
            if (calibration == null) {
                Text(stringResource(R.string.chip_not_calibrated), style = ReadingLarge, color = appColors.overLimit)
                BodyText(stringResource(R.string.correction_none_meaning))
            } else {
                Text(formatGain(calibration.gainDb), style = ReadingLarge)
                BodyText(correctionMeaning(calibration.gainDb))
                BodyText(stringResource(R.string.recalibrate_by, formatDate(recalibrateBy(calibration.epochMillis))))
            }
        }

        if (calibration != null) {
            Section(title = stringResource(R.string.phone_vs_meter)) {
                CalibrationChart(calibration, Modifier.fillMaxWidth().height(260.dp))
                ChartLegend()
            }
            Section(title = stringResource(R.string.calibration_points)) {
                PointTable(calibration.points, calibration.gainDb)
                SpreadText(calibration.points)
            }
            Section(title = stringResource(R.string.reference)) {
                InfoRow(stringResource(R.string.reference_meter), stringResource(R.string.not_recorded_yet))
                InfoRow(stringResource(R.string.reference_class), methodName(calibration.method))
                InfoRow(stringResource(R.string.reference_serial), stringResource(R.string.not_recorded_yet))
                InfoRow(
                    stringResource(R.string.reference_method),
                    pluralStringResource(R.plurals.reference_method_value, calibration.points.size, calibration.points.size),
                )
                InfoRow(stringResource(R.string.microphone_source), stringResource(inputPathName(calibration.inputPath)))
                InfoRow(stringResource(R.string.date), formatDate(calibration.epochMillis))
                EmptyState(stringResource(R.string.meter_details_not_built))
            }
        }

        Section(title = stringResource(R.string.other_sources)) {
            for (path in InputPath.entries.filter { it != state.inputPath }) {
                val other = state.bySource[path]
                InfoRow(
                    stringResource(inputPathName(path)),
                    when {
                        path !in state.available -> stringResource(R.string.source_not_available)
                        other == null -> stringResource(R.string.chip_not_calibrated)
                        else -> stringResource(R.string.calibrated_on, formatGain(other.gainDb), formatDate(other.epochMillis))
                    },
                )
            }
            Text(stringResource(R.string.other_sources_hint), style = MaterialTheme.typography.bodySmall, color = appColors.secondaryText)
        }
    }
}

private fun recalibrateBy(epochMillis: Long): Long =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).plusMonths(RECALIBRATE_AFTER_MONTHS).toInstant().toEpochMilli()

/** One plain sentence on what the signed correction does. */
@Composable
internal fun correctionMeaning(gainDb: Double): String {
    val shown = Math.round(gainDb * 10) / 10.0
    return when {
        shown > 0 -> stringResource(R.string.correction_positive, formatDb(shown))
        shown < 0 -> stringResource(R.string.correction_negative, formatDb(abs(shown)))
        else -> stringResource(R.string.correction_zero)
    }
}

/**
 * Phone level against meter level. Raw points are the phone's own readings, corrected points have the
 * correction added; a perfect phone would put the corrected points on the 1:1 line.
 */
@Composable
private fun CalibrationChart(calibration: Calibration, modifier: Modifier) {
    val colors = appColors
    val measurer = rememberTextMeasurer()
    val label = MaterialTheme.typography.labelSmall.copy(color = colors.secondaryText)
    val description = stringResource(R.string.phone_vs_meter)
    val gain = calibration.gainDb
    val values = calibration.points.flatMap { listOf(it.referenceDb, it.deviceDb, it.deviceDb + gain) }
    val low = floor((values.min() - 5) / 10) * 10
    val high = ceil((values.max() + 5) / 10) * 10
    Canvas(modifier.semantics { contentDescription = description }) {
        val axisText = measurer.measure("100", label)
        val left = axisText.size.width + 6.dp.toPx()
        val bottom = size.height - axisText.size.height - 6.dp.toPx()
        val top = 4.dp.toPx()
        val right = size.width - 4.dp.toPx()
        fun x(db: Double) = left + (right - left) * ((db - low) / (high - low)).toFloat()
        fun y(db: Double) = bottom - (bottom - top) * ((db - low) / (high - low)).toFloat()
        var tick = low
        while (tick <= high) {
            drawLine(colors.divider, Offset(left, y(tick)), Offset(right, y(tick)), 1.dp.toPx())
            val text = measurer.measure(tick.toInt().toString(), label)
            drawText(text, topLeft = Offset(left - text.size.width - 4.dp.toPx(), y(tick) - text.size.height / 2))
            drawText(text, topLeft = Offset((x(tick) - text.size.width / 2).coerceIn(0f, size.width - text.size.width), bottom + 4.dp.toPx()))
            tick += 10
        }
        drawLine(colors.secondaryText, Offset(x(low), y(low)), Offset(x(high), y(high)), 1.5.dp.toPx())
        for (point in calibration.points) {
            drawCircle(colors.overLimit, 5.dp.toPx(), Offset(x(point.referenceDb), y(point.deviceDb)), style = Stroke(2.dp.toPx()))
            drawCircle(colors.trace, 5.dp.toPx(), Offset(x(point.referenceDb), y(point.deviceDb + gain)))
        }
    }
}

@Composable
private fun ChartLegend() {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(stringResource(R.string.legend_axes), style = MaterialTheme.typography.bodySmall, color = appColors.secondaryText)
        Text(stringResource(R.string.legend_raw), style = MaterialTheme.typography.bodySmall, color = appColors.overLimit)
        Text(stringResource(R.string.legend_corrected), style = MaterialTheme.typography.bodySmall, color = appColors.trace)
        Text(stringResource(R.string.legend_one_to_one), style = MaterialTheme.typography.bodySmall, color = appColors.secondaryText)
    }
}

/** Point, meter, phone and meter minus phone, one row per level. */
@Composable
internal fun PointTable(points: List<CalibrationPoint>, gainDb: Double?) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        TableRow(
            stringResource(R.string.table_point), stringResource(R.string.table_meter),
            stringResource(R.string.table_phone), stringResource(R.string.table_difference), header = true,
        )
        points.forEachIndexed { i, point ->
            TableRow((i + 1).toString(), formatDb(point.referenceDb), formatDb(point.deviceDb), formatGain(point.gainDb).removeSuffix(" dB"))
        }
        if (gainDb != null) {
            TableRow(stringResource(R.string.table_mean), "", "", formatGain(gainDb).removeSuffix(" dB"), header = true)
        }
    }
}

@Composable
private fun TableRow(a: String, b: String, c: String, d: String, header: Boolean = false) {
    val style = if (header) MaterialTheme.typography.labelMedium else ReadingSmall
    val color = if (header) appColors.secondaryText else appColors.text
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(a, Modifier.weight(0.7f), style = style, color = color)
        Text(b, Modifier.weight(1f), style = style, color = color, textAlign = TextAlign.End)
        Text(c, Modifier.weight(1f), style = style, color = color, textAlign = TextAlign.End)
        Text(d, Modifier.weight(1.1f), style = style, color = color, textAlign = TextAlign.End)
    }
}

/** The spread of the gains, with a warning above 2 dB, or how to check it. */
@Composable
internal fun SpreadText(points: List<CalibrationPoint>) {
    Text(stringResource(R.string.spread_value, formatDb(points.gainSpreadDb)), style = MaterialTheme.typography.bodyMedium)
    when (points.linearity) {
        Linearity.NOT_CHECKED -> Text(
            stringResource(R.string.linearity_not_checked, MIN_LEVEL_RANGE_DB.toInt()),
            style = MaterialTheme.typography.bodySmall,
            color = appColors.secondaryText,
        )
        Linearity.LINEAR -> Text(
            stringResource(
                R.string.linearity_ok,
                formatDb(points.gainSpreadDb),
                formatDb(points.minOf { it.referenceDb }),
                formatDb(points.maxOf { it.referenceDb }),
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
        Linearity.NOT_LINEAR -> Text(
            stringResource(R.string.linearity_failed, formatDb(points.gainSpreadDb)),
            style = MaterialTheme.typography.bodyMedium,
            color = appColors.overLimit,
        )
    }
}

@Composable
internal fun methodName(method: CalibrationMethod) = stringResource(
    when (method) {
        CalibrationMethod.CLASS_1_METER -> R.string.class_1_meter
        CalibrationMethod.CLASS_2_METER -> R.string.class_2_meter
    },
)

// Previews: sample data only lives here.

private val previewCalibration = Calibration(
    CalibrationMethod.CLASS_1_METER,
    listOf(
        CalibrationPoint(50.2, 45.9), CalibrationPoint(60.1, 55.6), CalibrationPoint(70.0, 65.7),
        CalibrationPoint(80.3, 75.8), CalibrationPoint(90.1, 86.4),
    ),
    InputPath.UNPROCESSED,
    1_763_000_000_000L,
)

@Composable
private fun CalibrationPreview(dark: Boolean, calibrated: Boolean) {
    MyNoiseAppTheme(dark) {
        CalibrationContent(
            CalibrationUiState(
                inputPath = InputPath.UNPROCESSED,
                available = InputPath.entries,
                bySource = if (calibrated) mapOf(InputPath.UNPROCESSED to previewCalibration) else emptyMap(),
            ),
            onRecalibrate = {},
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Preview(name = "Calibrate, light", heightDp = 1500)
@Composable
private fun CalibrationLightPreview() = CalibrationPreview(dark = false, calibrated = true)

@Preview(name = "Calibrate, dark", heightDp = 1500)
@Composable
private fun CalibrationDarkPreview() = CalibrationPreview(dark = true, calibrated = true)

@Preview(name = "Not calibrated, light")
@Composable
private fun NotCalibratedPreview() = CalibrationPreview(dark = false, calibrated = false)
