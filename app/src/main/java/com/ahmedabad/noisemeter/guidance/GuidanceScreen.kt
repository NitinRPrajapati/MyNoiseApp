package com.ahmedabad.noisemeter.guidance

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ahmedabad.noisemeter.R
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

/** How to take a good measurement. */
@Composable
fun GuidanceScreen(onClose: () -> Unit, modifier: Modifier = Modifier) {
    BackHandler(onBack = onClose)
    GuidanceContent(onClose, modifier)
}

@Composable
private fun GuidanceContent(onClose: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            stringResource(R.string.guide_title),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
        )
        TextButton(onClose) { Text(stringResource(R.string.back)) }
        for (group in GROUPS) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
}

@Preview(showBackground = true, heightDp = 1000)
@Composable
private fun GuidancePreview() {
    MyNoiseAppTheme { GuidanceContent(onClose = {}) }
}
