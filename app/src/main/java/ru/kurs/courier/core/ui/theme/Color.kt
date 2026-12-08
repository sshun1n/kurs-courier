package ru.kurs.courier.core.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** Палитра «КУРС»: чёрный фон под OLED, один зелёный акцент для действий и смысловые цвета. */
@Immutable
data class KursColors(
    val background: Color = Color(0xFF000000),
    val surface: Color = Color(0xFF090A09),
    val surfaceRaised: Color = Color(0xFF101210),
    val surfaceHigh: Color = Color(0xFF171A17),
    val line: Color = Color(0xFF232723),
    val lineStrong: Color = Color(0xFF3A403A),
    val text: Color = Color(0xFFF1F3EF),
    val textMuted: Color = Color(0xFF8D948C),
    val textDim: Color = Color(0xFF585E57),
    val accent: Color = Color(0xFF36F06F),
    val onAccent: Color = Color(0xFF021407),
    val server: Color = Color(0xFF9A6CFF),
    val warning: Color = Color(0xFFFFB627),
    val danger: Color = Color(0xFFFF4D3D),
    val map: MapColors = MapColors(),
)

/** Цвета подложки карты: почти чёрная земля, тусклые улицы, тёмная вода. */
@Immutable
data class MapColors(
    val ground: Color = Color(0xFF050605),
    val block: Color = Color(0xFF0F120F),
    val park: Color = Color(0xFF07150B),
    val street: Color = Color(0xFF232823),
    val mainStreet: Color = Color(0xFF363C35),
    val water: Color = Color(0xFF071823),
    val waterEdge: Color = Color(0xFF0D2333),
    val label: Color = Color(0xFF6B7369),
    val waterLabel: Color = Color(0xFF2A5A7A),
)
