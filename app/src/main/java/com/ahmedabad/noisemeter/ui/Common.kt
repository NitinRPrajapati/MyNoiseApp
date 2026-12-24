package com.ahmedabad.noisemeter.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.core.content.ContextCompat
import com.ahmedabad.noisemeter.R
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import androidx.annotation.StringRes
import com.ahmedabad.noisemeter.measurement.InputPath

/** [runWithPermission] runs its action once microphone access is held, asking the user if necessary. */
class MicrophonePermission(val denied: Boolean, val runWithPermission: (() -> Unit) -> Unit)

/**
 * @param alsoRequest optional permissions to ask for together with the microphone.
 * @param onResult called after the user has answered, whatever the answer.
 */
@Composable
fun rememberMicrophonePermission(
    alsoRequest: Array<String> = emptyArray(),
    onResult: () -> Unit = {},
): MicrophonePermission {
    val context = LocalContext.current
    var denied by rememberSaveable { mutableStateOf(false) }
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        val granted = it[Manifest.permission.RECORD_AUDIO] == true
        onResult()
        denied = !granted
        if (granted) pending?.invoke()
        pending = null
    }
    return MicrophonePermission(denied) { action ->
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            denied = false
            action()
        } else {
            pending = action
            launcher.launch(arrayOf(Manifest.permission.RECORD_AUDIO, *alsoRequest))
        }
    }
}

@Composable
fun PermissionDeniedNotice() {
    val context = LocalContext.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(R.string.message_permission_needed), textAlign = TextAlign.Center)
        TextButton({ context.openAppSettings() }) { Text(stringResource(R.string.open_settings)) }
    }
}

fun Context.openAppSettings() = startActivity(
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)),
)

@Composable
fun KeepScreenOn(enabled: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, enabled) {
        view.keepScreenOn = enabled
        onDispose { view.keepScreenOn = false }
    }
}

fun formatDb(value: Double?): String =
    if (value == null) "--.-" else String.format(Locale.getDefault(), "%.1f", value)

/** Always signed, e.g. "+3.5 dB". */
fun formatGain(gainDb: Double): String = String.format(Locale.getDefault(), "%+.1f dB", gainDb)

fun formatDate(epochMillis: Long): String = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(epochMillis))

fun formatTime(epochMillis: Long): String = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(epochMillis))

@StringRes
fun inputPathName(path: InputPath): Int = when (path) {
    InputPath.UNPROCESSED -> R.string.source_unprocessed
    InputPath.VOICE_RECOGNITION -> R.string.source_voice_recognition
}

fun formatDuration(millis: Long): String {
    val seconds = millis / 1000
    return String.format(Locale.getDefault(), "%02d:%02d", seconds / 60, seconds % 60)
}
