package com.ahmedabad.noisemeter.results

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ahmedabad.noisemeter.R
import com.ahmedabad.noisemeter.assessment.AreaType
import com.ahmedabad.noisemeter.assessment.ClassMark
import com.ahmedabad.noisemeter.assessment.HealthSection
import com.ahmedabad.noisemeter.assessment.IndexClass
import com.ahmedabad.noisemeter.assessment.InterpretationDialog
import com.ahmedabad.noisemeter.assessment.InterpretedIndex
import com.ahmedabad.noisemeter.assessment.LimitPeriod
import com.ahmedabad.noisemeter.assessment.Quality
import com.ahmedabad.noisemeter.assessment.QualityFinding
import com.ahmedabad.noisemeter.assessment.QualitySection
import com.ahmedabad.noisemeter.assessment.label
import com.ahmedabad.noisemeter.assessment.limitDifferenceText
import com.ahmedabad.noisemeter.charts.PlotInput
import com.ahmedabad.noisemeter.charts.PlotView
import com.ahmedabad.noisemeter.location.TrackMap
import com.ahmedabad.noisemeter.storage.share
import com.ahmedabad.noisemeter.storage.shareAll
import com.ahmedabad.noisemeter.ui.BodyText
import com.ahmedabad.noisemeter.ui.EmptyState
import com.ahmedabad.noisemeter.ui.InfoRow
import com.ahmedabad.noisemeter.ui.LevelClass
import com.ahmedabad.noisemeter.ui.LevelClassTag
import com.ahmedabad.noisemeter.ui.Page
import com.ahmedabad.noisemeter.ui.PlotKind
import com.ahmedabad.noisemeter.ui.ReadingRow
import com.ahmedabad.noisemeter.ui.Section
import com.ahmedabad.noisemeter.ui.formatDate
import com.ahmedabad.noisemeter.ui.formatDb
import com.ahmedabad.noisemeter.ui.formatDuration
import com.ahmedabad.noisemeter.ui.formatTime
import com.ahmedabad.noisemeter.ui.theme.MyNoiseAppTheme
import com.ahmedabad.noisemeter.ui.theme.ReadingLarge
import com.ahmedabad.noisemeter.ui.theme.ReadingSmall
import com.ahmedabad.noisemeter.ui.theme.appColors
import java.util.Locale

/**
 * @param details null while loading or if the measurement cannot be read; [emptyText] then says which.
 * @param onSelectArea null if the area cannot be changed here.
 * @param savingText shown in place of the export buttons until the files exist.
 */
@Composable
fun ResultScreen(
    details: ResultDetails?,
    emptyText: String,
    onSelectArea: ((AreaType) -> Unit)?,
    savingText: String?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenPlot: (PlotKind) -> Unit = {},
) {
    val context = LocalContext.current
    val saved = details?.saved
    Page(
        title = stringResource(R.string.result_title),
        onBack = onBack,
        modifier = modifier,
        actions = {
            if (saved != null) {
                IconButton({ context.shareAll(saved) }) {
                    Icon(Icons.Filled.Share, stringResource(R.string.share_all))
                }
            }
        },
    ) {
        if (details == null) {
            Section { EmptyState(emptyText) }
            return@Page
        }
        ResultContent(
            details,
            onSelectArea,
            onOpenPlot,
            exports = {
                Section(title = stringResource(R.string.export)) {
                    if (saved == null) {
                        BodyText(savingText ?: stringResource(R.string.message_saving))
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton({ context.share(saved, saved.csv) }, Modifier.heightIn(min = 48.dp)) {
                                Text(stringResource(R.string.export_csv))
                            }
                            OutlinedButton({ context.share(saved, saved.geoJson) }, Modifier.heightIn(min = 48.dp)) {
                                Text(stringResource(R.string.export_geojson))
                            }
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun ResultContent(
    details: ResultDetails,
    onSelectArea: ((AreaType) -> Unit)?,
    onOpenPlot: (PlotKind) -> Unit,
    exports: @Composable () -> Unit,
) {
    var choosingArea by rememberSaveable { mutableStateOf(false) }
    var shownTable by rememberSaveable { mutableStateOf<InterpretedIndex?>(null) }
    if (choosingArea && onSelectArea != null) {
        AreaDialog(details.area, onSelect = {
            choosingArea = false
            onSelectArea(it)
        }, onDismiss = { choosingArea = false })
    }

    Section {
        val unknown = stringResource(R.string.unknown_value)
        InfoRow(stringResource(R.string.date), details.startedMillis?.let(::formatDate) ?: unknown)
        InfoRow(
            stringResource(R.string.start_end),
            stringResource(
                R.string.time_range,
                details.startedMillis?.let(::formatTime) ?: unknown,
                details.endedMillis?.let(::formatTime) ?: unknown,
            ),
        )
        InfoRow(stringResource(R.string.duration), details.durationMillis?.let(::formatDuration) ?: unknown)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                InfoRow(
                    stringResource(R.string.area_type),
                    details.area?.let { stringResource(it.label()) } ?: stringResource(R.string.area_not_chosen),
                )
            }
            if (onSelectArea != null) {
                TextButton({ choosingArea = true }, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.change)) }
            }
        }
    }

    Section {
        Text(stringResource(R.string.laeq_whole), style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(formatDb(details.laeqDb), style = ReadingLarge)
            Text(stringResource(R.string.unit_dba), Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.titleMedium)
        }
        details.laeqDb?.let { LevelClassTag(LevelClass.of(it)) }
        val difference = details.differenceDb
        val limit = details.limitDb
        if (difference != null && limit != null && details.period != null) {
            Text(
                limitDifferenceText(difference),
                style = MaterialTheme.typography.titleMedium,
                color = if (difference > 0) appColors.overLimit else appColors.text,
            )
            Text(
                stringResource(details.period.label()) + ": " + stringResource(R.string.limit_value, limit),
                style = MaterialTheme.typography.bodyMedium,
                color = appColors.secondaryText,
            )
            Text(stringResource(R.string.limit_note), style = MaterialTheme.typography.bodySmall, color = appColors.secondaryText)
        } else {
            EmptyState(stringResource(R.string.limit_needs_area))
        }
        Text(
            details.qualityScore?.let { stringResource(R.string.quality_score, it) } ?: stringResource(R.string.quality_unknown),
            style = MaterialTheme.typography.titleMedium,
        )
    }

    Section(title = stringResource(R.string.noise_indices)) {
        IndexRow(stringResource(R.string.lmin), details.minDb)
        IndexRow("L90", details.l90Db)
        IndexRow("L50", details.l50Db)
        IndexRow("L10", details.l10Db)
        IndexRow(stringResource(R.string.lmax), details.maxDb)
        val dba = " " + stringResource(R.string.unit_dba)
        InterpretedRow(InterpretedIndex.NC, details.noiseClimateDb?.let { formatDb(it) + dba }, details.ncInterpretation) { shownTable = it }
        InterpretedRow(InterpretedIndex.NPL, details.noisePollutionLevelDb?.let { formatDb(it) + dba }, details.nplInterpretation) { shownTable = it }
        InterpretedRow(InterpretedIndex.TNI, details.trafficNoiseIndexDb?.let { formatDb(it) + dba }, details.tniInterpretation) { shownTable = it }
        val nei = details.noiseExposureIndex
        InterpretedRow(
            InterpretedIndex.NEI,
            nei?.let { String.format(Locale.getDefault(), "%.2f", it) },
            details.neiInterpretation,
        ) { shownTable = it }
        Text(
            stringResource(if (nei == null) R.string.nei_needs_area else R.string.nei_note),
            style = MaterialTheme.typography.bodySmall,
            color = appColors.secondaryText,
        )
    }

    Section(title = stringResource(R.string.rne_title)) {
        val repartition = details.repartition
        if (repartition == null) {
            EmptyState(stringResource(R.string.rne_unknown))
        } else {
            InterpretedRow(InterpretedIndex.RNE, value = null, details.rneInterpretation) { shownTable = it }
            val total = repartition.values.sum()
            for ((levelClass, count) in repartition) ShareBar(levelClass, count.toDouble() / total)
            Text(
                pluralStringResource(R.plurals.rne_note, total, total),
                style = MaterialTheme.typography.bodySmall,
                color = appColors.secondaryText,
            )
        }
    }

    Section(title = stringResource(R.string.plots_title)) {
        val input = details.plotInput(interactive = false)
        for (kind in PlotKind.entries) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(kind.label), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                TextButton({ onOpenPlot(kind) }, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.plot_full_screen)) }
            }
            PlotView(kind, input, Modifier.fillMaxWidth().height(if (kind == PlotKind.MAP) 220.dp else 240.dp))
        }
    }

    details.laeqDb?.let { laeq -> details.period?.let { HealthSection(laeq, it) } }
        ?: Section(title = stringResource(R.string.health_heading)) { EmptyState(stringResource(R.string.health_unknown)) }

    details.quality?.let { QualitySection(it) }
        ?: Section(title = stringResource(R.string.quality_reasons)) { EmptyState(stringResource(R.string.quality_reasons_unknown)) }

    exports()

    shownTable?.let { index ->
        val current = when (index) {
            InterpretedIndex.NC -> details.ncInterpretation
            InterpretedIndex.NPL -> details.nplInterpretation
            InterpretedIndex.TNI -> details.tniInterpretation
            InterpretedIndex.NEI -> details.neiInterpretation
            InterpretedIndex.RNE -> details.rneInterpretation
        }
        InterpretationDialog(index, current) { shownTable = null }
    }
}

/**
 * The plots of this measurement. With [interactive] false the map ignores touch, so that the page
 * holding it still scrolls.
 */
@Composable
fun ResultDetails.plotInput(interactive: Boolean): PlotInput = PlotInput(
    chart = chart,
    bands = bands,
    limitDb = limitDb,
    laeqDb = laeqDb,
    emptyText = stringResource(if (chartPending) R.string.plot_preparing else R.string.plot_unreadable),
    map = { modifier -> TrackMap(mapPoints, modifier, interactive) },
)

/**
 * An index with its value and interpretation class; tapping opens the index's table. Without a value
 * it says "Not available" and shows no class. RNE has no single value: its row is the class alone,
 * above the bars.
 */
@Composable
private fun InterpretedRow(index: InterpretedIndex, value: String?, indexClass: IndexClass?, onShowTable: (InterpretedIndex) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(
                onClickLabel = stringResource(R.string.interpretation_show_table, stringResource(index.title)),
                role = Role.Button,
            ) { onShowTable(index) }
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (index != InterpretedIndex.RNE) {
            ReadingRow(stringResource(index.title), value ?: stringResource(R.string.not_available), style = ReadingSmall)
        }
        if (indexClass != null && (value != null || index == InterpretedIndex.RNE)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ClassMark(indexClass, Modifier.weight(1f))
                Icon(Icons.Outlined.Info, null, Modifier.size(18.dp), tint = appColors.secondaryText)
            }
        }
    }
}

@Composable
private fun IndexRow(label: String, value: Double?) {
    ReadingRow(label, formatDb(value) + " " + stringResource(R.string.unit_dba), style = ReadingSmall)
}

/** One level class: name and range, a bar for its share of the time (RNE_k), and the percentage. */
@Composable
private fun ShareBar(levelClass: LevelClass, share: Double) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                stringResource(levelClass.label) + " · " + stringResource(levelClass.range),
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(String.format(Locale.getDefault(), "%.1f %%", share * 100), style = ReadingSmall, fontWeight = FontWeight.Medium)
        }
        Box(Modifier.fillMaxWidth().height(12.dp).background(appColors.divider, MaterialTheme.shapes.small)) {
            if (share > 0) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(share.toFloat().coerceIn(0.01f, 1f))
                        .widthIn(min = 2.dp)
                        .background(levelClass.color, MaterialTheme.shapes.small),
                )
            }
        }
    }
}

@Composable
private fun AreaDialog(selected: AreaType?, onSelect: (AreaType) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.area_type)) },
        text = {
            Column(Modifier.selectableGroup()) {
                for (area in AreaType.entries) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(area == selected, onClick = { onSelect(area) }, role = Role.RadioButton),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RadioButton(area == selected, onClick = null)
                        Text(stringResource(area.label()))
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

// Previews: sample data only lives here.

private fun previewDetails() = ResultDetails(
    startedMillis = 1_766_570_400_000L,
    endedMillis = 1_766_570_400_000L + 312_000,
    durationMillis = 312_000,
    area = AreaType.RESIDENTIAL,
    period = LimitPeriod.DAY,
    laeqDb = 62.7, minDb = 49.8, maxDb = 78.3, l10Db = 66.1, l50Db = 60.4, l90Db = 53.2,
    noiseClimateDb = 12.9, noisePollutionLevelDb = 75.6, trafficNoiseIndexDb = 74.8,
    quality = Quality(
        listOf(
            QualityFinding.CALIBRATED, QualityFinding.GPS_FAIR, QualityFinding.SPEED_BRIEFLY_HIGH,
            QualityFinding.POSITION_OK, QualityFinding.DURATION_OK,
        ),
    ),
    levels = DoubleArray(300) { 48 + (it * 37 % 31).toDouble() },
    saved = null,
    samplingIntervalMillis = 1000,
)

@Composable
private fun ResultPreview(dark: Boolean) {
    MyNoiseAppTheme(dark) {
        ResultScreen(previewDetails(), emptyText = "", onSelectArea = {}, savingText = null, onBack = {}, modifier = Modifier.fillMaxSize())
    }
}

@Preview(name = "Result, light", heightDp = 2000)
@Composable
private fun ResultLightPreview() = ResultPreview(dark = false)

@Preview(name = "Result, dark", heightDp = 2000)
@Composable
private fun ResultDarkPreview() = ResultPreview(dark = true)
