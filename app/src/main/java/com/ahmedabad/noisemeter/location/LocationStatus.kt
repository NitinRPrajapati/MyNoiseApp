package com.ahmedabad.noisemeter.location

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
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
import com.ahmedabad.noisemeter.ui.ValueRow
import com.ahmedabad.noisemeter.ui.formatDb
import com.ahmedabad.noisemeter.ui.openAppSettings

val LOCATION_PERMISSIONS =
    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

/** GPS accuracy, speed and bearing, or what the user must do to get them. */
@Composable
fun LocationStatus(state: LocationState, onPermissionResult: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val fix = state.fix
            when {
                !state.permitted -> PermissionRequest(onPermissionResult)
                !state.enabled -> LocationSwitchedOff()
                fix == null -> Text(stringResource(R.string.location_searching))
                else -> {
                    ValueRow(
                        stringResource(R.string.gps_accuracy),
                        fix.accuracyM?.let { stringResource(R.string.accuracy_value, formatDb(it.toDouble())) } ?: "--",
                    )
                    ValueRow(
                        stringResource(R.string.speed),
                        stringResource(R.string.speed_value, formatDb(fix.speedKmh)),
                    )
                    if (fix.isHighSpeed) {
                        Text(stringResource(R.string.speed_too_high), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            state.headingDeg?.let {
                ValueRow(stringResource(R.string.bearing), stringResource(R.string.bearing_value, it))
            }
            if (state.heldCorrectly == false) {
                Text(stringResource(R.string.position_wrong), color = MaterialTheme.colorScheme.error)
            }
        }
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
    Text(stringResource(R.string.location_permission_needed))
    if (refused) {
        TextButton({ context.openAppSettings() }) { Text(stringResource(R.string.open_settings)) }
    } else {
        TextButton({ launcher.launch(LOCATION_PERMISSIONS) }) { Text(stringResource(R.string.allow_location)) }
    }
}

@Composable
private fun LocationSwitchedOff() {
    val context = LocalContext.current
    Text(stringResource(R.string.location_off))
    TextButton({ context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }) {
        Text(stringResource(R.string.open_location_settings))
    }
}
