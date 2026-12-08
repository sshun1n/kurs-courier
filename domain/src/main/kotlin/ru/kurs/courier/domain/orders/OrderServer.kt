package ru.kurs.courier.domain.orders

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import ru.kurs.courier.domain.model.Order
import ru.kurs.courier.domain.shift.ProblemReason
import java.time.Instant
import java.time.LocalTime

/** Сервер заказов на время смены: присылает заказы и принимает отчёты курьера. */
interface OrderServer {

    /** Связь с сервером. */
    val status: StateFlow<ServerStatus>

    /** Сначала приходит пакет заказов на смену, затем по одному новые заказы. */
    fun orders(): Flow<OrderEvent>

    /** Сообщает, что заказ вручён в [at]. */
    suspend fun reportDelivered(orderId: String, at: LocalTime)

    /** Сообщает о проблеме с заказом. */
    suspend fun reportProblem(orderId: String, reason: ProblemReason)

    /** Закрывает смену на сервере. */
    suspend fun endShift()
}

/** Связь с сервером: последний удачный ответ и не пора ли войти заново. */
data class ServerStatus(
    val isOnline: Boolean = false,
    val lastContact: Instant? = null,
    val isSessionExpired: Boolean = false,
)

/** Событие от сервера заказов. */
sealed interface OrderEvent {

    /** Заказы, назначенные курьеру на смену. */
    data class Assigned(val orders: List<Order>) : OrderEvent

    /** Новый заказ, добавленный во время смены. */
    data class Added(val order: Order) : OrderEvent
}
