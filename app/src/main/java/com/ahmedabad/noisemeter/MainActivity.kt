package com.ahmedabad.noisemeter

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.ahmedabad.noisemeter.calibration.CalibrationScreen
import com.ahmedabad.noisemeter.calibration.CalibrationViewModel
import com.ahmedabad.noisemeter.guidance.GuidanceScreen
import com.ahmedabad.noisemeter.measurement.MeasurementScreen
import com.ahmedabad.noisemeter.measurement.MeasurementViewModel
import com.ahmedabad.noisemeter.storage.SavedScreen
import com.ahmedabad.noisemeter.storage.SavedViewModel
import com.ahmedabad.noisemeter.ui.theme.MyNoiseAppTheme

private enum class Screen { MEASURE, CALIBRATE, SAVED, GUIDANCE }

class MainActivity : ComponentActivity() {
    private val measurement: MeasurementViewModel by viewModels()
    private val calibration: CalibrationViewModel by viewModels()
    private val saved: SavedViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyNoiseAppTheme {
                var screen by rememberSaveable { mutableStateOf(Screen.MEASURE) }
                val calibrationState by calibration.state.collectAsState()
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    val modifier = Modifier
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding)
                        .imePadding()
                    when (screen) {
                        Screen.CALIBRATE -> CalibrationScreen(
                            viewModel = calibration,
                            onSaved = {
                                // Results on screen were made with the previous gain.
                                measurement.clear()
                                screen = Screen.MEASURE
                            },
                            onClose = { screen = Screen.MEASURE },
                            modifier = modifier,
                        )
                        Screen.SAVED -> SavedScreen(
                            viewModel = saved,
                            onClose = { screen = Screen.MEASURE },
                            modifier = modifier,
                        )
                        Screen.GUIDANCE -> GuidanceScreen(onClose = { screen = Screen.MEASURE }, modifier = modifier)
                        Screen.MEASURE -> MeasurementScreen(
                            viewModel = measurement,
                            calibration = calibrationState.saved,
                            onCalibrate = { screen = Screen.CALIBRATE },
                            onOpenSaved = { screen = Screen.SAVED },
                            onOpenGuidance = { screen = Screen.GUIDANCE },
                            modifier = modifier,
                        )
                    }
                }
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
