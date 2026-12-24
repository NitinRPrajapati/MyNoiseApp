package com.ahmedabad.noisemeter.charts

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.ahmedabad.noisemeter.R
import com.ahmedabad.noisemeter.acoustics.ThirdOctaveBand
import com.ahmedabad.noisemeter.ui.formatDb
import com.ahmedabad.noisemeter.ui.formatDuration
import com.ahmedabad.noisemeter.ui.theme.appColors
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The plasma scale, dark violet (quiet) to yellow (loud): perceptually even, readable without hue alone. */
private val RAMP = listOf(
    0xFF0D0887, 0xFF5302A3, 0xFF8B0AA5, 0xFFB83289, 0xFFDB5C68, 0xFFF48849, 0xFFFEBC2A, 0xFFF0F921,
).map { Color(it) }

/** Fixed, so that measurements can be compared and the limit line stays in one place. */
private val LEVEL_AXIS = 20..100

/** Fixed, so that the colours of two measurements can be compared. Levels outside take the end colours. */
private const val RAMP_LOW_DB = 20
private const val RAMP_HIGH_DB = 90

private val LABELLED_HZ = setOf(31.5, 125.0, 500.0, 2000.0, 8000.0)

/**
 * Leq against time, like a paper chart recorder, on a fixed 20 to 100 dB axis.
 *
 * @param limitDb drawn as a dashed line, if an area was chosen.
 * @param laeqDb the measurement's LAeq so far, drawn as a solid line.
 */
@Composable
fun LevelChart(data: ChartData?, modifier: Modifier = Modifier, limitDb: Int? = null, laeqDb: Double? = null, emptyText: String? = null) {
    val touch = remember { Touch() }
    val touched = data?.columnAt(touch.fraction?.x)
    val caption = when {
        touched != null -> "${data.timeText(touched)}   ${formatDb(data.columns[touched].leqDb)} dB(A)"
        data?.condensed == true -> stringResource(R.string.chart_level_condensed)
        else -> stringResource(R.string.leq_label)
    }
    ChartFrame(data, caption, R.string.tab_level, modifier, emptyText) { chart ->
        val style = chartStyle()
        val axis = LEVEL_AXIS
        Canvas(Modifier.fillMaxSize().readTouch(touch)) {
            val step = 20
            val plot = drawAxes(
                style,
                xTicks = chart.timeAxis(),
                yTicks = (axis step step).map { Tick(fraction(it.toDouble(), axis), it.toString()) },
            )
            touch.plot = plot
            fun x(column: Int) = plot.left + plot.width * chart.centreOf(column)
            fun y(db: Double) = plot.bottom - plot.height * fraction(db, axis)

            if (chart.condensed) {
                val band = Path()
                chart.columns.forEachIndexed { i, c -> if (i == 0) band.moveTo(x(i), y(c.maxDb)) else band.lineTo(x(i), y(c.maxDb)) }
                for (i in chart.columns.indices.reversed()) band.lineTo(x(i), y(chart.columns[i].minDb))
                drawPath(band, style.line.copy(alpha = 0.25f))
            }
            val line = Path()
            chart.columns.forEachIndexed { i, c -> if (i == 0) line.moveTo(x(i), y(c.leqDb)) else line.lineTo(x(i), y(c.leqDb)) }
            clipRect(plot.left, plot.top, plot.right, plot.bottom) {
                drawPath(line, style.line, style = Stroke(2.dp.toPx(), join = StrokeJoin.Round))
            }
            if (limitDb != null) {
                val y = y(limitDb.toDouble())
                drawLine(
                    style.limit, Offset(plot.left, y), Offset(plot.right, y), 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 5.dp.toPx())),
                )
            }
            if (laeqDb != null) {
                val y = y(laeqDb)
                drawLine(style.ink, Offset(plot.left, y), Offset(plot.right, y), 1.5.dp.toPx())
            }

            if (touched != null) {
                val point = Offset(x(touched), y(chart.columns[touched].leqDb))
                drawLine(style.ink, Offset(point.x, plot.top), Offset(point.x, plot.bottom), 1.dp.toPx())
                drawCircle(style.surface, 6.dp.toPx(), point)
                drawCircle(style.line, 4.dp.toPx(), point)
            }
        }
    }
}

/** Level of every 1/3-octave band. */
@Composable
fun SpectrumChart(data: ChartData?, bands: List<ThirdOctaveBand>, modifier: Modifier = Modifier, emptyText: String? = null) {
    val touch = remember { Touch() }
    val touched = touch.fraction?.let { (it.x * bands.size).toInt().coerceIn(bands.indices) }
    val caption = when {
        touched != null && data != null -> "${bands[touched].text()}   ${formatDb(data.spectrumDb[touched])} dB"
        data?.whole == true -> stringResource(R.string.chart_spectrum_whole)
        else -> stringResource(R.string.chart_spectrum_live)
    }
    ChartFrame(data, caption, R.string.tab_spectrum, modifier, emptyText) { chart ->
        val style = chartStyle()
        Canvas(Modifier.fillMaxSize().readTouch(touch)) {
            val axis = 0..max(80, ceil(chart.spectrumDb.max() / 20).toInt() * 20)
            val plot = drawAxes(
                style,
                xTicks = bandTicks(bands),
                yTicks = (axis step 20).map { Tick(fraction(it.toDouble(), axis), it.toString()) },
            )
            touch.plot = plot
            val slot = plot.width / bands.size
            val gap = min(2.dp.toPx(), slot / 3)
            chart.spectrumDb.forEachIndexed { i, db ->
                val top = plot.bottom - plot.height * fraction(db, axis)
                val left = plot.left + slot * i + gap / 2
                val corner = CornerRadius(min(4.dp.toPx(), (slot - gap) / 2))
                val bar = Path().apply {
                    addRoundRect(
                        RoundRect(Rect(left, top, left + slot - gap, plot.bottom), topLeft = corner, topRight = corner),
                    )
                }
                drawPath(bar, if (touched == null || touched == i) style.line else style.line.copy(alpha = 0.4f))
            }
        }
    }
}

/** Band levels against time, with the level shown as colour. */
@Composable
fun SpectrogramChart(data: ChartData?, bands: List<ThirdOctaveBand>, modifier: Modifier = Modifier, emptyText: String? = null) {
    val touch = remember { Touch() }
    val column = data?.columnAt(touch.fraction?.x)
    val band = touch.fraction?.let { ((1 - it.y) * bands.size).toInt().coerceIn(bands.indices) }
    val caption = if (data != null && column != null && band != null) {
        "${data.timeText(column)}   ${bands[band].text()}   ${formatDb(data.columns[column].bandLeqDb[band])} dB"
    } else {
        stringResource(R.string.chart_spectrogram)
    }
    ChartFrame(data, caption, R.string.tab_spectrogram, modifier, emptyText, legend = { RampLegend() }) { chart ->
        val style = chartStyle()
        val image = remember(chart, style.ramp) { spectrogramImage(chart, style.ramp) }
        Canvas(Modifier.fillMaxSize().readTouch(touch)) {
            val plot = drawAxes(style, xTicks = chart.timeAxis(), yTicks = bandTicks(bands), grid = false)
            touch.plot = plot
            val width = plot.width * chart.columns.size * chart.columnMillis / chart.spanMillis
            clipRect(plot.left, plot.top, plot.right, plot.bottom) {
                drawImage(
                    image,
                    dstOffset = IntOffset(plot.left.roundToInt(), plot.top.roundToInt()),
                    dstSize = IntSize(ceil(width).toInt(), plot.height.roundToInt()),
                    filterQuality = FilterQuality.None,
                )
            }
            if (column != null && band != null) {
                val x = plot.left + plot.width * chart.centreOf(column)
                val y = plot.bottom - plot.height * (band + 0.5f) / bands.size
                drawLine(style.ink, Offset(x, plot.top), Offset(x, plot.bottom), 1.dp.toPx())
                drawLine(style.ink, Offset(plot.left, y), Offset(plot.right, y), 1.dp.toPx())
            }
        }
    }
}

/** One pixel per column and band, lowest band at the bottom. */
private fun spectrogramImage(data: ChartData, ramp: List<Color>): ImageBitmap {
    val shades = IntArray(64) { i ->
        val position = i / 63f * (ramp.size - 1)
        val step = min(position.toInt(), ramp.size - 2)
        lerp(ramp[step], ramp[step + 1], position - step).toArgb()
    }
    val width = data.columns.size
    val height = data.spectrumDb.size
    val pixels = IntArray(width * height)
    data.columns.forEachIndexed { x, column ->
        column.bandLeqDb.forEachIndexed { band, db ->
            pixels[(height - 1 - band) * width + x] =
                shades[(fraction(db, RAMP_LOW_DB..RAMP_HIGH_DB) * shades.lastIndex).roundToInt()]
        }
    }
    return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888).asImageBitmap()
}

@Composable
private fun RampLegend() {
    val ramp = chartStyle().ramp
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("≤$RAMP_LOW_DB", style = MaterialTheme.typography.labelSmall)
        Box(Modifier.size(72.dp, 10.dp).background(Brush.horizontalGradient(ramp)))
        Text("≥$RAMP_HIGH_DB dB", style = MaterialTheme.typography.labelSmall)
    }
}

/** Caption, which doubles as the read-out while touching, above the plot or a hint if there is no data. */
@Composable
private fun ChartFrame(
    data: ChartData?,
    caption: String,
    nameRes: Int,
    modifier: Modifier,
    emptyText: String? = null,
    legend: @Composable () -> Unit = {},
    plot: @Composable (ChartData) -> Unit,
) {
    val name = stringResource(nameRes)
    Column(
        modifier.background(MaterialTheme.colorScheme.surface).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (data == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(emptyText ?: stringResource(R.string.chart_empty), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            }
        } else {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(caption, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                legend()
            }
            Box(Modifier.fillMaxSize().semantics { contentDescription = name }) { plot(data) }
        }
    }
}

private class ChartStyle(
    val line: Color,
    val limit: Color,
    val ramp: List<Color>,
    val ink: Color,
    val surface: Color,
    val grid: Color,
    val label: TextStyle,
    val measurer: TextMeasurer,
)

@Composable
private fun chartStyle(): ChartStyle {
    // The app's own theme, which may differ from the phone's.
    val colors = MaterialTheme.colorScheme
    return ChartStyle(
        line = appColors.trace,
        limit = appColors.overLimit,
        ramp = RAMP,
        ink = colors.onSurface,
        surface = colors.surface,
        grid = colors.outlineVariant.copy(alpha = 0.6f),
        label = MaterialTheme.typography.labelSmall.copy(color = colors.onSurfaceVariant),
        measurer = rememberTextMeasurer(),
    )
}

/** A labelled position along an axis, from 0 (left or bottom) to 1. */
private class Tick(val fraction: Float, val label: String)

/** Draws grid lines and labels; returns the area left for the data. */
private fun DrawScope.drawAxes(style: ChartStyle, xTicks: List<Tick>, yTicks: List<Tick>, grid: Boolean = true): Rect {
    val yLabels = yTicks.map { it to style.measurer.measure(it.label, style.label) }
    val xLabels = xTicks.map { it to style.measurer.measure(it.label, style.label) }
    val lineHeight = yLabels.first().second.size.height.toFloat()
    val space = 4.dp.toPx()
    val plot = Rect(
        left = yLabels.maxOf { it.second.size.width } + space,
        top = lineHeight / 2,
        right = size.width - space,
        bottom = max(lineHeight, size.height - lineHeight - space),
    )
    for ((tick, text) in yLabels) {
        val y = plot.bottom - plot.height * tick.fraction
        if (grid) drawLine(style.grid, Offset(plot.left, y), Offset(plot.right, y), 1.dp.toPx())
        drawText(text, topLeft = Offset(plot.left - space - text.size.width, y - lineHeight / 2))
    }
    var free = 0f
    for ((tick, text) in xLabels) {
        val centre = plot.left + plot.width * tick.fraction
        val left = (centre - text.size.width / 2).coerceIn(0f, max(0f, size.width - text.size.width))
        if (left < free) continue // it would touch the previous label
        drawText(text, topLeft = Offset(left, plot.bottom + space))
        free = left + text.size.width + space
    }
    return plot
}

private fun ChartData.timeAxis() = timeTicks(startMillis, spanMillis).map {
    Tick((it - startMillis).toFloat() / spanMillis, formatDuration(it))
}

private fun bandTicks(bands: List<ThirdOctaveBand>) = bands.mapIndexedNotNull { i, band ->
    if (band.nominalHz in LABELLED_HZ) Tick((i + 0.5f) / bands.size, band.text()) else null
}

private fun ThirdOctaveBand.text(): String {
    val kilo = nominalHz >= 1000
    val number = (if (kilo) nominalHz / 1000 else nominalHz).toString().removeSuffix(".0")
    return if (kilo) "$number kHz" else "$number Hz"
}

private fun fraction(value: Double, axis: IntRange): Float =
    ((value - axis.first) / (axis.last - axis.first)).toFloat().coerceIn(0f, 1f)

private fun ChartData.centreOf(column: Int): Float =
    min(1f, (column + 0.5f) * columnMillis / spanMillis)

private fun ChartData.columnAt(fraction: Float?): Int? =
    fraction?.let { (it * spanMillis / columnMillis).toInt().coerceIn(columns.indices) }

private fun ChartData.timeText(column: Int) = formatDuration(startMillis + column * columnMillis)

/** Where the finger is, as a fraction of the plot from its top left; null when not touching. */
private class Touch {
    /** Set while drawing, only read by the touch handler, so it need not trigger updates. */
    var plot = Rect(Offset.Zero, Size(1f, 1f))
    var fraction by mutableStateOf<Offset?>(null)

    fun moveTo(position: Offset) {
        fraction = Offset(
            ((position.x - plot.left) / plot.width).coerceIn(0f, 1f),
            ((position.y - plot.top) / plot.height).coerceIn(0f, 1f),
        )
    }
}

private fun Modifier.readTouch(touch: Touch) = pointerInput(touch) {
    awaitEachGesture {
        try {
            touch.moveTo(awaitFirstDown().position)
            while (true) {
                val change = awaitPointerEvent().changes.first()
                if (!change.pressed) break
                touch.moveTo(change.position)
                change.consume()
            }
        } finally {
            touch.fraction = null
        }
    }
}
