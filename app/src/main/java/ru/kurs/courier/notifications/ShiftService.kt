package ru.kurs.courier.notifications

import android.Manifest
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

/**
 * Служба на время смены: держит процесс живым, чтобы заказы с сервера и геопозиция приходили,
 * пока приложение свёрнуто. Сама ничего не считает — работу делает репозиторий смены.
 */
class ShiftService : Service() {

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ServiceCompat.startForeground(
            this,
            ShiftNotifications.SHIFT_NOTIFICATION_ID,
            ShiftNotifications(this).shiftNotification(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
        )
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        /** Запускает службу, если выдан доступ к геопозиции: без него Android не даст службе такого типа стартовать. */
        fun start(context: Context) {
            if (!hasLocationPermission(context)) return
            ContextCompat.startForegroundService(context, Intent(context, ShiftService::class.java))
        }

        /** Останавливает службу после закрытия смены. */
        fun stop(context: Context) {
            context.stopService(Intent(context, ShiftService::class.java))
        }

        private fun hasLocationPermission(context: Context): Boolean =
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }
}
