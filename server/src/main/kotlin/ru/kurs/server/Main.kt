package ru.kurs.server

import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.respond
import io.ktor.server.routing.routing
import org.slf4j.LoggerFactory
import ru.kurs.courier.api.ErrorCodes
import ru.kurs.courier.api.ErrorDto
import ru.kurs.courier.api.KursArea
import ru.kurs.courier.api.KursJson
import ru.kurs.server.auth.CourierDirectory
import ru.kurs.server.auth.LoginThrottle
import ru.kurs.server.auth.SessionStore
import ru.kurs.server.orders.PlaceCatalog
import ru.kurs.server.routes.ServerServices
import ru.kurs.server.routes.kursRoutes
import ru.kurs.server.shift.ShiftService
import java.time.Clock

/** Запуск сервера: порт из `KURS_PORT`, справочник курьеров из `KURS_COURIERS_FILE` (иначе встроенный тестовый). */
fun main() {
    val port = System.getenv("KURS_PORT")?.toIntOrNull() ?: DEFAULT_PORT
    val services = createServices(System.getenv("KURS_COURIERS_FILE"))
    embeddedServer(Netty, port = port, host = "0.0.0.0") { kursModule(services) }.start(wait = true)
}

/** Собирает зависимости сервера: часы зоны, справочники, смены. */
fun createServices(couriersFile: String?, clock: Clock = Clock.system(KursArea.ZONE)): ServerServices = ServerServices(
    couriers = CourierDirectory.load(couriersFile),
    sessions = SessionStore(clock),
    throttle = LoginThrottle(clock),
    shifts = ShiftService(PlaceCatalog.load(), KursArea.NIZHNY_NOVGOROD, clock),
)

/** Плагины и маршруты приложения Ktor. */
fun Application.kursModule(services: ServerServices) {
    val log = LoggerFactory.getLogger("kurs")
    install(ContentNegotiation) { json(KursJson) }
    install(CallLogging)
    install(StatusPages) {
        exception<BadRequestException> { call, _ ->
            call.respond(HttpStatusCode.BadRequest, ErrorDto(ErrorCodes.BAD_REQUEST, "Неверный запрос"))
        }
        exception<Throwable> { call, error ->
            log.error("Ошибка обработки запроса", error)
            call.respond(HttpStatusCode.InternalServerError, ErrorDto("internal", "Ошибка сервера"))
        }
    }
    routing { kursRoutes(services) }
}

private const val DEFAULT_PORT = 8080
