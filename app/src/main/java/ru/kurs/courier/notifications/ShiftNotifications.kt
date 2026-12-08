package ru.kurs.courier.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import ru.kurs.courier.MainActivity
import ru.kurs.courier.R
import ru.kurs.courier.domain.model.Order

/** Системные уведомления: новый заказ и постоянная плашка «смена идёт». */
class ShiftNotifications(private val context: Context) {

    private val manager = NotificationManagerCompat.from(context)

    /** Каналы создаются один раз при запуске приложения. */
    fun createChannels() {
        val system = context.getSystemService(NotificationManager::class.java)
        system.createNotificationChannel(
            NotificationChannel(CHANNEL_ORDERS, context.getString(R.string.channel_orders), NotificationManager.IMPORTANCE_HIGH),
        )
        system.createNotificationChannel(
            NotificationChannel(CHANNEL_SHIFT, context.getString(R.string.channel_shift), NotificationManager.IMPORTANCE_LOW),
        )
    }

    /** Всплывающее уведомление о заказе, который сервер добавил в маршрут. */
    fun showNewOrder(order: Order, position: Int, extraMinutes: Long) {
        if (!canNotify()) return
        val notification = NotificationCompat.Builder(context, CHANNEL_ORDERS)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ACCENT)
            .setContentTitle(context.getString(R.string.notify_new_order, order.id, order.place))
            .setContentText(order.address)
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "${order.address}\n${context.getString(R.string.banner_new_order_text, position, extraMinutes)}",
                ),
            )
            .setContentIntent(openAppIntent())
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        manager.notify(order.id.hashCode(), notification)
    }

    /** Постоянное уведомление службы смены: без него система усыпит приложение. */
    fun shiftNotification(): Notification = NotificationCompat.Builder(context, CHANNEL_SHIFT)
        .setSmallIcon(R.drawable.ic_notification)
        .setColor(ACCENT)
        .setContentTitle(context.getString(R.string.notify_shift_title))
        .setContentText(context.getString(R.string.notify_shift_text))
        .setContentIntent(openAppIntent())
        .setOngoing(true)
        .setCategory(NotificationCompat.CATEGORY_SERVICE)
        .build()

    private fun canNotify(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED ||
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {
        /** Номер постоянного уведомления службы. */
        const val SHIFT_NOTIFICATION_ID = 417
        private const val CHANNEL_ORDERS = "orders"
        private const val CHANNEL_SHIFT = "shift"
        private const val ACCENT = 0xFF36F06F.toInt()
    }
}
