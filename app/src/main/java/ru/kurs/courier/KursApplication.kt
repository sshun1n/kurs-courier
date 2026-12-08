package ru.kurs.courier

import android.app.Application
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import org.maplibre.android.MapLibre
import ru.kurs.courier.core.format.Formats
import ru.kurs.courier.domain.shift.ShiftEvent
import ru.kurs.courier.notifications.ShiftService

/** Приложение: зависимости, карта, уведомления и служба смены на всё время жизни процесса. */
class KursApplication : Application() {

    /** Зависимости приложения. */
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        MapLibre.getInstance(this)
        container = AppContainer(this)
        container.notifications.createChannels()
        notifyAboutNewOrders()
        keepServiceWithShift()
    }

    /** Новый заказ, пока приложение свёрнуто, — системное уведомление; на экране его покажет баннер. */
    private fun notifyAboutNewOrders() {
        container.scope.launch {
            container.shiftRepository.events.filterIsInstance<ShiftEvent.OrderAdded>().collect { event ->
                if (!isInForeground()) {
                    container.notifications.showNewOrder(event.order, event.position, Formats.wholeMinutes(event.extraTime))
                }
            }
        }
    }

    /** Служба работает ровно столько, сколько идёт смена. */
    private fun keepServiceWithShift() {
        container.scope.launch {
            container.shiftRepository.state
                .map { it.isStarted }
                .distinctUntilChanged()
                .onEach { started -> if (started) ShiftService.start(this@KursApplication) else ShiftService.stop(this@KursApplication) }
                .collect()
        }
    }

    private fun isInForeground(): Boolean =
        ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
}
