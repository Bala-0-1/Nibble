package com.nibble.app.core.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.nibble.app.R
import androidx.compose.ui.graphics.toArgb
import com.nibble.app.core.design.NibbleLightColors
import com.nibble.app.core.domain.DripSnapshot
import com.nibble.app.core.text.resolveText

/** Off-app surfaces (§9): the lockscreen drip and streak nudge, with deep-link actions. */
object Notifier {
    const val CHANNEL_DRIP = "drip"
    const val CHANNEL_SYNC = "sync"
    private const val ID_DRIP = 1001
    private const val ID_STREAK = 1002
    private const val ID_SYNC = 1003
    private val notificationColor = NibbleLightColors.clay.toArgb()

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = context.getSystemService(NotificationManager::class.java)
            if (mgr.getNotificationChannel(CHANNEL_DRIP) == null) {
                mgr.createNotificationChannel(
                    NotificationChannel(CHANNEL_DRIP, context.getString(R.string.notification_channel_reading), NotificationManager.IMPORTANCE_DEFAULT).apply {
                        description = context.getString(R.string.notification_channel_reading_description)
                    },
                )
            }
            if (mgr.getNotificationChannel(CHANNEL_SYNC) == null) {
                // Quiet, low-priority: sync is background status, not something to buzz about.
                mgr.createNotificationChannel(
                    NotificationChannel(CHANNEL_SYNC, context.getString(R.string.notification_channel_sync), NotificationManager.IMPORTANCE_LOW).apply {
                        description = context.getString(R.string.notification_channel_sync_description)
                        setShowBadge(false)
                    },
                )
            }
        }
    }

    /**
     * One notification, updated through a sync: an ongoing "Uploading X…"/"Downloading X…"
     * while [ongoing], then a dismissible "Synced · …" or failure line. [text] null cancels it.
     */
    fun postSync(context: Context, title: String, text: String?, ongoing: Boolean) {
        ensureChannel(context)
        if (text == null) {
            NotificationManagerCompat.from(context).cancel(ID_SYNC)
            return
        }
        val n = NotificationCompat.Builder(context, CHANNEL_SYNC)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setColor(notificationColor)
            .setOngoing(ongoing)
            .setOnlyAlertOnce(true)          // updates shouldn't re-buzz
            .setAutoCancel(!ongoing)
            .apply { if (ongoing) setProgress(0, 0, true) }   // indeterminate bar while working
            .build()
        post(context, ID_SYNC, n)
    }

    private fun deepLink(context: Context, uri: String, req: Int): PendingIntent {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).setPackage(context.packageName)
        var flags = PendingIntent.FLAG_UPDATE_CURRENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags = flags or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(context, req, intent, flags)
    }

    suspend fun postDrip(context: Context, snap: DripSnapshot) {
        ensureChannel(context)
        val excerpt = snap.excerpt.resolveText()
        val subtitle = snap.sub.resolveText()
        val n = NotificationCompat.Builder(context, CHANNEL_DRIP)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notification_drip_title))
            .setContentText(excerpt)
            .setStyle(NotificationCompat.BigTextStyle().bigText(excerpt).setSummaryText(subtitle))
            .setSubText(subtitle)
            .setColor(notificationColor)
            .setContentIntent(deepLink(context, "nibble://read/${snap.bookId}", 0))
            .addAction(0, context.getString(R.string.notification_finish), deepLink(context, "nibble://read/${snap.bookId}", 1))
            .addAction(0, context.getString(R.string.notification_listen), deepLink(context, "nibble://read/${snap.bookId}?mode=audio", 2))
            .setAutoCancel(true)
            .build()
        post(context, ID_DRIP, n)
    }

    fun postStreakNudge(context: Context, bookId: String, text: String) {
        ensureChannel(context)
        val n = NotificationCompat.Builder(context, CHANNEL_DRIP)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setColor(notificationColor)
            .setContentIntent(deepLink(context, "nibble://read/$bookId", 3))
            .addAction(0, context.getString(R.string.notification_read_now), deepLink(context, "nibble://read/$bookId", 4))
            .setAutoCancel(true)
            .build()
        post(context, ID_STREAK, n)
    }

    fun hasPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun post(context: Context, id: Int, n: Notification) {
        if (!hasPermission(context)) return
        NotificationManagerCompat.from(context).notify(id, n)
    }
}
