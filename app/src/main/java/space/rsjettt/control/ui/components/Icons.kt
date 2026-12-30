package space.rsjettt.control.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Ikon garis tipis buatan sendiri, tanpa library ikon tambahan. */
object SpaceIcons {
    val Dashboard = icon("dashboard", "M4 4h6v8H4z M14 4h6v4h-6z M14 12h6v8h-6z M4 16h6v4H4z")
    val Game = icon("game", "M7 8h10a5 5 0 0 1 5 5v1a3 3 0 0 1-5.500 1.700L15.500 14h-7l-1 1.700A3 3 0 0 1 2 14v-1a5 5 0 0 1 5-5z M7 10v3 M5.500 11.500h3 M16 11h.01 M18 13h.01")
    val Control = icon("control", "M4 7h9 M17 7h3 M13 5h4v4h-4z M4 17h3 M11 17h9 M7 15h4v4H7z")
    val Performance = icon("performance", "M3 13h4l3-8 4 14 3-6h4")
    val Settings = icon("settings", "M12 2l8.5 5v10L12 22l-8.5-5V7z M9 12l3-3 3 3-3 3z")
    val Graphics = icon("graphics", "M12 3l9 5-9 5-9-5z M3 12l9 5 9-5 M3 16l9 5 9-5")
    val Battery = icon("battery", "M3 8h15v8H3z M21 10v4 M6 11v2 M9 11v2")
    val Memory = icon("memory", "M7 7h10v10H7z M10 10h4v4h-4z M10 3v4 M14 3v4 M10 17v4 M14 17v4 M3 10h4 M3 14h4 M17 10h4 M17 14h4")
    val Storage = icon("storage", "M4 5h16v6H4z M4 13h16v6H4z M7 8h2 M7 16h2")
    val Temperature = icon("temperature", "M10 14V5a2 2 0 0 1 4 0v9a4 4 0 1 1-4 0z M12 9v8")
    val Network = icon("network", "M3 9a13 13 0 0 1 18 0 M6 13a8.5 8.5 0 0 1 12 0 M9 17a4 4 0 0 1 6 0 M12 20h.01")

    private fun icon(name: String, path: String) = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).addPath(
        pathData = addPathNodes(path),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.7f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ).build()
}
