package ru.kurs.courier.domain.model

/** Профиль курьера, который вошёл в приложение. */
data class Courier(
    val personnelNumber: String,
    val fullName: String,
    val initials: String,
    val vehicle: String,
    val plate: String,
)
