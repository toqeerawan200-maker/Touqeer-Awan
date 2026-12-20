package com.example.player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
import com.example.VeloPlayApp

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private lateinit var player: ExoPlayer
    private lateinit var crossfadePlayer: ExoPlayer

    override fun onCreate() {
        super.onCreate()
        val app = application as VeloPlayApp
        val focusManager = app.container.audioFocusManager
        val audioAttributes = focusManager.buildMedia3Attributes()

        // Hardware-accelerated renderers with decoder fallback + BoostAudioProcessor for 300% boost + real-time visualizer
        val primaryRenderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(app.container.audioFxEngine.boostProcessor))
                    .build()
            }
        }
            .setEnableDecoderFallback(true)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)

        // Optimized LoadControl with extra buffer headroom so 3x/4x speed playback stays smooth
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 20_000,
                /* maxBufferMs = */ 60_000,
                /* bufferForPlaybackMs = */ 1_500,
                /* bufferForPlaybackAfterRebufferMs = */ 3_000,
            )
            .build()

        player = ExoPlayer.Builder(this, primaryRenderersFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, !focusManager.playWithOtherApps)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        // Secondary audio-only ExoPlayer dedicated to dual-player equal-power crossfades
        val fadeRenderersFactory = DefaultRenderersFactory(this)
            .setEnableDecoderFallback(true)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)

        val fadeLoadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 8_000,
                /* maxBufferMs = */ 20_000,
                /* bufferForPlaybackMs = */ 600,
                /* bufferForPlaybackAfterRebufferMs = */ 1_200,
            )
            .build()

        crossfadePlayer = ExoPlayer.Builder(this, fadeRenderersFactory)
            .setLoadControl(fadeLoadControl)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ false)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        crossfadePlayer.volume = 0f

        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                if (audioSessionId > 0) {
                    runCatching { app.container.audioFxEngine.attachToSession(audioSessionId) }
                }
            }
        })

        if (player.audioSessionId != C.AUDIO_SESSION_ID_UNSET && player.audioSessionId > 0) {
            runCatching { app.container.audioFxEngine.attachToSession(player.audioSessionId) }
        }

        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(LivePillNotificationManager.EXTRA_OPEN_NOW_PLAYING, true)
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityIntent)
            .build()

        app.container.playerController.bindLocalPlayer(player, crossfadePlayer)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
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
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val sessionPlayer = mediaSession?.player
        if (sessionPlayer == null || !sessionPlayer.playWhenReady || sessionPlayer.mediaItemCount == 0) {
            (application as? VeloPlayApp)?.container?.livePillNotificationManager?.cancel()
            stopSelf()
        }
    }

    override fun onDestroy() {
        val app = application as? VeloPlayApp
        runCatching { app?.container?.livePillNotificationManager?.cancel() }
        runCatching { app?.container?.playerController?.unbindLocalPlayer() }
        runCatching { app?.container?.audioFxEngine?.release() }
        runCatching { app?.container?.audioFocusManager?.abandonAnyHeldFocus() }
        runCatching { if (::crossfadePlayer.isInitialized) crossfadePlayer.release() }
        runCatching {
            mediaSession?.run {
                player.release()
                release()
                mediaSession = null
            }
        }
        super.onDestroy()
    }
}
