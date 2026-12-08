package ru.kurs.courier.domain.shift

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.kurs.courier.domain.model.Contact
import ru.kurs.courier.domain.model.GeoPoint
import ru.kurs.courier.domain.model.Order
import ru.kurs.courier.domain.model.OrderItem
import ru.kurs.courier.domain.model.Payment
import ru.kurs.courier.domain.model.TimeWindow
import java.time.Instant
import java.time.LocalTime

/** Переходы состояния смены. */
class ShiftStateTest {

    private val depot = GeoPoint(48.47, 135.06)
    private val first = order("A", Payment.Cash(1_500))
    private val second = order("B", Payment.Online)
    private val assigned = ShiftState(position = depot).withAssigned(listOf(first, second), Instant.EPOCH)

    /** Вручение убирает заказ из маршрута, переносит курьера и учитывает наличные. */
    @Test
    fun deliveryMovesCourierAndCountsCash() {
        val state = assigned.withDelivery("A", LocalTime.of(14, 30), distanceMeters = 800.0)

        assertEquals(listOf("B"), state.route)
        assertEquals(first.point, state.position)
        assertEquals(1_500L, state.cashCollectedRub)
        assertEquals(OrderStatus.DELIVERED, state.statusOf("A"))
        assertEquals(OrderStatus.NEXT, state.statusOf("B"))
    }

    /** Заказ готов к вручению, только когда сверены все позиции. */
    @Test
    fun fullCheckRequiresEveryItem() {
        val partly = assigned.toggledItem("A", 0)
        val fully = partly.toggledItem("A", 1)

        assertFalse(partly.isFullyChecked("A"))
        assertTrue(fully.isFullyChecked("A"))
    }

    /** Заказ, пришедший во время правки порядка, не теряется. */
    @Test
    fun customRouteKeepsOrdersAddedMeanwhile() {
        val third = order("C", Payment.Online)
        val withNew = assigned.withAdded(third, listOf(first, second, third), Instant.EPOCH)

        val state = withNew.withRoute(listOf(second, first))

        assertEquals(listOf("B", "A", "C"), state.route)
    }

    /** Заказ с двумя позициями и окном до 15:00. */
    private fun order(id: String, payment: Payment) = Order(
        id = id,
        kind = "",
        place = id,
        address = "",
        point = GeoPoint(depot.lat + id.hashCode() % 10 * 0.001, depot.lon),
        window = TimeWindow(LocalTime.of(14, 0), LocalTime.of(15, 0)),
        items = listOf(OrderItem("x", "1", 1, "шт"), OrderItem("y", "2", 1, "шт")),
        payment = payment,
        contact = Contact("", ""),
        note = "",
        packages = 1,
        weightKg = 1.0,
    )
}
