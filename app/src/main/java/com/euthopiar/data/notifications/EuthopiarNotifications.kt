package com.euthopiar.data.notifications

import android.Manifest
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
import com.euthopiar.MainActivity
import com.euthopiar.R
import com.euthopiar.data.update.ReleaseInfo

/**
 * Lightweight local Android notifications (0 bytes of server/Supabase polling overhead).
 * - [CHANNEL_UPDATES]: triggered once per release tag from existing GitHub Releases checks.
 * - [CHANNEL_TICKETS]: triggered once per new unread admin reply from existing throttled checks.
 */
object EuthopiarNotifications {
    private const val PREFS_NAME = "euthopiar_notifications"
    private const val KEY_LAST_UPDATE_TAG = "last_notified_update_tag"
    private const val KEY_LAST_TICKET_AT = "last_notified_ticket_reply_at"

    const val CHANNEL_UPDATES = "app_updates"
    const val CHANNEL_TICKETS = "support_replies"

    private const val NOTIF_ID_UPDATE = 9110
    private const val NOTIF_ID_TICKET = 9111

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val updates = NotificationChannel(
            CHANNEL_UPDATES,
            "App updates",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Alerts when a new Euthopiar release is available"
        }
        val tickets = NotificationChannel(
            CHANNEL_TICKETS,
            "Support replies",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Alerts when Euthopiar replies to your bug report or ticket"
        }
        mgr.createNotificationChannel(updates)
        mgr.createNotificationChannel(tickets)
    }

    private fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                return false
            }
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun buildLaunchIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        return PendingIntent.getActivity(context, requestCode, intent, flags)
    }

    fun notifyUpdateAvailable(context: Context, release: ReleaseInfo) {
        val appCtx = context.applicationContext
        val tag = release.tagName.trim().ifBlank { release.versionName.trim() }
        if (tag.isBlank()) return
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getString(KEY_LAST_UPDATE_TAG, null) == tag) return
        if (!canPost(appCtx)) return

        ensureChannels(appCtx)
        val body = buildString {
            if (release.apkSizeBytes > 0L) {
                append(String.format(java.util.Locale.US, "%.1f MB · ", release.apkSizeBytes / 1048576.0))
            }
            append("Tap to review changes and install")
        }
        val notif = NotificationCompat.Builder(appCtx, CHANNEL_UPDATES)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Euthopiar ${release.versionName} is ready")
            .setContentText(body)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(buildLaunchIntent(appCtx, NOTIF_ID_UPDATE))
            .build()

        runCatching {
            NotificationManagerCompat.from(appCtx).notify(NOTIF_ID_UPDATE, notif)
            prefs.edit().putString(KEY_LAST_UPDATE_TAG, tag).apply()
        }
    }

    fun notifyTicketReply(context: Context, message: String, replyTimestamp: String) {
        val appCtx = context.applicationContext
        if (replyTimestamp.isBlank()) return
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getString(KEY_LAST_TICKET_AT, null) == replyTimestamp) return
        if (!canPost(appCtx)) return

        ensureChannels(appCtx)
        val notif = NotificationCompat.Builder(appCtx, CHANNEL_TICKETS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Support reply")
            .setContentText(message)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(buildLaunchIntent(appCtx, NOTIF_ID_TICKET))
            .build()

        runCatching {
            NotificationManagerCompat.from(appCtx).notify(NOTIF_ID_TICKET, notif)
            prefs.edit().putString(KEY_LAST_TICKET_AT, replyTimestamp).apply()
        }
    }
}
