package ru.kurs.courier.domain.model

import kotlin.math.cos
import kotlin.math.hypot

/** Точка на карте в градусах WGS-84. */
data class GeoPoint(val lat: Double, val lon: Double) {

    /** Расстояние до точки в метрах; для масштабов города плоского приближения достаточно. */
    fun distanceTo(other: GeoPoint): Double {
        val northSouth = (other.lat - lat) * METERS_PER_DEGREE
        val eastWest = (other.lon - lon) * METERS_PER_DEGREE * cos(Math.toRadians((lat + other.lat) / 2))
        return hypot(northSouth, eastWest)
    }

    companion object {
        /** Длина одного градуса широты в метрах. */
        const val METERS_PER_DEGREE = 111_320.0
    }
}
