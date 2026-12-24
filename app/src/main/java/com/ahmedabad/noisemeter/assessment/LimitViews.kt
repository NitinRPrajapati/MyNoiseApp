package com.ahmedabad.noisemeter.assessment

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ahmedabad.noisemeter.R
import com.ahmedabad.noisemeter.ui.formatDb
import kotlin.math.abs

@StringRes
internal fun AreaType.label(): Int = when (this) {
    AreaType.INDUSTRIAL -> R.string.area_industrial
    AreaType.COMMERCIAL -> R.string.area_commercial
    AreaType.RESIDENTIAL -> R.string.area_residential
    AreaType.SILENCE -> R.string.area_silence
}

/** "x.x dB above the limit", "x.x dB below the limit" or "At the limit". [differenceDb] is already rounded. */
@Composable
fun limitDifferenceText(differenceDb: Double): String = when {
    differenceDb > 0 -> stringResource(R.string.limit_above, formatDb(differenceDb))
    differenceDb < 0 -> stringResource(R.string.limit_below, formatDb(abs(differenceDb)))
    else -> stringResource(R.string.limit_equal)
}

@StringRes
fun LimitPeriod.label(): Int = when (this) {
    LimitPeriod.DAY -> R.string.limit_day
    LimitPeriod.NIGHT -> R.string.limit_night
}
