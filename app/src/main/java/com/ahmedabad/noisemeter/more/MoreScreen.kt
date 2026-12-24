package com.ahmedabad.noisemeter.more

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.ahmedabad.noisemeter.R
import com.ahmedabad.noisemeter.ui.Route
import com.ahmedabad.noisemeter.ui.Page
import com.ahmedabad.noisemeter.ui.Section
import com.ahmedabad.noisemeter.ui.theme.MyNoiseAppTheme
import com.ahmedabad.noisemeter.ui.theme.appColors

/** Marks text the developer must still fill in; such values are never used as if they were real. */
internal const val PLACEHOLDER_MARK = "TODO_PLACEHOLDER"

private class MoreItem(@param:StringRes val title: Int, @param:StringRes val summary: Int, val route: Route?)

private val ITEMS = listOf(
    MoreItem(R.string.settings_title, R.string.settings_summary, Route.Settings),
    MoreItem(R.string.guide_title, R.string.guide_summary, Route.HowToMeasure),
    MoreItem(R.string.methods_title, R.string.methods_summary, Route.MethodsAndLimits),
    MoreItem(R.string.this_phone_title, R.string.this_phone_summary, Route.ThisPhone),
    MoreItem(R.string.about_title, R.string.about_summary, Route.About),
    MoreItem(R.string.privacy_title, R.string.privacy_summary, Route.Privacy),
    MoreItem(R.string.feedback_title, R.string.feedback_summary, null),
)

@Composable
fun MoreScreen(onOpen: (Route) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val contact = stringResource(R.string.about_contact)
    val subject = stringResource(R.string.feedback_subject)
    var noContact by rememberSaveable { mutableStateOf(false) }
    if (noContact) {
        AlertDialog(
            onDismissRequest = { noContact = false },
            title = { Text(stringResource(R.string.feedback_title)) },
            text = { Text(stringResource(R.string.feedback_no_contact)) },
            confirmButton = { TextButton({ noContact = false }) { Text(stringResource(R.string.ok)) } },
        )
    }
    Page(stringResource(R.string.nav_more), onBack = null, modifier = modifier) {
        Section {
            ITEMS.forEachIndexed { i, item ->
                if (i > 0) HorizontalDivider(thickness = 1.dp, color = appColors.divider)
                NavRow(item.title, item.summary) {
                    if (item.route != null) {
                        onOpen(item.route)
                    } else if (PLACEHOLDER_MARK in contact) {
                        noContact = true
                    } else {
                        val intent = Intent(Intent.ACTION_SENDTO, "mailto:".toUri())
                            .putExtra(Intent.EXTRA_EMAIL, arrayOf(contact))
                            .putExtra(Intent.EXTRA_SUBJECT, subject)
                        try {
                            context.startActivity(intent)
                        } catch (_: ActivityNotFoundException) {
                            noContact = true
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun NavRow(@StringRes title: Int, @StringRes summary: Int?, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
            if (summary != null) {
                Text(stringResource(summary), style = MaterialTheme.typography.bodySmall, color = appColors.secondaryText)
            }
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = appColors.secondaryText)
    }
}

@Preview(name = "More, light")
@Composable
private fun MoreLightPreview() = MyNoiseAppTheme(dark = false) { MoreScreen(onOpen = {}, modifier = Modifier.fillMaxSize()) }

@Preview(name = "More, dark")
@Composable
private fun MoreDarkPreview() = MyNoiseAppTheme(dark = true) { MoreScreen(onOpen = {}, modifier = Modifier.fillMaxSize()) }
