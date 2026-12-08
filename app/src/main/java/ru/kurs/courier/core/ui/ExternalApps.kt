package ru.kurs.courier.core.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import ru.kurs.courier.domain.model.GeoPoint

/** Открывает точку во внешнем навигаторе; false, если на телефоне нет подходящего приложения. */
fun Context.openInNavigator(point: GeoPoint, label: String): Boolean {
    val coordinates = "${point.lat},${point.lon}"
    val uri = Uri.parse("geo:$coordinates?q=$coordinates(${Uri.encode(label)})")
    return try {
        startActivity(Intent(Intent.ACTION_VIEW, uri))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
