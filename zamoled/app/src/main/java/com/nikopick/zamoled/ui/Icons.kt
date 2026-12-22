package com.nikopick.zamoled.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** The trio's own icon set: 24 px grid, 2 px round stroke. The same drawings as Purrcast and Maps and Cats. */
object Ic {
    val explore = icon("M4.5 4.5h6v8h-6zM13.5 4.5h6v5h-6zM13.5 12.5h6v7h-6zM4.5 15.5h6v4h-6z")
    val categories = icon("M4 7h16M4 12h16M4 17h10")
    private const val HEART = "M12 20s-7.5-4.6-7.5-10A4.2 4.2 0 0 1 12 7.3 4.2 4.2 0 0 1 19.5 10c0 5.4-7.5 10-7.5 10z"
    val heart = icon(HEART)
    val heartFull = icon(HEART, filled = true)
    val shuffle = icon("M4 7h3.5c4.5 0 5 10 9.5 10H20M4 17h3.5c1.8 0 2.9-1.5 3.8-3.4M13.5 9.5C14.3 8 15.3 7 17 7h3M17.5 4.5L20 7l-2.5 2.5M17.5 14.5L20 17l-2.5 2.5")
    val back = icon("M14.5 5.5L8 12l6.5 6.5")
    val next = icon("M9.5 5.5L16 12l-6.5 6.5")
    val tune = icon("M4 7h9M18 7h2M4 17h2M11 17h9M15.5 4.500v5M8.5 14.5v5")
    val save = icon("M12 4v11M7.5 10.5L12 15l4.5-4.5M5 19.5h14")
    val search = icon("M10.5 4.5a6 6 0 1 0 0 12a6 6 0 0 0 0-12M15 15l5 5")
    val close = icon("M6 6l12 12M18 6L6 18")
    val check = icon("M5 12.5l4.5 4.5L19 7.5")
    val share = icon("M12 15V4M7.5 8.5L12 4l4.5 4.5M5 13v6.5h14V13")
    val star = icon("M12 3.8l2.5 5.2 5.7.8-4.1 4 1 5.7-5.1-2.7-5.1 2.7 1-5.7-4.1-4 5.7-.8z")

    private fun icon(d: String, filled: Boolean = false): ImageVector =
        ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .addPath(
                pathData = addPathNodes(d),
                fill = if (filled) SolidColor(Color.Black) else null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
            .build()
}
