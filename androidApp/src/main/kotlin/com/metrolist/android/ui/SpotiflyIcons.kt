package com.metrolist.android.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

internal object SpotiflyIcons {
    private const val house = "M3 21V8.4Q3 7.8 3.6 7.45L11.3 3Q12 2.6 12.7 3L20.4 7.45Q21 7.8 21 8.4V21H14.5V14H9.5V21Z"
    private const val books = "M3 3V21M9 3V21M15 3L21 6.5V21H15Z"
    private const val lens = "M18 10.5A7.9 7.9 0 1 1 2.2 10.5A7.9 7.9 0 1 1 18 10.5ZM15.9 15.9L21.4 21.4"
    private const val clock = "M21.5 12A9.5 9.5 0 1 1 2.5 12A9.5 9.5 0 1 1 21.5 12Z"
    val home = icon("Home", house)
    val homeActive = icon("HomeSelected", house, filled = true)
    val library = icon("Library", books)
    val libraryActive = icon("LibrarySelected", books, filled = true)
    val search = icon("Search", lens)
    val searchActive = icon("SearchSelected", lens, width = 3f)
    val history = icon("History", clock + "M12 6V12H16.5")
    val historyActive = icon("HistorySelected", clock + "M11 5.8H13V11H17V13H11Z", width = 0f, filled = true)
    val add = icon("Add", "M3 12H21M12 3V21")

    private fun icon(name: String, path: String, width: Float = 1.8f, filled: Boolean = false): ImageVector {
        val ink = SolidColor(Color.White)
        return ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = PathParser().parsePathString(path).toNodes(),
                pathFillType = PathFillType.EvenOdd,
                fill = if (filled) ink else null,
                stroke = if (width > 0f) ink else null,
                strokeLineWidth = width,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
    }
}
