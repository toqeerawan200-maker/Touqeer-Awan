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
import android.os.SystemClock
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

    private val notificationManager: NotificationManager? =
        runCatching {
            context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        }.getOrNull()

    @Volatile
    private var lastNotifyElapsedMs: Long = 0L

    @Volatile
    private var lastNotifySignature: String = ""

    init {
        ensureChannel()
    }

    fun ensureChannel() {
        val manager = notificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Live Media Pill",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = "Shows live playback controls and Android 16+ status bar chip near the notch"
                    setShowBadge(false)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        }.getOrDefault(false)
    }

    fun canPostPromotedNotifications(): Boolean {
        val manager = notificationManager ?: return false
        return if (Build.VERSION.SDK_INT >= 36) {
            runCatching { manager.canPostPromotedNotifications() }.getOrDefault(false)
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
            } catch (_: Throwable) {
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
        } catch (_: Throwable) {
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
        val manager = notificationManager ?: return
        if (!enabled || item == null || !hasNotificationPermission()) {
            cancel()
            return
        }

        val nowElapsed = SystemClock.elapsedRealtime()
        val signature = "${item.uri}|$isPlaying|$isAudioOnly"
        if (signature == lastNotifySignature && nowElapsed - lastNotifyElapsedMs < MIN_NOTIFY_INTERVAL_MS) {
            return
        }
        lastNotifyElapsedMs = nowElapsed
        lastNotifySignature = signature

        runCatching {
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

            val largeIconBitmap = safeLogoBitmap()
            val subtitle = buildString {
                if (isAudioOnly && item.kind == MediaKind.VIDEO) {
                    append("Background Audio • ")
                }
                append(item.artistOrFolder.ifBlank { "VeloPlay" })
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

            val notification: Notification = if (Build.VERSION.SDK_INT >= 36) {
                runCatching {
                    buildApi36Notification(
                        title = item.title.ifBlank { "VeloPlay" },
                        subtitle = subtitle,
                        chipLabel = chipLabel,
                        isPlaying = isPlaying,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        largeIconBitmap = largeIconBitmap,
                        contentPendingIntent = contentPendingIntent,
                        playPausePendingIntent = playPausePendingIntent,
                        nextPendingIntent = nextPendingIntent,
                        dismissPendingIntent = dismissPendingIntent,
                    )
                }.getOrElse {
                    buildCompatNotification(
                        title = item.title.ifBlank { "VeloPlay" },
                        subtitle = subtitle,
                        isPlaying = isPlaying,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        largeIconBitmap = largeIconBitmap,
                        contentPendingIntent = contentPendingIntent,
                        playPausePendingIntent = playPausePendingIntent,
                        nextPendingIntent = nextPendingIntent,
                        dismissPendingIntent = dismissPendingIntent,
                    )
                }
            } else {
                buildCompatNotification(
                    title = item.title.ifBlank { "VeloPlay" },
                    subtitle = subtitle,
                    isPlaying = isPlaying,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    largeIconBitmap = largeIconBitmap,
                    contentPendingIntent = contentPendingIntent,
                    playPausePendingIntent = playPausePendingIntent,
                    nextPendingIntent = nextPendingIntent,
                    dismissPendingIntent = dismissPendingIntent,
                )
            }

            manager.notify(NOTIFICATION_ID, notification)
        }
    }

    private fun buildApi36Notification(
        title: String,
        subtitle: String,
        chipLabel: String,
        isPlaying: Boolean,
        positionMs: Long,
        durationMs: Long,
        largeIconBitmap: Bitmap?,
        contentPendingIntent: PendingIntent,
        playPausePendingIntent: PendingIntent,
        nextPendingIntent: PendingIntent,
        dismissPendingIntent: PendingIntent,
    ): Notification {
        val safeIcon = largeIconBitmap
            ?.takeIf { !it.isRecycled }
            ?.let { bmp -> runCatching { Icon.createWithBitmap(bmp) }.getOrNull() }
        return Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(subtitle)
            .apply { if (safeIcon != null) setLargeIcon(safeIcon) }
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
                    setProgress(
                        1000,
                        ((positionMs.toFloat() / durationMs) * 1000f).toInt().coerceIn(0, 1000),
                        false,
                    )
                }
            }
            .build()
    }

    private fun buildCompatNotification(
        title: String,
        subtitle: String,
        isPlaying: Boolean,
        positionMs: Long,
        durationMs: Long,
        largeIconBitmap: Bitmap?,
        contentPendingIntent: PendingIntent,
        playPausePendingIntent: PendingIntent,
        nextPendingIntent: PendingIntent,
        dismissPendingIntent: PendingIntent,
    ): Notification {
        val safeBitmap = largeIconBitmap?.takeIf { !it.isRecycled }
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(subtitle)
            .apply { if (safeBitmap != null) setLargeIcon(safeBitmap) }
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
                    setProgress(
                        1000,
                        ((positionMs.toFloat() / durationMs) * 1000f).toInt().coerceIn(0, 1000),
                        false,
                    )
                }
            }
            .build()
    }

    fun cancel() {
        lastNotifySignature = ""
        runCatching { notificationManager?.cancel(NOTIFICATION_ID) }
    }

    private fun safeLogoBitmap(): Bitmap? {
        return runCatching {
            val drawable = ContextCompat.getDrawable(context, R.drawable.img_veloplay_logo) ?: return null
            if (drawable is BitmapDrawable) {
                val bmp = drawable.bitmap
                if (bmp != null && !bmp.isRecycled) bmp else null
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
        private const val MIN_NOTIFY_INTERVAL_MS = 1000L
        private const val REQ_OPEN = 1001
        private const val REQ_PLAY_PAUSE = 1002
        private const val REQ_NEXT = 1003
        private const val REQ_DISMISS = 1004
    }
}
