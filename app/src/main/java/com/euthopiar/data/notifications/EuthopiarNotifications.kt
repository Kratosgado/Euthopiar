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
 * Lightweight local Android notifications (0 bytes of server polling overhead).
 * - [CHANNEL_UPDATES]: triggered once per release tag from existing GitHub Releases checks.
 */
object EuthopiarNotifications {
    private const val PREFS_NAME = "euthopiar_notifications"
    private const val KEY_LAST_UPDATE_TAG = "last_notified_update_tag"

    const val CHANNEL_UPDATES = "app_updates"

    private const val NOTIF_ID_UPDATE = 9110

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
        mgr.createNotificationChannel(updates)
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
}
