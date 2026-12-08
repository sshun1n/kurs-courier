package ru.kurs.courier.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import ru.kurs.courier.core.ui.icons.KursIcons
import ru.kurs.courier.core.ui.theme.Kurs

/** Отметка сверки: клетка заполняется пикселями 3×3 по диагонали, затем проступает галочка. */
@Composable
fun PixelCheckbox(checked: Boolean, modifier: Modifier = Modifier) {
    val colors = Kurs.colors
    val border by animateColorAsState(if (checked) colors.accent else colors.lineStrong, label = "checkBorder")
    val tickAlpha by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(TICK_MS, delayMillis = if (checked) TICK_DELAY_MS else 0),
        label = "tick",
    )
    Box(modifier.size(24.dp).border(1.dp, border)) {
        Column(Modifier.fillMaxSize()) {
            repeat(GRID) { row ->
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    repeat(GRID) { column -> PixelCell(checked, delayMillis = (row + column) * CELL_STEP_MS, Modifier.weight(1f)) }
                }
            }
        }
        Icon(KursIcons.CheckBold, contentDescription = null, modifier = Modifier.align(Alignment.Center).size(16.dp).alpha(tickAlpha), tint = colors.onAccent)
    }
}

/** Один пиксель заливки отметки. */
@Composable
private fun PixelCell(checked: Boolean, delayMillis: Int, modifier: Modifier) {
    val scale by animateFloatAsState(
        targetValue = if (checked) CELL_OVERLAP else 0f,
        animationSpec = tween(CELL_MS, delayMillis = if (checked) delayMillis else 0),
        label = "pixel",
    )
    Box(
        modifier
            .fillMaxHeight()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .background(Kurs.colors.accent),
    )
}

/** Прогресс сверки отрезками: один отрезок — одна позиция заказа. */
@Composable
fun SegmentedProgress(total: Int, filled: Set<Int>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(6.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(total) { index ->
            val color by animateColorAsState(
                targetValue = if (index in filled) Kurs.colors.accent else Kurs.colors.surfaceHigh,
                label = "segment",
            )
            Box(Modifier.weight(1f).fillMaxHeight().background(color))
        }
    }
}

private const val GRID = 3
private const val CELL_MS = 90
private const val CELL_STEP_MS = 40
private const val CELL_OVERLAP = 1.02f
private const val TICK_MS = 150
private const val TICK_DELAY_MS = 220
