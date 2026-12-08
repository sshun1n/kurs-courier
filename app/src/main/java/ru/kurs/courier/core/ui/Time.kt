package ru.kurs.courier.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant
import java.time.LocalTime

/** Текущее время, обновляемое раз в [periodMillis]. */
@Composable
fun rememberNow(periodMillis: Long = 30_000L): LocalTime {
    val now by produceState(LocalTime.now(), periodMillis) {
        while (true) {
            delay(periodMillis)
            value = LocalTime.now()
        }
    }
    return now
}

/** Сколько прошло с [since]; обновляется каждую секунду. */
@Composable
fun rememberElapsedSince(since: Instant?): Duration {
    val elapsed by produceState(elapsedSince(since), since) {
        while (true) {
            value = elapsedSince(since)
            delay(SECOND_MS)
        }
    }
    return elapsed
}

private fun elapsedSince(since: Instant?): Duration =
    if (since == null) Duration.ZERO else Duration.between(since, Instant.now())

private const val SECOND_MS = 1_000L
