package ru.kurs.courier.api

import kotlinx.serialization.Serializable

/** Адреса API сервера заказов. */
object ApiPaths {
    const val HEALTH = "/health"
    const val LOGIN = "/api/v1/auth/login"
    const val SHIFT = "/api/v1/shift"
    const val SHIFT_START = "/api/v1/shift/start"
    const val SHIFT_END = "/api/v1/shift/end"

    /** Отчёт о вручении заказа. */
    fun delivered(orderId: String) = "/api/v1/orders/$orderId/delivered"

    /** Отчёт о проблеме с заказом. */
    fun problem(orderId: String) = "/api/v1/orders/$orderId/problem"

    /** Заголовок с токеном смены: `Authorization: Bearer <токен>`. */
    const val AUTH_HEADER = "Authorization"
    const val BEARER = "Bearer "
}

/** Вход: табельный номер и PIN. */
@Serializable
data class LoginRequest(val personnelNumber: String, val pin: String)

/** Ответ на вход: токен для остальных запросов и профиль курьера. */
@Serializable
data class LoginResponse(val token: String, val courier: CourierDto)

/** Профиль курьера. */
@Serializable
data class CourierDto(
    val personnelNumber: String,
    val fullName: String,
    val initials: String,
    val vehicle: String,
    val plate: String,
)

/** Смена: когда началась и все заказы, назначенные на неё. */
@Serializable
data class ShiftDto(
    val startedAt: String,
    val orders: List<OrderDto>,
)

/** Заказ. Время окна — «ЧЧ:ММ» по времени города зоны. */
@Serializable
data class OrderDto(
    val id: String,
    val kind: String,
    val place: String,
    val address: String,
    val lat: Double,
    val lon: Double,
    val windowStart: String,
    val windowEnd: String,
    val items: List<OrderItemDto>,
    val payment: PaymentDto,
    val contactName: String,
    val contactPhone: String,
    val note: String,
    val packages: Int,
    val weightKg: Double,
)

/** Позиция состава. */
@Serializable
data class OrderItemDto(val name: String, val sku: String, val quantity: Int, val unit: String)

/** Оплата: `cash` с суммой, `online` или `contract`. */
@Serializable
data class PaymentDto(val type: String, val amountRub: Long = 0)

/** Отчёт о вручении: время «ЧЧ:ММ». */
@Serializable
data class DeliveryReport(val deliveredAt: String)

/** Отчёт о проблеме: код причины. */
@Serializable
data class ProblemReport(val reason: String)

/** Ошибка: машинный код и текст для человека. */
@Serializable
data class ErrorDto(val code: String, val message: String)

/** Коды ошибок API. */
object ErrorCodes {
    const val INVALID_CREDENTIALS = "invalid_credentials"
    const val TOO_MANY_ATTEMPTS = "too_many_attempts"
    const val UNAUTHORIZED = "unauthorized"
    const val NO_SHIFT = "no_shift"
    const val NOT_FOUND = "not_found"
    const val BAD_REQUEST = "bad_request"
}
