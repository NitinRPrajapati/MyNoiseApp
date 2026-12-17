package com.ahmedabad.noisemeter.storage

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ahmedabad.noisemeter.R
import com.ahmedabad.noisemeter.ui.ValueRow
import com.ahmedabad.noisemeter.ui.formatDb
import com.ahmedabad.noisemeter.ui.formatDuration
import java.text.DateFormat
import java.util.Date

@Composable
fun SavedScreen(viewModel: SavedViewModel, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsState()
    var deleting by remember { mutableStateOf<SavedMeasurement?>(null) }
    BackHandler(onBack = onClose)
    LaunchedEffect(viewModel) { viewModel.refresh() }

    deleting?.let {
        DeleteDialog(
            title = title(it),
            onDelete = {
                deleting = null
                viewModel.delete(it)
            },
            onDismiss = { deleting = null },
        )
    }

    Column(modifier.fillMaxSize()) {
        Column(Modifier.padding(start = 24.dp, top = 24.dp, end = 24.dp)) {
            Text(stringResource(R.string.saved_title), style = MaterialTheme.typography.headlineSmall)
            TextButton(onClose) { Text(stringResource(R.string.back)) }
            state.message?.let { Text(stringResource(it, EXPORT_FOLDER)) }
            if (state.measurements?.isEmpty() == true) Text(stringResource(R.string.saved_empty))
        }
        LazyColumn(
            contentPadding = PaddingValues(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(state.measurements.orEmpty(), key = { it.folder.name }) {
                MeasurementCard(it, state.copying, viewModel, onDelete = { deleting = it })
            }
        }
    }
}

@Composable
private fun MeasurementCard(
    measurement: SavedMeasurement,
    copying: Boolean,
    viewModel: SavedViewModel,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title(measurement), style = MaterialTheme.typography.titleMedium)
            ValueRow(stringResource(R.string.laeq), formatDb(measurement.laeqDb))
            ValueRow(
                stringResource(R.string.duration),
                measurement.durationMillis?.let(::formatDuration) ?: "--",
            )
            FlowRow {
                TextButton({ context.share(measurement, measurement.csv) }) {
                    Text(stringResource(R.string.share_csv))
                }
                TextButton({ context.share(measurement, measurement.geoJson) }) {
                    Text(stringResource(R.string.share_geojson))
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    TextButton({ viewModel.copyToDownloads(measurement) }, enabled = !copying) {
                        Text(stringResource(R.string.copy_to_downloads))
                    }
                }
                TextButton(onDelete, enabled = !copying) { Text(stringResource(R.string.delete)) }
            }
        }
    }
}

@Composable
private fun DeleteDialog(title: String, onDelete: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_title)) },
        text = { Text(stringResource(R.string.delete_text, title)) },
        confirmButton = { TextButton(onDelete) { Text(stringResource(R.string.delete)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

private fun title(measurement: SavedMeasurement): String = measurement.startedMillis?.let {
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.MEDIUM).format(Date(it))
} ?: measurement.folder.name
