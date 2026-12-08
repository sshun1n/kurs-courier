package ru.kurs.courier.data.routing

import ru.kurs.courier.domain.model.GeoPoint
import ru.kurs.courier.domain.model.Traffic
import java.time.Clock
import java.time.LocalTime
import kotlin.math.roundToLong
import kotlin.random.Random

/**
 * Модель пробок вместо живых данных: загрузка зависит от участка, класса дороги и часа.
 * Для участка в один и тот же час результат одинаков, поэтому маршрут не мигает при пересчёте.
 */
class TrafficModel(private val clock: Clock) {

    /** Загруженность участка около [point], где по свободной дороге едут со скоростью [freeSpeedKmh]. */
    fun trafficAt(point: GeoPoint, freeSpeedKmh: Double): Traffic {
        val hour = LocalTime.now(clock).hour
        val cell = (point.lat * CELLS_PER_DEGREE).roundToLong() * CELL_MIX + (point.lon * CELLS_PER_DEGREE).roundToLong()
        var load = Random(cell * HOURS + hour).nextFloat()
        if (freeSpeedKmh >= ARTERIAL_SPEED_KMH) load = load * ARTERIAL_SPREAD + (1 - ARTERIAL_SPREAD)
        if (hour in MORNING_RUSH || hour in EVENING_RUSH) load = (load + RUSH_BONUS).coerceAtMost(1f)
        return when {
            load > JAM_THRESHOLD -> Traffic.JAM
            load > SLOW_THRESHOLD -> Traffic.SLOW
            else -> Traffic.FREE
        }
    }

    /** Во сколько раз пробка удлиняет проезд. */
    fun slowdown(traffic: Traffic): Double = when (traffic) {
        Traffic.FREE -> 1.0
        Traffic.SLOW -> 1.7
        Traffic.JAM -> 3.0
    }

    /** Средний коэффициент для матрицы времени, где нет разбивки на участки. */
    fun averageSlowdown(): Double {
        val hour = LocalTime.now(clock).hour
        return if (hour in MORNING_RUSH || hour in EVENING_RUSH) RUSH_AVERAGE else NORMAL_AVERAGE
    }

    private companion object {
        /** Ячейка около 300 метров: соседние участки одной улицы ведут себя похоже. */
        const val CELLS_PER_DEGREE = 350.0
        const val CELL_MIX = 100_003L
        const val HOURS = 24
        const val ARTERIAL_SPEED_KMH = 40.0
        const val ARTERIAL_SPREAD = 0.65f
        const val RUSH_BONUS = 0.12f
        const val JAM_THRESHOLD = 0.86f
        const val SLOW_THRESHOLD = 0.64f
        const val NORMAL_AVERAGE = 1.2
        const val RUSH_AVERAGE = 1.45
        val MORNING_RUSH = 7..9
        val EVENING_RUSH = 17..19
    }
}
