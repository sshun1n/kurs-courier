package ru.kurs.courier.data.remote

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import ru.kurs.courier.api.ErrorCodes
import ru.kurs.courier.api.toDomain
import ru.kurs.courier.domain.model.Courier
import java.io.IOException

/** Вошедший курьер и его токен смены. */
data class Session(val token: String, val courier: Courier)

/** Итог попытки входа. */
sealed interface LoginResult {

    /** Вход выполнен. */
    data object Success : LoginResult

    /** Неверный табельный номер или PIN. */
    data object InvalidCredentials : LoginResult

    /** Сервер временно заблокировал вход после неверных попыток. */
    data object TooManyAttempts : LoginResult

    /** Сервер недоступен или ответил ошибкой. */
    data class Failed(val message: String) : LoginResult
}

/** Сессия курьера: вход, токен для запросов, выход. Хранится в памяти процесса. */
class SessionRepository(private val api: KursApi) {

    private val _session = MutableStateFlow<Session?>(null)

    /** Текущая сессия или null, если никто не вошёл. */
    val session: StateFlow<Session?> = _session.asStateFlow()

    /** Вход по табельному номеру и PIN. */
    suspend fun login(personnelNumber: String, pin: String): LoginResult = try {
        val response = api.login(personnelNumber, pin)
        _session.value = Session(response.token, response.courier.toDomain())
        LoginResult.Success
    } catch (error: CancellationException) {
        throw error
    } catch (error: ApiException) {
        when (error.code) {
            ErrorCodes.INVALID_CREDENTIALS -> LoginResult.InvalidCredentials
            ErrorCodes.TOO_MANY_ATTEMPTS -> LoginResult.TooManyAttempts
            else -> LoginResult.Failed(error.message.orEmpty())
        }
    } catch (error: IOException) {
        LoginResult.Failed(error.message.orEmpty())
    }

    /** Забывает сессию после закрытия смены. */
    fun logout() {
        _session.value = null
    }
}
