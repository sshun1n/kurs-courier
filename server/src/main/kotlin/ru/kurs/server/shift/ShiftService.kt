package ru.kurs.server.shift

import ru.kurs.courier.domain.model.Order
import ru.kurs.courier.domain.model.ServiceArea
import ru.kurs.courier.domain.shift.ProblemReason
import ru.kurs.server.orders.OrderGenerator
import ru.kurs.server.orders.Place
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import kotlin.random.Random

/** Сколько заказов выдавать и как часто присылать новые. */
data class ShiftTiming(
    val initialOrders: Int = 7,
    val maxAdded: Int = 5,
    val minGap: Duration = Duration.ofSeconds(30),
    val maxGap: Duration = Duration.ofSeconds(60),
)

/** Смена глазами сервера: когда началась и какие заказы назначены. */
data class ShiftSnapshot(val startedAt: Instant, val orders: List<Order>)

/**
 * Смены курьеров. Новые заказы «приходят», когда наступило их время: сервер добавляет их
 * при очередном опросе телефона, поэтому фоновые таймеры не нужны. Хранится в памяти.
 */
class ShiftService(
    private val places: List<Place>,
    private val area: ServiceArea,
    private val clock: Clock,
    private val random: Random = Random.Default,
    private val timing: ShiftTiming = ShiftTiming(),
) {
    private val shifts = HashMap<String, ActiveShift>()

    /** Начинает смену или возвращает уже идущую: повторный вход не сбрасывает заказы. */
    @Synchronized
    fun start(personnelNumber: String): ShiftSnapshot {
        val shift = shifts.getOrPut(personnelNumber) { newShift() }
        return shift.snapshot()
    }

    /** Текущая смена с заказами, чьё время пришло; null, если смена не начата. */
    @Synchronized
    fun current(personnelNumber: String): ShiftSnapshot? {
        val shift = shifts[personnelNumber] ?: return null
        shift.addDueOrders()
        return shift.snapshot()
    }

    /** Отмечает вручение; false, если такого заказа в смене нет. */
    @Synchronized
    fun markDelivered(personnelNumber: String, orderId: String, at: LocalTime): Boolean =
        shifts[personnelNumber]?.mark(orderId, "delivered $at") ?: false

    /** Отмечает проблему; false, если такого заказа в смене нет. */
    @Synchronized
    fun markProblem(personnelNumber: String, orderId: String, reason: ProblemReason): Boolean =
        shifts[personnelNumber]?.mark(orderId, "problem $reason") ?: false

    /** Закрывает смену. */
    @Synchronized
    fun end(personnelNumber: String) {
        shifts.remove(personnelNumber)
    }

    private fun newShift(): ActiveShift {
        val generator = OrderGenerator(places, area, clock, random)
        val orders = MutableList(timing.initialOrders) { generator.next() }
        return ActiveShift(clock.instant(), generator, orders, nextGap())
    }

    private fun nextGap(): Duration =
        Duration.ofMillis(random.nextLong(timing.minGap.toMillis(), timing.maxGap.toMillis() + 1))

    /** Идущая смена одного курьера. */
    private inner class ActiveShift(
        val startedAt: Instant,
        val generator: OrderGenerator,
        val orders: MutableList<Order>,
        firstGap: Duration,
    ) {
        private var nextOrderAt: Instant = startedAt.plus(firstGap)
        private var added = 0
        private val statuses = HashMap<String, String>()

        /** Добавляет все заказы, время которых уже наступило. */
        fun addDueOrders() {
            val now = clock.instant()
            while (!now.isBefore(nextOrderAt) && added < timing.maxAdded && generator.hasMore()) {
                orders += generator.next()
                added++
                nextOrderAt = nextOrderAt.plus(nextGap())
            }
        }

        fun mark(orderId: String, status: String): Boolean {
            if (orders.none { it.id == orderId }) return false
            statuses[orderId] = status
            return true
        }

        fun snapshot() = ShiftSnapshot(startedAt, orders.toList())
    }
}
