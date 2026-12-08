package ru.kurs.courier.domain.route

import ru.kurs.courier.domain.model.GeoPoint
import ru.kurs.courier.domain.model.RouteSegment
import java.time.Duration

/** Маршрутизатор: время между точками для подбора порядка и подробный путь для карты. */
interface Router {

    /** Время и расстояние между всеми парами [points]; одним запросом, без геометрии. */
    suspend fun matrix(points: List<GeoPoint>): TravelMatrix

    /** Путь через [points] по порядку: для каждого перегона — его участки. */
    suspend fun route(points: List<GeoPoint>): List<List<RouteSegment>>
}

/** Время и расстояние в пути между всеми парами точек. */
class TravelMatrix(
    points: List<GeoPoint>,
    private val seconds: List<List<Double>>,
    private val meters: List<List<Double>>,
) {
    private val index: Map<GeoPoint, Int> = points.withIndex().associate { it.value to it.index }

    /** Точки, для которых посчитана матрица. */
    val points: Set<GeoPoint> get() = index.keys

    /** Время в пути от [from] до [to]. */
    fun duration(from: GeoPoint, to: GeoPoint): Duration =
        Duration.ofSeconds(seconds[indexOf(from)][indexOf(to)].toLong())

    /** Расстояние от [from] до [to] в метрах. */
    fun distanceMeters(from: GeoPoint, to: GeoPoint): Double = meters[indexOf(from)][indexOf(to)]

    private fun indexOf(point: GeoPoint): Int =
        index[point] ?: throw IllegalArgumentException("Точки нет в матрице: $point")
}

/** Запоминает матрицы и пути, чтобы перестановки точек не обращались к серверу повторно. Вызывается из одного потока. */
class CachedRouter(private val origin: Router) : Router {

    private var lastMatrix: TravelMatrix? = null
    private val routes = LinkedHashMap<List<GeoPoint>, List<List<RouteSegment>>>()

    /** Матрица из кэша, если в ней уже есть все точки; иначе запрос с объединённым набором точек. */
    override suspend fun matrix(points: List<GeoPoint>): TravelMatrix {
        val cached = lastMatrix
        if (cached != null && cached.points.containsAll(points)) return cached
        val union = (cached?.points.orEmpty() + points).toList()
        val request = if (union.size <= MAX_MATRIX_POINTS) union else points.distinct()
        return origin.matrix(request).also { lastMatrix = it }
    }

    /** Путь из кэша или от исходного маршрутизатора; хранит последние пути. */
    override suspend fun route(points: List<GeoPoint>): List<List<RouteSegment>> {
        routes[points]?.let { return it }
        val legs = origin.route(points)
        routes[points] = legs
        if (routes.size > MAX_ROUTES) routes.remove(routes.keys.first())
        return legs
    }

    private companion object {
        const val MAX_MATRIX_POINTS = 60
        const val MAX_ROUTES = 40
    }
}

/** Суммарное время проезда участков. */
fun List<RouteSegment>.totalDuration(): Duration =
    fold(Duration.ZERO) { sum, segment -> sum.plus(segment.duration) }
