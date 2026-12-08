package ru.kurs.courier.ui.orders

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import ru.kurs.courier.R
import ru.kurs.courier.core.format.Formats
import ru.kurs.courier.core.ui.components.PixelTitle
import ru.kurs.courier.core.ui.components.StatusPill
import ru.kurs.courier.core.ui.components.StopNumber
import ru.kurs.courier.core.ui.crosshairCorners
import ru.kurs.courier.core.ui.rememberNow
import ru.kurs.courier.core.ui.theme.Kurs
import ru.kurs.courier.core.ui.theme.KursDimens
import ru.kurs.courier.core.ui.topLine
import ru.kurs.courier.domain.shift.OrderStatus

/** Вкладка «Заказы»: все заказы смены карточками, новые подсвечены. */
@Composable
fun OrdersScreen(viewModel: OrdersViewModel, onOpenOrder: (String) -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val now = rememberNow()
    val activeCount = state.counts[OrdersFilter.ACTIVE] ?: 0
    Column(
        Modifier
            .fillMaxSize()
            .background(Kurs.colors.background)
            .statusBarsPadding(),
    ) {
        PixelTitle(
            title = stringResource(R.string.orders_title),
            caption = stringResource(R.string.orders_caption, Formats.time(now), activeCount),
            modifier = Modifier.padding(horizontal = KursDimens.screenPadding),
        )
        FilterRow(state, viewModel::selectFilter)
        if (state.cards.isEmpty()) {
            Text(
                text = stringResource(R.string.orders_empty).uppercase(),
                style = Kurs.type.label,
                color = Kurs.colors.textMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 48.dp),
            )
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().navigationBarsPadding(),
            contentPadding = PaddingValues(
                start = KursDimens.screenPadding,
                end = KursDimens.screenPadding,
                top = 12.dp,
                bottom = KursDimens.tabBarHeight + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            itemsIndexed(state.cards, key = { _, card -> card.order.id }) { index, card ->
                OrderCardView(card, index, onClick = { onOpenOrder(card.order.id) }, modifier = Modifier.animateItem())
            }
        }
    }
}

/** Фильтры-пилюли со счётчиками. */
@Composable
private fun FilterRow(state: OrdersUiState, onSelect: (OrdersFilter) -> Unit) {
    val colors = Kurs.colors
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = KursDimens.screenPadding),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        OrdersFilter.entries.forEach { filter ->
            val selected = filter == state.filter
            Row(
                modifier = Modifier
                    .height(30.dp)
                    .background(if (selected) colors.text else colors.background, CircleShape)
                    .border(1.dp, if (selected) colors.text else colors.lineStrong, CircleShape)
                    .clickable { onSelect(filter) }
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(filter.label).uppercase(), style = Kurs.type.label, color = if (selected) colors.background else colors.text)
                Text((state.counts[filter] ?: 0).toString(), style = Kurs.type.mono, color = if (selected) colors.textDim else colors.textMuted)
            }
        }
    }
}

/** Карточка заказа с крестиками на углах; появляется с небольшой задержкой по порядку. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrderCardView(card: OrderCard, index: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = Kurs.colors
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(index.coerceAtMost(MAX_STAGGERED) * STAGGER_MS)
        appear.animateTo(1f, tween(APPEAR_MS))
    }
    val isDone = card.status == OrderStatus.DELIVERED
    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = appear.value * if (isDone) DONE_ALPHA else 1f
                translationY = (1 - appear.value) * APPEAR_SHIFT.toPx()
            }
            .crosshairCorners(colors.text)
            .border(if (card.isUnseen) 1.5.dp else 1.dp, if (card.isUnseen) colors.server else colors.lineStrong)
            .background(colors.surface)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            StopNumber(card.position ?: 0, highlighted = card.status == OrderStatus.NEXT, done = isDone)
            Text(card.order.id, style = Kurs.type.mono, color = colors.textMuted)
            if (card.isUnseen) Text(stringResource(R.string.orders_new), style = Kurs.type.mono, color = colors.server)
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) { StatusPill(card.status) }
        }
        Text(card.order.place.uppercase(), style = Kurs.type.title, color = colors.text)
        Text(card.order.address, style = Kurs.type.bodySmall, color = colors.textMuted)
        FlowRow(
            modifier = Modifier.fillMaxWidth().topLine(colors.line).padding(top = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            CardFact(stringResource(R.string.label_window), Formats.window(card.order.window))
            when {
                card.deliveredAt != null -> CardFact(stringResource(R.string.label_delivered_at), Formats.time(card.deliveredAt))
                card.arrival != null -> CardFact(stringResource(R.string.label_arrival), Formats.time(card.arrival), isAlert = card.isLate)
            }
            CardFact(
                stringResource(R.string.orders_items, card.order.items.size),
                stringResource(R.string.unit_kg, Formats.kilograms(card.order.weightKg)),
            )
        }
    }
}

/** Пара «подпись — значение» в подвале карточки. */
@Composable
private fun CardFact(label: String, value: String, isAlert: Boolean = false) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label.uppercase(), style = Kurs.type.label, color = Kurs.colors.textMuted)
        Text(value, style = Kurs.type.mono, color = if (isAlert) Kurs.colors.danger else Kurs.colors.text)
    }
}

/** Подпись фильтра. */
private val OrdersFilter.label: Int
    get() = when (this) {
        OrdersFilter.ALL -> R.string.filter_all
        OrdersFilter.ACTIVE -> R.string.filter_active
        OrdersFilter.DELIVERED -> R.string.filter_delivered
        OrdersFilter.PROBLEMS -> R.string.filter_problems
    }

private val APPEAR_SHIFT = 14.dp
private const val APPEAR_MS = 380
private const val STAGGER_MS = 50L
private const val MAX_STAGGERED = 8
private const val DONE_ALPHA = 0.55f
