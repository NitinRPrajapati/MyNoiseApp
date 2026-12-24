package com.ahmedabad.noisemeter.more

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ahmedabad.noisemeter.BuildConfig
import com.ahmedabad.noisemeter.R
import com.ahmedabad.noisemeter.ui.BodyText
import com.ahmedabad.noisemeter.ui.InfoRow
import com.ahmedabad.noisemeter.ui.Page
import com.ahmedabad.noisemeter.ui.Section
import com.ahmedabad.noisemeter.ui.theme.MyNoiseAppTheme
import com.ahmedabad.noisemeter.ui.theme.appColors
import com.mikepenz.aboutlibraries.ui.compose.android.produceLibraries
import com.mikepenz.aboutlibraries.ui.compose.m3.LibrariesContainer

private const val OSM_COPYRIGHT_URL = "https://www.openstreetmap.org/copyright"
private const val ODBL_URL = "https://opendatacommons.org/licenses/odbl/"

@Composable
fun AboutScreen(onOpenLicences: () -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val uri = LocalUriHandler.current
    Page(stringResource(R.string.about_title), onBack = onBack, modifier = modifier) {
        Section {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
            InfoRow(stringResource(R.string.about_version), BuildConfig.VERSION_NAME)
            InfoRow(stringResource(R.string.about_build), "${BuildConfig.VERSION_CODE} (${BuildConfig.BUILD_TYPE})")
            BodyText(stringResource(R.string.developed_by))
        }
        Section(title = stringResource(R.string.about_licence_title)) {
            PlaceholderRow(R.string.about_app_licence_label, R.string.about_app_licence)
            PlaceholderRow(R.string.about_copyright_label, R.string.about_copyright_owner)
            PlaceholderRow(R.string.about_organisation_label, R.string.about_organisation)
            PlaceholderRow(R.string.about_contact_label, R.string.about_contact)
        }
        Section(title = stringResource(R.string.about_open_source)) {
            BodyText(stringResource(R.string.about_open_source_text))
            TextButton(onOpenLicences, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.about_open_licences)) }
        }
        Section(title = stringResource(R.string.about_data)) {
            Column {
                Text(stringResource(R.string.about_osm), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                BodyText(stringResource(R.string.about_osm_text))
                TextButton({ uri.openUri(OSM_COPYRIGHT_URL) }, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.about_osm_link)) }
                TextButton({ uri.openUri(ODBL_URL) }, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.about_odbl_link)) }
            }
            BodyText(stringResource(R.string.about_tiles))
            BodyText(stringResource(R.string.about_cpcb))
            BodyText(stringResource(R.string.about_who))
        }
        Section(title = stringResource(R.string.about_disclaimer_title)) {
            Text(stringResource(R.string.disclaimer), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        }
    }
}

/** A value from strings.xml that may still be a placeholder; placeholders are marked as such. */
@Composable
private fun PlaceholderRow(@StringRes label: Int, @StringRes value: Int) {
    val text = stringResource(value)
    if (PLACEHOLDER_MARK in text) {
        Column {
            Text(stringResource(label), style = MaterialTheme.typography.bodyMedium, color = appColors.secondaryText)
            Text(stringResource(R.string.placeholder_not_set, text), style = MaterialTheme.typography.bodyMedium, color = appColors.overLimit)
        }
    } else {
        InfoRow(stringResource(label), text)
    }
}

/** Every dependency's licence, generated at build time from the real dependency graph; works offline. */
@Composable
fun LicencesScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val libraries by produceLibraries(R.raw.aboutlibraries)
    Page(stringResource(R.string.licences_title), onBack = onBack, modifier = modifier, scrollable = false) {
        LibrariesContainer(libraries, Modifier.fillMaxSize())
    }
}

@Preview(name = "About, light", heightDp = 1600)
@Composable
private fun AboutLightPreview() = MyNoiseAppTheme(dark = false) { AboutScreen(onOpenLicences = {}, onBack = {}, modifier = Modifier.fillMaxSize()) }

@Preview(name = "About, dark", heightDp = 1600)
@Composable
private fun AboutDarkPreview() = MyNoiseAppTheme(dark = true) { AboutScreen(onOpenLicences = {}, onBack = {}, modifier = Modifier.fillMaxSize()) }

@Preview(name = "Licences, light")
@Composable
private fun LicencesLightPreview() = MyNoiseAppTheme(dark = false) { LicencesScreen(onBack = {}, modifier = Modifier.fillMaxSize()) }

@Preview(name = "Licences, dark")
@Composable
private fun LicencesDarkPreview() = MyNoiseAppTheme(dark = true) { LicencesScreen(onBack = {}, modifier = Modifier.fillMaxSize()) }
