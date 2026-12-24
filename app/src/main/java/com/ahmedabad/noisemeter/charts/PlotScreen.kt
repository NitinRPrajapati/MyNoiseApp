package com.ahmedabad.noisemeter.charts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ahmedabad.noisemeter.acoustics.LevelSample
import com.ahmedabad.noisemeter.acoustics.ThirdOctaveBand
import com.ahmedabad.noisemeter.ui.Page
import com.ahmedabad.noisemeter.ui.PlotKind
import com.ahmedabad.noisemeter.ui.theme.MyNoiseAppTheme
import com.ahmedabad.noisemeter.ui.theme.appColors
import kotlin.math.sin

/**
 * What one plot needs, whichever measurement it shows.
 *
 * @property chart the samples to draw; null if there are none (yet).
 * @property limitDb the CPCB limit for the dashed line on the time plot; null without an area.
 * @property laeqDb the LAeq line on the time plot.
 * @property emptyText what to say when there is nothing to draw.
 * @property map draws the map at the size it is given.
 */
class PlotInput(
    val chart: ChartData?,
    val bands: List<ThirdOctaveBand>,
    val limitDb: Int?,
    val laeqDb: Double?,
    val emptyText: String?,
    val map: @Composable (Modifier) -> Unit,
)

/** One plot at the size of [modifier]. */
@Composable
fun PlotView(kind: PlotKind, input: PlotInput, modifier: Modifier = Modifier) {
    when (kind) {
        PlotKind.MAP -> input.map(modifier)
        PlotKind.TIME -> LevelChart(input.chart, modifier, input.limitDb, input.laeqDb, input.emptyText)
        PlotKind.SPECTRUM -> SpectrumChart(input.chart, input.bands, modifier, input.emptyText)
        PlotKind.SPECTROGRAM -> SpectrogramChart(input.chart, input.bands, modifier, input.emptyText)
    }
}

/** A plot on a page of its own, using all of the screen below the title bar. */
@Composable
fun PlotScreen(kind: PlotKind, subtitle: String?, input: PlotInput, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Page(stringResource(kind.label), onBack = onBack, modifier = modifier, scrollable = false) {
        if (subtitle != null) {
            Text(
                subtitle,
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = appColors.secondaryText,
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth().background(appColors.surface)) {
            PlotView(kind, input, Modifier.fillMaxSize())
        }
    }
}

// Previews: sample data only lives here.

private val PREVIEW_BANDS = ThirdOctaveBand.forSampleRate(48_000)

private fun previewInput() = PlotInput(
    chart = wholeChart(
        List(240) { i ->
            LevelSample(58 + 8 * sin(i / 9.0), DoubleArray(PREVIEW_BANDS.size) { b -> 62 - b + 6 * sin((i + b * 4) / 11.0) })
        },
        sampleMillis = 125,
    ),
    bands = PREVIEW_BANDS,
    limitDb = 55,
    laeqDb = 61.2,
    emptyText = null,
    map = { Box(it.background(appColors.divider)) },
)

@Composable
private fun PlotPreview(kind: PlotKind, dark: Boolean) {
    MyNoiseAppTheme(dark) { PlotScreen(kind, "24 Dec 2026 09:39 · 00:30", previewInput(), onBack = {}) }
}

@Preview(name = "Time plot, light")
@Composable
private fun TimeLightPreview() = PlotPreview(PlotKind.TIME, dark = false)

@Preview(name = "Time plot, dark")
@Composable
private fun TimeDarkPreview() = PlotPreview(PlotKind.TIME, dark = true)

@Preview(name = "Spectrogram plot, light")
@Composable
private fun SpectrogramLightPreview() = PlotPreview(PlotKind.SPECTROGRAM, dark = false)

@Preview(name = "Spectrogram plot, dark")
@Composable
private fun SpectrogramDarkPreview() = PlotPreview(PlotKind.SPECTROGRAM, dark = true)
