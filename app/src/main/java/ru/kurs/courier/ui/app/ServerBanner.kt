package ru.kurs.courier.ui.app

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import ru.kurs.courier.R
import ru.kurs.courier.core.format.Formats
import ru.kurs.courier.core.ui.icons.KursIcons
import ru.kurs.courier.core.ui.theme.Kurs
import ru.kurs.courier.domain.shift.ShiftEvent
import ru.kurs.courier.ui.order.label

/** Тон баннера: сообщение сервера, успех или проблема. */
enum class BannerTone { Server, Success, Problem }

/** Содержимое баннера. [id] нужен, чтобы одинаковые сообщения перезапускали отсчёт. */
data class BannerContent(
    val id: Long,
    val tone: BannerTone,
    val kicker: String,
    val title: String,
    val subtitle: String,
)

/** Баннер сверху: выезжает на каждое событие смены и уезжает через несколько секунд. */
@Composable
fun ServerBanner(events: Flow<ShiftEvent>, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var current by remember { mutableStateOf<BannerContent?>(null) }
    var shown by remember { mutableStateOf<BannerContent?>(null) }

    LaunchedEffect(events) {
        events.collect { event ->
            val content = event.toBanner(context)
            current = content
            shown = content
        }
    }
    LaunchedEffect(current?.id) {
        if (current != null) {
            delay(VISIBLE_MS)
            current = null
        }
    }

    AnimatedVisibility(
        visible = current != null,
        enter = slideInVertically(tween(SLIDE_MS)) { -it } + fadeIn(),
        exit = slideOutVertically(tween(SLIDE_MS)) { -it } + fadeOut(),
        modifier = modifier.statusBarsPadding().padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        shown?.let { BannerCard(it, onDismiss = { current = null }) }
    }
}

/** Карточка баннера с иконкой и полоской оставшегося времени. */
@Composable
private fun BannerCard(content: BannerContent, onDismiss: () -> Unit) {
    val colors = Kurs.colors
    val toneColor = when (content.tone) {
        BannerTone.Server -> colors.server
        BannerTone.Success -> colors.accent
        BannerTone.Problem -> colors.danger
    }
    val icon: ImageVector = when (content.tone) {
        BannerTone.Server -> KursIcons.Box
        BannerTone.Success -> KursIcons.Check
        BannerTone.Problem -> KursIcons.Alert
    }
    val remaining = remember(content.id) { Animatable(1f) }
    LaunchedEffect(content.id) { remaining.animateTo(0f, tween(VISIBLE_MS.toInt(), easing = LinearEasing)) }
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.Black)
            .background(toneColor.copy(alpha = TONE_TINT))
            .border(1.dp, toneColor, shape)
            .clickable(onClick = onDismiss),
    ) {
        Row(
            Modifier.padding(start = 12.dp, end = 14.dp, top = 12.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(36.dp).border(1.dp, toneColor, CircleShape), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = toneColor)
            }
            Column {
                Text(content.kicker.uppercase(), style = Kurs.type.label, color = toneColor)
                Text(content.title, style = Kurs.type.title.copy(fontSize = Kurs.type.body.fontSize), color = colors.text)
                Text(content.subtitle, style = Kurs.type.bodySmall, color = colors.textMuted)
            }
        }
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(2.dp)
                .graphicsLayer {
                    scaleX = remaining.value
                    transformOrigin = TransformOrigin(0f, 0.5f)
                }
                .background(toneColor),
        )
    }
}

/** Текст баннера для события смены. */
private fun ShiftEvent.toBanner(context: Context): BannerContent {
    val id = System.nanoTime()
    return when (this) {
        is ShiftEvent.OrderAdded -> BannerContent(
            id, BannerTone.Server,
            context.getString(R.string.banner_new_order),
            "${order.id} · ${order.address}",
            context.getString(R.string.banner_new_order_text, position, Formats.wholeMinutes(extraTime)),
        )
        is ShiftEvent.Delivered -> BannerContent(
            id, BannerTone.Success,
            context.getString(R.string.banner_delivered),
            "${order.id} · ${order.place}",
            next?.let { context.getString(R.string.banner_next, it.place, it.address) } ?: context.getString(R.string.banner_last_point),
        )
        is ShiftEvent.RouteApplied -> BannerContent(
            id, BannerTone.Success,
            context.getString(R.string.banner_route_saved),
            context.getString(R.string.banner_route_saved_text),
            context.getString(R.string.banner_finish, Formats.time(finish)),
        )
        is ShiftEvent.ProblemReported -> BannerContent(
            id, BannerTone.Problem,
            context.getString(R.string.banner_problem),
            "${order.id} · ${context.getString(reason.label)}",
            context.getString(R.string.banner_problem_text),
        )
    }
}

private const val VISIBLE_MS = 5_000L
private const val SLIDE_MS = 450
private const val TONE_TINT = 0.06f
