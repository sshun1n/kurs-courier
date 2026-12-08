package ru.kurs.courier.domain.model

/** Зона работы курьеров: склад и радиус, в котором принимаются заказы и учитывается геопозиция. */
data class ServiceArea(
    val name: String,
    val depot: GeoPoint,
    val depotLabel: String,
    val ordersRadiusMeters: Double,
    val cityRadiusMeters: Double,
) {
    /** Заказ с такой точкой можно отдать курьеру этой зоны. */
    fun acceptsOrderAt(point: GeoPoint): Boolean = depot.distanceTo(point) <= ordersRadiusMeters

    /** Курьер в этом городе, и маршрут можно строить от его геопозиции. */
    fun isInCity(point: GeoPoint): Boolean = depot.distanceTo(point) <= cityRadiusMeters
}
