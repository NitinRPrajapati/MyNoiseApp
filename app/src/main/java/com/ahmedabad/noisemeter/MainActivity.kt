package com.ahmedabad.noisemeter

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.ahmedabad.noisemeter.calibration.CalibrationViewModel
import com.ahmedabad.noisemeter.measurement.MeasurementViewModel
import com.ahmedabad.noisemeter.settings.AppSettings
import com.ahmedabad.noisemeter.storage.SavedViewModel
import com.ahmedabad.noisemeter.ui.theme.MyNoiseAppTheme

class MainActivity : ComponentActivity() {
    private val measurement: MeasurementViewModel by viewModels()
    private val calibration: CalibrationViewModel by viewModels()
    private val saved: SavedViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by AppSettings.get(this).state.collectAsState()
            MyNoiseAppTheme(settings.theme) {
                AppRoot(measurement, calibration, saved)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        measurement.onAppShown()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            measurement.onAppHidden()
            calibration.onAppHidden()
        }
    }
}
