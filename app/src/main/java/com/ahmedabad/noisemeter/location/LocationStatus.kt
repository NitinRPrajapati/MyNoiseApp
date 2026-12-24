package com.ahmedabad.noisemeter.location

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ahmedabad.noisemeter.R
import com.ahmedabad.noisemeter.ui.formatDb
import com.ahmedabad.noisemeter.ui.openAppSettings
import com.ahmedabad.noisemeter.ui.theme.ReadingSmall
import com.ahmedabad.noisemeter.ui.theme.appColors

val LOCATION_PERMISSIONS =
    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

/** What the user must do to get a GPS fix, or nothing once there is one. */
@Composable
fun LocationNotice(state: LocationState, onPermissionResult: () -> Unit) {
    when {
        !state.permitted -> PermissionRequest(onPermissionResult)
        !state.enabled -> LocationSwitchedOff()
        state.fix == null -> Text(stringResource(R.string.location_searching), style = MaterialTheme.typography.bodyMedium)
    }
}

/** GPS accuracy, speed, bearing and height in one row, which wraps when the text is large. */
@Composable
fun LocationReadings(state: LocationState, heightM: Double?, modifier: Modifier = Modifier) {
    val fix = state.fix
    FlowRow(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Reading(
            stringResource(R.string.gps_accuracy),
            fix?.accuracyM?.let { stringResource(R.string.accuracy_value, formatDb(it.toDouble())) },
        )
        Reading(stringResource(R.string.speed), fix?.speedKmh?.let { stringResource(R.string.speed_value, formatDb(it)) })
        Reading(stringResource(R.string.bearing), state.headingDeg?.let { stringResource(R.string.bearing_value, it) })
        Reading(stringResource(R.string.height_short), heightM?.let { stringResource(R.string.height_value, formatDb(it)) })
    }
}

@Composable
private fun Reading(label: String, value: String?) {
    Column(Modifier.widthIn(min = 72.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = appColors.secondaryText)
        Text(value ?: stringResource(R.string.unknown_value), style = ReadingSmall)
    }
}

@Composable
private fun PermissionRequest(onResult: () -> Unit) {
    val context = LocalContext.current
    var refused by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        refused = it[Manifest.permission.ACCESS_FINE_LOCATION] != true
        onResult()
    }
    Column {
        Text(stringResource(R.string.location_permission_needed), style = MaterialTheme.typography.bodyMedium)
        if (refused) {
            TextButton({ context.openAppSettings() }) { Text(stringResource(R.string.open_settings)) }
        } else {
            TextButton({ launcher.launch(LOCATION_PERMISSIONS) }) { Text(stringResource(R.string.allow_location)) }
        }
    }
}

@Composable
private fun LocationSwitchedOff() {
    val context = LocalContext.current
    Column {
        Text(stringResource(R.string.location_off), style = MaterialTheme.typography.bodyMedium)
        TextButton({ context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }) {
            Text(stringResource(R.string.open_location_settings))
        }
    }
}
