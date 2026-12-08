package ru.kurs.courier.ui.order

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ru.kurs.courier.R
import ru.kurs.courier.core.format.Formats
import ru.kurs.courier.core.ui.bottomLine
import ru.kurs.courier.core.ui.components.Eyebrow
import ru.kurs.courier.core.ui.components.KursTopBar
import ru.kurs.courier.core.ui.components.OutlinedIconButton
import ru.kurs.courier.core.ui.components.PixelCheckbox
import ru.kurs.courier.core.ui.components.SegmentedProgress
import ru.kurs.courier.core.ui.components.StatusPill
import ru.kurs.courier.core.ui.components.SwipeToConfirm
import ru.kurs.courier.core.ui.icons.KursIcons
import ru.kurs.courier.core.ui.theme.Kurs
import ru.kurs.courier.core.ui.theme.KursDimens
import ru.kurs.courier.core.ui.startLine
import ru.kurs.courier.core.ui.topLine
import ru.kurs.courier.domain.model.Order
import ru.kurs.courier.domain.model.OrderItem
import ru.kurs.courier.domain.model.Payment
import ru.kurs.courier.domain.shift.ProblemReason

/** Экран заказа: состав для сверки, оплата, получатель и вручение свайпом. */
@Composable
fun OrderScreen(viewModel: OrderViewModel, onBack: () -> Unit, onDelivered: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val order = state.order ?: return
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    var itemsTop by remember { mutableIntStateOf(0) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Kurs.colors.background)
            .statusBarsPadding(),
    ) {
        val position = state.position
        KursTopBar(
            title = order.id,
            caption = when {
                state.delivery != null -> stringResource(R.string.order_closed)
                position != null -> stringResource(R.string.order_point_of, position, state.routeSize)
                else -> null
            },
            onBack = onBack,
        ) { StatusPill(state.status) }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(scroll)
                .padding(horizontal = KursDimens.screenPadding),
        ) {
            OrderHeader(order, state)
            Section(
                title = stringResource(R.string.order_items_title),
                trailing = "${state.checked.size} / ${order.items.size}",
                trailingHighlighted = state.isFullyChecked,
                modifier = Modifier.onGloballyPositioned { itemsTop = it.positionInParent().y.toInt() },
            ) {
                SegmentedProgress(order.items.size, state.checked)
                order.items.forEachIndexed { index, item ->
                    ItemRow(item, checked = index in state.checked, onClick = { viewModel.toggleItem(index) })
                }
            }
            PaymentSection(order.payment)
            ContactSection(order)
            NoteBox(order.note)
        }

        DeliveryDock(
            state = state,
            onConfirm = {
                viewModel.deliver()
                onDelivered()
            },
            onLockedTap = { scope.launch { scroll.animateScrollTo(itemsTop) } },
            onProblem = viewModel::reportProblem,
        )
    }
}

/** Вид заказа, название, адрес и таблица с окном, прибытием, местами и весом. */
@Composable
private fun OrderHeader(order: Order, state: OrderUiState) {
    val colors = Kurs.colors
    Column(
        Modifier
            .fillMaxWidth()
            .bottomLine(colors.line)
            .padding(top = 14.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Eyebrow(order.kind)
        Text(order.place.uppercase(), style = Kurs.type.heading, color = colors.text)
        Text(order.address, style = Kurs.type.body, color = colors.textMuted)
        Row(Modifier.fillMaxWidth().padding(top = 10.dp).border(1.dp, colors.line)) {
            MetaCell(stringResource(R.string.label_window), Formats.window(order.window), Modifier.weight(WINDOW_WEIGHT), showDivider = false)
            val delivery = state.delivery
            if (delivery != null) {
                MetaCell(stringResource(R.string.label_delivered_at), Formats.time(delivery.at), Modifier.weight(1f))
            } else {
                MetaCell(stringResource(R.string.label_arrival), state.leg?.let { Formats.time(it.arrival) } ?: DASH, Modifier.weight(1f), isAlert = state.leg?.isLate == true)
            }
            MetaCell(stringResource(R.string.label_packages), order.packages.toString(), Modifier.weight(SMALL_WEIGHT))
            MetaCell(stringResource(R.string.label_weight), Formats.kilograms(order.weightKg), Modifier.weight(SMALL_WEIGHT))
        }
    }
}

/** Ячейка таблицы в шапке заказа. */
@Composable
private fun MetaCell(label: String, value: String, modifier: Modifier, isAlert: Boolean = false, showDivider: Boolean = true) {
    Column(
        modifier
            .then(if (showDivider) Modifier.startLine(Kurs.colors.line) else Modifier)
            .padding(horizontal = 9.dp, vertical = 8.dp),
    ) {
        Eyebrow(label)
        Text(value, style = Kurs.type.mono, color = if (isAlert) Kurs.colors.danger else Kurs.colors.text, maxLines = 1)
    }
}

/** Блок с заголовком-подписью и значением справа. */
@Composable
private fun Section(
    title: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    trailingHighlighted: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .bottomLine(Kurs.colors.line)
            .padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Eyebrow(title, Modifier.weight(1f))
            if (trailing != null) {
                Text(trailing, style = Kurs.type.mono, color = if (trailingHighlighted) Kurs.colors.accent else Kurs.colors.text)
            }
        }
        content()
    }
}

/** Позиция состава: отметка, название, артикул и количество. */
@Composable
private fun ItemRow(item: OrderItem, checked: Boolean, onClick: () -> Unit) {
    val colors = Kurs.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelCheckbox(checked)
        Column(Modifier.weight(1f)) {
            Text(item.name, style = Kurs.type.body, color = if (checked) colors.textMuted else colors.text)
            Text(stringResource(R.string.order_sku, item.sku), style = Kurs.type.mono.copy(fontSize = Kurs.type.label.fontSize), color = colors.textDim)
        }
        Text("× ${item.quantity} ${item.unit}", style = Kurs.type.monoMedium, color = colors.text)
    }
}

/** Как клиент платит и сколько получить. */
@Composable
private fun PaymentSection(payment: Payment) {
    val (title, hint, amount) = when (payment) {
        is Payment.Cash -> Triple(R.string.payment_cash, R.string.payment_cash_hint, stringResource(R.string.unit_rub, Formats.rubles(payment.amountRub)))
        Payment.Online -> Triple(R.string.payment_online, null, stringResource(R.string.unit_rub, "0"))
        Payment.Contract -> Triple(R.string.payment_contract, null, stringResource(R.string.payment_contract_document))
    }
    Section(stringResource(R.string.order_payment_title)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(title), style = Kurs.type.title, color = Kurs.colors.text)
                if (hint != null) Text(stringResource(hint), style = Kurs.type.bodySmall, color = Kurs.colors.textMuted)
            }
            Text(amount, style = Kurs.type.monoLarge, color = Kurs.colors.text)
        }
    }
}

/** Получатель и кнопка звонка. */
@Composable
private fun ContactSection(order: Order) {
    val context = LocalContext.current
    val callUnavailable = stringResource(R.string.order_call_unavailable)
    Section(stringResource(R.string.order_contact_title)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(order.contact.name, style = Kurs.type.title, color = Kurs.colors.text)
                Text(order.contact.maskedPhone, style = Kurs.type.mono, color = Kurs.colors.textMuted)
            }
            OutlinedIconButton(
                icon = KursIcons.Phone,
                contentDescription = stringResource(R.string.order_call),
                onClick = { Toast.makeText(context, callUnavailable, Toast.LENGTH_SHORT).show() },
                tint = Kurs.colors.accent,
                borderColor = Kurs.colors.accent,
            )
        }
    }
}

/** Комментарий к заказу в жёлтой рамке. */
@Composable
private fun NoteBox(note: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp)
            .border(1.dp, Kurs.colors.warning.copy(alpha = NOTE_BORDER_ALPHA))
            .background(Kurs.colors.warning.copy(alpha = NOTE_FILL_ALPHA))
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(KursIcons.Alert, contentDescription = null, modifier = Modifier.size(18.dp), tint = Kurs.colors.warning)
        Text(note, style = Kurs.type.body, color = Kurs.colors.text)
    }
}

/** Нижняя панель: свайп вручения или отметка, что заказ уже вручён; кнопка проблемы. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeliveryDock(
    state: OrderUiState,
    onConfirm: () -> Unit,
    onLockedTap: () -> Unit,
    onProblem: (ProblemReason) -> Unit,
) {
    val colors = Kurs.colors
    var reasonsOpen by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .topLine(colors.line)
            .background(colors.background)
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val delivery = state.delivery
        if (delivery != null) {
            Row(
                Modifier.fillMaxWidth().height(56.dp).border(1.dp, colors.lineStrong, CircleShape).padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(KursIcons.Check, contentDescription = null, tint = colors.accent)
                Eyebrow(stringResource(R.string.order_delivered_at, Formats.time(delivery.at)))
            }
            return@Column
        }
        SwipeToConfirm(
            label = stringResource(if (state.isFullyChecked) R.string.order_swipe else R.string.order_swipe_locked),
            enabled = state.isFullyChecked,
            onConfirm = onConfirm,
            onLockedTap = onLockedTap,
        )
        Box(Modifier.clickable { reasonsOpen = !reasonsOpen }.padding(horizontal = 8.dp, vertical = 4.dp)) {
            Eyebrow(stringResource(R.string.order_problem))
        }
        AnimatedVisibility(visible = reasonsOpen, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ProblemReason.entries.forEach { reason ->
                    Box(
                        Modifier
                            .height(30.dp)
                            .border(1.dp, colors.danger.copy(alpha = REASON_BORDER_ALPHA), CircleShape)
                            .clickable {
                                onProblem(reason)
                                reasonsOpen = false
                            }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Eyebrow(stringResource(reason.label), color = colors.danger)
                    }
                }
            }
        }
    }
}

/** Подпись причины проблемы. */
val ProblemReason.label: Int
    get() = when (this) {
        ProblemReason.NO_ANSWER -> R.string.problem_no_answer
        ProblemReason.NO_ACCESS -> R.string.problem_no_access
        ProblemReason.MISMATCH -> R.string.problem_mismatch
        ProblemReason.DAMAGED -> R.string.problem_damaged
    }

private const val WINDOW_WEIGHT = 1.5f
private const val SMALL_WEIGHT = 0.75f
private const val NOTE_BORDER_ALPHA = 0.4f
private const val NOTE_FILL_ALPHA = 0.06f
private const val REASON_BORDER_ALPHA = 0.5f
private const val DASH = "—"
