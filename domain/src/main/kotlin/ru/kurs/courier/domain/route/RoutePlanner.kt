package ru.kurs.courier.domain.route

import ru.kurs.courier.domain.model.GeoPoint
import ru.kurs.courier.domain.model.Order
import ru.kurs.courier.domain.model.RouteLeg
import ru.kurs.courier.domain.model.RoutePlan
import java.time.Duration
import java.time.LocalTime

/** Считает маршрут по заданному порядку, ищет удачный порядок и место для нового заказа. */
class RoutePlanner(
    private val router: Router,
    private val serviceTime: Duration = DEFAULT_SERVICE_TIME,
) {

    /** Маршрут из [start] через [orders] в заданном порядке с выездом в [departure]; путь берётся у маршрутизатора. */
    suspend fun plan(start: GeoPoint, departure: LocalTime, orders: List<Order>): RoutePlan {
        if (orders.isEmpty()) return RoutePlan(start, departure, emptyList(), Duration.ZERO)
        val legSegments = router.route(listOf(start) + orders.map(Order::point))
        var elapsed = Duration.ZERO
        val legs = orders.mapIndexed { index, order ->
            val segments = legSegments[index]
            elapsed = elapsed.plus(segments.totalDuration())
            val arrival = departure.plus(elapsed)
            elapsed = elapsed.plus(serviceTime)
            RouteLeg(order, segments, arrival, latenessAt(order, arrival))
        }
        return RoutePlan(start, departure, legs, elapsed)
    }

    /** Удачный порядок объезда: ближайший сосед, затем улучшение разворотом отрезков (2-opt). */
    suspend fun optimize(start: GeoPoint, departure: LocalTime, orders: List<Order>): List<Order> {
        if (orders.size < 2) return orders
        val matrix = router.matrix(listOf(start) + orders.map(Order::point))
        var best = nearestNeighbour(start, orders, matrix)
        var bestCost = cost(start, departure, best, matrix)
        var improved = true
        var passes = 0
        while (improved && passes++ < MAX_PASSES) {
            improved = false
            for (from in 0 until best.size - 1) {
                for (to in from + 1 until best.size) {
                    val candidate = best.reversedRange(from, to)
                    val candidateCost = cost(start, departure, candidate, matrix)
                    if (candidateCost < bestCost - MIN_GAIN_SECONDS) {
                        best = candidate
                        bestCost = candidateCost
                        improved = true
                    }
                }
            }
        }
        return best
    }

    /** Ставит [order] в [route] туда, где он меньше всего ухудшает маршрут. */
    suspend fun insert(start: GeoPoint, departure: LocalTime, route: List<Order>, order: Order): List<Order> {
        val matrix = router.matrix(listOf(start) + route.map(Order::point) + order.point)
        return (0..route.size)
            .map { position -> route.toMutableList().apply { add(position, order) } }
            .minBy { cost(start, departure, it, matrix) }
    }

    /** Цена порядка в секундах по матрице: время в пути и штраф за опоздания к клиентам. */
    private fun cost(start: GeoPoint, departure: LocalTime, orders: List<Order>, matrix: TravelMatrix): Double {
        var position = start
        var elapsed = Duration.ZERO
        var lateness = Duration.ZERO
        for (order in orders) {
            elapsed = elapsed.plus(matrix.duration(position, order.point))
            lateness = lateness.plus(latenessAt(order, departure.plus(elapsed)))
            elapsed = elapsed.plus(serviceTime)
            position = order.point
        }
        return elapsed.seconds + LATENESS_PENALTY * lateness.seconds
    }

    /** Жадный порядок: каждый раз едем к ближайшей по времени точке. */
    private fun nearestNeighbour(start: GeoPoint, orders: List<Order>, matrix: TravelMatrix): List<Order> {
        val rest = orders.toMutableList()
        val result = ArrayList<Order>(orders.size)
        var position = start
        while (rest.isNotEmpty()) {
            val next = rest.minBy { matrix.duration(position, it.point) }
            result += next
            rest -= next
            position = next.point
        }
        return result
    }

    /** Насколько курьер опоздает к концу окна, если приедет в [arrival]. */
    private fun latenessAt(order: Order, arrival: LocalTime): Duration =
        if (arrival.isAfter(order.window.end)) Duration.between(order.window.end, arrival) else Duration.ZERO

    companion object {
        /** Время на вручение: парковка, подъём, сверка, подпись. */
        val DEFAULT_SERVICE_TIME: Duration = Duration.ofMinutes(7)

        /** Минута опоздания весит как четыре минуты в пути. */
        private const val LATENESS_PENALTY = 4.0
        private const val MAX_PASSES = 40
        private const val MIN_GAIN_SECONDS = 1.0
    }
}

/** Копия списка, где отрезок [from]..[to] развёрнут. */
private fun <T> List<T>.reversedRange(from: Int, to: Int): List<T> =
    subList(0, from) + subList(from, to + 1).asReversed() + subList(to + 1, size)
