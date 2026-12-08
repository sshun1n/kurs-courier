package ru.kurs.courier.domain.location

import kotlinx.coroutines.flow.Flow
import ru.kurs.courier.domain.model.GeoPoint

/** Геопозиция телефона курьера. */
interface LocationSource {

    /** Координаты по мере перемещения; пусто, если доступ к геопозиции не выдан. */
    fun locations(): Flow<GeoPoint>
}
