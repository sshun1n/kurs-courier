package ru.kurs.courier.domain.route

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.kurs.courier.domain.model.Contact
import ru.kurs.courier.domain.model.GeoPoint
import ru.kurs.courier.domain.model.Order
import ru.kurs.courier.domain.model.Payment
import ru.kurs.courier.domain.model.RouteSegment
import ru.kurs.courier.domain.model.TimeWindow
import ru.kurs.courier.domain.model.Traffic
import java.time.Duration
import java.time.LocalTime

/** Проверки планировщика на прямой линии, где лучший порядок очевиден. */
class RoutePlannerTest {

    private val planner = RoutePlanner(StraightRouter, serviceTime = Duration.ZERO)
    private val start = GeoPoint(48.48, 135.00)
    private val departure = LocalTime.of(14, 0)

    /** Точки на одной линии объезжаются по порядку удаления. */
    @Test
    fun optimizeVisitsPointsAlongTheLine() = runTest {
        val near = orderAt("near", 0.01)
        val middle = orderAt("middle", 0.02)
        val far = orderAt("far", 0.03)

        val route = planner.optimize(start, departure, listOf(far, near, middle))

        assertEquals(listOf("near", "middle", "far"), route.map { it.id })
    }

    /** Новый заказ встаёт между соседями, а не в конец. */
    @Test
    fun insertPutsOrderBetweenNeighbours() = runTest {
        val near = orderAt("near", 0.01)
        val far = orderAt("far", 0.03)
        val middle = orderAt("middle", 0.02)

        val route = planner.insert(start, departure, listOf(near, far), middle)

        assertEquals(listOf("near", "middle", "far"), route.map { it.id })
    }

    /** Прибытие после конца окна считается опозданием. */
    @Test
    fun planReportsLateness() = runTest {
        val tight = orderAt("tight", 0.05, window = TimeWindow(LocalTime.of(13, 0), LocalTime.of(14, 0)))

        val plan = planner.plan(start, departure, listOf(tight))

        assertTrue(plan.legs.single().isLate)
    }

    /** Заказ на долготе [lon] со свободным окном по умолчанию. */
    private fun orderAt(
        id: String,
        lonOffset: Double,
        window: TimeWindow = TimeWindow(LocalTime.MIN, LocalTime.MAX),
    ) = Order(
        id = id,
        kind = "",
        place = id,
        address = "",
        point = GeoPoint(start.lat, start.lon + lonOffset),
        window = window,
        items = emptyList(),
        payment = Payment.Online,
        contact = Contact("", ""),
        note = "",
        packages = 1,
        weightKg = 1.0,
    )

    /** Едет по прямой со скоростью 10 м/с без пробок. */
    private object StraightRouter : Router {
        override suspend fun matrix(points: List<GeoPoint>): TravelMatrix = TravelMatrix(
            points,
            points.map { from -> points.map { to -> from.distanceTo(to) / SPEED } },
            points.map { from -> points.map { to -> from.distanceTo(to) } },
        )

        override suspend fun route(points: List<GeoPoint>): List<List<RouteSegment>> =
            points.zipWithNext { from, to ->
                val meters = from.distanceTo(to)
                listOf(RouteSegment(from, to, Traffic.FREE, meters, Duration.ofSeconds((meters / SPEED).toLong())))
            }

        private const val SPEED = 10.0
    }
}
