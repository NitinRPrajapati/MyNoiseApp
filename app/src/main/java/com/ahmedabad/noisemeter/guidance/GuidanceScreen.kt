package com.ahmedabad.noisemeter.guidance

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.ahmedabad.noisemeter.R
import com.ahmedabad.noisemeter.ui.Page
import com.ahmedabad.noisemeter.ui.Section
import com.ahmedabad.noisemeter.ui.theme.MyNoiseAppTheme

private class Tip(@param:StringRes val title: Int, @param:StringRes val text: Int)

private class TipGroup(@param:StringRes val title: Int, val tips: List<Tip>)

/** Items 16 to 24 of the specification, in the order the user needs them. */
private val GROUPS = listOf(
    TipGroup(
        R.string.guide_place,
        listOf(
            Tip(R.string.guide_outdoors, R.string.guide_outdoors_text), // 16
            Tip(R.string.guide_weather, R.string.guide_weather_text), // 21
        ),
    ),
    TipGroup(
        R.string.guide_phone,
        listOf(
            Tip(R.string.guide_hand, R.string.guide_hand_text), // 18
            Tip(R.string.guide_pocket, R.string.guide_pocket_text), // 17
            Tip(R.string.guide_microphone, R.string.guide_microphone_text), // 19
        ),
    ),
    TipGroup(
        R.string.guide_measuring,
        listOf(
            Tip(R.string.guide_quiet, R.string.guide_quiet_text), // 20
            Tip(R.string.guide_duration, R.string.guide_duration_text), // 24
            Tip(R.string.guide_walk, R.string.guide_walk_text), // 22
            Tip(R.string.guide_still, R.string.guide_still_text), // 23
        ),
    ),
)

/** How to take a good measurement: all nine field rules. */
@Composable
fun GuidanceScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    Page(stringResource(R.string.guide_title), onBack = onBack, modifier = modifier) {
        for (group in GROUPS) {
            Section {
                Text(
                    stringResource(group.title),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                )
                for (tip in group.tips) {
                    Column {
                        Text(stringResource(tip.title), style = MaterialTheme.typography.titleSmall)
                        Text(stringResource(tip.text), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Preview(name = "How to measure, light", heightDp = 1200)
@Composable
private fun GuidanceLightPreview() {
    MyNoiseAppTheme(dark = false) { GuidanceScreen(onBack = {}, modifier = Modifier.fillMaxSize()) }
}

@Preview(name = "How to measure, dark", heightDp = 1200)
@Composable
private fun GuidanceDarkPreview() {
    MyNoiseAppTheme(dark = true) { GuidanceScreen(onBack = {}, modifier = Modifier.fillMaxSize()) }
}
