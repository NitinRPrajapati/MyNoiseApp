package com.ahmedabad.noisemeter.assessment

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ahmedabad.noisemeter.R
import com.ahmedabad.noisemeter.ui.Section
import com.ahmedabad.noisemeter.ui.theme.appColors
import java.util.Locale
import kotlin.math.roundToInt

/** Long-term health effects that WHO links to a finished measurement's level. */
/**
 * WHO health effects, worded as risks of long-term exposure if this level is typical of the place,
 * never as harm found by one measurement.
 */
@Composable
fun HealthSection(laeqDb: Double, period: LimitPeriod) {
    val risks = healthRisks(laeqDb, period)
    Section(title = stringResource(R.string.health_heading)) {
        Text(stringResource(if (risks.isEmpty()) R.string.health_none else R.string.health_intro), style = MaterialTheme.typography.bodyMedium)
        for (risk in risks) {
            Column {
                Text(stringResource(risk.title()), style = MaterialTheme.typography.titleSmall)
                Text(risk.explanation(laeqDb, period), style = MaterialTheme.typography.bodyMedium)
            }
        }
        Text(stringResource(R.string.health_note), style = MaterialTheme.typography.bodySmall, color = appColors.secondaryText)
    }
}

private fun HealthRisk.title(): Int = when (this) {
    HealthRisk.HEARING -> R.string.health_hearing
    HealthRisk.HEART -> R.string.health_heart
    HealthRisk.SLEEP -> R.string.health_sleep
    HealthRisk.ANNOYANCE -> R.string.health_annoyance
}

@Composable
private fun HealthRisk.explanation(laeqDb: Double, period: LimitPeriod): String = when (this) {
    HealthRisk.HEARING -> stringResource(R.string.health_hearing_text, safeTimeText(safeMinutesPerWeek(laeqDb)))
    HealthRisk.HEART -> stringResource(
        if (period == LimitPeriod.NIGHT) R.string.health_heart_night_text else R.string.health_heart_day_text,
    )
    HealthRisk.SLEEP -> stringResource(R.string.health_sleep_text)
    HealthRisk.ANNOYANCE -> stringResource(R.string.health_annoyance_text)
}

/** Half hours from two hours up, otherwise whole minutes. */
@Composable
private fun safeTimeText(minutes: Double): String = when {
    minutes >= 120 -> {
        val hours = (minutes / 30).roundToInt() / 2.0
        stringResource(R.string.health_hours, String.format(Locale.getDefault(), if (hours % 1 == 0.0) "%.0f" else "%.1f", hours))
    }
    minutes >= 1 -> stringResource(R.string.health_minutes, minutes.toInt())
    else -> stringResource(R.string.health_under_a_minute)
}
