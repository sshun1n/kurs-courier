package ru.kurs.server

import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.kurs.courier.api.ApiPaths
import ru.kurs.courier.api.KursJson
import ru.kurs.courier.api.LoginResponse
import ru.kurs.courier.api.ShiftDto
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** Сценарии API: вход, смена, новые заказы по времени, защита от подбора PIN. */
class ServerTest {

    private val clock = MutableClock(Instant.parse("2026-12-08T09:00:00Z"))

    /** Без токена заказы не отдаются. */
    @Test
    fun shiftRequiresToken() = withServer {
        assertEquals(HttpStatusCode.Unauthorized, client.get(ApiPaths.SHIFT).status)
    }

    /** Верный PIN даёт токен, смена начинается с семи заказов, со временем приходят новые. */
    @Test
    fun loginStartAndNewOrders() = withServer {
        val token = login("0417", "1234")
        val start = KursJson.decodeFromString(ShiftDto.serializer(), authorized(token) { client.post(ApiPaths.SHIFT_START, it) }.bodyAsText())
        assertEquals(7, start.orders.size)

        clock.advance(Duration.ofMinutes(2))
        val later = KursJson.decodeFromString(ShiftDto.serializer(), authorized(token) { client.get(ApiPaths.SHIFT, it) }.bodyAsText())
        assertTrue(later.orders.size > start.orders.size)
    }

    /** После пяти неверных PIN вход блокируется даже с верным. */
    @Test
    fun throttlesPinGuessing() = withServer {
        repeat(5) { assertEquals(HttpStatusCode.Unauthorized, postLogin("0417", "0000").status) }
        assertEquals(HttpStatusCode.TooManyRequests, postLogin("0417", "1234").status)
    }

    private fun withServer(block: suspend ApplicationTestBuilder.() -> Unit) = testApplication {
        application { kursModule(createServices(couriersFile = null, clock = clock)) }
        block()
    }

    private suspend fun ApplicationTestBuilder.postLogin(number: String, pin: String): HttpResponse =
        client.post(ApiPaths.LOGIN) {
            contentType(ContentType.Application.Json)
            setBody("""{"personnelNumber":"$number","pin":"$pin"}""")
        }

    private suspend fun ApplicationTestBuilder.login(number: String, pin: String): String =
        KursJson.decodeFromString(LoginResponse.serializer(), postLogin(number, pin).bodyAsText()).token

    private suspend fun authorized(
        token: String,
        request: suspend (HttpRequestBuilder.() -> Unit) -> HttpResponse,
    ): HttpResponse = request { header(ApiPaths.AUTH_HEADER, ApiPaths.BEARER + token) }

    /** Часы, которые тест двигает вручную. */
    private class MutableClock(private var now: Instant) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = this
        override fun instant(): Instant = now
        fun advance(by: Duration) {
            now = now.plus(by)
        }
    }
}
