package com.euthopiar.download

import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.euthopiar.MainActivity

class EuthopiarDownloadService : Service() {

    @Volatile
    private var isServiceForeground = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        activeInstance = this
        createNotificationChannel(this)
    }

    override fun onDestroy() {
        isServiceForeground = false
        if (activeInstance === this) {
            activeInstance = null
            isForegroundActive = false
        }
        super.onDestroy()
    }

    override fun onTimeout(startId: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            super.onTimeout(startId)
        }
        try {
            DownloadRepository.getInstance(this).pauseAllDownloadsForTimeout()
        } catch (_: Exception) {
        } finally {
            stopForegroundAndReset()
            stopSelf(startId)
        }
    }

    private fun ensureForeground(title: String = "Preparing download..."): Boolean {
        if (isServiceForeground) return true
        val notification = buildNotification(this, title, "", 0, true)
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            isServiceForeground = true
            isForegroundActive = true
            true
        } catch (e: IllegalStateException) {
            // Covers ForegroundServiceStartNotAllowedException on API 31+ without
            // referencing the API 31-only class directly on minSdk 26-30.
            isServiceForeground = false
            if (activeInstance === this) isForegroundActive = false
            Log.w(TAG, "Unable to promote download service to foreground: ${e.javaClass.simpleName}: ${e.message}")
            false
        } catch (e: SecurityException) {
            isServiceForeground = false
            if (activeInstance === this) isForegroundActive = false
            Log.w(TAG, "SecurityException promoting download service to foreground: ${e.message}")
            false
        } catch (e: Exception) {
            isServiceForeground = false
            if (activeInstance === this) isForegroundActive = false
            Log.w(TAG, "Failed promoting download service to foreground: ${e.javaClass.simpleName}: ${e.message}")
            false
        }
    }

    private fun stopForegroundAndReset() {
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {}
        isServiceForeground = false
        if (activeInstance === this) {
            isForegroundActive = false
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val downloadId = intent?.getStringExtra(EXTRA_DOWNLOAD_ID)
        val wasForeground = isServiceForeground

        // Promote immediately BEFORE touching DownloadRepository or branching on action so any
        // pending startForegroundService() contract is satisfied even for ACTION_STOP_SERVICE,
        // other actions, or null/unknown intents (prevents ForegroundServiceDidNotStartInTimeException).
        val promoted = if (!wasForeground) {
            val initialTitle = if (action == ACTION_STOP_SERVICE) {
                "Finishing download..."
            } else {
                "Preparing download..."
            }
            ensureForeground(initialTitle)
        } else {
            true
        }

        when (action) {
            ACTION_START -> {
                if (!promoted) {
                    if (!isForegroundActive) {
                        startRequested = false
                    }
                    stopSelf(startId)
                }
            }
            ACTION_PAUSE -> {
                val repository = DownloadRepository.getInstance(this)
                if (!downloadId.isNullOrBlank()) {
                    repository.pauseDownload(downloadId)
                }
                if (!wasForeground && !repository.hasActiveDownloads()) {
                    stopForegroundAndReset()
                    stopSelf(startId)
                }
            }
            ACTION_RESUME -> {
                val repository = DownloadRepository.getInstance(this)
                if (!downloadId.isNullOrBlank()) {
                    repository.resumeDownload(downloadId)
                }
                if (!wasForeground && !repository.hasActiveDownloads()) {
                    stopForegroundAndReset()
                    stopSelf(startId)
                }
            }
            ACTION_CANCEL -> {
                val repository = DownloadRepository.getInstance(this)
                if (!downloadId.isNullOrBlank()) {
                    repository.removeDownload(downloadId)
                }
                if (!wasForeground && !repository.hasActiveDownloads()) {
                    stopForegroundAndReset()
                    stopSelf(startId)
                }
            }
            ACTION_STOP_SERVICE -> {
                stopForegroundAndReset()
                stopSelf(startId)
            }
            else -> {
                if (!wasForeground) {
                    stopForegroundAndReset()
                    stopSelf(startId)
                }
            }
        }

        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            super.onTimeout(startId, fgsType)
        }
        Log.w(TAG, "Foreground service timed out for startId=$startId, fgsType=$fgsType. Pausing active downloads for timeout.")
        try {
            DownloadRepository.getInstance(this).pauseAllDownloadsForTimeout()
        } catch (_: Exception) {
        } finally {
            stopForegroundAndReset()
            stopSelf(startId)
        }
    }

    companion object {
        private const val TAG = "DownloadService"
        const val CHANNEL_ID = "euthopiar_downloads"
        const val NOTIFICATION_ID = 1001

        @Volatile
        private var activeInstance: EuthopiarDownloadService? = null

        @Volatile
        internal var isForegroundActive: Boolean = false
            private set

        @Volatile
        private var startRequested: Boolean = false

        fun canStartForegroundService(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
            if (isForegroundActive) return true
            return try {
                val info = ActivityManager.RunningAppProcessInfo()
                ActivityManager.getMyMemoryState(info)
                // Robolectric or restricted sandboxes may leave importance unset (0).
                info.importance == 0 ||
                    info.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
            } catch (_: Throwable) {
                true
            }
        }

        fun createNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val name = "Downloads"
                val descriptionText = "Active download notifications and progress"
                val importance = NotificationManager.IMPORTANCE_LOW
                val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
                    description = descriptionText
                    setShowBadge(false)
                }
                val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
                notificationManager.createNotificationChannel(channel)
            }
        }

        fun buildNotification(
            context: Context,
            title: String,
            content: String,
            progress: Int,
            indeterminate: Boolean
        ): Notification {
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            return NotificationCompat.Builder(context, CHANNEL_ID)
                .setContentTitle(title)
                .setContentText(content)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setProgress(100, progress.coerceIn(0, 100), indeterminate)
                .setContentIntent(pendingIntent)
                .build()
        }

        const val ACTION_START = "com.euthopiar.download.START"
        const val ACTION_PAUSE = "com.euthopiar.download.PAUSE"
        const val ACTION_RESUME = "com.euthopiar.download.RESUME"
        const val ACTION_CANCEL = "com.euthopiar.download.CANCEL"
        const val ACTION_STOP_SERVICE = "com.euthopiar.download.STOP_SERVICE"

        const val EXTRA_DOWNLOAD_ID = "extra_download_id"

        fun start(context: Context): Boolean {
            if (isForegroundActive && startRequested) {
                return true
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !canStartForegroundService(context)) {
                Log.w(TAG, "Skipping startForegroundService from background on API ${Build.VERSION.SDK_INT}")
                return false
            }
            val intent = Intent(context, EuthopiarDownloadService::class.java).apply {
                action = ACTION_START
            }
            startRequested = true
            return try {
                ContextCompat.startForegroundService(context, intent)
                true
            } catch (e: IllegalStateException) {
                // Covers ForegroundServiceStartNotAllowedException on API 31+ without
                // referencing the API 31-only class directly on minSdk 26-30.
                if (!isForegroundActive) {
                    startRequested = false
                }
                Log.w(TAG, "Unable to start download foreground service: ${e.javaClass.simpleName}: ${e.message}")
                false
            } catch (e: SecurityException) {
                if (!isForegroundActive) {
                    startRequested = false
                }
                Log.w(TAG, "SecurityException starting download foreground service: ${e.message}")
                false
            } catch (e: Exception) {
                if (!isForegroundActive) {
                    startRequested = false
                }
                Log.w(TAG, "Failed to start download foreground service: ${e.javaClass.simpleName}: ${e.message}")
                false
            }
        }

        fun updateProgress(
            context: Context,
            title: String,
            subtitle: String,
            progress: Int,
            downloadId: String
        ) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

            val pauseIntent = Intent(context, EuthopiarDownloadService::class.java).apply {
                action = ACTION_PAUSE
                putExtra(EXTRA_DOWNLOAD_ID, downloadId)
            }
            val pausePendingIntent = PendingIntent.getService(
                context,
                downloadId.hashCode(),
                pauseIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val cancelIntent = Intent(context, EuthopiarDownloadService::class.java).apply {
                action = ACTION_CANCEL
                putExtra(EXTRA_DOWNLOAD_ID, downloadId)
            }
            val cancelPendingIntent = PendingIntent.getService(
                context,
                downloadId.hashCode() + 1,
                cancelIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val contentPendingIntent = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setContentTitle(title)
                .setContentText(subtitle)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setProgress(100, progress.coerceIn(0, 100), false)
                .setContentIntent(contentPendingIntent)
                .addAction(android.R.drawable.ic_media_pause, "Pause", pausePendingIntent)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancel", cancelPendingIntent)
                .build()

            manager.notify(NOTIFICATION_ID, notification)
        }

        fun notifyComplete(context: Context, title: String) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val contentPendingIntent = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setContentTitle(title)
                .setContentText("Download complete • Ready to play offline")
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setOngoing(false)
                .setAutoCancel(true)
                .setContentIntent(contentPendingIntent)
                .build()

            manager.notify(NOTIFICATION_ID, notification)
        }

        fun stop(context: Context) {
            if (!startRequested && !isForegroundActive) {
                return
            }
            startRequested = false
            val intent = Intent(context, EuthopiarDownloadService::class.java).apply {
                action = ACTION_STOP_SERVICE
            }
            try {
                context.startService(intent)
            } catch (e: IllegalStateException) {
                Log.w(TAG, "Unable to dispatch stop to download service: ${e.javaClass.simpleName}: ${e.message}")
            } catch (e: SecurityException) {
                Log.w(TAG, "SecurityException stopping download service: ${e.message}")
            } catch (e: Exception) {
                Log.w(TAG, "Failed stopping download service: ${e.javaClass.simpleName}: ${e.message}")
            }
        }
    }
}
