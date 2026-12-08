package ru.kurs.server.orders

import ru.kurs.courier.domain.model.Contact
import ru.kurs.courier.domain.model.Order
import ru.kurs.courier.domain.model.OrderItem
import ru.kurs.courier.domain.model.Payment
import ru.kurs.courier.domain.model.ServiceArea
import ru.kurs.courier.domain.model.TimeWindow
import java.time.Clock
import java.time.Duration
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import kotlin.random.Random

/** Собирает случайные заказы для реальных организаций из зоны склада. */
class OrderGenerator(
    places: List<Place>,
    area: ServiceArea,
    private val clock: Clock,
    private val random: Random,
) {
    private val candidates = places.filter { area.acceptsOrderAt(it.point) }.shuffled(random).toMutableList()
    private var lastNumber = FIRST_NUMBER + random.nextInt(NUMBER_SPREAD)

    /** Остались организации, которым ещё не отправляли заказ. */
    fun hasMore(): Boolean = candidates.isNotEmpty()

    /** Следующий заказ: новая организация, случайный состав, оплата и окно доставки. */
    fun next(): Order {
        val place = candidates.removeAt(0)
        lastNumber += 1 + random.nextInt(MAX_NUMBER_GAP)
        val items = itemsFor(place)
        return Order(
            id = "К-$lastNumber",
            kind = place.kind,
            place = place.name,
            address = place.address,
            point = place.point,
            window = window(),
            items = items,
            payment = payment(),
            contact = Contact(OrderCatalog.contacts.random(random), maskedPhone()),
            note = OrderCatalog.notes.random(random),
            packages = items.size + random.nextInt(MAX_EXTRA_PACKAGES),
            weightKg = (MIN_WEIGHT_KG + random.nextDouble() * WEIGHT_SPREAD_KG).roundToTenths(),
        )
    }

    /** От двух до пяти разных товаров, которые подходят виду организации. */
    private fun itemsFor(place: Place): List<OrderItem> {
        val pool = OrderCatalog.itemsByGroup.getValue(place.group)
        val count = (MIN_ITEMS + random.nextInt(MAX_ITEMS - MIN_ITEMS + 1)).coerceAtMost(pool.size)
        return pool.shuffled(random).take(count).map { item ->
            OrderItem(item.name, item.sku, 1 + random.nextInt(item.maxQuantity), item.unit)
        }
    }

    /** Чаще безнал по договору, реже наличные или онлайн. */
    private fun payment(): Payment = when (random.nextInt(PERCENT)) {
        in 0 until CONTRACT_SHARE -> Payment.Contract
        in CONTRACT_SHARE until CONTRACT_SHARE + CASH_SHARE -> Payment.Cash(MIN_CASH + random.nextLong(CASH_SPREAD) / CASH_STEP * CASH_STEP)
        else -> Payment.Online
    }

    /** Телефон с нижегородским кодом и скрытой серединой. */
    private fun maskedPhone(): String {
        val prefix = OrderCatalog.phonePrefixes.random(random)
        return "$prefix ••• %02d %02d".format(random.nextInt(PHONE_PAIR), random.nextInt(PHONE_PAIR))
    }

    /** Двухчасовое окно, начинающееся с ближайшего получаса или чуть позже. */
    private fun window(): TimeWindow {
        val now = LocalTime.now(clock)
        val halfHour = now.truncatedTo(ChronoUnit.HOURS).plusMinutes(if (now.minute >= HALF_HOUR) HALF_HOUR.toLong() else 0)
        val start = halfHour.plusMinutes(HALF_HOUR.toLong() * random.nextInt(MAX_START_SHIFT))
        return TimeWindow(start, start.plus(WINDOW_LENGTH))
    }

    private fun Double.roundToTenths(): Double = Math.round(this * TENTHS) / TENTHS

    private companion object {
        const val FIRST_NUMBER = 24_100
        const val NUMBER_SPREAD = 40
        const val MAX_NUMBER_GAP = 4
        const val MIN_ITEMS = 2
        const val MAX_ITEMS = 5
        const val MAX_EXTRA_PACKAGES = 3
        const val MIN_WEIGHT_KG = 2.0
        const val WEIGHT_SPREAD_KG = 45.0
        const val PERCENT = 100
        const val CONTRACT_SHARE = 50
        const val CASH_SHARE = 30
        const val MIN_CASH = 900L
        const val CASH_SPREAD = 14_000L
        const val CASH_STEP = 10L
        const val PHONE_PAIR = 100
        const val HALF_HOUR = 30
        const val MAX_START_SHIFT = 4
        const val TENTHS = 10.0
        val WINDOW_LENGTH: Duration = Duration.ofHours(2)
    }
}
