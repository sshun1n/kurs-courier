package ru.kurs.courier.data.shift

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.kurs.courier.domain.model.GeoPoint
import ru.kurs.courier.domain.model.Order
import ru.kurs.courier.domain.model.RoutePlan
import ru.kurs.courier.domain.model.ServiceArea
import ru.kurs.courier.domain.location.LocationSource
import ru.kurs.courier.domain.orders.OrderEvent
import ru.kurs.courier.domain.orders.OrderServer
import ru.kurs.courier.domain.orders.ServerStatus
import ru.kurs.courier.domain.route.RoutePlanner
import ru.kurs.courier.domain.shift.ProblemReason
import ru.kurs.courier.domain.shift.ShiftEvent
import ru.kurs.courier.domain.shift.ShiftState
import java.time.Clock
import java.time.LocalTime

/** Единственный источник правды о смене: заказы с сервера, порядок маршрута, сверка и вручения. */
@OptIn(ExperimentalCoroutinesApi::class)
class ShiftRepository(
    private val server: OrderServer,
    private val planner: RoutePlanner,
    private val area: ServiceArea,
    private val location: LocationSource,
    private val clock: Clock,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(ShiftState(position = area.depot))

    /** Текущее состояние смены. */
    val state: StateFlow<ShiftState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<ShiftEvent>(extraBufferCapacity = EVENT_BUFFER)

    /** События, о которых интерфейс сообщает курьеру баннером. */
    val events: SharedFlow<ShiftEvent> = _events.asSharedFlow()

    /** Маршрут по текущему порядку; пересчитывается при каждом изменении и раз в минуту. */
    val plan: StateFlow<RoutePlan?> = combine(_state, minuteTicks()) { shift, _ -> shift }
        .mapLatest { shift -> if (shift.isStarted) planner.plan(shift.routeStart, now(), shift.routeOrders) else null }
        .stateIn(scope, SharingStarted.Eagerly, null)

    private var shiftJob: Job? = null

    /** Зона, где работает курьер. */
    val serviceArea: ServiceArea get() = area

    /** Связь с сервером заказов. */
    val serverStatus: StateFlow<ServerStatus> get() = server.status

    /** Начинает смену: подписывается на заказы с сервера и на геопозицию телефона. */
    fun startShift() {
        if (_state.value.isStarted) return
        _state.update { it.started(clock.instant()) }
        shiftJob = scope.launch {
            launch { server.orders().collect(::onServerEvent) }
            launch { location.locations().collect(::onLocation) }
        }
    }

    /** Закрывает смену на сервере и забывает её данные. */
    suspend fun endShift() {
        shiftJob?.cancel()
        shiftJob = null
        server.endShift()
        _state.value = ShiftState(position = area.depot)
    }

    /** Маршрут для произвольного порядка от того места, откуда сейчас строится маршрут. */
    suspend fun planFor(orders: List<Order>): RoutePlan = planner.plan(_state.value.routeStart, now(), orders)

    /** Лучший найденный порядок для тех же заказов. */
    suspend fun optimized(orders: List<Order>): List<Order> = planner.optimize(_state.value.routeStart, now(), orders)

    /** Отмечает позицию заказа сверенной или снимает отметку. */
    fun toggleItem(orderId: String, index: Int) = _state.update { it.toggledItem(orderId, index) }

    /** Курьер открыл заказ, он больше не новый. */
    fun markSeen(orderId: String) = _state.update { it.seen(orderId) }

    /** Отмечает проблему с заказом. */
    fun reportProblem(orderId: String, reason: ProblemReason) {
        _state.update { it.withProblem(orderId, reason) }
        _state.value.orders[orderId]?.let { _events.tryEmit(ShiftEvent.ProblemReported(it, reason)) }
        scope.launch { server.reportProblem(orderId, reason) }
    }

    /** Применяет порядок объезда, выбранный курьером. */
    fun applyRoute(orders: List<Order>) {
        _state.update { it.withRoute(orders) }
        announceRoute()
    }

    /** Ставит заказ первым в маршруте. */
    fun moveToFront(orderId: String) {
        val current = _state.value.routeOrders
        val order = current.find { it.id == orderId } ?: return
        applyRoute(listOf(order) + (current - order))
    }

    /** Вручает заказ; курьер остаётся в его точке, маршрут пересчитывается от неё. */
    fun deliver(orderId: String) {
        val order = _state.value.orders[orderId] ?: return
        val distance = plan.value?.legOf(orderId)?.distanceMeters ?: 0.0
        val at = now()
        _state.update { it.withDelivery(orderId, at, distance) }
        _events.tryEmit(ShiftEvent.Delivered(order, _state.value.routeOrders.firstOrNull()))
        scope.launch { server.reportDelivered(orderId, at) }
    }

    /** Новая геопозиция; маршрут пересчитывается, только если курьер заметно сдвинулся. */
    private fun onLocation(point: GeoPoint) {
        val shift = _state.value
        val inCity = area.isInCity(point)
        val moved = shift.liveLocation?.distanceTo(point) ?: Double.MAX_VALUE
        if (moved >= REPLAN_DISTANCE_METERS || inCity != shift.isLiveInCity) {
            _state.update { it.withLiveLocation(point, inCity) }
        }
    }

    private suspend fun onServerEvent(event: OrderEvent) {
        when (event) {
            is OrderEvent.Assigned -> {
                val ordered = optimized(event.orders)
                _state.update { it.withAssigned(ordered, clock.instant()) }
            }
            is OrderEvent.Added -> addOrder(event.order)
        }
    }

    /** Ставит новый заказ в самое выгодное место маршрута и сообщает, на сколько он его удлинил. */
    private suspend fun addOrder(order: Order) {
        val current = _state.value.routeOrders
        val before = planFor(current)
        val route = planner.insert(_state.value.routeStart, now(), current, order)
        val after = planFor(route)
        _state.update { it.withAdded(order, route, clock.instant()) }
        _events.emit(ShiftEvent.OrderAdded(order, route.indexOf(order) + 1, after.totalDuration.minus(before.totalDuration)))
    }

    /** Сообщает новый финиш после смены порядка. */
    private fun announceRoute() {
        scope.launch {
            val finish = planFor(_state.value.routeOrders).finish
            _events.emit(ShiftEvent.RouteApplied(finish))
        }
    }

    private fun now(): LocalTime = LocalTime.now(clock)

    /** Сигнал раз в минуту: время прибытия зависит от текущего времени. */
    private fun minuteTicks(): Flow<Unit> = flow {
        while (true) {
            emit(Unit)
            delay(MINUTE_MS)
        }
    }

    private companion object {
        const val EVENT_BUFFER = 8
        const val MINUTE_MS = 60_000L

        /** Сдвиг меньше этого не стоит запроса к маршрутизатору. */
        const val REPLAN_DISTANCE_METERS = 150.0
    }
}
