package ru.kurs.server.orders

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import ru.kurs.courier.api.KursJson
import ru.kurs.courier.domain.model.GeoPoint

/** Чем организация занимается; от этого зависит, что ей везут. */
enum class PlaceGroup { FOOD, PHARMACY, RETAIL, OFFICE, SERVICE }

/** Реальная организация из OpenStreetMap, куда сервер может отправить заказ. */
data class Place(
    val name: String,
    val kind: String,
    val group: PlaceGroup,
    val address: String,
    val point: GeoPoint,
)

/** Строка файла `places_nn.json`, который готовит `tools/osm_places.py`. */
@Serializable
private data class PlaceRecord(
    @SerialName("n") val name: String,
    @SerialName("k") val kind: String,
    @SerialName("g") val group: PlaceGroup,
    @SerialName("a") val address: String,
    val lat: Double,
    val lon: Double,
)

/** Организации Нижнего Новгорода из ресурса сервера. Данные © участники OpenStreetMap, ODbL. */
object PlaceCatalog {

    /** Все организации из файла. */
    fun load(): List<Place> {
        val json = PlaceCatalog::class.java.getResource("/places_nn.json")?.readText() ?: error("Нет файла организаций")
        return KursJson.decodeFromString(ListSerializer(PlaceRecord.serializer()), json)
            .map { Place(it.name, it.kind, it.group, it.address, GeoPoint(it.lat, it.lon)) }
    }
}
