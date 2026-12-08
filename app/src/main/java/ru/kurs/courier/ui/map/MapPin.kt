package ru.kurs.courier.ui.map

import ru.kurs.courier.domain.model.GeoPoint

/** Метка точки на карте. */
data class MapPin(
    val id: String,
    val point: GeoPoint,
    val label: String,
    val style: PinStyle,
)

/** Вид метки по смыслу точки. */
enum class PinStyle { Next, Selected, Late, Fresh, Regular, Delivered }
