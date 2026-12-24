package com.ahmedabad.noisemeter.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.ahmedabad.noisemeter.R
import com.ahmedabad.noisemeter.ui.theme.appColors

const val BAR_LOW_DB = 30
const val BAR_HIGH_DB = 100

/**
 * A horizontal bar from 30 to 100 dB, with a mark at [limitDb]. The bar turns the over-limit colour
 * above the limit. Colour is not the only signal: the number is always printed beside it.
 */
@Composable
fun LevelBar(levelDb: Double?, limitDb: Int?, modifier: Modifier = Modifier) {
    val colors = appColors
    val measurer = rememberTextMeasurer()
    val label = MaterialTheme.typography.labelSmall.copy(color = colors.secondaryText)
    val limitLabel = MaterialTheme.typography.labelSmall.copy(color = colors.overLimit)
    val limitText = limitDb?.let { stringResource(R.string.limit_mark, it) }
    val description = stringResource(
        R.string.level_bar_description,
        formatDb(levelDb),
        limitDb?.toString() ?: stringResource(R.string.unknown_value),
    )
    // Room for a line of text above and below the bar, however large the user's font is.
    val textHeight = measurer.measure("100", label).size.height
    val height = with(LocalDensity.current) { (textHeight * 2).toDp() } + 22.dp
    val over = levelDb != null && limitDb != null && Math.round(levelDb * 10) > limitDb * 10
    Column(modifier.fillMaxWidth().semantics { contentDescription = description }) {
        Canvas(Modifier.fillMaxWidth().height(height)) {
            val barTop = textHeight + 6.dp.toPx()
            val barHeight = 12.dp.toPx()
            fun x(db: Double) =
                size.width * ((db - BAR_LOW_DB) / (BAR_HIGH_DB - BAR_LOW_DB)).toFloat().coerceIn(0f, 1f)
            val corner = CornerRadius(3.dp.toPx())
            drawRoundRect(colors.divider, Offset(0f, barTop), Size(size.width, barHeight), corner)
            if (levelDb != null) {
                drawRoundRect(
                    if (over) colors.overLimit else colors.trace,
                    Offset(0f, barTop),
                    Size(x(levelDb), barHeight),
                    corner,
                )
            }
            for (db in BAR_LOW_DB..BAR_HIGH_DB step 10) {
                val text = measurer.measure(db.toString(), label)
                val left = (x(db.toDouble()) - text.size.width / 2).coerceIn(0f, size.width - text.size.width)
                drawText(text, topLeft = Offset(left, barTop + barHeight + 2.dp.toPx()))
            }
            if (limitDb != null && limitText != null) {
                val limitX = x(limitDb.toDouble())
                drawLine(colors.overLimit, Offset(limitX, barTop - 4.dp.toPx()), Offset(limitX, barTop + barHeight + 2.dp.toPx()), 3.dp.toPx())
                val text = measurer.measure(limitText, limitLabel)
                val left = (limitX - text.size.width / 2).coerceIn(0f, size.width - text.size.width)
                drawText(text, topLeft = Offset(left, barTop - 4.dp.toPx() - text.size.height))
            }
        }
    }
}
