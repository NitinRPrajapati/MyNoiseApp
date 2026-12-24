package com.ahmedabad.noisemeter.assessment

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ahmedabad.noisemeter.R
import com.ahmedabad.noisemeter.ui.LevelClass
import com.ahmedabad.noisemeter.ui.theme.MyNoiseAppTheme
import com.ahmedabad.noisemeter.ui.theme.appColors

/** The indices that have interpretation tables, in the order the app shows them. */
enum class InterpretedIndex(@param:StringRes val title: Int, @param:StringRes val note: Int?) {
    NC(R.string.noise_climate_short, null),
    NPL(R.string.noise_pollution_level_short, null),
    TNI(R.string.traffic_noise_index_short, null),
    NEI(R.string.noise_exposure_index_short, R.string.nei_table_note),
    RNE(R.string.rne_short, R.string.rne_table_note);

    /** Each class with the range that leads to it, from low to severe (RNE: in checking order). */
    val rows: List<Pair<Int, IndexClass>>
        get() = when (this) {
            NC -> listOf(
                R.string.nc_range_low to NcClass.PURE_RESIDENTIAL_SILENCE,
                R.string.nc_range_moderate to NcClass.MODERATE_SUBURBAN_ROADS,
                R.string.nc_range_high to NcClass.HIGH_TRAFFIC_NEARBY,
            )
            NPL -> listOf(
                R.string.npl_range_calm to NplClass.CALM,
                R.string.npl_range_acceptable to NplClass.ACCEPTABLE,
                R.string.npl_range_moderate to NplClass.MODERATE,
                R.string.npl_range_critical to NplClass.CRITICAL,
                R.string.npl_range_extreme to NplClass.EXTREME,
            )
            TNI -> listOf(
                R.string.tni_range_low to TniClass.ACCEPTABLE_LOW_ANNOYANCE,
                R.string.tni_range_moderate to TniClass.MODERATE_ANNOYANCE,
                R.string.tni_range_high to TniClass.HIGH_SEVERE_DISSATISFACTION,
            )
            NEI -> listOf(
                R.string.nei_range_none to NeiClass.NO_ANNOYANCE,
                R.string.nei_range_tolerable to NeiClass.TOLERABLE,
                R.string.nei_range_noticeable to NeiClass.NOTICEABLE,
                R.string.nei_range_high to NeiClass.HIGH,
                R.string.nei_range_severe to NeiClass.SEVERE_CRITICAL,
            )
            RNE -> listOf(
                R.string.rne_range_critical to RneClass.CRITICAL_NOISE_EXPOSURE,
                R.string.rne_range_busy to RneClass.BUSY_URBAN_HIGH_TRAFFIC,
                R.string.rne_range_moderate_urban to RneClass.MODERATE_URBAN_COMMERCIAL,
                R.string.rne_range_calm to RneClass.CALM_RESIDENTIAL,
                R.string.rne_range_quiet to RneClass.QUIET,
                R.string.rne_range_mixed to RneClass.MIXED,
            )
        }
}

@StringRes
fun IndexClass.label(): Int = when (this) {
    NcClass.PURE_RESIDENTIAL_SILENCE -> R.string.nc_pure_residential_silence
    NcClass.MODERATE_SUBURBAN_ROADS -> R.string.nc_moderate_suburban_roads
    NcClass.HIGH_TRAFFIC_NEARBY -> R.string.nc_high_traffic_nearby
    TniClass.ACCEPTABLE_LOW_ANNOYANCE -> R.string.tni_acceptable
    TniClass.MODERATE_ANNOYANCE -> R.string.tni_moderate
    TniClass.HIGH_SEVERE_DISSATISFACTION -> R.string.tni_high
    NplClass.CALM -> R.string.npl_calm
    NplClass.ACCEPTABLE -> R.string.npl_acceptable
    NplClass.MODERATE -> R.string.npl_moderate
    NplClass.CRITICAL -> R.string.npl_critical
    NplClass.EXTREME -> R.string.npl_extreme
    NeiClass.NO_ANNOYANCE -> R.string.nei_no_annoyance
    NeiClass.TOLERABLE -> R.string.nei_tolerable
    NeiClass.NOTICEABLE -> R.string.nei_noticeable
    NeiClass.HIGH -> R.string.nei_high
    NeiClass.SEVERE_CRITICAL -> R.string.nei_severe
    RneClass.CRITICAL_NOISE_EXPOSURE -> R.string.rne_critical
    RneClass.BUSY_URBAN_HIGH_TRAFFIC -> R.string.rne_busy
    RneClass.MODERATE_URBAN_COMMERCIAL -> R.string.rne_moderate_urban
    RneClass.CALM_RESIDENTIAL -> R.string.rne_calm
    RneClass.QUIET -> R.string.rne_quiet
    RneClass.MIXED -> R.string.rne_mixed
}

@StringRes
fun NplClass.annoyed(): Int = when (this) {
    NplClass.CALM -> R.string.npl_annoyed_calm
    NplClass.ACCEPTABLE -> R.string.npl_annoyed_acceptable
    NplClass.MODERATE -> R.string.npl_annoyed_moderate
    NplClass.CRITICAL -> R.string.npl_annoyed_critical
    NplClass.EXTREME -> R.string.npl_annoyed_extreme
}

/** Low to severe, from the level-class colours; grey for a class without severity. */
private val IndexClass.color: Color
    @Composable get() = severity?.let { LevelClass.entries[it.coerceIn(0, MAX_SEVERITY)].color } ?: appColors.divider

/** The class name, with "x % annoyed" for NPL. */
@Composable
fun IndexClass.text(): String {
    val name = stringResource(label())
    return if (this is NplClass) name + " · " + stringResource(R.string.npl_annoyed, stringResource(annoyed())) else name
}

/** A colour mark and the class name: colour is never the only signal. */
@Composable
fun ClassMark(indexClass: IndexClass, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(12.dp).background(indexClass.color, MaterialTheme.shapes.small))
        Text(indexClass.text(), style = MaterialTheme.typography.bodyMedium)
    }
}

/** An index's table: range and class, with [current] highlighted and marked in words. */
@Composable
fun InterpretationTable(index: InterpretedIndex, current: IndexClass?) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.interpretation_range), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = appColors.secondaryText)
            Text(stringResource(R.string.interpretation_class), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = appColors.secondaryText)
        }
        for ((range, indexClass) in index.rows) {
            val isCurrent = indexClass == current
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 32.dp)
                    .background(if (isCurrent) appColors.primaryTint else Color.Transparent, MaterialTheme.shapes.small)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(range),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isCurrent) FontWeight.SemiBold else null,
                    )
                    ClassMark(indexClass, Modifier.weight(1f))
                }
                if (isCurrent) {
                    Text(
                        stringResource(R.string.interpretation_current),
                        style = MaterialTheme.typography.labelMedium,
                        color = appColors.primary,
                    )
                }
            }
        }
        index.note?.let { Text(stringResource(it), style = MaterialTheme.typography.bodySmall, color = appColors.secondaryText) }
    }
}

@Composable
fun InterpretationDialog(index: InterpretedIndex, current: IndexClass?, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(index.title)) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { InterpretationTable(index, current) } },
        confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

// Previews: sample data only lives here.

@Composable
private fun TablePreview(dark: Boolean) {
    MyNoiseAppTheme(dark) {
        Column(Modifier.background(appColors.surface).padding(16.dp)) { InterpretationTable(InterpretedIndex.NPL, NplClass.CRITICAL) }
    }
}

@Preview(name = "Interpretation table, light")
@Composable
private fun TableLightPreview() = TablePreview(dark = false)

@Preview(name = "Interpretation table, dark")
@Composable
private fun TableDarkPreview() = TablePreview(dark = true)
