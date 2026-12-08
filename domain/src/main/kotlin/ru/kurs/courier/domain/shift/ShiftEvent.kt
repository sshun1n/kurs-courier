package ru.kurs.courier.domain.shift

import ru.kurs.courier.domain.model.Order
import java.time.Duration
import java.time.LocalTime

/** Заметное событие смены, о котором стоит сказать курьеру. */
sealed interface ShiftEvent {

    /** Сервер прислал заказ, он встал в маршрут на место [position] и удлинил его на [extraTime]. */
    data class OrderAdded(val order: Order, val position: Int, val extraTime: Duration) : ShiftEvent

    /** Заказ вручён; [next] — следующая точка или null, если маршрут пройден. */
    data class Delivered(val order: Order, val next: Order?) : ShiftEvent

    /** Курьер поменял порядок объезда, новый финиш в [finish]. */
    data class RouteApplied(val finish: LocalTime) : ShiftEvent

    /** Курьер отметил проблему с заказом. */
    data class ProblemReported(val order: Order, val reason: ProblemReason) : ShiftEvent
}
