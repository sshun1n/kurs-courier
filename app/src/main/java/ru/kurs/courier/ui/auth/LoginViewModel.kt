package ru.kurs.courier.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.kurs.courier.data.remote.LoginResult
import ru.kurs.courier.data.remote.SessionRepository
import ru.kurs.courier.data.shift.ShiftRepository

/** Почему не удалось войти. */
sealed interface LoginError {

    /** Неверный табельный номер или PIN. */
    data object InvalidCredentials : LoginError

    /** Слишком много неверных попыток. */
    data object TooManyAttempts : LoginError

    /** Сервер недоступен. */
    data class Network(val details: String) : LoginError
}

/** Поля и ход входа. */
data class LoginUiState(
    val personnelNumber: String = "",
    val pin: String = "",
    val isLoading: Boolean = false,
    val error: LoginError? = null,
    val isSignedIn: Boolean = false,
) {
    /** Оба поля заполнены и запрос не идёт. */
    val canStart: Boolean get() = personnelNumber.isNotEmpty() && pin.length == LoginViewModel.PIN_LENGTH && !isLoading
}

/** Вход в смену: проверка номера и PIN на сервере, затем старт смены. */
class LoginViewModel(
    private val sessions: SessionRepository,
    private val shift: ShiftRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(LoginUiState())

    /** Состояние полей. */
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    /** Табельный номер: только цифры. */
    fun onNumberChange(value: String) = _state.update {
        it.copy(personnelNumber = value.filter(Char::isDigit).take(MAX_NUMBER_LENGTH), error = null)
    }

    /** PIN: только цифры, не длиннее четырёх. */
    fun onPinChange(value: String) = _state.update { it.copy(pin = value.filter(Char::isDigit).take(PIN_LENGTH), error = null) }

    /** Проверяет вход на сервере и при успехе начинает смену. */
    fun start() {
        val current = _state.value
        if (!current.canStart) return
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val result = sessions.login(current.personnelNumber, current.pin)
            if (result == LoginResult.Success) shift.startShift()
            _state.update { it.afterLogin(result) }
        }
    }

    private fun LoginUiState.afterLogin(result: LoginResult): LoginUiState = when (result) {
        LoginResult.Success -> copy(isLoading = false, isSignedIn = true, pin = "")
        LoginResult.InvalidCredentials -> copy(isLoading = false, error = LoginError.InvalidCredentials, pin = "")
        LoginResult.TooManyAttempts -> copy(isLoading = false, error = LoginError.TooManyAttempts, pin = "")
        is LoginResult.Failed -> copy(isLoading = false, error = LoginError.Network(result.message))
    }

    companion object {
        const val PIN_LENGTH = 4
        private const val MAX_NUMBER_LENGTH = 6
    }
}
