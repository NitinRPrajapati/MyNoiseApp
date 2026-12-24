package com.ahmedabad.noisemeter.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.ahmedabad.noisemeter.R

/** The four destinations of the bottom bar. */
enum class Tab(@param:StringRes val label: Int) {
    MEASURE(R.string.nav_measure),
    SAVED(R.string.nav_saved),
    CALIBRATE(R.string.nav_calibrate),
    MORE(R.string.nav_more),
}

/** The four plots, each opened in its own page. */
enum class PlotKind(@param:StringRes val label: Int) {
    MAP(R.string.tab_map),
    TIME(R.string.tab_time),
    SPECTRUM(R.string.tab_spectrum),
    SPECTROGRAM(R.string.tab_spectrogram),
}

/** A page. Each tab's first page is its root; the others are inner pages with a back arrow. */
sealed interface Route {
    data object Measure : Route
    data object NewMeasurement : Route

    /** @property folder a saved measurement's folder, or null for the one just finished. */
    data class Result(val folder: String?) : Route

    /**
     * One plot on a page of its own. With [fromResult] false it follows the measurement on Measure, live
     * while it runs; otherwise it shows the Result page's measurement: a saved [folder], or with a null
     * folder the one just finished.
     */
    data class Plot(val kind: PlotKind, val fromResult: Boolean, val folder: String?) : Route
    data object Saved : Route
    data object Calibrate : Route
    data object CalibrationPoint : Route
    data object More : Route
    data object Settings : Route
    data object HowToMeasure : Route
    data object MethodsAndLimits : Route
    data object ThisPhone : Route
    data object About : Route
    data object Licences : Route
    data object AppLicence : Route
    data object MapLibreNativeLicences : Route
    data object Privacy : Route

    companion object {
        private val SIMPLE = listOf(
            Measure, NewMeasurement, Saved, Calibrate, CalibrationPoint, More, Settings, HowToMeasure,
            MethodsAndLimits, ThisPhone, About, Licences,
            AppLicence, MapLibreNativeLicences, Privacy,
        )

        fun root(tab: Tab): Route = when (tab) {
            Tab.MEASURE -> Measure
            Tab.SAVED -> Saved
            Tab.CALIBRATE -> Calibrate
            Tab.MORE -> More
        }

        internal fun encode(route: Route): String = when (route) {
            is Result -> RESULT + (route.folder ?: "")
            is Plot -> PLOT + route.kind.name + ":" + route.fromResult + ":" + (route.folder ?: "")
            else -> route.toString()
        }

        internal fun decode(text: String): Route? = when {
            text.startsWith(RESULT) -> Result(text.removePrefix(RESULT).ifEmpty { null })
            text.startsWith(PLOT) -> text.removePrefix(PLOT).split(":", limit = 3).takeIf { it.size == 3 }?.let { (kind, fromResult, folder) ->
                PlotKind.entries.find { it.name == kind }?.let { Plot(it, fromResult.toBoolean(), folder.ifEmpty { null }) }
            }
            else -> SIMPLE.find { it.toString() == text }
        }

        private const val RESULT = "Result:"
        private const val PLOT = "Plot:"
    }
}

/** One back stack per tab, so switching tabs keeps each tab where it was. Survives rotation and process death. */
@Stable
class Navigator internal constructor(initialTab: Tab, stacks: Map<Tab, List<Route>>) {
    var tab by mutableStateOf(initialTab)
        private set
    private val stacks = mutableStateMapOf<Tab, List<Route>>().apply { putAll(stacks) }

    private fun stack(tab: Tab) = stacks[tab] ?: listOf(Route.root(tab))

    val current: Route get() = stack(tab).last()

    val canGoBack: Boolean get() = stack(tab).size > 1 || tab != Tab.MEASURE

    /** Selecting the tab already shown returns it to its root page. */
    fun select(target: Tab) {
        if (target == tab) stacks[target] = listOf(Route.root(target))
        tab = target
    }

    fun push(route: Route) {
        stacks[tab] = stack(tab) + route
    }

    /** Replaces the current page, so that back skips it. */
    fun replace(route: Route) {
        stacks[tab] = stack(tab).dropLast(1) + route
    }

    /** Inner pages go back within their tab; the root of another tab goes back to Measure. */
    fun back() {
        val stack = stack(tab)
        if (stack.size > 1) stacks[tab] = stack.dropLast(1) else tab = Tab.MEASURE
    }

    /** Shows [route] on top of [target]'s root page. */
    fun open(target: Tab, route: Route) {
        stacks[target] = listOf(Route.root(target), route).distinct()
        tab = target
    }

    internal fun save(): List<String> =
        listOf(tab.name) + Tab.entries.map { t -> t.name + "=" + stack(t).joinToString("|") { Route.encode(it) } }

    companion object {
        internal val Saver = Saver<Navigator, List<String>>(
            save = { it.save() },
            restore = { saved ->
                val tab = Tab.entries.find { it.name == saved.first() } ?: Tab.MEASURE
                val stacks = saved.drop(1).mapNotNull { line ->
                    val t = Tab.entries.find { it.name == line.substringBefore('=') } ?: return@mapNotNull null
                    val routes = line.substringAfter('=').split('|').mapNotNull(Route::decode)
                    if (routes.isEmpty()) null else t to routes
                }.toMap()
                Navigator(tab, stacks)
            },
        )
    }
}

@Composable
fun rememberNavigator(): Navigator =
    rememberSaveable(saver = Navigator.Saver) { Navigator(Tab.MEASURE, emptyMap()) }
