package ru.kurs.courier.domain.model

import java.time.Duration
import java.time.LocalTime

/** Загруженность участка дороги. */
enum class Traffic { FREE, SLOW, JAM }

/** Прямой участок пути с одной загруженностью. */
data class RouteSegment(
    val from: GeoPoint,
    val to: GeoPoint,
    val traffic: Traffic,
    val distanceMeters: Double,
    val duration: Duration,
)

/** Путь до одной точки маршрута и расчётное прибытие на неё. */
data class RouteLeg(
    val order: Order,
    val segments: List<RouteSegment>,
    val arrival: LocalTime,
    val lateness: Duration,
) {
    /** Длина пути до точки в метрах. */
    val distanceMeters: Double get() = segments.sumOf { it.distanceMeters }

    /** Курьер не успевает к концу окна клиента. */
    val isLate: Boolean get() = lateness > LATENESS_TOLERANCE

    private companion object {
        /** Опоздание меньше этого считаем погрешностью расчёта. */
        val LATENESS_TOLERANCE: Duration = Duration.ofSeconds(30)
    }
}

/** Рассчитанный маршрут: точки по порядку, пути между ними и итоговое время. */
data class RoutePlan(
    val start: GeoPoint,
    val departure: LocalTime,
    val legs: List<RouteLeg>,
    val totalDuration: Duration,
) {
    /** Общая длина маршрута в метрах. */
    val distanceMeters: Double get() = legs.sumOf { it.distanceMeters }

    /** Время, когда курьер закончит последнюю точку. */
    val finish: LocalTime get() = departure.plus(totalDuration)

    /** Сумма опозданий по всем точкам. */
    val totalLateness: Duration get() = legs.fold(Duration.ZERO) { sum, leg -> sum.plus(leg.lateness) }

    /** Заказы в порядке объезда. */
    val orders: List<Order> get() = legs.map { it.order }

    /** Путь до заказа или null, если заказа нет в маршруте. */
    fun legOf(orderId: String?): RouteLeg? = legs.find { it.order.id == orderId }

    /** Номер заказа в маршруте с нуля или -1. */
    fun indexOf(orderId: String): Int = legs.indexOfFirst { it.order.id == orderId }
}
