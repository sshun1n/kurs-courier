package ru.kurs.courier.ui.shift

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.kurs.courier.data.remote.SessionRepository
import ru.kurs.courier.data.shift.ShiftRepository
import ru.kurs.courier.domain.model.Courier
import ru.kurs.courier.domain.orders.ServerStatus
import ru.kurs.courier.domain.shift.ShiftState

/** Состояние вкладки «Смена». */
data class ShiftUiState(
    val courier: Courier?,
    val shift: ShiftState,
    val server: ServerStatus,
) {
    /** Вручено заказов. */
    val deliveredCount: Int get() = shift.deliveries.size

    /** Всего заказов за смену. */
    val totalCount: Int get() = shift.orders.size

    /** Доля вручённых вовремя в процентах; пока вручений нет — 100. */
    val onTimePercent: Int get() = ((shift.onTimeShare ?: 1.0) * PERCENT).toInt()

    private companion object {
        const val PERCENT = 100
    }
}

/** Итоги смены и её закрытие. */
class ShiftViewModel(
    private val repository: ShiftRepository,
    private val sessions: SessionRepository,
) : ViewModel() {

    /** Состояние для отрисовки. */
    val uiState: StateFlow<ShiftUiState> =
        combine(sessions.session, repository.state, repository.serverStatus) { session, shift, server ->
            ShiftUiState(session?.courier, shift, server)
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            ShiftUiState(sessions.session.value?.courier, repository.state.value, repository.serverStatus.value),
        )

    /** Закрывает смену на сервере, выходит из сессии и сообщает [onClosed]. */
    fun endShift(onClosed: () -> Unit) {
        viewModelScope.launch {
            repository.endShift()
            sessions.logout()
            onClosed()
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
