package ru.kurs.courier.ui.route.editor

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.kurs.courier.R
import ru.kurs.courier.core.format.Formats
import ru.kurs.courier.core.ui.bottomLine
import ru.kurs.courier.core.ui.components.ButtonTone
import ru.kurs.courier.core.ui.components.Eyebrow
import ru.kurs.courier.core.ui.components.KursButton
import ru.kurs.courier.core.ui.components.KursTopBar
import ru.kurs.courier.core.ui.components.OutlinedIconButton
import ru.kurs.courier.core.ui.components.StopNumber
import ru.kurs.courier.core.ui.icons.KursIcons
import ru.kurs.courier.core.ui.startLine
import ru.kurs.courier.core.ui.theme.Kurs
import ru.kurs.courier.core.ui.theme.KursDimens
import ru.kurs.courier.core.ui.topLine
import ru.kurs.courier.domain.model.GeoPoint
import ru.kurs.courier.domain.model.Order
import ru.kurs.courier.domain.model.RouteLeg
import ru.kurs.courier.ui.map.KursMap
import ru.kurs.courier.ui.map.KursMapController
import ru.kurs.courier.ui.map.MapPadding
import ru.kurs.courier.ui.map.MapPin
import ru.kurs.courier.ui.map.PinStyle
import ru.kurs.courier.ui.map.allSegments
import java.time.Duration
import kotlin.math.roundToInt

/** Редактор маршрута: мини-карта, итоги с разницей и список точек, которые двигаются пальцем. */
@Composable
fun RouteEditorScreen(viewModel: RouteEditorViewModel, depot: GeoPoint, onBack: () -> Unit) {
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val preview by viewModel.preview.collectAsStateWithLifecycle()
    Column(
        Modifier
            .fillMaxSize()
            .background(Kurs.colors.background)
            .statusBarsPadding(),
    ) {
        KursTopBar(
            title = stringResource(R.string.editor_title).uppercase(),
            caption = stringResource(R.string.editor_caption),
            onBack = onBack,
            titleStyle = Kurs.type.title,
        ) {
            OutlinedIconButton(KursIcons.Reset, stringResource(R.string.editor_reset), viewModel::reset)
        }
        MiniMap(draft, preview, depot)
        Totals(preview)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = KursDimens.screenPadding, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Eyebrow(stringResource(R.string.route_order_title), Modifier.weight(1f))
            val late = preview?.lateCount ?: 0
            if (late > 0) {
                Eyebrow(stringResource(R.string.editor_late_count, late), color = Kurs.colors.danger)
            } else {
                Eyebrow(stringResource(R.string.editor_all_in_window), color = Kurs.colors.accent)
            }
        }
        ReorderableStops(draft, preview, viewModel::move, Modifier.weight(1f))
        Row(
            Modifier
                .fillMaxWidth()
                .topLine(Kurs.colors.line)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            KursButton(stringResource(R.string.editor_optimize), viewModel::optimize, Modifier.weight(1f), leadingIcon = KursIcons.Bolt)
            KursButton(
                text = stringResource(R.string.editor_apply),
                onClick = {
                    viewModel.apply()
                    onBack()
                },
                modifier = Modifier.weight(APPLY_WEIGHT),
                tone = ButtonTone.Accent,
                trailingIcon = KursIcons.Check,
            )
        }
    }
}

/** Карта черновика целиком, без жестов. */
@Composable
private fun MiniMap(draft: List<Order>, preview: EditorPreview?, depot: GeoPoint) {
    val controller = remember { KursMapController() }
    val density = LocalDensity.current
    val start = preview?.draft?.start ?: depot
    val points = listOf(start) + draft.map(Order::point)
    val inset = with(density) { MINI_MAP_INSET.roundToPx() }
    LaunchedEffect(points.toSet(), controller.map) { controller.fit(points, MapPadding(inset, inset, inset, inset)) }
    KursMap(
        controller = controller,
        start = start,
        depot = depot,
        segments = preview?.draft.allSegments(),
        nextLeg = emptyList(),
        pins = draft.mapIndexed { index, order ->
            MapPin(order.id, order.point, (index + 1).toString(), if (index == 0) PinStyle.Next else PinStyle.Regular)
        },
        interactive = false,
        modifier = Modifier
            .fillMaxWidth()
            .height(MINI_MAP_HEIGHT)
            .bottomLine(Kurs.colors.line),
    )
}

/** Время, пробег и финиш черновика с разницей к текущему и лучшему маршруту. */
@Composable
private fun Totals(preview: EditorPreview?) {
    val colors = Kurs.colors
    Row(Modifier.fillMaxWidth().bottomLine(colors.line)) {
        if (preview == null) {
            TotalsCell(stringResource(R.string.totals_drive), DASH, null, null, Modifier.weight(1f), false)
            TotalsCell(stringResource(R.string.editor_distance), DASH, null, null, Modifier.weight(1f), true)
            TotalsCell(stringResource(R.string.totals_finish), DASH, null, null, Modifier.weight(1f), true)
            return@Row
        }
        val timeDelta = preview.draft.totalDuration.minus(preview.current.totalDuration)
        val distanceDelta = preview.draft.distanceMeters - preview.current.distanceMeters
        val toOptimal = preview.draft.totalDuration.minus(preview.optimal.totalDuration)
        TotalsCell(
            stringResource(R.string.totals_drive),
            Formats.hoursMinutes(preview.draft.totalDuration),
            signedMinutes(timeDelta),
            isWorse(timeDelta),
            Modifier.weight(1f),
            showDivider = false,
        )
        TotalsCell(
            stringResource(R.string.editor_distance),
            stringResource(R.string.unit_km, Formats.kilometers(preview.draft.distanceMeters)),
            signedKilometers(distanceDelta),
            distanceDelta > DISTANCE_TOLERANCE_METERS,
            Modifier.weight(1f),
            showDivider = true,
        )
        TotalsCell(
            stringResource(R.string.totals_finish),
            Formats.time(preview.draft.finish),
            if (isWorse(toOptimal)) stringResource(R.string.editor_vs_optimal, Formats.wholeMinutes(toOptimal)) else stringResource(R.string.editor_optimal),
            isWorse(toOptimal),
            Modifier.weight(1f),
            showDivider = true,
        )
    }
}

/** Ячейка итогов: подпись, значение, разница. */
@Composable
private fun TotalsCell(label: String, value: String, delta: String?, isWorse: Boolean?, modifier: Modifier, showDivider: Boolean) {
    val colors = Kurs.colors
    Column(
        modifier
            .then(if (showDivider) Modifier.startLine(colors.line) else Modifier)
            .padding(start = 16.dp, top = 10.dp, bottom = 10.dp),
    ) {
        Eyebrow(label)
        Text(value, style = Kurs.type.monoMedium, color = colors.text)
        if (delta != null) {
            val color = when (isWorse) {
                true -> colors.danger
                false -> colors.accent
                null -> colors.textMuted
            }
            Text(delta, style = Kurs.type.mono.copy(fontSize = Kurs.type.label.fontSize), color = color)
        }
    }
}

/** Список точек: тянешь за ручку — строка едет за пальцем, соседи расступаются. */
@Composable
private fun ReorderableStops(
    draft: List<Order>,
    preview: EditorPreview?,
    onMove: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val step = with(density) { (ROW_HEIGHT + ROW_GAP).toPx() }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val currentDraft by rememberUpdatedState(draft)
    val currentOnMove by rememberUpdatedState(onMove)

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = KursDimens.screenPadding, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(ROW_GAP),
    ) {
        itemsIndexed(draft, key = { _, order -> order.id }) { index, order ->
            val isDragging = order.id == draggingId
            val rowModifier = if (isDragging) {
                Modifier.zIndex(1f).graphicsLayer { translationY = dragOffset }
            } else {
                Modifier.animateItem()
            }
            val handle = Modifier.pointerInput(order.id) {
                detectDragGestures(
                    onDragStart = {
                        draggingId = order.id
                        dragOffset = 0f
                    },
                    onDragEnd = { draggingId = null },
                    onDragCancel = { draggingId = null },
                ) { change, amount ->
                    change.consume()
                    dragOffset += amount.y
                    val from = currentDraft.indexOfFirst { it.id == order.id }
                    val to = (from + (dragOffset / step).roundToInt()).coerceIn(0, currentDraft.lastIndex)
                    if (from >= 0 && to != from) {
                        currentOnMove(from, to)
                        dragOffset -= (to - from) * step
                    }
                }
            }
            StopRow(order, index, preview?.draft?.legOf(order.id), isDragging, handle, rowModifier)
        }
    }
}

/** Строка редактора: ручка, номер, название с окном и расчётное прибытие. */
@Composable
private fun StopRow(order: Order, index: Int, leg: RouteLeg?, isDragging: Boolean, handle: Modifier, modifier: Modifier) {
    val colors = Kurs.colors
    val lift by animateFloatAsState(if (isDragging) LIFTED_SCALE else 1f, label = "lift")
    val border = when {
        isDragging -> colors.accent
        leg?.isLate == true -> colors.danger.copy(alpha = LATE_BORDER_ALPHA)
        else -> colors.line
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(ROW_HEIGHT)
            .graphicsLayer {
                scaleX = lift
                scaleY = lift
            }
            .background(if (isDragging) colors.surfaceRaised else colors.surface)
            .border(1.dp, border),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(handle.width(40.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
            Icon(KursIcons.Drag, contentDescription = stringResource(R.string.editor_drag), tint = if (isDragging) colors.accent else colors.textDim)
        }
        StopNumber(index + 1, highlighted = index == 0)
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(order.place, style = Kurs.type.body, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(Formats.window(order.window), style = Kurs.type.mono.copy(fontSize = Kurs.type.label.fontSize), color = colors.textMuted)
        }
        Column(Modifier.padding(end = 12.dp), horizontalAlignment = Alignment.End) {
            Text(leg?.let { Formats.time(it.arrival) } ?: DASH, style = Kurs.type.mono, color = colors.text)
            if (leg != null) {
                Eyebrow(
                    if (leg.isLate) stringResource(R.string.late_minutes, Formats.wholeMinutes(leg.lateness)) else stringResource(R.string.in_window),
                    color = if (leg.isLate) colors.danger else colors.textMuted,
                )
            }
        }
    }
}

/** Разница во времени со знаком, «+4 мин». */
@Composable
private fun signedMinutes(delta: Duration): String {
    val minutes = delta.toMinutes()
    return when {
        minutes > 0 -> stringResource(R.string.delta_plus_minutes, minutes)
        minutes < 0 -> stringResource(R.string.delta_minus_minutes, -minutes)
        else -> stringResource(R.string.delta_zero)
    }
}

/** Разница в пробеге со знаком, «−1,2 км». */
@Composable
private fun signedKilometers(deltaMeters: Double): String = when {
    deltaMeters > DISTANCE_TOLERANCE_METERS -> stringResource(R.string.delta_plus_km, Formats.kilometers(deltaMeters))
    deltaMeters < -DISTANCE_TOLERANCE_METERS -> stringResource(R.string.delta_minus_km, Formats.kilometers(-deltaMeters))
    else -> stringResource(R.string.delta_zero)
}

/** Черновик хуже хотя бы на минуту. */
private fun isWorse(delta: Duration): Boolean = delta.toMinutes() > 0

private val MINI_MAP_HEIGHT = 220.dp
private val MINI_MAP_INSET = 28.dp
private val ROW_HEIGHT = 60.dp
private val ROW_GAP = 6.dp
private const val DISTANCE_TOLERANCE_METERS = 50.0
private const val APPLY_WEIGHT = 1.2f
private const val LIFTED_SCALE = 1.02f
private const val LATE_BORDER_ALPHA = 0.45f
private const val DASH = "—"
