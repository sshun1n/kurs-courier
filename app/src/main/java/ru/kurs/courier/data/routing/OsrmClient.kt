package ru.kurs.courier.data.routing

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import ru.kurs.courier.domain.model.GeoPoint
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** HTTP-клиент OSRM. Демо-сервер просит не чаще одного запроса в секунду, поэтому запросы идут по очереди. */
class OsrmClient(private val baseUrl: String) {

    private val queue = Mutex()
    private var lastRequestAt = 0L

    /** Ответ сервиса [service] (`route`, `table`) для точек [points] с параметрами [query]. */
    suspend fun get(service: String, points: List<GeoPoint>, query: String): JSONObject = queue.withLock {
        val wait = lastRequestAt + MIN_INTERVAL_MS - System.currentTimeMillis()
        if (wait > 0) delay(wait)
        lastRequestAt = System.currentTimeMillis()
        val coordinates = points.joinToString(";") { "${it.lon},${it.lat}" }
        val json = fetch("$baseUrl/$service/v1/driving/$coordinates?$query")
        if (json.optString("code") != "Ok") throw IOException("OSRM: ${json.optString("code")} ${json.optString("message")}")
        json
    }

    private suspend fun fetch(url: String): JSONObject = withContext(Dispatchers.IO) {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.setRequestProperty("User-Agent", USER_AGENT)
            val body = (if (connection.responseCode < HTTP_ERROR) connection.inputStream else connection.errorStream)
                ?.bufferedReader()?.use { it.readText() }
                ?: throw IOException("OSRM: пустой ответ, код ${connection.responseCode}")
            JSONObject(body)
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val MIN_INTERVAL_MS = 1_000L
        const val TIMEOUT_MS = 15_000
        const val HTTP_ERROR = 400
        const val USER_AGENT = "kurs-coursework/0.1"
    }
}
