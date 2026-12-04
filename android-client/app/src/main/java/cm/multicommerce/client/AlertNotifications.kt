package cm.multicommerce.client

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

/**
 * System notifications for alerts (ALT-002, cahier des charges addendum A):
 * reserved to IMPORTANT events — "Action immédiate" alerts, plus "À traiter"
 * when the owner opts in — and always GROUPED: a single summary notification
 * per evaluation, never one notification per alert. Lower levels
 * (À surveiller, Opportunité) never notify. Evaluation happens when the app
 * refreshes its data; nothing is scheduled in the background.
 */
object AlertNotifications {
    const val CHANNEL_ID = "alertes-importantes"
    const val NOTIFICATION_ID = 4201
    const val EXTRA_OPEN_ALERTS = "cm.multicommerce.client.OPEN_ALERTS"

    /** Whether the platform would let a notification through right now. */
    fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 33) return true
        return context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }

    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Alertes importantes", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Alertes « Action immédiate » de vos magasins, regroupées."
                })
        }
    }

    /** Content signature of a notifiable set: reposting is skipped while it is unchanged. */
    fun signature(alerts: List<AlertView>): String =
        alerts.map { "${it.key}:${it.status}:${it.level}" }.sorted().joinToString("|")

    /** The alerts a notification may speak about, given the owner's setting. */
    fun notifiable(alerts: List<AlertView>, includeHandle: Boolean): List<AlertView> =
        alerts.filter {
            it.status != AlertStatus.DONE &&
                (it.level == AlertLevel.IMMEDIATE || (includeHandle && it.level == AlertLevel.HANDLE))
        }

    fun post(context: Context, alerts: List<AlertView>) {
        if (alerts.isEmpty() || !canPost(context)) return
        ensureChannel(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val immediate = alerts.count { it.level == AlertLevel.IMMEDIATE }
        val handle = alerts.count { it.level == AlertLevel.HANDLE }
        val title = when {
            immediate > 0 && handle > 0 -> "$immediate alertes immédiates · $handle à traiter"
            immediate > 0 -> if (immediate == 1) "1 alerte « Action immédiate »" else "$immediate alertes « Action immédiate »"
            else -> if (handle == 1) "1 alerte « À traiter »" else "$handle alertes « À traiter »"
        }
        val intent = Intent(context, MainActivity::class.java)
            .putExtra(EXTRA_OPEN_ALERTS, true)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pending = PendingIntent.getActivity(context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val bigText = alerts.sortedWith(compareBy({ it.level.rank }, { it.firstSeen }))
            .joinToString("\n") { "• ${it.title} — ${it.body}" }
        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_alerts)
            .setContentTitle(title)
            .setContentText(alerts.firstOrNull()?.title ?: "")
            .setStyle(Notification.BigTextStyle().bigText(bigText))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_REMINDER)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    fun cancel(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
    }
}
