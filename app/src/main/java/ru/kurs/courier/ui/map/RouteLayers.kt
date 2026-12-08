package ru.kurs.courier.ui.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonOptions
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import ru.kurs.courier.R
import ru.kurs.courier.core.ui.theme.KursColors
import ru.kurs.courier.domain.model.GeoPoint
import ru.kurs.courier.domain.model.RouteSegment
import ru.kurs.courier.domain.model.Traffic
import kotlin.math.pow

/**
 * Слои «КУРС» внутри MapLibre: маршрут, метки, склад и курьер рисует видеокарта вместе с тайлами.
 * Анимации меняют только свойства слоёв (градиент, радиус), без пересчёта геометрии.
 */
class RouteLayers(
    private val context: Context,
    private val style: Style,
    private val colors: KursColors,
) {
    private val density = context.resources.displayMetrics.density
    private val routeSource = GeoJsonSource(ROUTE, GeoJsonOptions().withLineMetrics(true))
    private val nextSource = GeoJsonSource(NEXT)
    private val pinSource = GeoJsonSource(PINS)
    private val courierSource = GeoJsonSource(COURIER)
    private val depotSource = GeoJsonSource(DEPOT)
    private val pixelFont: Typeface? = ResourcesCompat.getFont(context, R.font.handjet)

    private var runs: List<Pair<Float, Traffic>> = emptyList()
    private var showTraffic = true
    private var progress = 1f
    private var pins: List<MapPin> = emptyList()

    init {
        listOf(routeSource, nextSource, pinSource, courierSource, depotSource).forEach(style::addSource)
        style.addImage(DEPOT_ICON, depotBitmap())
        addLayers()
    }

    /** Новый маршрут: одна линия, цвета пробок задаются градиентом вдоль неё. */
    fun setRoute(segments: List<RouteSegment>, showTraffic: Boolean) {
        this.showTraffic = showTraffic
        runs = trafficRuns(segments)
        routeSource.setGeoJson(lineFeature(segments))
        applyProgress()
    }

    /** Доля прорисованного маршрута от 0 до 1; метки выскакивают по очереди. */
    fun setProgress(value: Float) {
        progress = value.coerceIn(0f, 1f)
        applyProgress()
        pinSource.setGeoJson(pinFeatures())
    }

    /** Пунктир к следующей точке. */
    fun setNextLeg(segments: List<RouteSegment>) {
        nextSource.setGeoJson(lineFeature(segments))
    }

    /** Метки точек; картинки с номерами рисуются один раз на каждый вид и номер. */
    fun setPins(value: List<MapPin>) {
        pins = value
        value.forEach { pin ->
            val name = iconName(pin)
            if (style.getImage(name) == null) style.addImage(name, pinBitmap(pin))
        }
        pinSource.setGeoJson(pinFeatures())
    }

    /** Курьер и склад. */
    fun setPlaces(courier: GeoPoint, depot: GeoPoint) {
        courierSource.setGeoJson(Point.fromLngLat(courier.lon, courier.lat))
        depotSource.setGeoJson(Point.fromLngLat(depot.lon, depot.lat))
    }

    /** Кольцо вокруг курьера расходится и гаснет; [phase] от 0 до 1. */
    fun pulse(phase: Float) {
        style.getLayer(COURIER_RING)?.setProperties(
            PropertyFactory.circleRadius(COURIER_RADIUS * (1 + COURIER_RING_GROWTH * phase)),
            PropertyFactory.circleStrokeOpacity((1 - phase) * RING_ALPHA),
        )
    }

    /** Номер метки под пальцем или null. */
    fun pinAt(map: MapLibreMap, screen: PointF): String? {
        val radius = PIN_HIT_DP * density
        val area = RectF(screen.x - radius, screen.y - radius, screen.x + radius, screen.y + radius)
        return map.queryRenderedFeatures(area, PINS_LAYER).firstOrNull()?.getStringProperty(PROP_ID)
    }

    private fun addLayers() {
        val round = arrayOf(PropertyFactory.lineCap(Property.LINE_CAP_ROUND), PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND))
        style.addLayer(LineLayer(ROUTE_GLOW, ROUTE).withProperties(*round, PropertyFactory.lineWidth(UNDER_WIDTH * GLOW_SCALE)))
        style.addLayer(LineLayer(ROUTE_UNDER, ROUTE).withProperties(*round, PropertyFactory.lineWidth(UNDER_WIDTH)))
        style.addLayer(LineLayer(ROUTE_LINE, ROUTE).withProperties(*round, PropertyFactory.lineWidth(ROUTE_WIDTH)))
        style.addLayer(
            LineLayer(NEXT_LAYER, NEXT).withProperties(
                *round,
                PropertyFactory.lineWidth(FLOW_WIDTH),
                PropertyFactory.lineColor(Color.White.copy(alpha = FLOW_ALPHA).toArgb()),
                PropertyFactory.lineDasharray(arrayOf(FLOW_DASH, FLOW_GAP)),
            ),
        )
        style.addLayer(SymbolLayer(DEPOT_LAYER, DEPOT).withProperties(PropertyFactory.iconImage(DEPOT_ICON), PropertyFactory.iconAllowOverlap(true), PropertyFactory.iconIgnorePlacement(true)))
        style.addLayer(
            SymbolLayer(PINS_LAYER, PINS).withProperties(
                PropertyFactory.iconImage(Expression.get(PROP_ICON)),
                PropertyFactory.iconSize(Expression.get(PROP_SCALE)),
                PropertyFactory.symbolSortKey(Expression.get(PROP_ORDER)),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
            ),
        )
        style.addLayer(
            CircleLayer(COURIER_RING, COURIER).withProperties(
                PropertyFactory.circleRadius(COURIER_RADIUS),
                PropertyFactory.circleOpacity(0f),
                PropertyFactory.circleStrokeColor(colors.accent.toArgb()),
                PropertyFactory.circleStrokeWidth(RING_STROKE),
            ),
        )
        style.addLayer(
            CircleLayer(COURIER_DOT, COURIER).withProperties(
                PropertyFactory.circleRadius(COURIER_RADIUS),
                PropertyFactory.circleColor(colors.accent.toArgb()),
                PropertyFactory.circleStrokeColor(Color.Black.toArgb()),
                PropertyFactory.circleStrokeWidth(DOT_STROKE),
            ),
        )
    }

    /** Градиенты всех трёх линий маршрута обрезаются на доле [progress]. */
    private fun applyProgress() {
        style.getLayer(ROUTE_LINE)?.setProperties(PropertyFactory.lineGradient(gradient(::trafficColor)))
        style.getLayer(ROUTE_UNDER)?.setProperties(PropertyFactory.lineGradient(gradient { Color.Black.copy(alpha = UNDER_ALPHA) }))
        style.getLayer(ROUTE_GLOW)?.setProperties(PropertyFactory.lineGradient(gradient { colors.accent.copy(alpha = GLOW_ALPHA) }))
        style.getLayer(NEXT_LAYER)?.setProperties(PropertyFactory.lineOpacity(if (progress >= 1f) 1f else 0f))
    }

    /** Ступенчатый градиент вдоль линии: цвет каждого отрезка пробок, после [progress] — прозрачно. */
    private fun gradient(colorOf: (Traffic) -> Color): Expression {
        val visible = runs.filter { (start, _) -> start < progress }
        if (visible.isEmpty()) return Expression.color(TRANSPARENT)
        val stops = visible.drop(1).map { (start, traffic) -> Expression.stop(start, Expression.color(colorOf(traffic).toArgb())) } +
            listOfNotNull(if (progress < 1f) Expression.stop(progress, Expression.color(TRANSPARENT)) else null)
        return Expression.step(Expression.lineProgress(), Expression.color(colorOf(visible.first().second).toArgb()), *stops.toTypedArray())
    }

    private fun trafficColor(traffic: Traffic): Color = if (!showTraffic) colors.accent else when (traffic) {
        Traffic.FREE -> colors.accent
        Traffic.SLOW -> colors.warning
        Traffic.JAM -> colors.danger
    }

    /** Начало каждого отрезка одинаковой загруженности как доля длины маршрута. */
    private fun trafficRuns(segments: List<RouteSegment>): List<Pair<Float, Traffic>> {
        val total = segments.sumOf { it.distanceMeters }.takeIf { it > 0 } ?: return emptyList()
        var walked = 0.0
        val result = mutableListOf<Pair<Float, Traffic>>()
        segments.forEach { segment ->
            if (result.lastOrNull()?.second != segment.traffic) result += (walked / total).toFloat() to segment.traffic
            walked += segment.distanceMeters
        }
        return result
    }

    private fun lineFeature(segments: List<RouteSegment>): FeatureCollection {
        if (segments.isEmpty()) return FeatureCollection.fromFeatures(emptyList())
        val points = listOf(segments.first().from) + segments.map { it.to }
        return FeatureCollection.fromFeature(Feature.fromGeometry(LineString.fromLngLats(points.map { Point.fromLngLat(it.lon, it.lat) })))
    }

    private fun pinFeatures(): FeatureCollection = FeatureCollection.fromFeatures(
        pins.mapIndexed { index, pin ->
            Feature.fromGeometry(Point.fromLngLat(pin.point.lon, pin.point.lat)).apply {
                addStringProperty(PROP_ID, pin.id)
                addStringProperty(PROP_ICON, iconName(pin))
                addNumberProperty(PROP_SCALE, pinAppearance(index, pins.size, progress))
                addNumberProperty(PROP_ORDER, if (pin.style == PinStyle.Next) pins.size else pins.size - index)
            }
        },
    )

    private fun iconName(pin: MapPin) = "kurs-pin-${pin.style}-${pin.label}"

    /** Квадратная метка с номером пиксельным шрифтом, как в дизайне. */
    private fun pinBitmap(pin: MapPin): Bitmap {
        val size = (PIN_SIZE_DP * density).toInt()
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val border = pinBorderWidth(pin.style) * density
        val fill = Paint().apply { color = (if (pin.style == PinStyle.Next) colors.accent else Color.Black).toArgb() }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = border
            color = pinBorder(pin.style).toArgb()
        }
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), fill)
        canvas.drawRect(border / 2, border / 2, size - border / 2, size - border / 2, stroke)
        if (pin.style == PinStyle.Delivered) drawCheck(canvas, size.toFloat()) else drawLabel(canvas, pin, size.toFloat())
        return bitmap
    }

    private fun drawLabel(canvas: Canvas, pin: MapPin, size: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = pixelFont
            textSize = PIN_TEXT_SP * density
            textAlign = Paint.Align.CENTER
            color = (if (pin.style == PinStyle.Next) colors.onAccent else colors.text).toArgb()
        }
        val baseline = size / 2 - (paint.descent() + paint.ascent()) / 2
        canvas.drawText(pin.label, size / 2, baseline, paint)
    }

    private fun drawCheck(canvas: Canvas, size: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = CHECK_STROKE * density
            color = colors.textDim.toArgb()
        }
        val half = size / 2
        canvas.drawLine(half - half * 0.45f, half + half * 0.05f, half - half * 0.12f, half + half * 0.38f, paint)
        canvas.drawLine(half - half * 0.12f, half + half * 0.38f, half + half * 0.45f, half - half * 0.32f, paint)
    }

    /** Склад пунктирным квадратом. */
    private fun depotBitmap(): Bitmap {
        val size = (DEPOT_SIZE_DP * density).toInt()
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = density
            color = colors.textMuted.toArgb()
            pathEffect = DashPathEffect(floatArrayOf(DASH_DP * density, DASH_DP * density), 0f)
        }
        Canvas(bitmap).drawRect(density, density, size - density, size - density, paint)
        return bitmap
    }

    private fun pinBorder(style: PinStyle): Color = when (style) {
        PinStyle.Next, PinStyle.Selected -> colors.accent
        PinStyle.Late -> colors.danger
        PinStyle.Fresh -> colors.server
        PinStyle.Delivered -> colors.textDim
        PinStyle.Regular -> colors.text
    }

    private fun pinBorderWidth(style: PinStyle): Float = when (style) {
        PinStyle.Selected, PinStyle.Late, PinStyle.Fresh -> 2f
        else -> 1.2f
    }

    /** Насколько метка уже выскочила: по очереди, с небольшим перелётом. */
    private fun pinAppearance(index: Int, count: Int, progress: Float): Float {
        if (progress >= 1f) return 1f
        val start = index.toFloat() / count.coerceAtLeast(1) * PIN_APPEAR_SPREAD
        val t = ((progress - start) / PIN_APPEAR_LENGTH).coerceIn(0f, 1f)
        if (t <= 0f) return 0f
        return 1 + (BACK_OVERSHOOT + 1) * (t - 1).pow(3) + BACK_OVERSHOOT * (t - 1).pow(2)
    }

    private companion object {
        const val ROUTE = "kurs-route"
        const val NEXT = "kurs-next"
        const val PINS = "kurs-pins"
        const val COURIER = "kurs-courier"
        const val DEPOT = "kurs-depot"
        const val ROUTE_GLOW = "kurs-route-glow"
        const val ROUTE_UNDER = "kurs-route-under"
        const val ROUTE_LINE = "kurs-route-line"
        const val NEXT_LAYER = "kurs-next-line"
        const val PINS_LAYER = "kurs-pins-layer"
        const val DEPOT_LAYER = "kurs-depot-layer"
        const val COURIER_RING = "kurs-courier-ring"
        const val COURIER_DOT = "kurs-courier-dot"
        const val DEPOT_ICON = "kurs-depot-icon"
        const val PROP_ID = "id"
        const val PROP_ICON = "icon"
        const val PROP_SCALE = "scale"
        const val PROP_ORDER = "order"
        const val TRANSPARENT = 0x00000000
        const val ROUTE_WIDTH = 3.5f
        const val UNDER_WIDTH = 8f
        const val GLOW_SCALE = 1.7f
        const val GLOW_ALPHA = 0.14f
        const val UNDER_ALPHA = 0.9f
        const val FLOW_WIDTH = 1.4f
        const val FLOW_ALPHA = 0.85f
        const val FLOW_DASH = 1f
        const val FLOW_GAP = 4f
        const val COURIER_RADIUS = 6f
        const val COURIER_RING_GROWTH = 2.4f
        const val RING_ALPHA = 0.9f
        const val RING_STROKE = 1.2f
        const val DOT_STROKE = 2f
        const val PIN_SIZE_DP = 22
        const val PIN_TEXT_SP = 15
        const val PIN_HIT_DP = 22
        const val CHECK_STROKE = 1.6f
        const val DEPOT_SIZE_DP = 24
        const val DASH_DP = 4f
        const val PIN_APPEAR_SPREAD = 0.75f
        const val PIN_APPEAR_LENGTH = 0.25f
        const val BACK_OVERSHOOT = 1.70158f
    }
}
