package ru.kurs.courier.data.routing

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONException
import ru.kurs.courier.domain.model.GeoPoint
import ru.kurs.courier.domain.model.RouteSegment
import ru.kurs.courier.domain.model.Traffic
import ru.kurs.courier.domain.route.Router
import ru.kurs.courier.domain.route.TravelMatrix
import java.io.IOException
import java.time.Duration
import kotlin.math.roundToLong

/** Если основной маршрутизатор недоступен, считает по прямой с поправкой на изгибы улиц: приложение не ломается без сети. */
class FallbackRouter(private val primary: Router) : Router {

    private val _isOffline = MutableStateFlow(false)

    /** Последний запрос ушёл в запасной расчёт. */
    val isOffline: StateFlow<Boolean> = _isOffline.asStateFlow()

    override suspend fun matrix(points: List<GeoPoint>): TravelMatrix = withFallback({ primary.matrix(points) }) {
        TravelMatrix(
            points = points,
            seconds = points.map { from -> points.map { to -> estimateSeconds(from, to) } },
            meters = points.map { from -> points.map { to -> roadMeters(from, to) } },
        )
    }

    override suspend fun route(points: List<GeoPoint>): List<List<RouteSegment>> = withFallback({ primary.route(points) }) {
        points.zipWithNext { from, to ->
            listOf(RouteSegment(from, to, Traffic.FREE, roadMeters(from, to), Duration.ofSeconds(estimateSeconds(from, to).roundToLong())))
        }
    }

    private suspend fun <T> withFallback(request: suspend () -> T, estimate: () -> T): T = try {
        request().also { _isOffline.value = false }
    } catch (error: CancellationException) {
        throw error
    } catch (_: IOException) {
        _isOffline.value = true
        estimate()
    } catch (_: JSONException) {
        _isOffline.value = true
        estimate()
    }

    private fun roadMeters(from: GeoPoint, to: GeoPoint): Double = from.distanceTo(to) * DETOUR

    private fun estimateSeconds(from: GeoPoint, to: GeoPoint): Double = roadMeters(from, to) / (CITY_SPEED_KMH / KMH_PER_MS)

    private companion object {
        /** Дорога в городе в среднем длиннее прямой примерно на треть. */
        const val DETOUR = 1.35
        const val CITY_SPEED_KMH = 22.0
        const val KMH_PER_MS = 3.6
    }
}
