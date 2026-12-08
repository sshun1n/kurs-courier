package ru.kurs.server.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import ru.kurs.courier.api.ApiPaths
import ru.kurs.courier.api.DeliveryReport
import ru.kurs.courier.api.ErrorCodes
import ru.kurs.courier.api.ErrorDto
import ru.kurs.courier.api.LoginRequest
import ru.kurs.courier.api.LoginResponse
import ru.kurs.courier.api.ProblemReport
import ru.kurs.courier.api.ShiftDto
import ru.kurs.courier.api.toDto
import ru.kurs.courier.api.toLocalTime
import ru.kurs.courier.domain.shift.ProblemReason
import ru.kurs.server.auth.CourierDirectory
import ru.kurs.server.auth.LoginThrottle
import ru.kurs.server.auth.SessionStore
import ru.kurs.server.shift.ShiftService
import ru.kurs.server.shift.ShiftSnapshot

/** Всё, что нужно обработчикам запросов. */
class ServerServices(
    val couriers: CourierDirectory,
    val sessions: SessionStore,
    val throttle: LoginThrottle,
    val shifts: ShiftService,
)

/** Маршруты API: вход, смена, отчёты по заказам. */
fun Route.kursRoutes(services: ServerServices) {
    get(ApiPaths.HEALTH) { call.respondText("ok") }
    post(ApiPaths.LOGIN) { call.login(services) }
    post(ApiPaths.SHIFT_START) {
        val courier = call.courierOrReject(services) ?: return@post
        call.respond(services.shifts.start(courier).toDto())
    }
    get(ApiPaths.SHIFT) {
        val courier = call.courierOrReject(services) ?: return@get
        val shift = services.shifts.current(courier)
        if (shift == null) call.fail(HttpStatusCode.NotFound, ErrorCodes.NO_SHIFT, "Смена не начата") else call.respond(shift.toDto())
    }
    post(ApiPaths.SHIFT_END) {
        val courier = call.courierOrReject(services) ?: return@post
        services.shifts.end(courier)
        call.respond(HttpStatusCode.NoContent)
    }
    post("/api/v1/orders/{id}/delivered") {
        val courier = call.courierOrReject(services) ?: return@post
        val report = call.receive<DeliveryReport>()
        val found = services.shifts.markDelivered(courier, call.orderId(), report.deliveredAt.toLocalTime())
        call.respondMarked(found)
    }
    post("/api/v1/orders/{id}/problem") {
        val courier = call.courierOrReject(services) ?: return@post
        val reason = ProblemReason.entries.find { it.name == call.receive<ProblemReport>().reason }
        if (reason == null) {
            call.fail(HttpStatusCode.BadRequest, ErrorCodes.BAD_REQUEST, "Неизвестная причина")
            return@post
        }
        call.respondMarked(services.shifts.markProblem(courier, call.orderId(), reason))
    }
}

/** Вход: проверка номера и PIN с защитой от подбора. */
private suspend fun ApplicationCall.login(services: ServerServices) {
    val request = receive<LoginRequest>()
    if (services.throttle.isBlocked(request.personnelNumber)) {
        fail(HttpStatusCode.TooManyRequests, ErrorCodes.TOO_MANY_ATTEMPTS, "Слишком много попыток, подождите 10 минут")
        return
    }
    val courier = services.couriers.verify(request.personnelNumber, request.pin)
    if (courier == null) {
        services.throttle.recordFailure(request.personnelNumber)
        fail(HttpStatusCode.Unauthorized, ErrorCodes.INVALID_CREDENTIALS, "Неверный табельный номер или PIN")
        return
    }
    services.throttle.reset(request.personnelNumber)
    respond(LoginResponse(services.sessions.open(courier.personnelNumber), courier.toDto()))
}

/** Табельный номер по токену; если токена нет или он истёк — ответ 401 и null. */
private suspend fun ApplicationCall.courierOrReject(services: ServerServices): String? {
    val token = request.headers[ApiPaths.AUTH_HEADER]?.removePrefix(ApiPaths.BEARER)?.trim()
    val courier = token?.let(services.sessions::personnelNumberOf)
    if (courier == null) fail(HttpStatusCode.Unauthorized, ErrorCodes.UNAUTHORIZED, "Нужно войти заново")
    return courier
}

private suspend fun ApplicationCall.respondMarked(found: Boolean) {
    if (found) respond(HttpStatusCode.NoContent) else fail(HttpStatusCode.NotFound, ErrorCodes.NOT_FOUND, "Заказ не найден в смене")
}

private suspend fun ApplicationCall.fail(status: HttpStatusCode, code: String, message: String) =
    respond(status, ErrorDto(code, message))

private fun ApplicationCall.orderId(): String = parameters["id"].orEmpty()

private fun ShiftSnapshot.toDto() = ShiftDto(startedAt.toString(), orders.map { it.toDto() })
