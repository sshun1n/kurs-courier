package ru.kurs.courier.domain.shift

import ru.kurs.courier.domain.model.GeoPoint
import ru.kurs.courier.domain.model.Order
import ru.kurs.courier.domain.model.Payment
import java.time.Instant
import java.time.LocalTime

/** Статус заказа глазами курьера. */
enum class OrderStatus { WAITING, NEXT, DELIVERED, PROBLEM }

/** Причина, по которой заказ не удаётся вручить. */
enum class ProblemReason { NO_ANSWER, NO_ACCESS, MISMATCH, DAMAGED }

/** Факт вручения заказа. */
data class Delivery(
    val orderId: String,
    val at: LocalTime,
    val onTime: Boolean,
    val distanceMeters: Double,
)

/** Смена курьера целиком. Неизменяема: каждый переход возвращает новую копию. */
data class ShiftState(
    val position: GeoPoint,
    val isStarted: Boolean = false,
    val startedAt: Instant? = null,
    val orders: Map<String, Order> = emptyMap(),
    val route: List<String> = emptyList(),
    val deliveries: List<Delivery> = emptyList(),
    val checkedItems: Map<String, Set<Int>> = emptyMap(),
    val problems: Map<String, ProblemReason> = emptyMap(),
    val unseen: Set<String> = emptySet(),
    val lastSync: Instant? = null,
    val liveLocation: GeoPoint? = null,
    val isLiveInCity: Boolean = false,
) {
    /** Откуда строить маршрут: от телефона, если курьер в городе, иначе от последней известной точки. */
    val routeStart: GeoPoint get() = liveLocation?.takeIf { isLiveInCity } ?: position

    /** Заказы, которые ещё предстоит развезти, в порядке маршрута. */
    val routeOrders: List<Order> get() = route.mapNotNull(orders::get)

    /** Наличные, принятые за смену. */
    val cashCollectedRub: Long
        get() = deliveries.sumOf { (orders[it.orderId]?.payment as? Payment.Cash)?.amountRub ?: 0L }

    /** Пробег до вручённых заказов в метрах. */
    val distanceDrivenMeters: Double get() = deliveries.sumOf { it.distanceMeters }

    /** Доля заказов, вручённых в окно клиента; null, пока вручений нет. */
    val onTimeShare: Double?
        get() = if (deliveries.isEmpty()) null else deliveries.count { it.onTime }.toDouble() / deliveries.size

    /** Вручение заказа или null. */
    fun deliveryOf(orderId: String): Delivery? = deliveries.find { it.orderId == orderId }

    /** Номера сверенных позиций заказа. */
    fun checkedOf(orderId: String): Set<Int> = checkedItems[orderId].orEmpty()

    /** Все позиции заказа сверены, можно вручать. */
    fun isFullyChecked(orderId: String): Boolean =
        orders[orderId]?.let { checkedOf(orderId).size == it.items.size } ?: false

    /** Статус заказа: вручён, проблема, следующий по маршруту или ожидает. */
    fun statusOf(orderId: String): OrderStatus = when {
        deliveryOf(orderId) != null -> OrderStatus.DELIVERED
        orderId in problems -> OrderStatus.PROBLEM
        route.firstOrNull() == orderId -> OrderStatus.NEXT
        else -> OrderStatus.WAITING
    }

    /** Телефон сообщил новую геопозицию; [inCity] — курьер в городе зоны. */
    fun withLiveLocation(point: GeoPoint, inCity: Boolean): ShiftState = copy(liveLocation = point, isLiveInCity = inCity)

    /** Смена началась в [at]. */
    fun started(at: Instant): ShiftState = copy(isStarted = true, startedAt = at)

    /** Сервер назначил заказы; [ordered] уже в порядке объезда. */
    fun withAssigned(ordered: List<Order>, at: Instant): ShiftState = copy(
        orders = orders + ordered.associateBy(Order::id),
        route = ordered.map(Order::id),
        lastSync = at,
    )

    /** Сервер прислал [order]; [newRoute] — порядок объезда уже с ним. */
    fun withAdded(order: Order, newRoute: List<Order>, at: Instant): ShiftState = copy(
        orders = orders + (order.id to order),
        route = newRoute.map(Order::id).filter { deliveryOf(it) == null },
        unseen = unseen + order.id,
        lastSync = at,
    )

    /** Курьер задал свой порядок; заказы, пришедшие во время правки, остаются в конце. */
    fun withRoute(ordered: List<Order>): ShiftState {
        val chosen = ordered.map(Order::id).filter { it in route }
        return copy(route = chosen + (route - chosen.toSet()))
    }

    /** Отметка позиции [index] заказа сверенной или снятие отметки. */
    fun toggledItem(orderId: String, index: Int): ShiftState {
        val checked = checkedOf(orderId)
        val next = if (index in checked) checked - index else checked + index
        return copy(checkedItems = checkedItems + (orderId to next))
    }

    /** У заказа проблема; он остаётся в маршруте до решения. */
    fun withProblem(orderId: String, reason: ProblemReason): ShiftState =
        copy(problems = problems + (orderId to reason))

    /** Курьер открыл новый заказ, отметка «новый» снимается. */
    fun seen(orderId: String): ShiftState = copy(unseen = unseen - orderId)

    /** Заказ вручён в [at]; курьер оказывается в точке заказа. */
    fun withDelivery(orderId: String, at: LocalTime, distanceMeters: Double): ShiftState {
        val order = orders[orderId] ?: return this
        val delivery = Delivery(orderId, at, onTime = !at.isAfter(order.window.end), distanceMeters)
        return copy(
            deliveries = deliveries + delivery,
            route = route - orderId,
            position = order.point,
            problems = problems - orderId,
            unseen = unseen - orderId,
        )
    }
}
