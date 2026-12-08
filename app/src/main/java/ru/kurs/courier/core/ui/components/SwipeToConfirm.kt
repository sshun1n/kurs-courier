package ru.kurs.courier.core.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ru.kurs.courier.core.ui.icons.KursIcons
import ru.kurs.courier.core.ui.theme.Kurs
import kotlin.math.roundToInt

/** Свайп-подтверждение: срабатывает, если довести ручку почти до конца; иначе пружинит назад. */
@Composable
fun SwipeToConfirm(
    label: String,
    enabled: Boolean,
    onConfirm: () -> Unit,
    onLockedTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Kurs.colors
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val knob = remember { Animatable(0f) }
    val shake = remember { Animatable(0f) }
    var trackWidth by remember { mutableIntStateOf(0) }
    val knobPx = with(density) { KNOB_SIZE.toPx() }
    val insetPx = with(density) { KNOB_INSET.toPx() }
    val confirm by rememberUpdatedState(onConfirm)
    val lockedTap by rememberUpdatedState(onLockedTap)

    fun maxOffset(): Float = (trackWidth - knobPx - 2 * insetPx).coerceAtLeast(1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .graphicsLayer { translationX = shake.value }
            .clip(CircleShape)
            .border(1.dp, if (enabled) colors.accent else colors.lineStrong, CircleShape)
            .onSizeChanged { trackWidth = it.width },
    ) {
        if (knob.value > 0f) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .width(with(density) { (knob.value + knobPx + insetPx * 2).toDp() })
                    .clip(CircleShape)
                    .background(colors.accent.copy(alpha = FILL_ALPHA)),
            )
        }
        ShimmerLabel(label, enabled, Modifier.align(Alignment.Center).padding(start = 40.dp))
        Box(
            modifier = Modifier
                .offset { IntOffset((insetPx + knob.value).roundToInt(), insetPx.roundToInt()) }
                .size(KNOB_SIZE)
                .clip(CircleShape)
                .background(if (enabled) colors.accent else colors.surfaceHigh)
                .pointerInput(enabled) {
                    if (!enabled) {
                        detectTapGestures {
                            scope.launch { shake.animateTo(0f, shakeSpec()) }
                            lockedTap()
                        }
                    } else {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                scope.launch {
                                    if (knob.value > maxOffset() * CONFIRM_FRACTION) {
                                        knob.animateTo(maxOffset())
                                        confirm()
                                    } else {
                                        knob.animateTo(0f, spring(dampingRatio = SPRING_DAMPING, stiffness = Spring.StiffnessMediumLow))
                                    }
                                }
                            },
                        ) { change, dragAmount ->
                            change.consume()
                            scope.launch { knob.snapTo((knob.value + dragAmount).coerceIn(0f, maxOffset())) }
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(KursIcons.ArrowRight, contentDescription = null, tint = if (enabled) colors.onAccent else colors.textDim)
        }
    }
}

/** Подпись дорожки; когда свайп доступен, мягко мерцает. */
@Composable
private fun ShimmerLabel(label: String, enabled: Boolean, modifier: Modifier) {
    val pulse = rememberInfiniteTransition(label = "swipeLabel")
    val alpha by pulse.animateFloat(
        initialValue = 1f,
        targetValue = LABEL_MIN_ALPHA,
        animationSpec = infiniteRepeatable(tween(LABEL_PULSE_MS), RepeatMode.Reverse),
        label = "swipeLabelAlpha",
    )
    Text(
        text = label.uppercase(),
        modifier = modifier.graphicsLayer { this.alpha = if (enabled) alpha else 1f },
        style = Kurs.type.button,
        color = if (enabled) Kurs.colors.accent else Kurs.colors.textDim,
        maxLines = 1,
    )
}

/** Короткое покачивание «нельзя». */
private fun shakeSpec() = keyframes {
    durationMillis = SHAKE_MS
    0f at 0
    -10f at 60
    10f at 140
    -6f at 210
    0f at SHAKE_MS
}

private val KNOB_SIZE = 46.dp
private val KNOB_INSET = 4.dp
private const val CONFIRM_FRACTION = 0.85f
private const val SPRING_DAMPING = 0.55f
private const val FILL_ALPHA = 0.12f
private const val LABEL_MIN_ALPHA = 0.55f
private const val LABEL_PULSE_MS = 1300
private const val SHAKE_MS = 300
