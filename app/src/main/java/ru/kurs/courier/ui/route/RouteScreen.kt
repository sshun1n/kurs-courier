package ru.kurs.courier.ui.route

import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.kurs.courier.R
import ru.kurs.courier.core.ui.components.OutlinedIconButton
import ru.kurs.courier.core.ui.icons.KursIcons
import ru.kurs.courier.core.ui.openInNavigator
import ru.kurs.courier.core.ui.rememberElapsedSince
import ru.kurs.courier.core.ui.theme.Kurs
import ru.kurs.courier.core.ui.theme.KursDimens
import ru.kurs.courier.domain.model.Order
import ru.kurs.courier.ui.map.KursMap
import ru.kurs.courier.ui.map.KursMapController
import ru.kurs.courier.ui.map.MapPadding
import ru.kurs.courier.ui.map.allSegments
import ru.kurs.courier.ui.map.routePins
import ru.kurs.courier.ui.map.trafficScore
import ru.kurs.courier.domain.orders.ServerStatus

/** Главный экран: карта с маршрутом по пробкам и шторка со следующей точкой. */
@Composable
fun RouteScreen(
    viewModel: RouteViewModel,
    onOpenOrder: (String) -> Unit,
    onEditRoute: () -> Unit,
    onOpenShift: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val noNavigator = stringResource(R.string.navigator_missing)
    val controller = remember { KursMapController() }
    val drawProgress = remember { Animatable(0f) }
    val padding = rememberMapPadding()
    val routePoints = listOf(state.shift.routeStart) + state.plan?.orders.orEmpty().map(Order::point)

    LaunchedEffect(state.routeKey) {
        if (state.routeKey.isEmpty()) return@LaunchedEffect
        drawProgress.snapTo(0f)
        drawProgress.animateTo(1f, tween(ROUTE_DRAW_MS, easing = LinearEasing))
    }
    LaunchedEffect(state.routeKey, state.shift.routeStart, controller.map) { controller.fit(routePoints, padding) }

    Box(Modifier.fillMaxSize().background(Kurs.colors.background)) {
        KursMap(
            controller = controller,
            start = state.shift.routeStart,
            depot = state.area.depot,
            segments = state.plan.allSegments(),
            nextLeg = state.plan?.legs?.firstOrNull()?.segments.orEmpty(),
            pins = routePins(state.plan, state.shift, state.selectedId),
            showTraffic = state.showTraffic,
            drawProgress = { drawProgress.value },
            attributionTop = ATTRIBUTION_TOP,
            onPinTap = { id -> if (state.shift.deliveryOf(id) != null) onOpenOrder(id) else viewModel.select(id) },
            modifier = Modifier.fillMaxSize(),
        )

        Column(Modifier.align(Alignment.TopCenter).statusBarsPadding()) {
            MapTopBar(
                server = state.server,
                trafficScore = trafficScore(state.plan),
                showTraffic = state.showTraffic,
                onToggleTraffic = viewModel::toggleTraffic,
            )
            MapNotice(state)
        }

        MapControls(
            onZoomIn = { controller.zoomBy(1.0) },
            onZoomOut = { controller.zoomBy(-1.0) },
            onFit = { controller.fit(routePoints, padding) },
            modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 56.dp, end = 12.dp),
        )

        RouteSheet(
            state = state,
            onOpenOrder = onOpenOrder,
            onNavigate = { order -> if (!context.openInNavigator(order.point, order.place)) Toast.makeText(context, noNavigator, Toast.LENGTH_SHORT).show() },
            onMakeNext = viewModel::makeNext,
            onSelect = viewModel::select,
            onEditRoute = onEditRoute,
            onOpenShift = onOpenShift,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = KursDimens.tabBarHeight),
        )
    }
}

/** Сколько карты закрывают шапка, кнопки и свёрнутая шторка. */
@Composable
private fun rememberMapPadding(): MapPadding {
    val density = LocalDensity.current
    val top = WindowInsets.statusBars.getTop(density) + with(density) { PADDING_TOP.roundToPx() }
    val bottom = WindowInsets.navigationBars.getBottom(density) + with(density) { (SHEET_PEEK + KursDimens.tabBarHeight + PADDING_BOTTOM_GAP).roundToPx() }
    val side = with(density) { PADDING_SIDE.roundToPx() }
    val controls = with(density) { PADDING_CONTROLS.roundToPx() }
    return remember(top, bottom) { MapPadding(side, top, controls, bottom) }
}

/** Шапка карты: связь с сервером и переключатель пробок. */
@Composable
private fun MapTopBar(
    server: ServerStatus,
    trafficScore: Int,
    showTraffic: Boolean,
    onToggleTraffic: () -> Unit,
) {
    val colors = Kurs.colors
    val sinceSync = rememberElapsedSince(server.lastContact)
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MapChip {
            LiveDot(if (server.isOnline) colors.accent else colors.danger)
            Text(
                text = stringResource(if (server.isOnline) R.string.map_online else R.string.map_offline).uppercase(),
                style = Kurs.type.label,
                color = colors.text,
            )
            if (server.isOnline && server.lastContact != null) {
                Text(stringResource(R.string.map_synced, sinceSync.seconds), style = Kurs.type.mono, color = colors.textMuted)
            }
        }
        MapChip(onClick = onToggleTraffic) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                listOf(colors.accent, colors.warning, colors.danger).forEach { color ->
                    Box(Modifier.size(5.dp).background(if (showTraffic) color else colors.textDim))
                }
            }
            Text(
                text = stringResource(R.string.map_traffic, trafficScore).uppercase(),
                style = Kurs.type.label,
                color = if (showTraffic) colors.text else colors.textDim,
            )
        }
    }
}

/** Предупреждения под шапкой: нет связи с маршрутизатором или курьер вне города. */
@Composable
private fun MapNotice(state: RouteUiState) {
    val text = when {
        state.server.isSessionExpired -> stringResource(R.string.map_session_expired)
        state.isRoutingOffline -> stringResource(R.string.map_routing_offline)
        state.isOutsideCity -> stringResource(R.string.map_outside_city, state.area.name)
        else -> return
    }
    Row(Modifier.padding(horizontal = 12.dp)) {
        MapChip { Text(text.uppercase(), style = Kurs.type.label, color = Kurs.colors.warning) }
    }
}

/** Плашка на карте с полупрозрачным фоном. */
@Composable
private fun MapChip(onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .height(36.dp)
            .background(Color.Black.copy(alpha = CHIP_ALPHA), CircleShape)
            .border(1.dp, Kurs.colors.lineStrong, CircleShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

/** Пульсирующая точка «на линии». */
@Composable
private fun LiveDot(color: Color) {
    val pulse = rememberInfiniteTransition(label = "live")
    val alpha by pulse.animateFloat(1f, LIVE_MIN_ALPHA, infiniteRepeatable(tween(LIVE_PULSE_MS), RepeatMode.Reverse), label = "liveAlpha")
    Box(Modifier.size(7.dp).graphicsLayer { this.alpha = alpha }.background(color, CircleShape))
}

/** Кнопки масштаба и «показать весь маршрут». */
@Composable
private fun MapControls(onZoomIn: () -> Unit, onZoomOut: () -> Unit, onFit: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedIconButton(KursIcons.Plus, stringResource(R.string.map_zoom_in), onZoomIn, shape = shape)
        OutlinedIconButton(KursIcons.Minus, stringResource(R.string.map_zoom_out), onZoomOut, shape = shape)
        OutlinedIconButton(KursIcons.Locate, stringResource(R.string.map_fit), onFit, shape = shape)
    }
}

/** Видимая высота свёрнутой шторки. */
val SHEET_PEEK = 236.dp

private val PADDING_TOP = 64.dp
private val PADDING_BOTTOM_GAP = 16.dp
private val PADDING_SIDE = 28.dp
private val PADDING_CONTROLS = 72.dp
private val ATTRIBUTION_TOP = 110.dp
private const val ROUTE_DRAW_MS = 1_700
private const val CHIP_ALPHA = 0.82f
private const val LIVE_MIN_ALPHA = 0.35f
private const val LIVE_PULSE_MS = 900
