package ru.kurs.courier.core.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Линейные иконки из дизайна: сетка 24×24, обводка без заливки, цвет задаёт tint. */
object KursIcons {
    val Route = lineIcon("Route", circle(6f, 18f, 2.2f), circle(18f, 6f, 2.2f), "M8.2 18H15a3 3 0 0 0 0-6H9a3 3 0 0 1 0-6h6.8")
    val Box = lineIcon("Box", "M4 7.5L12 4l8 3.5v9L12 20l-8-3.5z", "M4 7.5L12 11l8-3.5M12 11v9")
    val Clock = lineIcon("Clock", circle(12f, 12f, 8f), "M12 7.5V12l3 2")
    val ArrowRight = lineIcon("ArrowRight", "M4 12h15M13 6l6 6-6 6")
    val ArrowLeft = lineIcon("ArrowLeft", "M20 12H5M11 6l-6 6 6 6")
    val Plus = lineIcon("Plus", "M12 5v14M5 12h14")
    val Minus = lineIcon("Minus", "M5 12h14")
    val Locate = lineIcon("Locate", circle(12f, 12f, 3.5f), "M12 2v4M12 18v4M2 12h4M18 12h4")
    val Phone = lineIcon("Phone", "M6 3h4l1.5 5-2.5 1.5a11 11 0 0 0 5.5 5.5L16 12.5l5 1.5v4a2 2 0 0 1-2 2A16 16 0 0 1 4 5a2 2 0 0 1 2-2z")
    val Drag = lineIcon("Drag", "M9 6h.01M15 6h.01M9 12h.01M15 12h.01M9 18h.01M15 18h.01", strokeWidth = 2.8f, cap = StrokeCap.Round)
    val Check = lineIcon("Check", "M5 12.5L10 17L19 7")
    val CheckBold = lineIcon("CheckBold", "M5 12.5L10 17L19 7", strokeWidth = 2.6f)
    val Alert = lineIcon("Alert", "M12 4L21 20H3z", "M12 10v4M12 17v.01")
    val Navigate = lineIcon("Navigate", "M4 11L20 4l-7 16-2-7z")
    val Edit = lineIcon("Edit", "M4 20h4L19 9l-4-4L4 16z")
    val Reset = lineIcon("Reset", "M4 12a8 8 0 1 0 2.4-5.7M4 4v5h5")
    val Bolt = lineIcon("Bolt", "M13 3L5 13h6l-1 8 8-10h-6z")
}

/** Окружность в синтаксисе SVG-пути. */
private fun circle(cx: Float, cy: Float, r: Float): String =
    "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0"

/** Иконка из SVG-путей с обводкой. */
private fun lineIcon(
    name: String,
    vararg paths: String,
    strokeWidth: Float = 1.6f,
    cap: StrokeCap = StrokeCap.Square,
): ImageVector = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
    paths.forEach { path ->
        addPath(
            pathData = PathParser().parsePathString(path).toNodes(),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = strokeWidth,
            strokeLineCap = cap,
            strokeLineJoin = StrokeJoin.Miter,
        )
    }
}.build()
