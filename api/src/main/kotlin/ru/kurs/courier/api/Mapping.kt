package ru.kurs.courier.api

import kotlinx.serialization.json.Json
import ru.kurs.courier.domain.model.Contact
import ru.kurs.courier.domain.model.Courier
import ru.kurs.courier.domain.model.GeoPoint
import ru.kurs.courier.domain.model.Order
import ru.kurs.courier.domain.model.OrderItem
import ru.kurs.courier.domain.model.Payment
import ru.kurs.courier.domain.model.TimeWindow
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Общие настройки JSON: незнакомые поля пропускаются, чтобы сервер мог добавлять новые без поломки старых приложений. */
val KursJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

private val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/** Время в формате API. */
fun LocalTime.toApi(): String = format(TIME)

/** Время из формата API. */
fun String.toLocalTime(): LocalTime = LocalTime.parse(this, TIME)

/** Заказ для отправки. */
fun Order.toDto() = OrderDto(
    id = id,
    kind = kind,
    place = place,
    address = address,
    lat = point.lat,
    lon = point.lon,
    windowStart = window.start.toApi(),
    windowEnd = window.end.toApi(),
    items = items.map { OrderItemDto(it.name, it.sku, it.quantity, it.unit) },
    payment = payment.toDto(),
    contactName = contact.name,
    contactPhone = contact.maskedPhone,
    note = note,
    packages = packages,
    weightKg = weightKg,
)

/** Заказ из ответа сервера. */
fun OrderDto.toDomain() = Order(
    id = id,
    kind = kind,
    place = place,
    address = address,
    point = GeoPoint(lat, lon),
    window = TimeWindow(windowStart.toLocalTime(), windowEnd.toLocalTime()),
    items = items.map { OrderItem(it.name, it.sku, it.quantity, it.unit) },
    payment = payment.toDomain(),
    contact = Contact(contactName, contactPhone),
    note = note,
    packages = packages,
    weightKg = weightKg,
)

/** Профиль курьера для отправки. */
fun Courier.toDto() = CourierDto(personnelNumber, fullName, initials, vehicle, plate)

/** Профиль курьера из ответа сервера. */
fun CourierDto.toDomain() = Courier(personnelNumber, fullName, initials, vehicle, plate)

private fun Payment.toDto(): PaymentDto = when (this) {
    is Payment.Cash -> PaymentDto(PAYMENT_CASH, amountRub)
    Payment.Online -> PaymentDto(PAYMENT_ONLINE)
    Payment.Contract -> PaymentDto(PAYMENT_CONTRACT)
}

private fun PaymentDto.toDomain(): Payment = when (type) {
    PAYMENT_CASH -> Payment.Cash(amountRub)
    PAYMENT_ONLINE -> Payment.Online
    else -> Payment.Contract
}

private const val PAYMENT_CASH = "cash"
private const val PAYMENT_ONLINE = "online"
private const val PAYMENT_CONTRACT = "contract"
