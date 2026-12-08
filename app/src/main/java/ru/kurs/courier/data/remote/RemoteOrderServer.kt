package ru.kurs.courier.data.remote

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import ru.kurs.courier.api.DeliveryReport
import ru.kurs.courier.api.ProblemReport
import ru.kurs.courier.api.ShiftDto
import ru.kurs.courier.api.toApi
import ru.kurs.courier.api.toDomain
import ru.kurs.courier.domain.orders.OrderEvent
import ru.kurs.courier.domain.orders.OrderServer
import ru.kurs.courier.domain.orders.ServerStatus
import ru.kurs.courier.domain.shift.ProblemReason
import java.io.IOException
import java.net.HttpURLConnection
import java.time.Clock
import java.time.LocalTime

/** Сервер заказов по сети: телефон опрашивает смену раз в [pollMillis] и узнаёт о новых заказах по их номерам. */
class RemoteOrderServer(
    private val api: KursApi,
    private val sessions: SessionRepository,
    private val clock: Clock,
    private val pollMillis: Long = DEFAULT_POLL_MS,
) : OrderServer {

    private val _status = MutableStateFlow(ServerStatus())
    override val status: StateFlow<ServerStatus> = _status.asStateFlow()

    /** Первый ответ — пакет заказов на смену, дальше по одному новые. Ошибки сети не рвут поток: опрос продолжается. */
    override fun orders(): Flow<OrderEvent> = flow {
        val known = HashSet<String>()
        while (true) {
            request { token -> api.shiftOrStart(token) }?.let { emitNew(it, known) }
            delay(pollMillis)
        }
    }

    override suspend fun reportDelivered(orderId: String, at: LocalTime) {
        request { api.reportDelivered(it, orderId, DeliveryReport(at.toApi())) }
    }

    override suspend fun reportProblem(orderId: String, reason: ProblemReason) {
        request { api.reportProblem(it, orderId, ProblemReport(reason.name)) }
    }

    override suspend fun endShift() {
        request { api.endShift(it) }
        _status.value = ServerStatus()
    }

    /** Текущая смена; если сервер её не знает (например, его перезапустили), начинает заново. */
    private suspend fun KursApi.shiftOrStart(token: String): ShiftDto = try {
        shift(token)
    } catch (error: ApiException) {
        if (error.httpStatus == HttpURLConnection.HTTP_NOT_FOUND) startShift(token) else throw error
    }

    /** Новые заказы смены: первый раз все сразу, потом только незнакомые номера. */
    private suspend fun FlowCollector<OrderEvent>.emitNew(shift: ShiftDto, known: MutableSet<String>) {
        val fresh = shift.orders.filter { it.id !in known }
        if (fresh.isEmpty()) return
        if (known.isEmpty()) emit(OrderEvent.Assigned(fresh.map { it.toDomain() })) else fresh.forEach { emit(OrderEvent.Added(it.toDomain())) }
        known += fresh.map { it.id }
    }

    /** Запрос с токеном сессии; ошибку сети записывает в статус связи и возвращает null. */
    private suspend fun <T> request(call: suspend (String) -> T): T? {
        val token = sessions.session.value?.token ?: return null
        return try {
            call(token).also { _status.value = ServerStatus(isOnline = true, lastContact = clock.instant()) }
        } catch (error: CancellationException) {
            throw error
        } catch (error: IOException) {
            Log.w(TAG, "Сервер не ответил: ${error.message}")
            val expired = (error as? ApiException)?.httpStatus == HttpURLConnection.HTTP_UNAUTHORIZED
            _status.update { it.copy(isOnline = false, isSessionExpired = expired) }
            null
        }
    }

    private companion object {
        const val TAG = "KursServer"
        const val DEFAULT_POLL_MS = 10_000L
    }
}
