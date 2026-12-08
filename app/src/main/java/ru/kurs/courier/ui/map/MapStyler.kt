package ru.kurs.courier.ui.map

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.BackgroundLayer
import org.maplibre.android.style.layers.FillExtrusionLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.Layer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import ru.kurs.courier.core.ui.theme.MapColors

/** Перекрашивает тёмный стиль OpenFreeMap в палитру «КУРС»: чёрная земля, тусклые улицы, без значков заведений. */
object MapStyler {

    /** Стиль-основа; тайлы OpenFreeMap бесплатны и не требуют ключа. */
    const val STYLE_URL = "https://tiles.openfreemap.org/styles/dark"

    /** Применяет палитру ко всем слоям стиля. */
    fun apply(style: Style, colors: MapColors) {
        style.layers.forEach { layer -> restyle(layer, layer.id.lowercase(), colors) }
    }

    private fun restyle(layer: Layer, id: String, colors: MapColors) {
        when (layer) {
            is BackgroundLayer -> layer.setProperties(PropertyFactory.backgroundColor(colors.ground.hex()))
            is FillLayer -> fillColorFor(id, colors)?.let { layer.setProperties(PropertyFactory.fillColor(it.hex())) }
            is LineLayer -> lineColorFor(id, colors)?.let { layer.setProperties(PropertyFactory.lineColor(it.hex())) }
            is FillExtrusionLayer -> layer.setProperties(PropertyFactory.visibility(Property.NONE))
            is SymbolLayer -> restyleLabels(layer, id, colors)
        }
    }

    private fun fillColorFor(id: String, colors: MapColors): Color? = when {
        WATER in id -> colors.water
        "building" in id -> colors.block
        GREENERY.any { it in id } -> colors.park
        else -> null
    }

    private fun lineColorFor(id: String, colors: MapColors): Color? = when {
        WATER in id -> colors.waterEdge
        ROADS.any { it in id } -> if (MAJOR_ROADS.any { it in id }) colors.mainStreet else colors.street
        else -> null
    }

    /** Значки заведений прячем — точки заказов рисуем сами; подписи улиц делаем приглушёнными. */
    private fun restyleLabels(layer: SymbolLayer, id: String, colors: MapColors) {
        if ("poi" in id) {
            layer.setProperties(PropertyFactory.visibility(Property.NONE))
            return
        }
        val color = if (WATER in id) colors.waterLabel else colors.label
        layer.setProperties(PropertyFactory.textColor(color.hex()), PropertyFactory.textHaloColor(colors.ground.hex()))
    }

    private fun Color.hex(): String = String.format("#%06X", toArgb() and RGB_MASK)

    private const val WATER = "water"
    private const val RGB_MASK = 0xFFFFFF
    private val GREENERY = listOf("park", "wood", "grass", "landcover", "forest", "garden")
    private val ROADS = listOf("road", "highway", "bridge", "tunnel", "street")
    private val MAJOR_ROADS = listOf("major", "motorway", "trunk", "primary", "secondary")
}
