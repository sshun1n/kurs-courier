package ru.kurs.courier.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import ru.kurs.courier.api.ApiPaths
import ru.kurs.courier.api.DeliveryReport
import ru.kurs.courier.api.ErrorDto
import ru.kurs.courier.api.KursJson
import ru.kurs.courier.api.LoginRequest
import ru.kurs.courier.api.LoginResponse
import ru.kurs.courier.api.ProblemReport
import ru.kurs.courier.api.ShiftDto
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Ответ сервера с ошибкой: HTTP-код и код ошибки API. */
class ApiException(val httpStatus: Int, val code: String?, message: String) : IOException(message)

/** Клиент API сервера заказов «КУРС». Все методы бросают [IOException] при ошибке сети или ответа. */
class KursApi(private val baseUrl: String) {

    /** Вход по табельному номеру и PIN. */
    suspend fun login(personnelNumber: String, pin: String): LoginResponse =
        decode(LoginResponse.serializer(), call("POST", ApiPaths.LOGIN, null, encode(LoginRequest.serializer(), LoginRequest(personnelNumber, pin))))

    /** Начинает смену или возвращает идущую. */
    suspend fun startShift(token: String): ShiftDto = decode(ShiftDto.serializer(), call("POST", ApiPaths.SHIFT_START, token, null))

    /** Текущая смена со всеми заказами. */
    suspend fun shift(token: String): ShiftDto = decode(ShiftDto.serializer(), call("GET", ApiPaths.SHIFT, token, null))

    /** Отчёт о вручении. */
    suspend fun reportDelivered(token: String, orderId: String, report: DeliveryReport) {
        call("POST", ApiPaths.delivered(orderId), token, encode(DeliveryReport.serializer(), report))
    }

    /** Отчёт о проблеме. */
    suspend fun reportProblem(token: String, orderId: String, report: ProblemReport) {
        call("POST", ApiPaths.problem(orderId), token, encode(ProblemReport.serializer(), report))
    }

    /** Закрывает смену. */
    suspend fun endShift(token: String) {
        call("POST", ApiPaths.SHIFT_END, token, null)
    }

    /** Запрос с необязательным JSON-телом; возвращает текст ответа или бросает [ApiException]. */
    private suspend fun call(method: String, path: String, token: String?, body: String?): String = withContext(Dispatchers.IO) {
        val connection = URL(baseUrl + path).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.setRequestProperty("Accept", JSON)
            token?.let { connection.setRequestProperty(ApiPaths.AUTH_HEADER, ApiPaths.BEARER + it) }
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", JSON)
                connection.outputStream.use { it.write(body.toByteArray()) }
            }
            val status = connection.responseCode
            val text = (if (status < HTTP_ERROR) connection.inputStream else connection.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (status >= HTTP_ERROR) throw errorOf(status, text)
            text
        } finally {
            connection.disconnect()
        }
    }

    private fun <T> encode(serializer: KSerializer<T>, value: T): String = KursJson.encodeToString(serializer, value)

    /** Разбор ответа; непонятный ответ — тоже ошибка ввода-вывода, чтобы вызывающий код обрабатывал один тип. */
    private fun <T> decode(serializer: KSerializer<T>, text: String): T = try {
        KursJson.decodeFromString(serializer, text)
    } catch (error: SerializationException) {
        throw IOException("Непонятный ответ сервера", error)
    }

    private fun errorOf(status: Int, text: String): ApiException {
        val error = try {
            KursJson.decodeFromString(ErrorDto.serializer(), text)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
        return ApiException(status, error?.code, error?.message ?: "Ошибка сервера $status")
    }

    private companion object {
        const val TIMEOUT_MS = 15_000
        const val HTTP_ERROR = 400
        const val JSON = "application/json"
    }
}
