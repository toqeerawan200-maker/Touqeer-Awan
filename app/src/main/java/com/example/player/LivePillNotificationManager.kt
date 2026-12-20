package com.example.player

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.MediaItemData
import com.example.data.model.MediaKind

/**
 * Manages the system-level Live Pill / Ongoing Media indicator:
 * - On Android 16+ (API 36+), opts into Live Updates via setRequestPromotedOngoing(true)
 *   and setShortCriticalText() so supported OEM launchers display a status-bar chip near the notch.
 * - On Android 7–15 (or devices where promoted notifications are disabled), posts a clean,
 *   stable ongoing notification with Play/Pause & Next actions that deep-links to Now Playing.
 *
 * Never uses SYSTEM_ALERT_WINDOW or custom RemoteViews for full Play Policy & Android 16 compliance.
 */
class LivePillNotificationManager(private val context: Context) {

    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    init {
        ensureChannel()
    }

    fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Live Media Pill",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Shows live playback controls and Android 16+ status bar chip near the notch"
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun canPostPromotedNotifications(): Boolean {
        return if (Build.VERSION.SDK_INT >= 36) {
            runCatching { notificationManager.canPostPromotedNotifications() }.getOrDefault(false)
        } else {
            false
        }
    }

    fun openPromotionSettings(activityContext: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 36) {
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, activityContext.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return try {
                activityContext.startActivity(intent)
                true
            } catch (_: ActivityNotFoundException) {
                openAppNotificationSettings(activityContext)
            }
        }
        return openAppNotificationSettings(activityContext)
    }

    private fun openAppNotificationSettings(activityContext: Context): Boolean {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, activityContext.packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", activityContext.packageName, null)
            }
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            activityContext.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    fun update(
        enabled: Boolean,
        item: MediaItemData?,
        isPlaying: Boolean,
        positionMs: Long,
        durationMs: Long,
        isAudioOnly: Boolean,
    ) {
        if (!enabled || item == null || !hasNotificationPermission()) {
            cancel()
            return
        }
        ensureChannel()

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_NOW_PLAYING, true)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            REQ_OPEN,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val playPauseIntent = Intent(context, PlaybackService::class.java).apply {
            action = ACTION_TOGGLE_PLAY_PAUSE
        }
        val playPausePendingIntent = PendingIntent.getService(
            context,
            REQ_PLAY_PAUSE,
            playPauseIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val nextIntent = Intent(context, PlaybackService::class.java).apply {
            action = ACTION_NEXT_TRACK
        }
        val nextPendingIntent = PendingIntent.getService(
            context,
            REQ_NEXT,
            nextIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val dismissIntent = Intent(context, PlaybackService::class.java).apply {
            action = ACTION_DISMISS_LIVE_PILL
        }
        val dismissPendingIntent = PendingIntent.getService(
            context,
            REQ_DISMISS,
            dismissIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val largeIconBitmap = rememberLogoBitmap()
        val subtitle = buildString {
            if (isAudioOnly && item.kind == MediaKind.VIDEO) {
                append("Background Audio • ")
            }
            append(item.artistOrFolder)
        }
        val chipLabel = if (isPlaying) {
            if (durationMs > positionMs && durationMs > 0L) {
                val remSec = ((durationMs - positionMs) / 1000L).coerceAtLeast(0L)
                val m = remSec / 60L
                val s = remSec % 60L
                if (m < 99L) "%d:%02d".format(m, s) else "PLAY"
            } else {
                "LIVE"
            }
        } else {
            "PAUSED"
        }

        val notification = if (Build.VERSION.SDK_INT >= 36) {
            Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(item.title)
                .setContentText(subtitle)
                .setLargeIcon(largeIconBitmap?.let(Icon::createWithBitmap))
                .setContentIntent(contentPendingIntent)
                .setDeleteIntent(dismissPendingIntent)
                .setOngoing(isPlaying)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setCategory(Notification.CATEGORY_TRANSPORT)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setRequestPromotedOngoing(true)
                .setShortCriticalText(chipLabel)
                .addAction(
                    Notification.Action.Builder(
                        null,
                        if (isPlaying) "Pause" else "Play",
                        playPausePendingIntent,
                    ).build(),
                )
                .addAction(
                    Notification.Action.Builder(
                        null,
                        "Next",
                        nextPendingIntent,
                    ).build(),
                )
                .apply {
                    if (durationMs > 0L) {
                        setProgress(1000, ((positionMs.toFloat() / durationMs) * 1000f).toInt().coerceIn(0, 1000), false)
                    }
                }
                .build()
        } else {
            NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(item.title)
                .setContentText(subtitle)
                .setLargeIcon(largeIconBitmap)
                .setContentIntent(contentPendingIntent)
                .setDeleteIntent(dismissPendingIntent)
                .setOngoing(isPlaying)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .addAction(
                    0,
                    if (isPlaying) "Pause" else "Play",
                    playPausePendingIntent,
                )
                .addAction(
                    0,
                    "Next",
                    nextPendingIntent,
                )
                .apply {
                    if (durationMs > 0L) {
                        setProgress(1000, ((positionMs.toFloat() / durationMs) * 1000f).toInt().coerceIn(0, 1000), false)
                    }
                }
                .build()
        }

        runCatching {
            notificationManager.notify(NOTIFICATION_ID, notification)
        }
    }

    fun cancel() {
        runCatching { notificationManager.cancel(NOTIFICATION_ID) }
    }

    private fun rememberLogoBitmap(): Bitmap? {
        return runCatching {
            val drawable = ContextCompat.getDrawable(context, R.drawable.img_islamic_logo) ?: return null
            if (drawable is BitmapDrawable && drawable.bitmap != null) {
                drawable.bitmap
            } else {
                val bmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                drawable.setBounds(0, 0, canvas.width, canvas.height)
                drawable.draw(canvas)
                bmp
            }
        }.getOrNull()
    }

    companion object {
        const val CHANNEL_ID = "veloplay_live_updates"
        const val NOTIFICATION_ID = 4207
        const val EXTRA_OPEN_NOW_PLAYING = "com.example.OPEN_NOW_PLAYING"
        const val ACTION_TOGGLE_PLAY_PAUSE = "com.example.action.LIVE_PILL_TOGGLE"
        const val ACTION_NEXT_TRACK = "com.example.action.LIVE_PILL_NEXT"
        const val ACTION_DISMISS_LIVE_PILL = "com.example.action.LIVE_PILL_DISMISS"
        private const val REQ_OPEN = 1001
        private const val REQ_PLAY_PAUSE = 1002
        private const val REQ_NEXT = 1003
        private const val REQ_DISMISS = 1004
    }
}
