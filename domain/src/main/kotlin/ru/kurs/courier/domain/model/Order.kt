package ru.kurs.courier.domain.model

import java.time.LocalTime

/** Заказ, который курьер везёт клиенту. */
data class Order(
    val id: String,
    val kind: String,
    val place: String,
    val address: String,
    val point: GeoPoint,
    val window: TimeWindow,
    val items: List<OrderItem>,
    val payment: Payment,
    val contact: Contact,
    val note: String,
    val packages: Int,
    val weightKg: Double,
)

/** Позиция в составе заказа, которую курьер сверяет при вручении. */
data class OrderItem(
    val name: String,
    val sku: String,
    val quantity: Int,
    val unit: String,
)

/** Интервал, в который клиент ждёт доставку. */
data class TimeWindow(val start: LocalTime, val end: LocalTime)

/** Получатель заказа; телефон приходит с сервера уже замаскированным. */
data class Contact(val name: String, val maskedPhone: String)

/** Способ оплаты заказа. */
sealed interface Payment {

    /** Курьер принимает наличные при вручении. */
    data class Cash(val amountRub: Long) : Payment

    /** Клиент уже оплатил онлайн. */
    data object Online : Payment

    /** Безналичный расчёт по договору с организацией. */
    data object Contract : Payment
}
