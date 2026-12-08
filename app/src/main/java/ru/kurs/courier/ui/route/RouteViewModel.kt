package ru.kurs.courier.ui.route

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import ru.kurs.courier.data.shift.ShiftRepository
import ru.kurs.courier.domain.model.RouteLeg
import ru.kurs.courier.domain.model.RoutePlan
import ru.kurs.courier.domain.model.ServiceArea
import ru.kurs.courier.domain.orders.ServerStatus
import ru.kurs.courier.domain.shift.ShiftState

/** Состояние экрана маршрута. */
data class RouteUiState(
    val shift: ShiftState,
    val area: ServiceArea,
    val plan: RoutePlan? = null,
    val selectedId: String? = null,
    val showTraffic: Boolean = true,
    val isRoutingOffline: Boolean = false,
    val server: ServerStatus = ServerStatus(),
) {
    /** Выбранная точка или следующая по маршруту. */
    val focusedLeg: RouteLeg? get() = plan?.legOf(selectedId) ?: plan?.legs?.firstOrNull()

    /** Меняется только при смене порядка точек: по нему маршрут перерисовывается с анимацией. */
    val routeKey: String get() = plan?.legs.orEmpty().joinToString(",") { it.order.id }

    /** Заказы с сервера ещё не пришли. */
    val isWaitingForOrders: Boolean get() = shift.orders.isEmpty()

    /** Все заказы смены вручены. */
    val isRouteDone: Boolean get() = shift.orders.isNotEmpty() && shift.route.isEmpty()

    /** Геопозиция известна, но курьер не в городе зоны: маршрут строится от склада. */
    val isOutsideCity: Boolean get() = shift.liveLocation != null && !shift.isLiveInCity
}

/** Экран маршрута: карта, выбранная точка и пробки. */
class RouteViewModel(
    private val repository: ShiftRepository,
    routingOffline: StateFlow<Boolean>,
) : ViewModel() {

    private val selectedId = MutableStateFlow<String?>(null)
    private val showTraffic = MutableStateFlow(true)

    /** Состояние для отрисовки. */
    val uiState: StateFlow<RouteUiState> =
        combine(
            combine(repository.state, repository.plan, repository.serverStatus, ::Triple),
            selectedId,
            showTraffic,
            routingOffline,
        ) { (shift, plan, server), selected, traffic, offline ->
            RouteUiState(shift, repository.serviceArea, plan, selected, traffic, offline, server)
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            RouteUiState(repository.state.value, repository.serviceArea, repository.plan.value),
        )

    /** Курьер нажал на точку на карте или в списке. */
    fun select(orderId: String) {
        selectedId.value = orderId
    }

    /** Показать или скрыть цвета пробок. */
    fun toggleTraffic() = showTraffic.update { !it }

    /** Ехать сначала в выбранную точку. */
    fun makeNext(orderId: String) {
        repository.moveToFront(orderId)
        selectedId.value = orderId
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
