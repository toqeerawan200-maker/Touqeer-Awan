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
import android.os.SystemClock
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.MediaItemData
import com.example.data.model.MediaKind
import java.util.concurrent.Executors

/**
 * Manages the system-level Live Pill / Ongoing Media indicator completely off the main thread.
 * All channel creation, bitmap decoding, notification building, and NotificationManager Binder IPC
 * execute on a single dedicated background daemon thread, throttled to at most once per second.
 */
class LivePillNotificationManager(private val context: Context) {

    private val notificationManager: NotificationManager? by lazy {
        runCatching {
            context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        }.getOrNull()
    }

    private val notifExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "VeloPlay-Notif").apply {
            isDaemon = true
            priority = Thread.MIN_PRIORITY
        }
    }

    @Volatile
    private var channelCreated: Boolean = false

    @Volatile
    private var cachedLogoBitmap: Bitmap? = null

    @Volatile
    private var lastNotifyElapsedMs: Long = 0L

    @Volatile
    private var lastNotifySignature: String = ""

    fun ensureChannelAsync() {
        if (channelCreated) return
        notifExecutor.execute { ensureChannelInternal() }
    }

    private fun ensureChannelInternal() {
        if (channelCreated) return
        val manager = notificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Live Media Pill",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = "Shows live playback controls and status bar playback indicator"
                    setShowBadge(false)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
                manager.createNotificationChannel(channel)
                channelCreated = true
            }
        } else {
            channelCreated = true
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
        if (!enabled || item == null) {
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

        val snapshotTitle = item.title.ifBlank { "VeloPlay" }
        val snapshotSubtitle = buildString {
            if (isAudioOnly && item.kind == MediaKind.VIDEO) append("Background Audio • ")
            append(item.artistOrFolder.ifBlank { "VeloPlay" })
        }

        notifExecutor.execute {
            val manager = notificationManager ?: return@execute
            if (!hasNotificationPermission()) {
                runCatching { manager.cancel(NOTIFICATION_ID) }
                return@execute
            }
            runCatching {
                ensureChannelInternal()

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
                val playPausePendingIntent = PendingIntent.getService(
                    context,
                    REQ_PLAY_PAUSE,
                    Intent(context, PlaybackService::class.java).apply { action = ACTION_TOGGLE_PLAY_PAUSE },
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                val nextPendingIntent = PendingIntent.getService(
                    context,
                    REQ_NEXT,
                    Intent(context, PlaybackService::class.java).apply { action = ACTION_NEXT_TRACK },
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                val dismissPendingIntent = PendingIntent.getService(
                    context,
                    REQ_DISMISS,
                    Intent(context, PlaybackService::class.java).apply { action = ACTION_DISMISS_LIVE_PILL },
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )

                val largeIconBitmap = safeLogoBitmapCached()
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
                            title = snapshotTitle,
                            subtitle = snapshotSubtitle,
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
                            title = snapshotTitle,
                            subtitle = snapshotSubtitle,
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
                        title = snapshotTitle,
                        subtitle = snapshotSubtitle,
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
            .addAction(0, if (isPlaying) "Pause" else "Play", playPausePendingIntent)
            .addAction(0, "Next", nextPendingIntent)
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
        notifExecutor.execute {
            runCatching { notificationManager?.cancel(NOTIFICATION_ID) }
        }
    }

    private fun safeLogoBitmapCached(): Bitmap? {
        cachedLogoBitmap?.takeIf { !it.isRecycled }?.let { return it }
        val created = runCatching {
            val drawable = ContextCompat.getDrawable(context, R.drawable.img_veloplay_logo) ?: return null
            if (drawable is BitmapDrawable) {
                drawable.bitmap?.takeIf { !it.isRecycled }
            } else {
                val bmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                drawable.setBounds(0, 0, canvas.width, canvas.height)
                drawable.draw(canvas)
                bmp
            }
        }.getOrNull()
        cachedLogoBitmap = created
        return created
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
