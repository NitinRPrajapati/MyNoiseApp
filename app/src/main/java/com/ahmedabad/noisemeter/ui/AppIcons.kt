package com.ahmedabad.noisemeter.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Simple icons the core icon set lacks, drawn on a 24 x 24 grid. */
object AppIcons {
    /** Level bars of different heights. */
    val Measure: ImageVector by lazy {
        icon("Measure") {
            bar(3f, 13f, 4f)
            bar(8f, 7f, 4f)
            bar(13f, 3f, 4f)
            bar(18f, 10f, 3f)
        }
    }

    /** Two sliders, for adjusting a correction. */
    val Calibrate: ImageVector by lazy {
        icon("Calibrate") {
            rect(3f, 6f, 18f, 2f)
            rect(13f, 3f, 3f, 8f)
            rect(3f, 16f, 18f, 2f)
            rect(7f, 13f, 3f, 8f)
        }
    }

    private class Shapes(val builder: androidx.compose.ui.graphics.vector.PathBuilder) {
        fun rect(x: Float, y: Float, w: Float, h: Float) = with(builder) {
            moveTo(x, y)
            horizontalLineToRelative(w)
            verticalLineToRelative(h)
            horizontalLineToRelative(-w)
            close()
        }

        /** A bar from [top] down to the baseline at 21. */
        fun bar(x: Float, top: Float, w: Float) = rect(x, top, w, 21f - top)
    }

    private fun icon(name: String, shapes: Shapes.() -> Unit) =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
            .path(fill = SolidColor(Color.Black)) { Shapes(this).shapes() }
            .build()
}
