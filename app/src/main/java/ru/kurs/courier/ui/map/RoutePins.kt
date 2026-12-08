package ru.kurs.courier.ui.map

import ru.kurs.courier.domain.model.RoutePlan
import ru.kurs.courier.domain.model.RouteSegment
import ru.kurs.courier.domain.model.Traffic
import ru.kurs.courier.domain.shift.ShiftState
import kotlin.math.roundToInt

/** Метки для карты: вручённые заказы и точки маршрута по порядку. */
fun routePins(plan: RoutePlan?, shift: ShiftState?, selectedId: String?): List<MapPin> {
    val delivered = shift?.deliveries.orEmpty().mapNotNull { delivery ->
        shift?.orders?.get(delivery.orderId)?.let { MapPin(it.id, it.point, "", PinStyle.Delivered) }
    }
    val active = plan?.legs.orEmpty().mapIndexed { index, leg ->
        val id = leg.order.id
        val style = when {
            index == 0 -> PinStyle.Next
            id == selectedId -> PinStyle.Selected
            leg.isLate -> PinStyle.Late
            shift?.unseen?.contains(id) == true -> PinStyle.Fresh
            else -> PinStyle.Regular
        }
        MapPin(id, leg.order.point, (index + 1).toString(), style)
    }
    return delivered + active
}

/** Все участки маршрута подряд. */
fun RoutePlan?.allSegments(): List<RouteSegment> = this?.legs.orEmpty().flatMap { it.segments }

/** Балл пробок по маршруту от 1 до 10, как в привычных навигаторах. */
fun trafficScore(plan: RoutePlan?): Int {
    val segments = plan.allSegments()
    val total = segments.sumOf { it.distanceMeters }
    if (total <= 0.0) return MIN_SCORE
    val slow = segments.filter { it.traffic == Traffic.SLOW }.sumOf { it.distanceMeters } / total
    val jam = segments.filter { it.traffic == Traffic.JAM }.sumOf { it.distanceMeters } / total
    return (MIN_SCORE + (MAX_SCORE - MIN_SCORE) * (slow * SLOW_WEIGHT + jam)).roundToInt().coerceIn(MIN_SCORE, MAX_SCORE)
}

private const val MIN_SCORE = 1
private const val MAX_SCORE = 10
private const val SLOW_WEIGHT = 0.5
