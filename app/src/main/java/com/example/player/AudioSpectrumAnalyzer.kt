package com.example.player

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Immutable snapshot of real-time decoded PCM audio energy, waveform samples,
 * and a 32-band magnitude spectrum produced directly from Media3's audio pipeline.
 * Requires zero microphone/RECORD_AUDIO permissions.
 */
@Immutable
data class VisualizerFrame(
    val bars: FloatArray = FloatArray(BAR_COUNT),
    val waveform: FloatArray = FloatArray(WAVE_COUNT),
    val energy: Float = 0f,
    val bass: Float = 0f,
    val sequence: Long = 0L,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is VisualizerFrame) return false
        return sequence == other.sequence && energy == other.energy
    }

    override fun hashCode(): Int = sequence.hashCode() * 31 + energy.hashCode()

    companion object {
        const val BAR_COUNT = 32
        const val WAVE_COUNT = 64
        val EMPTY = VisualizerFrame()
    }
}

/**
 * Lightweight, allocation-minimal PCM analyzer invoked inside BoostAudioProcessor.
 * Runs a fast 128-point Hann-windowed DFT (first 32 musical bins using log grouping)
 * plus downsampled waveform capture and smooth exponential attack/decay envelopes.
 * Throttled to ~45 Hz so it stays silky smooth without taxing the audio thread or GC.
 */
class AudioSpectrumAnalyzer {

    private val _frames = MutableStateFlow(VisualizerFrame.EMPTY)
    val frames: StateFlow<VisualizerFrame> = _frames.asStateFlow()

    @Volatile
    var enabled: Boolean = true

    private val fftSize = 128
    private val halfFft = fftSize / 2
    private val ringBuffer = FloatArray(fftSize)
    private var ringWritePos = 0

    private val hannWindow = FloatArray(fftSize) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / (fftSize - 1)))).toFloat()
    }

    // Precomputed trig lookup tables for fast DFT on 32 selected frequency bins
    private val cosTable = Array(halfFft) { k ->
        FloatArray(fftSize) { n -> cos(2.0 * PI * k * n / fftSize).toFloat() }
    }
    private val sinTable = Array(halfFft) { k ->
        FloatArray(fftSize) { n -> sin(2.0 * PI * k * n / fftSize).toFloat() }
    }

    private val rawBins = FloatArray(halfFft)
    private val smoothedBars = FloatArray(VisualizerFrame.BAR_COUNT)
    private val smoothedWave = FloatArray(VisualizerFrame.WAVE_COUNT)
    private var smoothedEnergy = 0f
    private var smoothedBass = 0f
    private var lastEmitNanos = 0L
    private var sequenceCounter = 0L

    // Throttle emissions to ~16ms (~60 FPS) for silky-smooth real-time waveform animation
    private val minEmitIntervalNanos = 16_000_000L

    fun onPcmSampleMono(sample: Float) {
        if (!enabled) return
        ringBuffer[ringWritePos] = sample.coerceIn(-1.5f, 1.5f)
        ringWritePos = (ringWritePos + 1) and (fftSize - 1)
    }

    fun maybeEmitFrame() {
        if (!enabled) return
        val now = System.nanoTime()
        if (now - lastEmitNanos < minEmitIntervalNanos) return
        lastEmitNanos = now

        val writeSnapshot = ringWritePos

        // Capture downsampled waveform & compute RMS energy
        var sumSq = 0f
        val waveOut = FloatArray(VisualizerFrame.WAVE_COUNT)
        val step = fftSize / VisualizerFrame.WAVE_COUNT // 2 samples per point
        for (i in 0 until VisualizerFrame.WAVE_COUNT) {
            val idx = (writeSnapshot + i * step) and (fftSize - 1)
            val s = ringBuffer[idx]
            val smooth = smoothedWave[i] * 0.36f + s * 0.64f
            smoothedWave[i] = smooth
            waveOut[i] = (smooth * 1.15f).coerceIn(-1f, 1f)
            sumSq += s * s
        }
        val rms = sqrt(sumSq / VisualizerFrame.WAVE_COUNT).coerceIn(0f, 1.2f)
        val targetEnergy = (rms * 2.4f).coerceIn(0f, 1f)
        smoothedEnergy = if (targetEnergy > smoothedEnergy) {
            smoothedEnergy * 0.32f + targetEnergy * 0.68f
        } else {
            smoothedEnergy * 0.78f + targetEnergy * 0.22f
        }

        // Fast Hann-windowed DFT for frequency bins 1..63
        for (k in 1 until halfFft) {
            var re = 0f
            var im = 0f
            val cRow = cosTable[k]
            val sRow = sinTable[k]
            for (n in 0 until fftSize) {
                val sample = ringBuffer[(writeSnapshot + n) and (fftSize - 1)] * hannWindow[n]
                re += sample * cRow[n]
                im -= sample * sRow[n]
            }
            val mag = sqrt(re * re + im * im) / (fftSize * 0.145f)
            rawBins[k] = mag.coerceIn(0f, 1.6f)
        }

        // Map bins musically into 32 display bars (denser resolution in lows/mids, airy highs)
        val barsOut = FloatArray(VisualizerFrame.BAR_COUNT)
        for (i in 0 until VisualizerFrame.BAR_COUNT) {
            val ratio = i.toFloat() / (VisualizerFrame.BAR_COUNT - 1).toFloat()
            val binStart = (1 + (ratio * ratio * 46f).toInt()).coerceIn(1, halfFft - 1)
            val binEnd = (binStart + if (i < 10) 1 else 2).coerceIn(binStart, halfFft - 1)
            var peak = 0f
            for (b in binStart..binEnd) {
                if (rawBins[b] > peak) peak = rawBins[b]
            }
            // Slight treble lift so high frequencies stay visually lively alongside bass hits
            val tilt = 0.88f + ratio * 1.05f
            val target = (peak * tilt).coerceIn(0f, 1f)
            val prev = smoothedBars[i]
            val next = if (target > prev) {
                prev * 0.28f + target * 0.72f
            } else {
                prev * 0.76f + target * 0.24f
            }
            smoothedBars[i] = next
            barsOut[i] = next
        }

        val bassTarget = ((barsOut[0] * 0.35f + barsOut[1] * 0.3f + barsOut[2] * 0.2f + barsOut[3] * 0.15f))
            .coerceIn(0f, 1f)
        smoothedBass = if (bassTarget > smoothedBass) {
            smoothedBass * 0.26f + bassTarget * 0.74f
        } else {
            smoothedBass * 0.80f + bassTarget * 0.20f
        }

        sequenceCounter++
        _frames.value = VisualizerFrame(
            bars = barsOut,
            waveform = waveOut,
            energy = smoothedEnergy,
            bass = smoothedBass,
            sequence = sequenceCounter,
        )
    }

    fun reset() {
        ringBuffer.fill(0f)
        rawBins.fill(0f)
        smoothedBars.fill(0f)
        smoothedWave.fill(0f)
        smoothedEnergy = 0f
        smoothedBass = 0f
        ringWritePos = 0
        sequenceCounter++
        _frames.value = VisualizerFrame(sequence = sequenceCounter)
    }
}
