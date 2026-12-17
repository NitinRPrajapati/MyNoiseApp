package com.ahmedabad.noisemeter.assessment

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ahmedabad.noisemeter.R
import com.ahmedabad.noisemeter.ui.ValueRow
import com.ahmedabad.noisemeter.ui.formatDb
import kotlin.math.abs

@Composable
fun AreaSelector(selected: AreaType?, onSelect: (AreaType) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.area_type), style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (area in AreaType.entries) {
                FilterChip(
                    selected = area == selected,
                    onClick = { onSelect(area) },
                    label = { Text(stringResource(area.label())) },
                )
            }
        }
        val hint = when (selected) {
            null -> R.string.area_choose
            AreaType.SILENCE -> R.string.area_silence_hint
            else -> return@Column
        }
        Text(stringResource(hint), style = MaterialTheme.typography.bodySmall)
    }
}

/** Compares a measurement's LAeq, final or so far, with the limit for the area. */
@Composable
fun LimitCard(laeqDb: Double, area: AreaType, period: LimitPeriod) {
    val limit = area.limitDb(period)
    val difference = differenceFromLimit(laeqDb, limit)
    val colors = MaterialTheme.colorScheme
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                when {
                    difference > 0 -> stringResource(R.string.limit_above, formatDb(difference))
                    difference < 0 -> stringResource(R.string.limit_below, formatDb(abs(difference)))
                    else -> stringResource(R.string.limit_equal)
                },
                style = MaterialTheme.typography.titleMedium,
                color = if (difference > 0) colors.error else colors.onSurface,
            )
            val periodName = when (period) {
                LimitPeriod.DAY -> R.string.limit_day
                LimitPeriod.NIGHT -> R.string.limit_night
            }
            ValueRow(stringResource(R.string.area_type), stringResource(area.label()))
            ValueRow(stringResource(periodName), stringResource(R.string.limit_value, limit))
            Text(stringResource(R.string.limit_note), style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun AreaType.label(): Int = when (this) {
    AreaType.INDUSTRIAL -> R.string.area_industrial
    AreaType.COMMERCIAL -> R.string.area_commercial
    AreaType.RESIDENTIAL -> R.string.area_residential
    AreaType.SILENCE -> R.string.area_silence
}
