package com.example.player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
import com.example.VeloPlayApp
import com.example.data.model.DecoderMode

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var player: ExoPlayer? = null
    private var crossfadePlayer: ExoPlayer? = null
    private var activeDecoderMode: DecoderMode = DecoderMode.AUTO

    override fun onCreate() {
        super.onCreate()
        val app = application as? VeloPlayApp ?: return
        val focusManager = app.container.audioFocusManager
        val audioAttributes = runCatching { focusManager.buildMedia3Attributes() }.getOrNull()

        val primary = runCatching { buildPrimaryPlayer(app, activeDecoderMode) }
            .onFailure { Log.e(TAG, "Primary player build failed, using fallback", it) }
            .getOrElse {
                runCatching {
                    ExoPlayer.Builder(this)
                        .apply {
                            if (audioAttributes != null) {
                                setAudioAttributes(audioAttributes, !focusManager.playWithOtherApps)
                            }
                        }
                        .setHandleAudioBecomingNoisy(true)
                        .build()
                }.getOrNull()
            } ?: return
        player = primary

        val sessionActivityIntent = runCatching {
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(LivePillNotificationManager.EXTRA_OPEN_NOW_PLAYING, true)
                },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }.onFailure {
            Log.w(TAG, "Session activity PendingIntent creation failed", it)
        }.getOrNull()

        mediaSession = runCatching {
            MediaSession.Builder(this, primary)
                .apply {
                    if (sessionActivityIntent != null) {
                        setSessionActivity(sessionActivityIntent)
                    }
                }
                .build()
        }.onFailure {
            Log.e(TAG, "MediaSession creation failed", it)
        }.getOrNull()

        runCatching {
            app.container.playerController.bindLocalPlayer(primary, null)
            app.container.playerController.onDecoderModeRequested = { mode ->
                if (mode != activeDecoderMode) {
                    switchDecoderMode(mode)
                }
            }
        }.onFailure {
            Log.w(TAG, "Local player binding failed", it)
        }

        // Defer secondary crossfade ExoPlayer & notification channel creation so onCreate() returns immediately
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            if (player !== primary) return@post
            runCatching { app.container.livePillNotificationManager.ensureChannelAsync() }
            if (crossfadePlayer == null) {
                crossfadePlayer = runCatching {
                    val fadeRenderersFactory = DefaultRenderersFactory(this)
                        .setEnableDecoderFallback(true)
                        .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
                    val fadeLoadControl = DefaultLoadControl.Builder()
                        .setBufferDurationsMs(8_000, 20_000, 600, 1_200)
                        .build()
                    ExoPlayer.Builder(this, fadeRenderersFactory)
                        .setLoadControl(fadeLoadControl)
                        .apply {
                            if (audioAttributes != null) {
                                setAudioAttributes(audioAttributes, false)
                            }
                        }
                        .setWakeMode(C.WAKE_MODE_LOCAL)
                        .build()
                        .also { it.volume = 0f }
                }.onFailure {
                    Log.w(TAG, "Deferred crossfade player init failed", it)
                }.getOrNull()
                if (crossfadePlayer != null) {
                    runCatching { app.container.playerController.bindLocalPlayer(primary, crossfadePlayer) }
                }
            }
        }
    }

    private fun buildPrimaryPlayer(app: VeloPlayApp, mode: DecoderMode): ExoPlayer {
        val focusManager = app.container.audioFocusManager
        val audioAttributes = focusManager.buildMedia3Attributes()
        val codecSelector = buildCodecSelector(mode)

        val primaryRenderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink {
                return runCatching {
                    DefaultAudioSink.Builder(context)
                        .setEnableFloatOutput(enableFloatOutput)
                        .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                        .setAudioProcessors(arrayOf(app.container.audioFxEngine.boostProcessor))
                        .build()
                }.getOrElse {
                    Log.w(TAG, "Custom AudioSink build failed; falling back to default sink", it)
                    DefaultAudioSink.Builder(context).build()
                }
            }
        }
            .setMediaCodecSelector(codecSelector)
            .setEnableDecoderFallback(true)
            .setExtensionRendererMode(
                if (mode == DecoderMode.SOFTWARE) {
                    DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
                } else {
                    DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
                },
            )

        // Optimized LoadControl with extra buffer headroom so 3x/4x speed playback stays smooth
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 20_000,
                /* maxBufferMs = */ 60_000,
                /* bufferForPlaybackMs = */ 1_500,
                /* bufferForPlaybackAfterRebufferMs = */ 3_000,
            )
            .build()

        val exo = ExoPlayer.Builder(this, primaryRenderersFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, !focusManager.playWithOtherApps)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        exo.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                if (audioSessionId > 0) {
                    runCatching { app.container.audioFxEngine.attachToSession(audioSessionId) }
                }
            }
        })
        if (exo.audioSessionId != C.AUDIO_SESSION_ID_UNSET && exo.audioSessionId > 0) {
            runCatching { app.container.audioFxEngine.attachToSession(exo.audioSessionId) }
        }
        return exo
    }

    private fun buildCodecSelector(mode: DecoderMode): MediaCodecSelector {
        if (mode == DecoderMode.AUTO) return MediaCodecSelector.DEFAULT
        return MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
            val defaults = runCatching {
                MediaCodecSelector.DEFAULT.getDecoderInfos(
                    mimeType,
                    requiresSecureDecoder,
                    requiresTunnelingDecoder,
                )
            }.getOrDefault(emptyList())
            if (defaults.isEmpty()) return@MediaCodecSelector defaults
            if (!mimeType.startsWith("video/")) return@MediaCodecSelector defaults
            when (mode) {
                DecoderMode.SOFTWARE -> defaults.sortedByDescending { info -> info.isSoftwareDecoder() }
                DecoderMode.HARDWARE -> defaults.sortedBy { info -> info.isSoftwareDecoder() }
                DecoderMode.AUTO -> defaults
            }
        }
    }

    private fun MediaCodecInfo.isSoftwareDecoder(): Boolean {
        val lower = name.lowercase()
        if (lower.startsWith("c2.android.") || lower.startsWith("omx.google.") || lower.contains(".sw.")) {
            return true
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            softwareOnly
        } else {
            false
        }
    }

    private fun switchDecoderMode(mode: DecoderMode) {
        val app = application as? VeloPlayApp ?: return
        val old = player ?: return
        runCatching {
            val savedItems = mutableListOf<MediaItem>()
            val savedIndex = old.currentMediaItemIndex.coerceAtLeast(0)
            val savedPos = old.currentPosition.coerceAtLeast(0L)
            val savedPlay = old.playWhenReady
            val savedParams = old.playbackParameters
            val savedShuffle = old.shuffleModeEnabled
            val savedRepeat = old.repeatMode
            val savedSkipSilence = old.skipSilenceEnabled
            for (i in 0 until old.mediaItemCount) {
                runCatching { savedItems.add(old.getMediaItemAt(i)) }
            }

            val fresh = buildPrimaryPlayer(app, mode)
            fresh.playbackParameters = savedParams
            fresh.shuffleModeEnabled = savedShuffle
            fresh.repeatMode = savedRepeat
            fresh.skipSilenceEnabled = savedSkipSilence
            if (savedItems.isNotEmpty()) {
                fresh.setMediaItems(savedItems, savedIndex.coerceIn(0, savedItems.lastIndex), savedPos)
                fresh.prepare()
                fresh.playWhenReady = savedPlay
            }
            activeDecoderMode = mode
            player = fresh
            runCatching { mediaSession?.setPlayer(fresh) }
            runCatching { app.container.playerController.bindLocalPlayer(fresh, crossfadePlayer) }
            runCatching { old.release() }
        }.onFailure {
            Log.e(TAG, "Decoder mode switch failed; keeping active player", it)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        runCatching {
            val app = application as? VeloPlayApp
            when (intent?.action) {
                LivePillNotificationManager.ACTION_TOGGLE_PLAY_PAUSE -> {
                    app?.container?.playerController?.togglePlayPause()
                }
                LivePillNotificationManager.ACTION_NEXT_TRACK -> {
                    app?.container?.playerController?.next()
                }
                LivePillNotificationManager.ACTION_DISMISS_LIVE_PILL -> {
                    app?.container?.livePillNotificationManager?.cancel()
                }
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        runCatching {
            val sessionPlayer = mediaSession?.player
            if (sessionPlayer == null || !sessionPlayer.playWhenReady || sessionPlayer.mediaItemCount == 0) {
                (application as? VeloPlayApp)?.container?.livePillNotificationManager?.cancel()
                stopSelf()
            }
        }
    }

    override fun onDestroy() {
        val app = application as? VeloPlayApp
        runCatching { app?.container?.playerController?.onDecoderModeRequested = null }
        runCatching { app?.container?.livePillNotificationManager?.cancel() }
        runCatching { app?.container?.playerController?.unbindLocalPlayer() }
        runCatching { app?.container?.audioFxEngine?.release() }
        runCatching { app?.container?.audioFocusManager?.abandonAnyHeldFocus() }
        runCatching { crossfadePlayer?.release(); crossfadePlayer = null }
        runCatching {
            mediaSession?.run {
                player.release()
                release()
                mediaSession = null
            } ?: player?.release()
            player = null
        }
        super.onDestroy()
    }

    private companion object {
        const val TAG = "PlaybackService"
    }
}
