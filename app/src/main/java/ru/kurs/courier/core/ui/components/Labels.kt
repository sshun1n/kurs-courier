package ru.kurs.courier.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import ru.kurs.courier.R
import ru.kurs.courier.core.ui.icons.KursIcons
import ru.kurs.courier.core.ui.theme.Kurs
import ru.kurs.courier.domain.shift.OrderStatus

/** Мелкая подпись в верхнем регистре над блоком или значением. */
@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier, color: Color = Kurs.colors.textMuted) {
    Text(
        text = text.uppercase(),
        modifier = modifier,
        style = Kurs.type.label,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Крупный пиксельный заголовок вкладки с подписью справа. */
@Composable
fun PixelTitle(title: String, caption: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(top = 10.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(title.uppercase(), style = Kurs.type.display, color = Kurs.colors.accent)
        Text(caption, style = Kurs.type.mono, color = Kurs.colors.textMuted, modifier = Modifier.padding(bottom = 6.dp))
    }
}

/** Пилюля с цветной точкой. */
@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier, borderColor: Color = color.copy(alpha = PILL_BORDER_ALPHA)) {
    Row(
        modifier = modifier.height(22.dp).border(1.dp, borderColor, CircleShape).padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(5.dp).background(color, CircleShape))
        Text(text.uppercase(), style = pillTextStyle(), color = color, maxLines = 1)
    }
}

/** Статус заказа в виде пилюли. */
@Composable
fun StatusPill(status: OrderStatus, modifier: Modifier = Modifier) {
    val colors = Kurs.colors
    when (status) {
        OrderStatus.WAITING -> Pill(stringResource(R.string.status_waiting), colors.textMuted, modifier, colors.lineStrong)
        OrderStatus.NEXT -> Pill(stringResource(R.string.status_next), colors.accent, modifier)
        OrderStatus.DELIVERED -> Pill(stringResource(R.string.status_delivered), colors.textDim, modifier, colors.line)
        OrderStatus.PROBLEM -> Pill(stringResource(R.string.status_problem), colors.danger, modifier)
    }
}

/** Квадрат с номером точки; следующая точка залита акцентом, вручённая показывает галочку. */
@Composable
fun StopNumber(
    number: Int,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    done: Boolean = false,
    size: Dp = 26.dp,
    style: TextStyle = Kurs.type.pin,
) {
    val colors = Kurs.colors
    val border = when {
        highlighted -> colors.accent
        done -> colors.textDim
        else -> colors.text
    }
    Box(
        modifier = modifier
            .size(size)
            .background(if (highlighted) colors.accent else Color.Transparent)
            .border(1.dp, border),
        contentAlignment = Alignment.Center,
    ) {
        if (done) {
            Icon(KursIcons.Check, contentDescription = null, modifier = Modifier.size(size * CHECK_SCALE), tint = colors.textDim)
        } else {
            Text(number.toString(), style = style, color = if (highlighted) colors.onAccent else colors.text)
        }
    }
}

@Composable
private fun pillTextStyle(): TextStyle = Kurs.type.label.copy(fontSize = 9.5.sp, letterSpacing = 0.1.em)

private const val PILL_BORDER_ALPHA = 0.5f
private const val CHECK_SCALE = 0.55f
