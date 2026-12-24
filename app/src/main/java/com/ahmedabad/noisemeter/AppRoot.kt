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
import com.ahmedabad.noisemeter.more.LicenceTextScreen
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
import com.ahmedabad.noisemeter.results.plotInput
import com.ahmedabad.noisemeter.charts.PlotInput
import com.ahmedabad.noisemeter.charts.PlotScreen
import com.ahmedabad.noisemeter.assessment.LimitPeriod
import com.ahmedabad.noisemeter.location.NoiseMap
import com.ahmedabad.noisemeter.measurement.BANDS
import com.ahmedabad.noisemeter.ui.PlotKind
import com.ahmedabad.noisemeter.ui.formatDate
import com.ahmedabad.noisemeter.ui.formatDuration
import com.ahmedabad.noisemeter.ui.formatTime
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
            onOpenPlot = { navigator.push(Route.Plot(it, fromResult = false, folder = null)) },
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
        is Route.Result -> ResultRoute(
            route,
            measurement,
            saved,
            onOpenPlot = { navigator.push(Route.Plot(it, fromResult = true, folder = route.folder)) },
            onBack = back,
            modifier = modifier,
        )
        is Route.Plot -> if (route.fromResult) {
            ResultPlotRoute(route, measurement, saved, back, modifier)
        } else {
            MeasurePlotRoute(route.kind, measurement, back, modifier)
        }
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
        Route.About -> AboutScreen(
            onOpenLicences = { navigator.push(Route.Licences) },
            onOpenAppLicence = { navigator.push(Route.AppLicence) },
            onBack = back,
            modifier = modifier,
        )
        Route.Licences -> LicencesScreen(onOpenMapLibreNative = { navigator.push(Route.MapLibreNativeLicences) }, onBack = back, modifier = modifier)
        Route.AppLicence -> LicenceTextScreen(R.string.app_licence_title, R.raw.app_licence, onBack = back, modifier = modifier)
        Route.MapLibreNativeLicences ->
            LicenceTextScreen(R.string.maplibre_native_title, R.raw.maplibre_native_licences, onBack = back, modifier = modifier)
        Route.Privacy -> PrivacyScreen(onBack = back, modifier = modifier)
    }
}

/** A measurement for the Result page: one saved in [folder], or with a null folder the one just finished. */
private class LoadedResult(val details: ResultDetails?, val emptyText: String, val live: Boolean)

@Composable
private fun loadResult(folder: String?, measurement: MeasurementViewModel, saved: SavedViewModel): LoadedResult {
    if (folder == null) {
        val state by measurement.state.collectAsState()
        val record = state.record
        val details = remember(record, state.saved, state.chart) { record?.let { ResultDetails.of(it, state.saved, state.chart) } }
        return LoadedResult(details, stringResource(R.string.result_gone), live = true)
    }
    val state by saved.state.collectAsState()
    LaunchedEffect(folder) { saved.open(folder) }
    val opened = state.openedDetails?.takeIf { state.opened == folder }
    val details = remember(opened) { opened?.let(ResultDetails::of) }
    return LoadedResult(details, stringResource(if (state.loading) R.string.loading else R.string.result_unreadable), live = false)
}

@Composable
private fun ResultRoute(
    route: Route.Result,
    measurement: MeasurementViewModel,
    saved: SavedViewModel,
    onOpenPlot: (PlotKind) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier,
) {
    val loaded = loadResult(route.folder, measurement, saved)
    val state by measurement.state.collectAsState()
    ResultScreen(
        details = loaded.details,
        emptyText = loaded.emptyText,
        onSelectArea = if (loaded.live) measurement::selectArea else null,
        savingText = if (loaded.live) state.message?.takeIf { state.saved == null }?.let { stringResource(it) } else null,
        onBack = onBack,
        modifier = modifier,
        onOpenPlot = onOpenPlot,
    )
}

/** A plot of the Result page's measurement, with its date, start and duration. */
@Composable
private fun ResultPlotRoute(route: Route.Plot, measurement: MeasurementViewModel, saved: SavedViewModel, onBack: () -> Unit, modifier: Modifier) {
    val loaded = loadResult(route.folder, measurement, saved)
    val details = loaded.details
    if (details == null) {
        PlotScreen(route.kind, null, PlotInput(null, emptyList(), null, null, loaded.emptyText) {}, onBack, modifier)
        return
    }
    val subtitle = listOfNotNull(
        details.startedMillis?.let { formatDate(it) + " " + formatTime(it) },
        details.durationMillis?.let { formatDuration(it) },
    ).joinToString(" · ").ifEmpty { null }
    PlotScreen(route.kind, subtitle, details.plotInput(interactive = true), onBack, modifier)
}

/**
 * A plot of the measurement on Measure: the last 30 s and the phone's position while it runs, the whole
 * measurement after Stop. It updates as the measurement does.
 */
@Composable
private fun MeasurePlotRoute(kind: PlotKind, measurement: MeasurementViewModel, onBack: () -> Unit, modifier: Modifier) {
    val state by measurement.state.collectAsState()
    val location by measurement.location.collectAsState()
    val active = state.phase == Phase.RUNNING || state.phase == Phase.PAUSED
    val record = state.record.takeIf { state.phase == Phase.FINISHED }
    val input = PlotInput(
        chart = state.chart.takeIf { active || record != null },
        bands = record?.bands ?: BANDS,
        limitDb = state.area?.limitDb(record?.period ?: LimitPeriod.at(System.currentTimeMillis())),
        laeqDb = record?.results?.laeq ?: state.reading?.laeqDb?.takeIf { active },
        emptyText = null,
        map = { NoiseMap(location, state.track, it) },
    )
    val subtitle = when {
        active -> stringResource(if (kind == PlotKind.MAP) R.string.plot_live_map else R.string.plot_live)
        record != null -> stringResource(R.string.plot_last_measurement)
        else -> null
    }
    PlotScreen(kind, subtitle, input, onBack, modifier)
}
