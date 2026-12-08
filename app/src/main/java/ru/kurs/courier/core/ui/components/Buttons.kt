package ru.kurs.courier.core.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ru.kurs.courier.core.ui.theme.Kurs
import ru.kurs.courier.core.ui.theme.KursDimens

/** Вид кнопки: акцентная для главного действия экрана, контурные для остальных. */
enum class ButtonTone { Accent, Outline, OutlineAccent, Danger }

/** Кнопка-пилюля из дизайна; у акцентной иконка справа стоит в круге. */
@Composable
fun KursButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: ButtonTone = ButtonTone.Outline,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    enabled: Boolean = true,
    height: Dp = KursDimens.buttonHeight,
) {
    val colors = buttonColors(tone)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) PRESSED_SCALE else 1f, label = "buttonScale")
    Row(
        modifier = modifier
            .height(height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else DISABLED_ALPHA
            }
            .clip(CircleShape)
            .background(colors.background)
            .border(1.dp, colors.border, CircleShape)
            .clickable(interactionSource = interaction, indication = ripple(color = colors.content), enabled = enabled, onClick = onClick)
            .padding(start = 16.dp, end = if (trailingIcon != null) 6.dp else 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.content)
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text.uppercase(),
            style = Kurs.type.button,
            color = colors.content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (trailingIcon != null) {
            Spacer(Modifier.width(10.dp))
            Box(Modifier.size(34.dp).border(1.dp, colors.content, CircleShape), contentAlignment = Alignment.Center) {
                Icon(trailingIcon, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.content)
            }
        }
    }
}

/** Кнопка-иконка с обводкой: назад, звонок, масштаб карты. */
@Composable
fun OutlinedIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Kurs.colors.text,
    borderColor: Color = Kurs.colors.lineStrong,
    shape: Shape = CircleShape,
    size: Dp = 40.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Kurs.colors.background.copy(alpha = ICON_BUTTON_BACKGROUND_ALPHA))
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, modifier = Modifier.size(18.dp), tint = tint)
    }
}

/** Цвета кнопки одного вида. */
private data class ButtonColors(val background: Color, val content: Color, val border: Color)

@Composable
private fun buttonColors(tone: ButtonTone): ButtonColors {
    val colors = Kurs.colors
    return when (tone) {
        ButtonTone.Accent -> ButtonColors(colors.accent, colors.onAccent, colors.accent)
        ButtonTone.Outline -> ButtonColors(Color.Transparent, colors.text, colors.lineStrong)
        ButtonTone.OutlineAccent -> ButtonColors(Color.Transparent, colors.accent, colors.accent)
        ButtonTone.Danger -> ButtonColors(Color.Transparent, colors.danger, colors.danger.copy(alpha = HALF))
    }
}

private const val PRESSED_SCALE = 0.97f
private const val DISABLED_ALPHA = 0.4f
private const val ICON_BUTTON_BACKGROUND_ALPHA = 0.8f
private const val HALF = 0.5f
