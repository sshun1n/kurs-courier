package ru.kurs.courier.ui.order

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import ru.kurs.courier.data.shift.ShiftRepository
import ru.kurs.courier.domain.model.Order
import ru.kurs.courier.domain.model.RouteLeg
import ru.kurs.courier.domain.model.RoutePlan
import ru.kurs.courier.domain.shift.Delivery
import ru.kurs.courier.domain.shift.OrderStatus
import ru.kurs.courier.domain.shift.ProblemReason
import ru.kurs.courier.domain.shift.ShiftState

/** Состояние экрана заказа. */
data class OrderUiState(
    val order: Order?,
    val status: OrderStatus = OrderStatus.WAITING,
    val position: Int? = null,
    val routeSize: Int = 0,
    val leg: RouteLeg? = null,
    val delivery: Delivery? = null,
    val checked: Set<Int> = emptySet(),
) {
    /** Все позиции сверены, можно вручать. */
    val isFullyChecked: Boolean get() = order != null && checked.size == order.items.size
}

/** Заказ: сверка состава, вручение и проблемы. */
class OrderViewModel(
    private val orderId: String,
    private val repository: ShiftRepository,
) : ViewModel() {

    init {
        repository.markSeen(orderId)
    }

    /** Состояние для отрисовки. */
    val uiState: StateFlow<OrderUiState> = combine(repository.state, repository.plan, ::buildState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), buildState(repository.state.value, repository.plan.value))

    /** Отметить позицию сверенной или снять отметку. */
    fun toggleItem(index: Int) {
        if (uiState.value.delivery == null) repository.toggleItem(orderId, index)
    }

    /** Заказ вручён клиенту. */
    fun deliver() = repository.deliver(orderId)

    /** Не получается вручить. */
    fun reportProblem(reason: ProblemReason) = repository.reportProblem(orderId, reason)

    private fun buildState(shift: ShiftState, plan: RoutePlan?): OrderUiState {
        val index = plan?.indexOf(orderId) ?: -1
        return OrderUiState(
            order = shift.orders[orderId],
            status = shift.statusOf(orderId),
            position = index.takeIf { it >= 0 }?.plus(1),
            routeSize = plan?.legs?.size ?: 0,
            leg = plan?.legOf(orderId),
            delivery = shift.deliveryOf(orderId),
            checked = shift.checkedOf(orderId),
        )
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
