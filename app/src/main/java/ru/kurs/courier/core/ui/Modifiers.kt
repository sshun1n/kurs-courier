package ru.kurs.courier.core.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Тонкая линия по нижнему краю элемента. */
fun Modifier.bottomLine(color: Color, width: Dp = 1.dp): Modifier = drawBehind {
    val y = size.height - width.toPx() / 2
    drawLine(color, Offset(0f, y), Offset(size.width, y), width.toPx())
}

/** Тонкая линия по верхнему краю элемента. */
fun Modifier.topLine(color: Color, width: Dp = 1.dp): Modifier = drawBehind {
    val y = width.toPx() / 2
    drawLine(color, Offset(0f, y), Offset(size.width, y), width.toPx())
}

/** Тонкая линия по левому краю элемента: разделитель ячеек в строке. */
fun Modifier.startLine(color: Color, width: Dp = 1.dp): Modifier = drawBehind {
    val x = width.toPx() / 2
    drawLine(color, Offset(x, 0f), Offset(x, size.height), width.toPx())
}

/** Крестики «+» на верхних углах, как на сетке из дизайна. */
fun Modifier.crosshairCorners(color: Color, arm: Dp = 4.5.dp): Modifier = drawBehind {
    crosshair(Offset(0f, 0f), arm.toPx(), color)
    crosshair(Offset(size.width, 0f), arm.toPx(), color)
}

private fun DrawScope.crosshair(center: Offset, arm: Float, color: Color) {
    val stroke = 1.dp.toPx()
    drawLine(color, Offset(center.x - arm, center.y), Offset(center.x + arm, center.y), stroke)
    drawLine(color, Offset(center.x, center.y - arm), Offset(center.x, center.y + arm), stroke)
}
