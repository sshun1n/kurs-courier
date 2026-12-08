package ru.kurs.courier.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import ru.kurs.courier.domain.location.LocationSource
import ru.kurs.courier.domain.model.GeoPoint

/** Геопозиция через системный LocationManager: работает и без сервисов Google. */
class AndroidLocationSource(private val context: Context) : LocationSource {

    private val manager = context.getSystemService(LocationManager::class.java)

    @SuppressLint("MissingPermission")
    override fun locations(): Flow<GeoPoint> = callbackFlow {
        if (!hasPermission()) {
            close()
            return@callbackFlow
        }
        val listener = LocationListener { location -> trySend(location.toGeoPoint()) }
        providers().forEach { provider ->
            manager.getLastKnownLocation(provider)?.let { trySend(it.toGeoPoint()) }
            manager.requestLocationUpdates(provider, INTERVAL_MS, MIN_DISTANCE_M, listener, Looper.getMainLooper())
        }
        awaitClose { manager.removeUpdates(listener) }
    }

    /** На новых Android есть «слитый» провайдер; на старых — GPS и сеть вместе. */
    private fun providers(): List<String> {
        val enabled = manager.getProviders(true)
        val fused = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && LocationManager.FUSED_PROVIDER in enabled
        return if (fused) listOf(LocationManager.FUSED_PROVIDER) else enabled.filter { it == LocationManager.GPS_PROVIDER || it == LocationManager.NETWORK_PROVIDER }
    }

    private fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun Location.toGeoPoint() = GeoPoint(latitude, longitude)

    private companion object {
        const val INTERVAL_MS = 5_000L
        const val MIN_DISTANCE_M = 10f
    }
}
