package com.ahmedabad.noisemeter.storage

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ahmedabad.noisemeter.R
import com.ahmedabad.noisemeter.assessment.AreaType
import com.ahmedabad.noisemeter.assessment.label
import com.ahmedabad.noisemeter.assessment.limitDifferenceText
import com.ahmedabad.noisemeter.location.MeasurementMarker
import com.ahmedabad.noisemeter.location.MeasurementsMap
import com.ahmedabad.noisemeter.ui.BodyText
import com.ahmedabad.noisemeter.ui.EmptyState
import com.ahmedabad.noisemeter.ui.LevelClass
import com.ahmedabad.noisemeter.ui.Page
import com.ahmedabad.noisemeter.ui.Section
import com.ahmedabad.noisemeter.ui.formatDate
import com.ahmedabad.noisemeter.ui.formatDb
import com.ahmedabad.noisemeter.ui.formatDuration
import com.ahmedabad.noisemeter.ui.formatTime
import com.ahmedabad.noisemeter.ui.theme.MyNoiseAppTheme
import com.ahmedabad.noisemeter.ui.theme.ReadingMedium
import com.ahmedabad.noisemeter.ui.theme.appColors
import java.io.File
import java.util.Locale

private enum class SavedView { LIST, MAP }

@Composable
fun SavedScreen(viewModel: SavedViewModel, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsState()
    LaunchedEffect(viewModel) { viewModel.refresh() }
    SavedContent(
        state = state,
        canCopy = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q,
        onExportAll = { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) viewModel.copyAllToDownloads() },
        onOpen = { onOpen(it.folder.name) },
        onDelete = viewModel::delete,
        modifier = modifier,
    )
}

@Composable
private fun SavedContent(
    state: SavedUiState,
    canCopy: Boolean,
    onExportAll: () -> Unit,
    onOpen: (SavedMeasurement) -> Unit,
    onDelete: (SavedMeasurement) -> Unit,
    modifier: Modifier = Modifier,
) {
    var view by rememberSaveable { mutableStateOf(SavedView.LIST) }
    var deleting by remember { mutableStateOf<SavedMeasurement?>(null) }
    deleting?.let {
        DeleteDialog(
            title = title(it),
            onDelete = {
                deleting = null
                onDelete(it)
            },
            onDismiss = { deleting = null },
        )
    }

    val measurements = state.measurements
    Page(stringResource(R.string.nav_saved), onBack = null, modifier = modifier, scrollable = false) {
        Section {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SavedView.entries.forEachIndexed { i, option ->
                    SegmentedButton(
                        selected = view == option,
                        onClick = { view = option },
                        shape = SegmentedButtonDefaults.itemShape(i, SavedView.entries.size),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(stringResource(if (option == SavedView.LIST) R.string.view_list else R.string.view_map)) }
                }
            }
            OutlinedButton(
                onExportAll,
                Modifier.fillMaxWidth().heightIn(min = 48.dp),
                enabled = canCopy && !state.copying && !measurements.isNullOrEmpty(),
            ) { Text(stringResource(R.string.export_all)) }
            if (!canCopy) BodyText(stringResource(R.string.export_all_unavailable))
            state.message?.let { BodyText(stringResource(it, EXPORT_FOLDER)) }
        }
        when {
            measurements == null -> Section { EmptyState(stringResource(R.string.loading)) }
            measurements.isEmpty() -> Section { EmptyState(stringResource(R.string.saved_empty)) }
            view == SavedView.MAP -> {
                val markers = measurements.mapNotNull { m ->
                    val place = m.place ?: return@mapNotNull null
                    m.laeqDb?.let { MeasurementMarker(place.latitude, place.longitude, it) }
                }
                if (markers.size < measurements.size) {
                    val missing = measurements.size - markers.size
                    Section { BodyText(pluralStringResource(R.plurals.map_missing_places, missing, missing)) }
                }
                MeasurementsMap(markers, Modifier.fillMaxWidth().weight(1f))
            }
            else -> LazyColumn(Modifier.fillMaxWidth().weight(1f).background(appColors.surface)) {
                items(measurements, key = { it.folder.name }) {
                    MeasurementRow(it, onOpen = { onOpen(it) }, onDelete = { deleting = it })
                    HorizontalDivider(thickness = 1.dp, color = appColors.divider)
                }
            }
        }
    }
}

/** Level-class strip, LAeq, place, date, duration, area, quality and the difference from the limit. */
@Composable
private fun MeasurementRow(measurement: SavedMeasurement, onOpen: () -> Unit, onDelete: () -> Unit) {
    val unknown = stringResource(R.string.unknown_value)
    val levelClass = measurement.laeqDb?.let(LevelClass::of)
    Row(
        Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clickable(onClick = onOpen),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(8.dp).fillMaxHeight().background(levelClass?.color ?: appColors.divider))
        Column(Modifier.weight(1f).padding(start = 12.dp, top = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(formatDb(measurement.laeqDb), style = ReadingMedium)
                Text(stringResource(R.string.unit_dba), style = MaterialTheme.typography.bodySmall)
                levelClass?.let {
                    Text(stringResource(it.label), style = MaterialTheme.typography.bodySmall, color = appColors.secondaryText)
                }
            }
            Text(
                measurement.place?.let { stringResource(R.string.place_value, coordinate(it.latitude), coordinate(it.longitude)) }
                    ?: stringResource(R.string.no_location),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                listOf(
                    measurement.startedMillis?.let { formatDate(it) + " " + formatTime(it) } ?: measurement.folder.name,
                    measurement.durationMillis?.let(::formatDuration) ?: unknown,
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = appColors.secondaryText,
            )
            val area = AreaType.entries.find { it.name == measurement.areaName }
            Text(
                listOf(
                    area?.let { stringResource(it.label()) } ?: stringResource(R.string.area_not_chosen),
                    measurement.qualityScore?.let { stringResource(R.string.quality_score, it) } ?: stringResource(R.string.quality_unknown),
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = appColors.secondaryText,
            )
            measurement.aboveLimitDb?.let {
                Text(
                    limitDifferenceText(it),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (it > 0) appColors.overLimit else appColors.text,
                )
            }
        }
        IconButton(onDelete) { Icon(Icons.Filled.Delete, stringResource(R.string.delete)) }
    }
}

private fun coordinate(value: Double) = String.format(Locale.ROOT, "%.5f", value)

@Composable
private fun DeleteDialog(title: String, onDelete: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_title)) },
        text = { Text(stringResource(R.string.delete_text, title)) },
        confirmButton = { TextButton(onDelete) { Text(stringResource(R.string.delete), color = appColors.overLimit) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

private fun title(measurement: SavedMeasurement): String =
    measurement.startedMillis?.let { formatDate(it) + " " + formatTime(it) } ?: measurement.folder.name

// Previews: sample data only lives here.

private fun previewMeasurements() = listOf(
    SavedMeasurement(File("noise_2025-12-24_15-30-00"), 1_766_590_200_000L, 312_000, 68.4, "COMMERCIAL", 8, 3.4, SavedPosition(23.02251, 72.57136)),
    SavedMeasurement(File("noise_2025-12-24_10-00-00"), 1_766_570_400_000L, 64_000, 52.1, "RESIDENTIAL", 10, -2.9, SavedPosition(23.03012, 72.58077)),
    SavedMeasurement(File("noise_2025-12-23_21-45-00"), 1_766_526_300_000L, 25_000, 77.9, null, 5, null, null),
)

@Composable
private fun SavedPreview(dark: Boolean, measurements: List<SavedMeasurement>) {
    MyNoiseAppTheme(dark) {
        SavedContent(
            SavedUiState(measurements = measurements),
            canCopy = true, onExportAll = {}, onOpen = {}, onDelete = {},
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Preview(name = "Saved, light")
@Composable
private fun SavedLightPreview() = SavedPreview(dark = false, previewMeasurements())

@Preview(name = "Saved, dark")
@Composable
private fun SavedDarkPreview() = SavedPreview(dark = true, previewMeasurements())

@Preview(name = "Saved, empty")
@Composable
private fun SavedEmptyPreview() = SavedPreview(dark = false, emptyList())
