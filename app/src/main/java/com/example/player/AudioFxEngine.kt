package com.example.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import com.example.data.model.EqualizerUiState
import kotlin.math.roundToInt

/**
 * Wraps platform Android AudioFX (Equalizer, BassBoost, Virtualizer) safely
 * and binds them to ExoPlayer's active audio session ID.
 */
class AudioFxEngine {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var attachedSessionId: Int = 0
    private var currentState: EqualizerUiState = EqualizerUiState()

    var hardwareSupported: Boolean = true
        private set

    fun attachToSession(sessionId: Int) {
        if (sessionId == 0 || sessionId == attachedSessionId) return
        release()
        attachedSessionId = sessionId
        try {
            equalizer = Equalizer(0, sessionId).apply {
                enabled = currentState.enabled
            }
            bassBoost = runCatching {
                BassBoost(0, sessionId).apply {
                    enabled = currentState.enabled
                }
            }.getOrNull()
            virtualizer = runCatching {
                Virtualizer(0, sessionId).apply {
                    enabled = currentState.enabled
                }
            }.getOrNull()
            hardwareSupported = equalizer != null
            applyState(currentState)
        } catch (_: Throwable) {
            hardwareSupported = false
            release()
        }
    }

    fun applyState(state: EqualizerUiState) {
        currentState = state
        val eq = equalizer
        if (eq != null) {
            runCatching {
                eq.enabled = state.enabled
                val numBands = eq.numberOfBands.toInt()
                val range = eq.bandLevelRange
                val minMb = range[0].toInt()
                val maxMb = range[1].toInt()
                for (i in 0 until numBands) {
                    val mappedIdx = if (state.bandLevelsDb.isNotEmpty()) {
                        (i * state.bandLevelsDb.size / numBands).coerceIn(0, state.bandLevelsDb.lastIndex)
                    } else 0
                    val db = state.bandLevelsDb.getOrElse(mappedIdx) { 0f }
                    val mb = (db * 100f).roundToInt().coerceIn(minMb, maxMb).toShort()
                    eq.setBandLevel(i.toShort(), mb)
                }
            }
        }
        runCatching {
            bassBoost?.let { bb ->
                bb.enabled = state.enabled && state.bassBoost > 0
                if (bb.strengthSupported) {
                    bb.setStrength(state.bassBoost.coerceIn(0, 1000).toShort())
                }
            }
        }
        runCatching {
            virtualizer?.let { vz ->
                vz.enabled = state.enabled && state.virtualizer > 0
                if (vz.strengthSupported) {
                    vz.setStrength(state.virtualizer.coerceIn(0, 1000).toShort())
                }
            }
        }
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        attachedSessionId = 0
    }
}
