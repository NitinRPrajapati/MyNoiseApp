package com.ahmedabad.noisemeter.assessment

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ahmedabad.noisemeter.R
import com.ahmedabad.noisemeter.ui.Section
import com.ahmedabad.noisemeter.ui.theme.ReadingSmall
import com.ahmedabad.noisemeter.ui.theme.appColors

/** The reason for every point lost, deductions first, then what was fine. */
@Composable
fun QualitySection(quality: Quality) {
    Section(title = stringResource(R.string.quality_heading, quality.score, stringResource(quality.rating.label()))) {
        val (lost, fine) = quality.findings.partition { it.pointsLost > 0 }
        if (lost.isEmpty()) Text(stringResource(R.string.quality_no_deductions), style = MaterialTheme.typography.bodyMedium)
        for (finding in lost + fine) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(finding.text()), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text(
                    if (finding.pointsLost == 0) stringResource(R.string.quality_ok_mark) else "−${finding.pointsLost}",
                    style = ReadingSmall,
                    color = if (finding.pointsLost == 0) appColors.secondaryText else appColors.overLimit,
                )
            }
        }
    }
}

internal fun QualityRating.label(): Int = when (this) {
    QualityRating.VERY_POOR -> R.string.quality_very_poor
    QualityRating.POOR -> R.string.quality_poor
    QualityRating.FAIR -> R.string.quality_fair
    QualityRating.GOOD -> R.string.quality_good
    QualityRating.EXCELLENT -> R.string.quality_excellent
}

private fun QualityFinding.text(): Int = when (this) {
    QualityFinding.CALIBRATED -> R.string.finding_calibrated
    QualityFinding.CALIBRATION_OLD -> R.string.finding_calibration_old
    QualityFinding.CALIBRATION_NOT_LINEAR -> R.string.finding_calibration_not_linear
    QualityFinding.NOT_CALIBRATED -> R.string.finding_not_calibrated
    QualityFinding.GPS_GOOD -> R.string.finding_gps_good
    QualityFinding.GPS_FAIR -> R.string.finding_gps_fair
    QualityFinding.GPS_INTERRUPTED -> R.string.finding_gps_interrupted
    QualityFinding.GPS_POOR -> R.string.finding_gps_poor
    QualityFinding.GPS_MISSING -> R.string.finding_gps_missing
    QualityFinding.SPEED_OK -> R.string.finding_speed_ok
    QualityFinding.SPEED_UNKNOWN -> R.string.finding_speed_unknown
    QualityFinding.SPEED_BRIEFLY_HIGH -> R.string.finding_speed_briefly_high
    QualityFinding.SPEED_OFTEN_HIGH -> R.string.finding_speed_often_high
    QualityFinding.SPEED_MOSTLY_HIGH -> R.string.finding_speed_mostly_high
    QualityFinding.POSITION_OK -> R.string.finding_position_ok
    QualityFinding.POSITION_UNKNOWN -> R.string.finding_position_unknown
    QualityFinding.POSITION_SOMETIMES_WRONG -> R.string.finding_position_sometimes_wrong
    QualityFinding.POSITION_MOSTLY_WRONG -> R.string.finding_position_mostly_wrong
    QualityFinding.DURATION_OK -> R.string.finding_duration_ok
    QualityFinding.DURATION_SHORT -> R.string.finding_duration_short
    QualityFinding.DURATION_VERY_SHORT -> R.string.finding_duration_very_short
}
