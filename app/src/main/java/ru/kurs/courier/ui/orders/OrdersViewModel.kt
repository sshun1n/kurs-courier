package ru.kurs.courier.ui.orders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import ru.kurs.courier.data.shift.ShiftRepository
import ru.kurs.courier.domain.model.Order
import ru.kurs.courier.domain.model.RoutePlan
import ru.kurs.courier.domain.shift.OrderStatus
import ru.kurs.courier.domain.shift.ShiftState
import java.time.LocalTime

/** Фильтр списка заказов. */
enum class OrdersFilter { ALL, ACTIVE, DELIVERED, PROBLEMS }

/** Карточка заказа в списке. */
data class OrderCard(
    val order: Order,
    val position: Int?,
    val status: OrderStatus,
    val arrival: LocalTime?,
    val isLate: Boolean,
    val deliveredAt: LocalTime?,
    val isUnseen: Boolean,
)

/** Состояние списка заказов. */
data class OrdersUiState(
    val filter: OrdersFilter = OrdersFilter.ALL,
    val cards: List<OrderCard> = emptyList(),
    val counts: Map<OrdersFilter, Int> = emptyMap(),
)

/** Список заказов смены с фильтрами. */
class OrdersViewModel(repository: ShiftRepository) : ViewModel() {

    private val filter = MutableStateFlow(OrdersFilter.ALL)

    /** Состояние для отрисовки. */
    val uiState: StateFlow<OrdersUiState> = combine(repository.state, repository.plan, filter, ::buildState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), buildState(repository.state.value, repository.plan.value, OrdersFilter.ALL))

    /** Курьер выбрал фильтр. */
    fun selectFilter(value: OrdersFilter) {
        filter.value = value
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L

        /** Карточки по маршруту, затем вручённые; счётчики для каждого фильтра. */
        fun buildState(shift: ShiftState, plan: RoutePlan?, filter: OrdersFilter): OrdersUiState {
            val active = shift.routeOrders.map { card(it, shift, plan) }
            val delivered = shift.deliveries.mapNotNull { shift.orders[it.orderId] }.map { card(it, shift, plan) }
            val problems = active.filter { it.status == OrderStatus.PROBLEM }
            val cards = when (filter) {
                OrdersFilter.ALL -> active + delivered
                OrdersFilter.ACTIVE -> active
                OrdersFilter.DELIVERED -> delivered
                OrdersFilter.PROBLEMS -> problems
            }
            val counts = mapOf(
                OrdersFilter.ALL to active.size + delivered.size,
                OrdersFilter.ACTIVE to active.size,
                OrdersFilter.DELIVERED to delivered.size,
                OrdersFilter.PROBLEMS to problems.size,
            )
            return OrdersUiState(filter, cards, counts)
        }

        private fun card(order: Order, shift: ShiftState, plan: RoutePlan?): OrderCard {
            val leg = plan?.legOf(order.id)
            return OrderCard(
                order = order,
                position = plan?.indexOf(order.id)?.takeIf { it >= 0 }?.plus(1),
                status = shift.statusOf(order.id),
                arrival = leg?.arrival,
                isLate = leg?.isLate == true,
                deliveredAt = shift.deliveryOf(order.id)?.at,
                isUnseen = order.id in shift.unseen,
            )
        }
    }
}
