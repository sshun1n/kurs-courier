package ru.kurs.courier

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import ru.kurs.courier.api.KursArea
import ru.kurs.courier.data.location.AndroidLocationSource
import ru.kurs.courier.data.remote.KursApi
import ru.kurs.courier.data.remote.RemoteOrderServer
import ru.kurs.courier.data.remote.SessionRepository
import ru.kurs.courier.data.routing.FallbackRouter
import ru.kurs.courier.data.routing.OsrmClient
import ru.kurs.courier.data.routing.OsrmRouter
import ru.kurs.courier.data.routing.TrafficModel
import ru.kurs.courier.data.shift.ShiftRepository
import ru.kurs.courier.domain.route.CachedRouter
import ru.kurs.courier.domain.route.RoutePlanner
import ru.kurs.courier.notifications.ShiftNotifications
import java.time.Clock

/** Ручная сборка зависимостей: сервер заказов, маршрутизатор, геопозиция, уведомления. */
class AppContainer(context: Context) {

    private val clock: Clock = Clock.systemDefaultZone()
    private val api = KursApi(SERVER_URL)

    /** Корутины, живущие всё время работы приложения. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val router = FallbackRouter(OsrmRouter(OsrmClient(OSRM_URL), TrafficModel(clock)))
    private val planner = RoutePlanner(CachedRouter(router))

    /** Вход курьера и токен смены. */
    val sessions = SessionRepository(api)

    /** Маршрутизатор недоступен, маршруты считаются приблизительно. */
    val isRoutingOffline: StateFlow<Boolean> = router.isOffline

    /** Системные уведомления. */
    val notifications = ShiftNotifications(context)

    /** Смена курьера. */
    val shiftRepository = ShiftRepository(
        server = RemoteOrderServer(api, sessions, clock),
        planner = planner,
        area = KursArea.NIZHNY_NOVGOROD,
        location = AndroidLocationSource(context),
        clock = clock,
        scope = scope,
    )

    private companion object {
        /** Сервер заказов «КУРС» (LXC 113 за Traefik). */
        const val SERVER_URL = "https://kurs.sshunin.ru"

        /** Публичный демо-сервер OSRM: для учебного проекта; для работы нужен свой. */
        const val OSRM_URL = "https://router.project-osrm.org"
    }
}
