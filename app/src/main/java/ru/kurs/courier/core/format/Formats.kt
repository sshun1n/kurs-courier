package ru.kurs.courier.core.format

import ru.kurs.courier.domain.model.TimeWindow
import java.text.NumberFormat
import java.time.Duration
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil

/** Числа, время и деньги в привычном для курьера виде. Единицы измерения — в строковых ресурсах. */
object Formats {

    private val russian: Locale = Locale.forLanguageTag("ru-RU")
    private val clock: DateTimeFormatter = DateTimeFormatter.ofPattern("H:mm")
    private val clockWithSeconds: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")

    /** Время суток, «14:05». */
    fun time(time: LocalTime): String = time.format(clock)

    /** Окно доставки, «14:00–16:00». */
    fun window(window: TimeWindow): String = "${time(window.start)}–${time(window.end)}"

    /** Длительность как часы и минуты, «2:46». */
    fun hoursMinutes(duration: Duration): String {
        val minutes = duration.toMinutes().coerceAtLeast(0)
        return "%d:%02d".format(minutes / MINUTES_IN_HOUR, minutes % MINUTES_IN_HOUR)
    }

    /** Таймер смены, «03:41:07». */
    fun stopwatch(duration: Duration): String =
        LocalTime.MIDNIGHT.plus(duration.coerceAtLeast(Duration.ZERO)).format(clockWithSeconds)

    /** Целые минуты с округлением вверх, не меньше одной. */
    fun wholeMinutes(duration: Duration): Long = ceil(duration.seconds / SECONDS_IN_MINUTE).toLong().coerceAtLeast(1)

    /** Километры с одним знаком и запятой, «44,3». */
    fun kilometers(meters: Double): String = String.format(russian, "%.1f", meters / METERS_IN_KILOMETER)

    /** Вес с одним знаком, «18,6». */
    fun kilograms(kilograms: Double): String = String.format(russian, "%.1f", kilograms)

    /** Сумма с разрядами, «12 640». */
    fun rubles(amount: Long): String = NumberFormat.getIntegerInstance(russian).format(amount)

    private const val MINUTES_IN_HOUR = 60
    private const val SECONDS_IN_MINUTE = 60.0
    private const val METERS_IN_KILOMETER = 1000.0
}
