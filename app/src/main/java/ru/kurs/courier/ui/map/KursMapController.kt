package ru.kurs.courier.ui.map

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import ru.kurs.courier.domain.model.GeoPoint

/** Отступы карты в пикселях: столько закрывают шапка, кнопки и шторка. */
data class MapPadding(val left: Int, val top: Int, val right: Int, val bottom: Int)

/** Управляет камерой карты: показать маршрут целиком, приблизить, отдалить. */
@Stable
class KursMapController {

    /** Карта после загрузки; до этого null. */
    var map: MapLibreMap? by mutableStateOf(null)
        private set

    private var hasFitted = false

    /** Подключает загруженную карту. */
    fun attach(loaded: MapLibreMap) {
        map = loaded
    }

    /** Показывает все [points] с отступами [padding]; первый раз без анимации. */
    fun fit(points: List<GeoPoint>, padding: MapPadding) {
        val target = map ?: return
        if (points.isEmpty()) return
        val update = if (points.distinct().size == 1) {
            CameraUpdateFactory.newLatLngZoom(points.first().toLatLng(), SINGLE_POINT_ZOOM)
        } else {
            val bounds = LatLngBounds.Builder().includes(points.map { it.toLatLng() }).build()
            CameraUpdateFactory.newLatLngBounds(bounds, padding.left, padding.top, padding.right, padding.bottom)
        }
        if (hasFitted) target.animateCamera(update, FIT_MS) else target.moveCamera(update)
        hasFitted = true
    }

    /** Приблизить или отдалить на [steps] уровней. */
    fun zoomBy(steps: Double) {
        map?.animateCamera(CameraUpdateFactory.zoomBy(steps), ZOOM_MS)
    }

    private companion object {
        const val SINGLE_POINT_ZOOM = 15.0
        const val FIT_MS = 600
        const val ZOOM_MS = 300
    }
}

/** Координаты в формате MapLibre. */
fun GeoPoint.toLatLng(): LatLng = LatLng(lat, lon)
