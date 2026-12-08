package ru.kurs.courier.core.ui.components

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import ru.kurs.courier.core.ui.theme.Kurs

/** Логотип с зелёным сдвигом в правом нижнем углу, который изредка дёргается. */
@Composable
fun GlitchLogo(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    val glitch = rememberInfiniteTransition(label = "glitch")
    val jump by glitch.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            keyframes {
                durationMillis = CYCLE_MS
                0f at 0
                0f at 4_300
                1f at 4_360
                -0.4f at 4_460
                0f at 4_540
            },
        ),
        label = "glitchJump",
    )
    Box(modifier) {
        Text(text, style = style, color = Kurs.colors.text)
        Text(
            text = text,
            style = style,
            color = Kurs.colors.accent,
            modifier = Modifier
                .graphicsLayer {
                    translationX = (OFFSET_X - JUMP_X * jump).dp.toPx()
                    translationY = OFFSET_Y.dp.toPx()
                }
                .drawWithContent {
                    clipRect(left = size.width * CLIP_LEFT, top = size.height * CLIP_TOP) {
                        this@drawWithContent.drawContent()
                    }
                },
        )
    }
}

private const val CYCLE_MS = 5_000
private const val OFFSET_X = 5f
private const val OFFSET_Y = 4f
private const val JUMP_X = 9f
private const val CLIP_LEFT = 0.55f
private const val CLIP_TOP = 0.52f
