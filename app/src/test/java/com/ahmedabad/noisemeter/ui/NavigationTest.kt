package com.ahmedabad.noisemeter.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NavigationTest {
    private fun roundTrip(route: Route) = Route.decode(Route.encode(route))

    @Test
    fun plotRoutes_surviveSaving() {
        for (kind in PlotKind.entries) {
            val routes = listOf(
                Route.Plot(kind, fromResult = false, folder = null),
                Route.Plot(kind, fromResult = true, folder = null),
                Route.Plot(kind, fromResult = true, folder = "noise_2026-12-24_09-39-10"),
            )
            for (route in routes) assertEquals(route, roundTrip(route))
        }
    }

    @Test
    fun otherRoutes_stillSurviveSaving() {
        assertEquals(Route.Result("noise_2026-12-24_09-39-10"), roundTrip(Route.Result("noise_2026-12-24_09-39-10")))
        assertEquals(Route.Result(null), roundTrip(Route.Result(null)))
        assertEquals(Route.MethodsAndLimits, roundTrip(Route.MethodsAndLimits))
    }

    @Test
    fun unknownPlot_isIgnored() {
        assertNull(Route.decode("Plot:RADAR:false:"))
        assertNull(Route.decode("Plot:MAP"))
    }
}
