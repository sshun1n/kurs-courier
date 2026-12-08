package ru.kurs.courier.ui.route.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.kurs.courier.data.shift.ShiftRepository
import ru.kurs.courier.domain.model.Order
import ru.kurs.courier.domain.model.RoutePlan

/** Расчёт черновика рядом с текущим и лучшим найденным маршрутом. */
data class EditorPreview(
    val draft: RoutePlan,
    val current: RoutePlan,
    val optimal: RoutePlan,
) {
    /** Сколько точек черновика вне окна клиента. */
    val lateCount: Int get() = draft.legs.count { it.isLate }
}

/** Редактор порядка объезда: курьер двигает точки, итоги пересчитываются сразу. */
@OptIn(ExperimentalCoroutinesApi::class)
class RouteEditorViewModel(private val repository: ShiftRepository) : ViewModel() {

    private val _draft = MutableStateFlow(repository.state.value.routeOrders)

    /** Порядок в черновике; меняется мгновенно, чтобы список успевал за пальцем. */
    val draft: StateFlow<List<Order>> = _draft.asStateFlow()

    /** Итоги черновика; считаются в фоне и чуть отстают от перетаскивания. */
    val preview: StateFlow<EditorPreview?> = combine(_draft, repository.plan.filterNotNull()) { draft, current -> draft to current }
        .mapLatest { (draft, current) ->
            EditorPreview(
                draft = repository.planFor(draft),
                current = current,
                optimal = repository.planFor(repository.optimized(draft)),
            )
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch { repository.state.collect { shift -> _draft.update { it.syncedWith(shift.routeOrders) } } }
    }

    /** Перенос точки с места [from] на место [to]. */
    fun move(from: Int, to: Int) = _draft.update { orders ->
        orders.toMutableList().apply { add(to, removeAt(from)) }
    }

    /** Вернуть порядок, который сейчас в маршруте. */
    fun reset() {
        _draft.value = repository.state.value.routeOrders
    }

    /** Подставить лучший найденный порядок. */
    fun optimize() {
        viewModelScope.launch { _draft.value = repository.optimized(_draft.value) }
    }

    /** Сохранить черновик как маршрут. */
    fun apply() = repository.applyRoute(_draft.value)
}

/** Порядок черновика без вручённых заказов и с новыми заказами в конце. */
private fun List<Order>.syncedWith(active: List<Order>): List<Order> {
    val activeIds = active.map(Order::id).toSet()
    val kept = filter { it.id in activeIds }
    val keptIds = kept.map(Order::id).toSet()
    return kept + active.filter { it.id !in keptIds }
}
