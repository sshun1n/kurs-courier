package ru.kurs.courier.ui.map

import android.view.Gravity
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import ru.kurs.courier.core.ui.theme.Kurs
import ru.kurs.courier.core.ui.theme.MapColors
import ru.kurs.courier.domain.model.GeoPoint
import ru.kurs.courier.domain.model.RouteSegment

/**
 * Настоящая карта OpenStreetMap (MapLibre) со слоями «КУРС»: маршрут по пробкам, метки, склад и курьер.
 * Всё рисует видеокарта внутри MapLibre; Compose только передаёт данные и значения анимаций.
 */
@Composable
fun KursMap(
    controller: KursMapController,
    start: GeoPoint,
    depot: GeoPoint,
    segments: List<RouteSegment>,
    nextLeg: List<RouteSegment>,
    pins: List<MapPin>,
    modifier: Modifier = Modifier,
    showTraffic: Boolean = true,
    drawProgress: () -> Float = { 1f },
    interactive: Boolean = true,
    attributionTop: Dp = 8.dp,
    onPinTap: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val colors = Kurs.colors
    val mapView = rememberMapViewWithLifecycle()
    var layers by remember { mutableStateOf<RouteLayers?>(null) }
    val currentOnPinTap by rememberUpdatedState(onPinTap)
    val attribution = with(LocalDensity.current) { IntOffset(ATTRIBUTION_SIDE.roundToPx(), attributionTop.roundToPx()) }

    AndroidView(
        factory = {
            mapView.apply {
                getMapAsync { map ->
                    configure(map, colors.map, interactive, start, attribution) { style -> layers = RouteLayers(context, style, colors) }
                    controller.attach(map)
                    map.addOnMapClickListener { latLng ->
                        val pin = layers?.pinAt(map, map.projection.toScreenLocation(latLng))
                        pin?.let { currentOnPinTap(it) }
                        pin != null
                    }
                }
            }
        },
        modifier = modifier.background(colors.map.ground),
    )

    val ready = layers ?: return
    LaunchedEffect(ready, segments, showTraffic) {
        ready.setRoute(segments, showTraffic)
        snapshotFlow(drawProgress).collect(ready::setProgress)
    }
    LaunchedEffect(ready, pins) { ready.setPins(pins) }
    LaunchedEffect(ready, nextLeg) { ready.setNextLeg(nextLeg) }
    LaunchedEffect(ready, start, depot) { ready.setPlaces(start, depot) }
    LaunchedEffect(ready) {
        while (true) {
            withFrameNanos { nanos -> ready.pulse((nanos / NANOS_PER_MS % PULSE_MS).toFloat() / PULSE_MS) }
        }
    }
}

/** Стиль, жесты и подпись источников карты (её требует лицензия OpenStreetMap). */
private fun configure(
    map: MapLibreMap,
    colors: MapColors,
    interactive: Boolean,
    start: GeoPoint,
    attribution: IntOffset,
    onStyleLoaded: (Style) -> Unit,
) {
    map.cameraPosition = CameraPosition.Builder().target(start.toLatLng()).zoom(START_ZOOM).build()
    map.setStyle(Style.Builder().fromUri(MapStyler.STYLE_URL)) { style ->
        MapStyler.apply(style, colors)
        onStyleLoaded(style)
    }
    map.uiSettings.apply {
        setAllGesturesEnabled(interactive)
        isRotateGesturesEnabled = false
        isTiltGesturesEnabled = false
        isCompassEnabled = false
        isLogoEnabled = false
        attributionGravity = Gravity.TOP or Gravity.START
        setAttributionMargins(attribution.x, attribution.y, 0, 0)
        setAttributionTintColor(colors.label.toArgb())
    }
}

/** MapView, который живёт по жизненному циклу экрана. */
@Composable
private fun rememberMapViewWithLifecycle(): MapView {
    val context = LocalContext.current
    val mapView = remember { MapView(context).apply { onCreate(null) } }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onStop()
            mapView.onDestroy()
        }
    }
    return mapView
}

private val ATTRIBUTION_SIDE = 8.dp
private const val START_ZOOM = 13.0
private const val PULSE_MS = 2_000L
private const val NANOS_PER_MS = 1_000_000L
