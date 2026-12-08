package ru.kurs.courier.data.routing

import org.json.JSONArray
import org.json.JSONObject
import ru.kurs.courier.domain.model.GeoPoint
import ru.kurs.courier.domain.model.RouteSegment
import ru.kurs.courier.domain.route.Router
import ru.kurs.courier.domain.route.TravelMatrix
import java.time.Duration
import kotlin.math.roundToLong

/** Маршруты по реальным дорогам OpenStreetMap через OSRM; пробки добавляет [traffic]. */
class OsrmRouter(
    private val client: OsrmClient,
    private val traffic: TrafficModel,
) : Router {

    /** Матрица времени одним запросом `table`; время умножается на средний коэффициент пробок. */
    override suspend fun matrix(points: List<GeoPoint>): TravelMatrix {
        val json = client.get("table", points, "annotations=duration,distance")
        val slowdown = traffic.averageSlowdown()
        return TravelMatrix(
            points = points,
            seconds = json.getJSONArray("durations").toMatrix().map { row -> row.map { it * slowdown } },
            meters = json.getJSONArray("distances").toMatrix(),
        )
    }

    /** Путь одним запросом `route`: полная геометрия, разбитая на перегоны и участки между узлами дорог. */
    override suspend fun route(points: List<GeoPoint>): List<List<RouteSegment>> {
        val json = client.get("route", points, "overview=full&geometries=geojson&annotations=distance,duration")
        val route = json.getJSONArray("routes").getJSONObject(0)
        val nodes = route.getJSONObject("geometry").getJSONArray("coordinates").toPoints()
        val legs = route.getJSONArray("legs")
        var nodeIndex = 0
        return (0 until legs.length()).map { legIndex ->
            val annotation = legs.getJSONObject(legIndex).getJSONObject("annotation")
            val segments = segmentsOf(annotation, nodes, nodeIndex)
            nodeIndex += annotation.getJSONArray("distance").length()
            segments
        }
    }

    /** Участки перегона: узлы с [firstNode], длина и время из аннотации, загрузка из модели пробок. */
    private fun segmentsOf(annotation: JSONObject, nodes: List<GeoPoint>, firstNode: Int): List<RouteSegment> {
        val distances = annotation.getJSONArray("distance")
        val durations = annotation.getJSONArray("duration")
        return (0 until distances.length()).map { i ->
            val from = nodes[firstNode + i]
            val to = nodes[firstNode + i + 1]
            val meters = distances.getDouble(i)
            val freeSeconds = durations.getDouble(i)
            val freeSpeed = if (freeSeconds > 0) meters / freeSeconds * KMH_PER_MS else 0.0
            val level = traffic.trafficAt(from, freeSpeed)
            RouteSegment(from, to, level, meters, Duration.ofMillis((freeSeconds * traffic.slowdown(level) * MS_PER_SECOND).roundToLong()))
        }
    }

    private fun JSONArray.toMatrix(): List<List<Double>> =
        (0 until length()).map { row -> getJSONArray(row).let { cells -> (0 until cells.length()).map { cells.optDouble(it, UNREACHABLE) } } }

    private fun JSONArray.toPoints(): List<GeoPoint> =
        (0 until length()).map { getJSONArray(it).let { pair -> GeoPoint(lat = pair.getDouble(1), lon = pair.getDouble(0)) } }

    private companion object {
        const val KMH_PER_MS = 3.6
        const val MS_PER_SECOND = 1_000
        /** Недостижимая пара получает большое время, чтобы планировщик её избегал. */
        const val UNREACHABLE = 86_400.0
    }
}
