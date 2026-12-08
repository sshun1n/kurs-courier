package ru.kurs.courier.api

import ru.kurs.courier.domain.model.GeoPoint
import ru.kurs.courier.domain.model.ServiceArea
import java.time.ZoneId

/** Зона работы курьеров: общая для сервера и приложения, чтобы склад и радиусы совпадали. */
object KursArea {

    /** Нижний Новгород: склад на площади Горького, заказы в радиусе нагорной части. */
    val NIZHNY_NOVGOROD = ServiceArea(
        name = "Нижний Новгород",
        depot = GeoPoint(56.31359, 43.99369),
        depotLabel = "Склад, пл. Горького",
        ordersRadiusMeters = 4_000.0,
        cityRadiusMeters = 40_000.0,
    )

    /** Часовой пояс зоны: в нём считаются окна доставки. */
    val ZONE: ZoneId = ZoneId.of("Europe/Moscow")
}
