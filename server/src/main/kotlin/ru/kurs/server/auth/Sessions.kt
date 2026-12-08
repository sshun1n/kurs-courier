package ru.kurs.server.auth

import java.security.SecureRandom
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap

/** Токены смен: выдаются при входе и живут [lifetime]. Хранятся в памяти: перезапуск сервера требует войти заново. */
class SessionStore(
    private val clock: Clock,
    private val lifetime: Duration = Duration.ofHours(16),
) {
    private val sessions = ConcurrentHashMap<String, Session>()
    private val random = SecureRandom()

    /** Новый токен для курьера с номером [personnelNumber]. */
    fun open(personnelNumber: String): String {
        val bytes = ByteArray(TOKEN_BYTES).also(random::nextBytes)
        val token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        sessions[token] = Session(personnelNumber, clock.instant().plus(lifetime))
        return token
    }

    /** Табельный номер по живому токену или null. */
    fun personnelNumberOf(token: String): String? {
        val session = sessions[token] ?: return null
        if (clock.instant().isAfter(session.expiresAt)) {
            sessions.remove(token)
            return null
        }
        return session.personnelNumber
    }

    /** Закрывает токен. */
    fun close(token: String) {
        sessions.remove(token)
    }

    private data class Session(val personnelNumber: String, val expiresAt: Instant)

    private companion object {
        const val TOKEN_BYTES = 32
    }
}

/** Защита от подбора PIN: не больше [maxFailures] неудачных входов на номер за [window]. */
class LoginThrottle(
    private val clock: Clock,
    private val maxFailures: Int = 5,
    private val window: Duration = Duration.ofMinutes(10),
) {
    private val failures = ConcurrentHashMap<String, List<Instant>>()

    /** Попытки входа с этим номером временно запрещены. */
    fun isBlocked(personnelNumber: String): Boolean = recent(personnelNumber).size >= maxFailures

    /** Учитывает неудачную попытку. */
    fun recordFailure(personnelNumber: String) {
        failures[personnelNumber] = recent(personnelNumber) + clock.instant()
    }

    /** Удачный вход сбрасывает счётчик. */
    fun reset(personnelNumber: String) {
        failures.remove(personnelNumber)
    }

    private fun recent(personnelNumber: String): List<Instant> {
        val since = clock.instant().minus(window)
        return failures[personnelNumber].orEmpty().filter { it.isAfter(since) }
    }
}
