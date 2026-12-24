package com.ahmedabad.noisemeter

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ahmedabad.noisemeter.calibration.CalibrationPointScreen
import com.ahmedabad.noisemeter.calibration.CalibrationScreen
import com.ahmedabad.noisemeter.calibration.CalibrationViewModel
import com.ahmedabad.noisemeter.guidance.GuidanceScreen
import com.ahmedabad.noisemeter.storage.deviceDetails
import com.ahmedabad.noisemeter.measurement.Phase
import com.ahmedabad.noisemeter.more.PrivacyScreen
import com.ahmedabad.noisemeter.more.LicencesScreen
import com.ahmedabad.noisemeter.more.AboutScreen
import com.ahmedabad.noisemeter.more.ThisPhoneScreen
import com.ahmedabad.noisemeter.more.MethodsAndLimitsScreen
import com.ahmedabad.noisemeter.more.SettingsScreen
import com.ahmedabad.noisemeter.more.MoreScreen
import com.ahmedabad.noisemeter.measurement.MeasurementScreen
import com.ahmedabad.noisemeter.measurement.MeasurementViewModel
import com.ahmedabad.noisemeter.measurement.NewMeasurementScreen
import com.ahmedabad.noisemeter.results.ResultDetails
import com.ahmedabad.noisemeter.results.ResultScreen
import com.ahmedabad.noisemeter.settings.AppSettings
import com.ahmedabad.noisemeter.storage.SavedScreen
import com.ahmedabad.noisemeter.storage.SavedViewModel
import com.ahmedabad.noisemeter.ui.AppIcons
import com.ahmedabad.noisemeter.ui.Navigator
import com.ahmedabad.noisemeter.ui.Route
import com.ahmedabad.noisemeter.ui.Tab
import com.ahmedabad.noisemeter.ui.rememberNavigator
import com.ahmedabad.noisemeter.ui.theme.appColors

/** The bottom bar and the page of the selected tab. */
@Composable
fun AppRoot(measurement: MeasurementViewModel, calibration: CalibrationViewModel, saved: SavedViewModel) {
    val navigator = rememberNavigator()
    BackHandler(enabled = navigator.canGoBack) { navigator.back() }
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = appColors.background,
        bottomBar = { BottomBar(navigator) },
    ) { innerPadding ->
        val modifier = Modifier
            .padding(innerPadding)
            .consumeWindowInsets(innerPadding)
            .imePadding()
        Destination(navigator, measurement, calibration, saved, modifier)
    }
}

@Composable
private fun BottomBar(navigator: Navigator) {
    Column {
        HorizontalDivider(thickness = 1.dp, color = appColors.divider)
        NavigationBar(containerColor = appColors.surface, tonalElevation = 0.dp) {
            for (tab in Tab.entries) {
                NavigationBarItem(
                    selected = tab == navigator.tab,
                    onClick = { navigator.select(tab) },
                    icon = { Icon(tab.icon, contentDescription = null) },
                    label = { Text(stringResource(tab.label), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = appColors.primary,
                        selectedTextColor = appColors.primary,
                        indicatorColor = appColors.primaryTint,
                        unselectedIconColor = appColors.secondaryText,
                        unselectedTextColor = appColors.secondaryText,
                    ),
                )
            }
        }
    }
}

private val Tab.icon: ImageVector
    get() = when (this) {
        Tab.MEASURE -> AppIcons.Measure
        Tab.SAVED -> Icons.AutoMirrored.Filled.List
        Tab.CALIBRATE -> AppIcons.Calibrate
        Tab.MORE -> Icons.Filled.Menu
    }

@Composable
private fun Destination(
    navigator: Navigator,
    measurement: MeasurementViewModel,
    calibration: CalibrationViewModel,
    saved: SavedViewModel,
    modifier: Modifier,
) {
    val calibrationState by calibration.state.collectAsState()
    val measurementState by measurement.state.collectAsState()
    val context = LocalContext.current
    val settings by AppSettings.get(context).state.collectAsState()
    val back = navigator::back
    when (val route = navigator.current) {
        Route.Measure -> MeasurementScreen(
            viewModel = measurement,
            calibration = calibrationState.bySource[measurementState.inputPath],
            keepScreenOn = settings.keepScreenOn,
            onCalibrate = { navigator.select(Tab.CALIBRATE) },
            onNewMeasurement = { navigator.push(Route.NewMeasurement) },
            onResult = { navigator.push(Route.Result(null)) },
            modifier = modifier,
        )
        Route.NewMeasurement -> NewMeasurementScreen(
            viewModel = measurement,
            calibration = calibrationState.bySource[measurementState.inputPath],
            fieldCheck = settings.fieldCheck,
            onStarted = back,
            onBack = back,
            modifier = modifier,
        )
        is Route.Result -> ResultRoute(route, measurement, saved, back, modifier)
        Route.Saved -> SavedScreen(viewModel = saved, onOpen = { navigator.push(Route.Result(it)) }, modifier = modifier)
        Route.Calibrate -> CalibrationScreen(
            viewModel = calibration,
            onRecalibrate = { navigator.push(Route.CalibrationPoint) },
            modifier = modifier,
        )
        Route.CalibrationPoint -> CalibrationPointScreen(
            viewModel = calibration,
            onSaved = {
                // Results on screen were made with the previous gain.
                measurement.clear()
                back()
            },
            onBack = back,
            modifier = modifier,
        )
        Route.More -> MoreScreen(onOpen = navigator::push, modifier = modifier)
        Route.Settings -> SettingsScreen(
            settings = settings,
            available = calibrationState.available,
            measuring = measurementState.phase == Phase.RUNNING || measurementState.phase == Phase.PAUSED,
            onChange = AppSettings.get(context)::update,
            onBack = back,
            modifier = modifier,
        )
        Route.HowToMeasure -> GuidanceScreen(onBack = back, modifier = modifier)
        Route.MethodsAndLimits -> MethodsAndLimitsScreen(onBack = back, modifier = modifier)
        Route.ThisPhone -> ThisPhoneScreen(
            device = remember { deviceDetails(context) },
            inputPath = measurementState.inputPath,
            available = calibrationState.available,
            calibration = calibrationState.bySource[measurementState.inputPath],
            onBack = back,
            modifier = modifier,
        )
        Route.About -> AboutScreen(onOpenLicences = { navigator.push(Route.Licences) }, onBack = back, modifier = modifier)
        Route.Licences -> LicencesScreen(onBack = back, modifier = modifier)
        Route.Privacy -> PrivacyScreen(onBack = back, modifier = modifier)
    }
}

@Composable
private fun ResultRoute(
    route: Route.Result,
    measurement: MeasurementViewModel,
    saved: SavedViewModel,
    onBack: () -> Unit,
    modifier: Modifier,
) {
    val folder = route.folder
    if (folder == null) {
        val state by measurement.state.collectAsState()
        val record = state.record
        ResultScreen(
            details = remember(record, state.saved) { record?.let { ResultDetails.of(it, state.saved) } },
            emptyText = stringResource(R.string.result_gone),
            onSelectArea = measurement::selectArea,
            savingText = state.message?.takeIf { state.saved == null }?.let { stringResource(it) },
            onBack = onBack,
            modifier = modifier,
        )
    } else {
        val state by saved.state.collectAsState()
        LaunchedEffect(folder) { saved.open(folder) }
        val details = state.openedDetails?.takeIf { state.opened == folder }
        ResultScreen(
            details = remember(details) { details?.let(ResultDetails::of) },
            emptyText = stringResource(if (state.loading) R.string.loading else R.string.result_unreadable),
            onSelectArea = null,
            savingText = null,
            onBack = onBack,
            modifier = modifier,
        )
    }
}
