package com.ahmedabad.noisemeter.more

import androidx.annotation.RawRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val SOURCE_URL = "https://github.com/NitinRPrajapati/MyNoiseApp"
private const val CC_BY_URL = "https://creativecommons.org/licenses/by/4.0/"
private const val OSM_COPYRIGHT_URL = "https://www.openstreetmap.org/copyright"
private const val ODBL_URL = "https://opendatacommons.org/licenses/odbl/"

@Composable
fun AboutScreen(onOpenLicences: () -> Unit, onOpenAppLicence: () -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val uri = LocalUriHandler.current
    Page(stringResource(R.string.about_title), onBack = onBack, modifier = modifier) {
        Section {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
            InfoRow(stringResource(R.string.about_version), BuildConfig.VERSION_NAME)
            InfoRow(stringResource(R.string.about_build), "${BuildConfig.VERSION_CODE} (${BuildConfig.BUILD_TYPE})")
            BodyText(stringResource(R.string.developed_by))
        }
        Section(title = stringResource(R.string.about_licence_title)) {
            InfoRow(stringResource(R.string.about_app_licence_label), stringResource(R.string.about_app_licence))
            InfoRow(stringResource(R.string.about_copyright_label), stringResource(R.string.about_copyright_owner))
            InfoRow(stringResource(R.string.about_contact_label), stringResource(R.string.about_contact))
            TextButton(onOpenAppLicence, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.about_read_licence)) }
            TextButton({ uri.openUri(SOURCE_URL) }, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.about_source_link)) }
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
            Column {
                BodyText(stringResource(R.string.about_tiles))
                TextButton({ uri.openUri(CC_BY_URL) }, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.about_cc_by_link)) }
            }
            BodyText(stringResource(R.string.about_cpcb))
            BodyText(stringResource(R.string.about_who))
        }
        Section(title = stringResource(R.string.about_disclaimer_title)) {
            Text(stringResource(R.string.disclaimer), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        }
    }
}

/** Every dependency's licence, generated at build time from the real dependency graph; works offline. */
@Composable
fun LicencesScreen(onOpenMapLibreNative: () -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val libraries by produceLibraries(R.raw.aboutlibraries)
    Page(stringResource(R.string.licences_title), onBack = onBack, modifier = modifier, scrollable = false) {
        // MapLibre's native library contains software that is not in the dependency graph.
        Section { NavRow(R.string.maplibre_native_title, summary = null, onClick = onOpenMapLibreNative) }
        LibrariesContainer(libraries, Modifier.weight(1f).fillMaxWidth())
    }
}

/** A long licence text bundled in res/raw, word for word; works offline. */
@Composable
fun LicenceTextScreen(@StringRes title: Int, @RawRes text: Int, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val resources = LocalResources.current
    val paragraphs by produceState(emptyList<String>(), text) {
        value = withContext(Dispatchers.IO) {
            resources.openRawResource(text).bufferedReader().use { it.readText() }
                .replace("\r\n", "\n").split("\n\n").filter { it.isNotBlank() }.map { it.trim('\n') }
        }
    }
    Page(stringResource(title), onBack = onBack, modifier = modifier, scrollable = false) {
        SelectionContainer(Modifier.weight(1f).fillMaxWidth().background(appColors.surface)) {
            LazyColumn(contentPadding = PaddingValues(16.dp)) {
                items(paragraphs) { Text(it, Modifier.padding(bottom = 12.dp), style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

@Preview(name = "About, light", heightDp = 1600)
@Composable
private fun AboutLightPreview() = MyNoiseAppTheme(dark = false) { AboutScreen(onOpenLicences = {}, onOpenAppLicence = {}, onBack = {}, modifier = Modifier.fillMaxSize()) }

@Preview(name = "About, dark", heightDp = 1600)
@Composable
private fun AboutDarkPreview() = MyNoiseAppTheme(dark = true) { AboutScreen(onOpenLicences = {}, onOpenAppLicence = {}, onBack = {}, modifier = Modifier.fillMaxSize()) }

@Preview(name = "Licences, light")
@Composable
private fun LicencesLightPreview() = MyNoiseAppTheme(dark = false) { LicencesScreen(onOpenMapLibreNative = {}, onBack = {}, modifier = Modifier.fillMaxSize()) }

@Preview(name = "Licences, dark")
@Composable
private fun LicencesDarkPreview() = MyNoiseAppTheme(dark = true) { LicencesScreen(onOpenMapLibreNative = {}, onBack = {}, modifier = Modifier.fillMaxSize()) }

@Preview(name = "Licence text, light")
@Composable
private fun LicenceTextLightPreview() = MyNoiseAppTheme(dark = false) { LicenceTextScreen(R.string.app_licence_title, R.raw.app_licence, onBack = {}) }

@Preview(name = "Licence text, dark")
@Composable
private fun LicenceTextDarkPreview() = MyNoiseAppTheme(dark = true) { LicenceTextScreen(R.string.app_licence_title, R.raw.app_licence, onBack = {}) }
