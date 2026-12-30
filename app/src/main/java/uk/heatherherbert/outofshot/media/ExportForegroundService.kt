package uk.heatherherbert.outofshot.media

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import uk.heatherherbert.outofshot.R

/**
 * Keeps MP4 exports alive in the background with a user-visible progress notification.
 */
class ExportForegroundService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        ensureChannel()
        val progress = intent?.getIntExtra(EXTRA_PROGRESS, 0) ?: 0
        startForeground(NOTIFICATION_ID, buildNotification(progress))
        return START_NOT_STICKY
    }

    private fun ensureChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.export_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.export_channel_desc)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(progressPercent: Int): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.export_notification_title))
            .setContentText(getString(R.string.export_notification_progress, progressPercent))
            .setProgress(100, progressPercent.coerceIn(0, 100), false)
            .setOngoing(true)
            .build()

    companion object {
        private const val CHANNEL_ID = "out_of_shot_exports"
        private const val NOTIFICATION_ID = 4_001
        private const val EXTRA_PROGRESS = "extra_progress"

        /** Starts the foreground export notification service. */
        fun start(
            context: Context,
            progressPercent: Int,
        ) {
            val intent = Intent(context, ExportForegroundService::class.java).apply {
                putExtra(EXTRA_PROGRESS, progressPercent)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        /** Updates the notification progress bar. */
        fun update(
            context: Context,
            progressPercent: Int,
        ) {
            val manager = context.getSystemService(NotificationManager::class.java)
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(context.getString(R.string.export_notification_title))
                .setContentText(
                    context.getString(R.string.export_notification_progress, progressPercent),
                )
                .setProgress(100, progressPercent.coerceIn(0, 100), false)
                .setOngoing(true)
                .build()
            manager.notify(NOTIFICATION_ID, notification)
        }

        /** Stops the foreground service and clears the notification. */
        fun stop(context: Context) {
            context.stopService(Intent(context, ExportForegroundService::class.java))
        }
    }
}
