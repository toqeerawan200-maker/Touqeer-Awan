package com.example.player

import android.content.Context
import android.media.AudioAttributes as PlatformAudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer

/**
 * Coordinates Android AudioAttributes and AudioFocus policy across Media3 players:
 * - Exclusive mode (default): requests AUDIOFOCUS_GAIN via ExoPlayer so calls/other media apps pause cleanly.
 * - Mix mode ("Play together with other apps"): disables ExoPlayer's automatic focus handling and
 *   abandons any active focus request so audio plays simultaneously with other apps.
 */
class AudioFocusManager(context: Context) {

    private val audioManager: AudioManager? =
        runCatching { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }.getOrNull()
    private var legacyFocusListener: AudioManager.OnAudioFocusChangeListener? = null
    private var focusRequest: AudioFocusRequest? = null

    @Volatile
    var playWithOtherApps: Boolean = false
        private set

    fun buildMedia3Attributes(forSpeech: Boolean = false): AudioAttributes {
        return AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(if (forSpeech) C.AUDIO_CONTENT_TYPE_SPEECH else C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
    }

    /**
     * Applies current focus policy directly to the given ExoPlayer instance.
     * When playWithOtherApps is true, Media3 will NOT pause or duck other apps or react to focus loss.
     */
    fun applyToPlayer(player: ExoPlayer, mixWithOthers: Boolean) {
        playWithOtherApps = mixWithOthers
        val attrs = buildMedia3Attributes()
        runCatching {
            player.setAudioAttributes(attrs, /* handleAudioFocus = */ !mixWithOthers)
        }
        if (mixWithOthers) {
            abandonAnyHeldFocus()
        }
    }

    /**
     * Explicitly abandons any lingering system audio focus held via AudioManager
     * so other apps immediately regain uninterrupted playback when Mix mode is enabled.
     */
    fun abandonAnyHeldFocus() {
        val mgr = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { mgr.abandonAudioFocusRequest(it) }
                focusRequest = null
            } else {
                @Suppress("DEPRECATION")
                legacyFocusListener?.let { mgr.abandonAudioFocus(it) }
                legacyFocusListener = null
            }
        }
    }

    /**
     * Requests transient duck/gain focus only when exclusive mode is active.
     */
    fun requestExclusiveFocusIfNeeded(onFocusChange: (Int) -> Unit): Boolean {
        if (playWithOtherApps) return true
        val mgr = audioManager ?: return false
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs = PlatformAudioAttributes.Builder()
                    .setUsage(PlatformAudioAttributes.USAGE_MEDIA)
                    .setContentType(PlatformAudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(attrs)
                    .setAcceptsDelayedFocusGain(true)
                    .setWillPauseWhenDucked(false)
                    .setOnAudioFocusChangeListener(onFocusChange)
                    .build()
                focusRequest = req
                mgr.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            } else {
                @Suppress("DEPRECATION")
                val listener = AudioManager.OnAudioFocusChangeListener(onFocusChange)
                legacyFocusListener = listener
                @Suppress("DEPRECATION")
                mgr.requestAudioFocus(
                    listener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN,
                ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            }
        }.getOrDefault(false)
    }

    fun statusLabel(): String = if (playWithOtherApps) {
        "Mixing with other apps"
    } else {
        "Exclusive audio focus"
    }
}
