package ru.kurs.courier.ui.route

import androidx.compose.animation.Animatable
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ru.kurs.courier.R
import ru.kurs.courier.core.format.Formats
import ru.kurs.courier.core.ui.bottomLine
import ru.kurs.courier.core.ui.components.ButtonTone
import ru.kurs.courier.core.ui.components.Eyebrow
import ru.kurs.courier.core.ui.components.KursButton
import ru.kurs.courier.core.ui.components.StopNumber
import ru.kurs.courier.core.ui.icons.KursIcons
import ru.kurs.courier.core.ui.rememberNow
import ru.kurs.courier.core.ui.theme.Kurs
import ru.kurs.courier.core.ui.topLine
import ru.kurs.courier.domain.model.Order
import ru.kurs.courier.domain.model.RouteLeg
import java.time.Duration
import kotlin.math.roundToInt

/** Шторка маршрута: итоги, текущая точка с действиями и, если вытянуть, весь порядок объезда. */
@Composable
fun RouteSheet(
    state: RouteUiState,
    onOpenOrder: (String) -> Unit,
    onNavigate: (Order) -> Unit,
    onMakeNext: (String) -> Unit,
    onSelect: (String) -> Unit,
    onEditRoute: () -> Unit,
    onOpenShift: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val collapsed = with(density) { (SHEET_HEIGHT - SHEET_PEEK).toPx() }
    val offset = remember(collapsed) { Animatable(collapsed) }
    val scope = rememberCoroutineScope()
    val dragState = rememberDraggableState { delta ->
        scope.launch { offset.snapTo((offset.value + delta).coerceIn(0f, collapsed)) }
    }

    fun settle(expand: Boolean) {
        scope.launch { offset.animateTo(if (expand) 0f else collapsed, tween(SETTLE_MS)) }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(SHEET_HEIGHT)
            .clipToBounds()
            .offset { IntOffset(0, offset.value.roundToInt()) }
            .clip(SHEET_SHAPE)
            .background(Kurs.colors.background.copy(alpha = SHEET_ALPHA))
            .border(1.dp, Kurs.colors.lineStrong, SHEET_SHAPE)
            .draggable(
                state = dragState,
                orientation = Orientation.Vertical,
                onDragStopped = { velocity ->
                    settle(
                        when {
                            velocity < -FLING_VELOCITY -> true
                            velocity > FLING_VELOCITY -> false
                            else -> offset.value < collapsed / 2
                        },
                    )
                },
            ),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(22.dp)
                .clickable { settle(offset.value > collapsed / 2) },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.width(36.dp).height(3.dp).background(Kurs.colors.lineStrong, RoundedCornerShape(2.dp)))
        }
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            RouteTotals(state)
            FocusedStop(state, onOpenOrder, onNavigate, onMakeNext, onOpenShift)
        }
        StopList(
            state = state,
            onSelect = { id ->
                onSelect(id)
                settle(expand = false)
            },
            onOpenOrder = onOpenOrder,
            onEditRoute = onEditRoute,
            modifier = Modifier.weight(1f),
        )
    }
}

/** Четыре итоговые цифры маршрута; при пересчёте вспыхивают фиолетовым. */
@Composable
private fun RouteTotals(state: RouteUiState) {
    val plan = state.plan
    val values = listOf(
        plan?.legs?.size?.toString() ?: DASH,
        plan?.let { Formats.kilometers(it.distanceMeters) } ?: DASH,
        plan?.let { Formats.hoursMinutes(it.totalDuration) } ?: DASH,
        plan?.takeIf { it.legs.isNotEmpty() }?.let { Formats.time(it.finish) } ?: DASH,
    )
    val labels = listOf(R.string.totals_stops, R.string.totals_km, R.string.totals_drive, R.string.totals_finish)
    val textColor = Kurs.colors.text
    val flash = remember { Animatable(textColor) }
    val serverColor = Kurs.colors.server
    LaunchedEffect(values) {
        flash.snapTo(serverColor)
        flash.animateTo(textColor, tween(FLASH_MS))
    }
    Row(
        Modifier
            .fillMaxWidth()
            .topLine(Kurs.colors.line)
            .bottomLine(Kurs.colors.line),
    ) {
        values.forEachIndexed { index, value ->
            Column(
                Modifier
                    .weight(1f)
                    .padding(start = if (index == 0) 0.dp else 10.dp, top = 7.dp, bottom = 7.dp),
            ) {
                Text(value, style = Kurs.type.monoMedium.copy(fontSize = Kurs.type.monoLarge.fontSize * TOTALS_SCALE), color = flash.value)
                Eyebrow(stringResource(labels[index]))
            }
        }
    }
}

/** Карточка выбранной точки: номер, адрес, прибытие и действия. */
@Composable
private fun FocusedStop(
    state: RouteUiState,
    onOpenOrder: (String) -> Unit,
    onNavigate: (Order) -> Unit,
    onMakeNext: (String) -> Unit,
    onOpenShift: () -> Unit,
) {
    val leg = state.focusedLeg
    when {
        state.isWaitingForOrders -> SheetMessage(stringResource(R.string.route_waiting_title), stringResource(R.string.route_waiting_text))
        state.isRouteDone -> {
            SheetMessage(stringResource(R.string.route_done_title), stringResource(R.string.route_done_text))
            KursButton(stringResource(R.string.route_done_action), onOpenShift, Modifier.fillMaxWidth(), ButtonTone.Accent, trailingIcon = KursIcons.ArrowRight)
        }
        leg != null -> {
            val index = state.plan?.indexOf(leg.order.id) ?: 0
            StopSummary(leg, index, state.plan?.legs?.size ?: 0)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KursButton(stringResource(R.string.route_contents), { onOpenOrder(leg.order.id) }, Modifier.weight(1f), leadingIcon = KursIcons.Box)
                if (index == 0) {
                    KursButton(stringResource(R.string.route_navigator), { onNavigate(leg.order) }, Modifier.weight(NAV_WEIGHT), ButtonTone.Accent, trailingIcon = KursIcons.Navigate)
                } else {
                    KursButton(stringResource(R.string.route_go_here), { onMakeNext(leg.order.id) }, Modifier.weight(NAV_WEIGHT), ButtonTone.OutlineAccent)
                }
            }
        }
    }
}

/** Номер, название, адрес и время прибытия точки. */
@Composable
private fun StopSummary(leg: RouteLeg, index: Int, count: Int) {
    val colors = Kurs.colors
    val now = rememberNow()
    val isNext = index == 0
    val caption = if (isNext) {
        stringResource(R.string.route_next, Formats.window(leg.order.window))
    } else {
        stringResource(R.string.route_point_of, index + 1, count, Formats.window(leg.order.window))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        StopNumber(index + 1, highlighted = isNext, size = 40.dp, style = Kurs.type.pinLarge)
        Column(Modifier.weight(1f)) {
            Eyebrow(caption, color = if (isNext) colors.accent else colors.textMuted)
            Text(leg.order.place, style = Kurs.type.title, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(leg.order.address, style = Kurs.type.bodySmall, color = colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(Formats.time(leg.arrival), style = Kurs.type.monoLarge, color = if (leg.isLate) colors.danger else colors.text)
            val hint = if (leg.isLate) {
                stringResource(R.string.route_late_by, Formats.wholeMinutes(leg.lateness))
            } else {
                stringResource(R.string.route_in_minutes, Formats.wholeMinutes(Duration.between(now, leg.arrival)))
            }
            Eyebrow(hint, color = if (leg.isLate) colors.danger else colors.textMuted)
        }
    }
}

/** Заглушка шторки, пока нет точки для показа. */
@Composable
private fun SheetMessage(title: String, text: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(title.uppercase(), style = Kurs.type.title, color = Kurs.colors.accent)
        Text(text, style = Kurs.type.bodySmall, color = Kurs.colors.textMuted)
    }
}

/** Порядок объезда: оставшиеся точки и уже вручённые. */
@Composable
private fun StopList(
    state: RouteUiState,
    onSelect: (String) -> Unit,
    onOpenOrder: (String) -> Unit,
    onEditRoute: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Kurs.colors
    Column(
        modifier
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 20.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Eyebrow(stringResource(R.string.route_order_title), Modifier.weight(1f))
            Row(
                Modifier.clickable(onClick = onEditRoute).padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(KursIcons.Edit, contentDescription = null, modifier = Modifier.size(14.dp), tint = colors.accent)
                Eyebrow(stringResource(R.string.route_edit), color = colors.accent)
            }
        }
        state.plan?.legs.orEmpty().forEachIndexed { index, leg ->
            StopRow(
                number = index + 1,
                highlighted = index == 0,
                done = false,
                title = leg.order.place,
                subtitle = "${leg.order.address} · ${Formats.window(leg.order.window)}",
                time = Formats.time(leg.arrival),
                hint = if (leg.isLate) stringResource(R.string.late_minutes, Formats.wholeMinutes(leg.lateness)) else stringResource(R.string.in_window),
                hintColor = if (leg.isLate) colors.danger else colors.textMuted,
                onClick = { onSelect(leg.order.id) },
            )
        }
        state.shift.deliveries.forEach { delivery ->
            val order = state.shift.orders[delivery.orderId] ?: return@forEach
            StopRow(
                number = 0,
                highlighted = false,
                done = true,
                title = order.place,
                subtitle = order.address,
                time = Formats.time(delivery.at),
                hint = stringResource(R.string.status_delivered),
                hintColor = colors.textMuted,
                onClick = { onOpenOrder(order.id) },
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

/** Строка списка точек. */
@Composable
private fun StopRow(
    number: Int,
    highlighted: Boolean,
    done: Boolean,
    title: String,
    subtitle: String,
    time: String,
    hint: String,
    hintColor: Color,
    onClick: () -> Unit,
) {
    val colors = Kurs.colors
    val contentAlpha = if (done) DONE_ALPHA else 1f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .topLine(colors.line)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StopNumber(number, highlighted = highlighted, done = done, size = 28.dp)
        Column(Modifier.weight(1f)) {
            Text(title, style = Kurs.type.body, color = colors.text.copy(alpha = contentAlpha), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = Kurs.type.bodySmall, color = colors.textMuted.copy(alpha = contentAlpha), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(time, style = Kurs.type.mono, color = colors.text.copy(alpha = contentAlpha), textAlign = TextAlign.End)
            Eyebrow(hint, color = hintColor)
        }
    }
}

private val SHEET_HEIGHT = 500.dp
private val SHEET_SHAPE = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
private const val SHEET_ALPHA = 0.96f
private const val SETTLE_MS = 420
private const val FLING_VELOCITY = 600f
private const val FLASH_MS = 900
private const val TOTALS_SCALE = 0.85f
private const val NAV_WEIGHT = 1.25f
private const val DONE_ALPHA = 0.5f
private const val DASH = "—"
