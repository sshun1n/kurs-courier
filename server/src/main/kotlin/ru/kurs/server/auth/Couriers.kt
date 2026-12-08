package ru.kurs.server.auth

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import ru.kurs.courier.api.KursJson
import ru.kurs.courier.domain.model.Courier
import java.io.File
import java.security.MessageDigest
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Запись курьера в справочнике: профиль и хеш PIN-кода. Сам PIN нигде не хранится. */
@Serializable
data class CourierRecord(
    val personnelNumber: String,
    val fullName: String,
    val initials: String,
    val vehicle: String,
    val plate: String,
    val pinHash: String,
) {
    /** Профиль без хеша. */
    fun toCourier() = Courier(personnelNumber, fullName, initials, vehicle, plate)
}

/** Справочник курьеров: проверка табельного номера и PIN. */
class CourierDirectory(records: List<CourierRecord>) {

    private val byNumber = records.associateBy { it.personnelNumber }

    /** Курьер, если номер и PIN верны; иначе null. */
    fun verify(personnelNumber: String, pin: String): Courier? {
        val record = byNumber[personnelNumber] ?: return null
        return record.takeIf { PinHasher.matches(pin, it.pinHash) }?.toCourier()
    }

    /** Профиль по табельному номеру. */
    fun find(personnelNumber: String): Courier? = byNumber[personnelNumber]?.toCourier()

    companion object {
        /** Из файла [path], если он задан, иначе встроенный тестовый справочник. */
        fun load(path: String?): CourierDirectory {
            val json = path?.let { File(it).readText() }
                ?: CourierDirectory::class.java.getResource("/couriers.json")?.readText()
                ?: error("Нет справочника курьеров")
            return CourierDirectory(KursJson.decodeFromString(ListSerializer(CourierRecord.serializer()), json))
        }
    }
}

/** Хеш PIN-кода: PBKDF2 с солью, формат `pbkdf2$итерации$соль$хеш` в Base64. */
object PinHasher {

    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val PREFIX = "pbkdf2"
    private const val KEY_BITS = 256

    /** Совпадает ли [pin] с сохранённым [stored]; сравнение за постоянное время. */
    fun matches(pin: String, stored: String): Boolean {
        val parts = stored.split('$')
        if (parts.size != 4 || parts[0] != PREFIX) return false
        val iterations = parts[1].toIntOrNull() ?: return false
        val salt = Base64.getDecoder().decode(parts[2])
        val expected = Base64.getDecoder().decode(parts[3])
        return MessageDigest.isEqual(derive(pin, salt, iterations), expected)
    }

    private fun derive(pin: String, salt: ByteArray, iterations: Int): ByteArray =
        SecretKeyFactory.getInstance(ALGORITHM).generateSecret(PBEKeySpec(pin.toCharArray(), salt, iterations, KEY_BITS)).encoded
}
