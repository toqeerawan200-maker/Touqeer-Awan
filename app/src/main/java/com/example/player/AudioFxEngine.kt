package com.example.player

import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import com.example.data.model.EqualizerUiState
import com.example.data.model.ReverbPreset
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Dual-layer AudioFX engine binding Android Equalizer (10-band mapped),
 * BassBoost, Virtualizer, LoudnessEnhancer (+15dB turbo headroom above 100%),
 * and PresetReverb directly to ExoPlayer's audio session ID, plus real-time
 * sync with BoostAudioProcessor.
 */
class AudioFxEngine(
    val boostProcessor: BoostAudioProcessor = BoostAudioProcessor(),
) {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var presetReverb: PresetReverb? = null
    private var attachedSessionId: Int = 0
    private var currentState: EqualizerUiState = EqualizerUiState()
    private var equalizerUnsupported: Boolean = false
    private var bassBoostUnsupported: Boolean = false
    private var virtualizerUnsupported: Boolean = false
    private var loudnessEnhancerUnsupported: Boolean = false
    private var presetReverbUnsupported: Boolean = false
    private val supportedEffects: List<AudioEffect.Descriptor> by lazy {
        runCatching { AudioEffect.queryEffects()?.toList().orEmpty() }.getOrDefault(emptyList())
    }

    val visualizerFrames = boostProcessor.spectrumAnalyzer.frames

    var hardwareSupported: Boolean = true
        private set

    private fun isEffectSupported(typeUuid: UUID, requireInsertMode: Boolean = false): Boolean {
        return supportedEffects.any { descriptor ->
            descriptor.type == typeUuid &&
                (!requireInsertMode || descriptor.connectMode == AudioEffect.EFFECT_INSERT)
        }
    }

    private fun ensureEqualizer(sessionId: Int): Equalizer? {
        equalizer?.let { return it }
        if (sessionId == 0 || equalizerUnsupported) return null
        if (!isEffectSupported(AudioEffect.EFFECT_TYPE_EQUALIZER)) {
            equalizerUnsupported = true
            hardwareSupported = false
            return null
        }
        val created = runCatching { Equalizer(0, sessionId) }.getOrNull()
        if (created == null) {
            equalizerUnsupported = true
            hardwareSupported = false
        } else {
            equalizer = created
            hardwareSupported = true
        }
        return created
    }

    private fun ensureBassBoost(sessionId: Int): BassBoost? {
        bassBoost?.let { return it }
        if (sessionId == 0 || bassBoostUnsupported) return null
        if (!isEffectSupported(AudioEffect.EFFECT_TYPE_BASS_BOOST)) {
            bassBoostUnsupported = true
            return null
        }
        val created = runCatching { BassBoost(0, sessionId) }.getOrNull()
        if (created == null) {
            bassBoostUnsupported = true
        } else {
            bassBoost = created
        }
        return created
    }

    private fun ensureVirtualizer(sessionId: Int): Virtualizer? {
        virtualizer?.let { return it }
        if (sessionId == 0 || virtualizerUnsupported) return null
        if (!isEffectSupported(AudioEffect.EFFECT_TYPE_VIRTUALIZER)) {
            virtualizerUnsupported = true
            return null
        }
        val created = runCatching { Virtualizer(0, sessionId) }.getOrNull()
        if (created == null) {
            virtualizerUnsupported = true
        } else {
            virtualizer = created
        }
        return created
    }

    private fun ensureLoudnessEnhancer(sessionId: Int): LoudnessEnhancer? {
        loudnessEnhancer?.let { return it }
        if (sessionId == 0 || loudnessEnhancerUnsupported) return null
        if (!isEffectSupported(EFFECT_TYPE_LOUDNESS_ENHANCER_UUID)) {
            loudnessEnhancerUnsupported = true
            return null
        }
        val created = runCatching { LoudnessEnhancer(sessionId) }.getOrNull()
        if (created == null) {
            loudnessEnhancerUnsupported = true
        } else {
            loudnessEnhancer = created
        }
        return created
    }

    private fun ensurePresetReverb(sessionId: Int): PresetReverb? {
        presetReverb?.let { return it }
        if (sessionId == 0 || presetReverbUnsupported) return null
        if (!isEffectSupported(AudioEffect.EFFECT_TYPE_PRESET_REVERB, requireInsertMode = true)) {
            presetReverbUnsupported = true
            return null
        }
        val created = runCatching { PresetReverb(0, sessionId) }.getOrNull()
        if (created == null) {
            presetReverbUnsupported = true
        } else {
            presetReverb = created
        }
        return created
    }

    fun setVisualizerEnabled(enabled: Boolean) {
        boostProcessor.spectrumAnalyzer.enabled = enabled
        if (!enabled) boostProcessor.spectrumAnalyzer.reset()
    }

    fun attachToSession(sessionId: Int) {
        if (sessionId == 0 || sessionId == attachedSessionId) return
        release()
        attachedSessionId = sessionId
        hardwareSupported = !equalizerUnsupported && isEffectSupported(AudioEffect.EFFECT_TYPE_EQUALIZER)
        applyState(currentState)
    }

    fun applyState(state: EqualizerUiState) {
        currentState = state

        // Always update software PCM processor immediately (works on EVERY device & emulator!)
        boostProcessor.boostPercent = state.volumeBoostPercent.coerceIn(0, 300)
        boostProcessor.preampDb = if (state.enabled) state.preampDb.coerceIn(-12f, 12f) else 0f
        boostProcessor.nightModeEnabled = state.nightMode
        boostProcessor.voiceClarityEnabled = state.voiceClarity

        val eqNeeded = state.enabled && (state.bandLevelsDb.any { it != 0f } || state.voiceClarity)
        val eq = if (eqNeeded) ensureEqualizer(attachedSessionId) else equalizer
        if (eq != null) {
            runCatching {
                eq.enabled = state.enabled
                val numBands = eq.numberOfBands.toInt()
                val range = eq.bandLevelRange
                val minMb = range[0].toInt()
                val maxMb = range[1].toInt()
                for (i in 0 until numBands) {
                    val mappedDb = interpolateBandDb(state, i, numBands)
                    val mb = (mappedDb * 100f).roundToInt().coerceIn(minMb, maxMb).toShort()
                    eq.setBandLevel(i.toShort(), mb)
                }
            }
        }
        runCatching {
            if (state.enabled && state.bassBoost > 0) {
                ensureBassBoost(attachedSessionId)?.let { bb ->
                    bb.enabled = true
                    if (bb.strengthSupported) {
                        bb.setStrength(state.bassBoost.coerceIn(0, 1000).toShort())
                    }
                }
            } else {
                bassBoost?.enabled = false
            }
        }
        runCatching {
            if (state.enabled && state.virtualizer > 0) {
                ensureVirtualizer(attachedSessionId)?.let { vz ->
                    vz.enabled = true
                    if (vz.strengthSupported) {
                        vz.setStrength(state.virtualizer.coerceIn(0, 1000).toShort())
                    }
                }
            } else {
                virtualizer?.enabled = false
            }
        }
        runCatching {
            val boostOver100 = (state.volumeBoostPercent - 100).coerceIn(0, 200)
            if (boostOver100 > 0) {
                ensureLoudnessEnhancer(attachedSessionId)?.let { le ->
                    // Add up to +1200 mB hardware loudness lift alongside PCM boost for ultra-loud output
                    val gainMb = (boostOver100 * 6).coerceIn(0, 1200)
                    le.setTargetGain(gainMb)
                    le.enabled = true
                }
            } else {
                loudnessEnhancer?.let { le ->
                    le.setTargetGain(0)
                    le.enabled = false
                }
            }
        }
        runCatching {
            if (state.enabled && state.reverbPreset != ReverbPreset.NONE) {
                ensurePresetReverb(attachedSessionId)?.let { pr ->
                    pr.preset = state.reverbPreset.presetId
                    pr.enabled = true
                }
            } else {
                presetReverb?.enabled = false
            }
        }
    }

    fun setMuted(muted: Boolean) {
        boostProcessor.muted = muted
    }

    fun setVolumeBoostOnly(percent: Int) {
        applyState(currentState.copy(volumeBoostPercent = percent.coerceIn(0, 300)))
    }

    private fun interpolateBandDb(state: EqualizerUiState, hwBandIdx: Int, numHwBands: Int): Float {
        if (state.bandLevelsDb.isEmpty()) return 0f
        if (numHwBands <= 1) return state.bandLevelsDb.first()
        val pos = hwBandIdx.toFloat() / (numHwBands - 1).toFloat() * (state.bandLevelsDb.size - 1)
        val lo = pos.toInt().coerceIn(0, state.bandLevelsDb.lastIndex)
        val hi = (lo + 1).coerceIn(0, state.bandLevelsDb.lastIndex)
        val frac = pos - lo
        var db = state.bandLevelsDb[lo] * (1f - frac) + state.bandLevelsDb[hi] * frac
        if (state.voiceClarity) {
            val norm = hwBandIdx.toFloat() / (numHwBands - 1).toFloat()
            if (norm in 0.4f..0.8f) db += 3.5f
        }
        return db
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { loudnessEnhancer?.release() }
        runCatching { presetReverb?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
        presetReverb = null
        attachedSessionId = 0
    }

    private companion object {
        val EFFECT_TYPE_LOUDNESS_ENHANCER_UUID: UUID =
            UUID.fromString("fe3199be-aed0-413f-87bb-11260eb63cf1")
    }
}
