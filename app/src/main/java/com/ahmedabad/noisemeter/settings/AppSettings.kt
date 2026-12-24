package com.ahmedabad.noisemeter.settings

import android.content.Context
import androidx.core.content.edit
import com.ahmedabad.noisemeter.acoustics.SamplingMode
import com.ahmedabad.noisemeter.assessment.AreaType
import com.ahmedabad.noisemeter.measurement.InputPath
import com.ahmedabad.noisemeter.storage.ExportOptions
import com.ahmedabad.noisemeter.storage.TimestampFormat
import com.ahmedabad.noisemeter.ui.theme.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * The user's choices. The defaults reproduce the app's behaviour before these settings existed.
 *
 * @property area the area preselected for the next measurement; null until one is chosen.
 * @property inputPath the chosen microphone source; null means the best one this phone offers.
 */
data class Settings(
    val theme: ThemeMode = ThemeMode.LIGHT,
    val mode: SamplingMode = SamplingMode.FAST,
    val area: AreaType? = null,
    val fieldCheck: Boolean = true,
    val keepScreenOn: Boolean = true,
    val inputPath: InputPath? = null,
    val export: ExportOptions = ExportOptions(),
)

/** One instance per process, in the "settings" preferences file, which already held the area and height. */
class AppSettings private constructor(context: Context) {
    private val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(read())
    val state: StateFlow<Settings> = _state.asStateFlow()

    private fun read(): Settings {
        val defaults = Settings()
        return Settings(
            theme = enumOr(THEME, defaults.theme),
            mode = enumOr(MODE, defaults.mode),
            area = preferences.getString(AREA, null)?.let { saved -> AreaType.entries.find { it.name == saved } },
            fieldCheck = preferences.getBoolean(FIELD_CHECK, defaults.fieldCheck),
            keepScreenOn = preferences.getBoolean(KEEP_SCREEN_ON, defaults.keepScreenOn),
            inputPath = preferences.getString(INPUT_PATH, null)?.let { saved -> InputPath.entries.find { it.name == saved } },
            export = ExportOptions(
                timestamps = enumOr(TIMESTAMPS, defaults.export.timestamps),
                tagHighSpeed = preferences.getBoolean(TAG_HIGH_SPEED, defaults.export.tagHighSpeed),
                deviceDetails = preferences.getBoolean(DEVICE_DETAILS, defaults.export.deviceDetails),
            ),
        )
    }

    private inline fun <reified E : Enum<E>> enumOr(key: String, default: E): E =
        preferences.getString(key, null)?.let { saved -> enumValues<E>().find { it.name == saved } } ?: default

    fun update(change: (Settings) -> Settings) {
        _state.update(change)
        val now = _state.value
        preferences.edit {
            putString(THEME, now.theme.name)
            putString(MODE, now.mode.name)
            if (now.area == null) remove(AREA) else putString(AREA, now.area.name)
            putBoolean(FIELD_CHECK, now.fieldCheck)
            putBoolean(KEEP_SCREEN_ON, now.keepScreenOn)
            if (now.inputPath == null) remove(INPUT_PATH) else putString(INPUT_PATH, now.inputPath.name)
            putString(TIMESTAMPS, now.export.timestamps.name)
            putBoolean(TAG_HIGH_SPEED, now.export.tagHighSpeed)
            putBoolean(DEVICE_DETAILS, now.export.deviceDetails)
        }
    }

    /** Phone height as typed; kept under the key the app has always used. */
    var heightText: String?
        get() = preferences.getString(HEIGHT, null)
        set(value) = preferences.edit { putString(HEIGHT, value) }

    companion object {
        private const val THEME = "theme"
        private const val MODE = "sampling_mode"
        private const val AREA = "area"
        private const val HEIGHT = "height_m"
        private const val FIELD_CHECK = "field_check"
        private const val KEEP_SCREEN_ON = "keep_screen_on"
        private const val INPUT_PATH = "input_path"
        private const val TIMESTAMPS = "timestamps"
        private const val TAG_HIGH_SPEED = "tag_high_speed"
        private const val DEVICE_DETAILS = "device_details"

        @Volatile
        private var instance: AppSettings? = null

        fun get(context: Context): AppSettings =
            instance ?: synchronized(this) { instance ?: AppSettings(context.applicationContext).also { instance = it } }
    }
}
