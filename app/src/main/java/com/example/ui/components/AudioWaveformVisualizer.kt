package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.data.model.VisualizerStyle
import com.example.player.VisualizerFrame
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * Smooths real-time [VisualizerFrame] bars, peaks, and waveform samples at display
 * frame rate (60/90/120 Hz) using delta-time exponential attack/decay envelopes.
 *
 * Uses [rememberUpdatedState] so the frame loop always reads the latest live PCM
 * frame emitted by Media3's audio pipeline instead of stalling on the initial frame.
 */
@Composable
private fun rememberSmoothedAudioState(
    frame: VisualizerFrame,
    isPlaying: Boolean,
    sensitivity: Float,
): SmoothedVisualizerState {
    val state = remember { SmoothedVisualizerState() }
    val latestFrame by rememberUpdatedState(frame)
    val latestSensitivity by rememberUpdatedState(sensitivity)
    var tick by remember { mutableLongStateOf(0L) }

    LaunchedEffect(isPlaying) {
        var lastNanos = 0L
        while (true) {
            var shouldStop = false
            withFrameNanos { frameNanos ->
                val dtSec = if (lastNanos == 0L) {
                    1f / 60f
                } else {
                    ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
                }
                lastNanos = frameNanos

                val curFrame = latestFrame
                val sens = latestSensitivity.coerceIn(0.4f, 2.2f)
                val targetBars = curFrame.bars
                val targetWave = curFrame.waveform

                // Frame-rate independent exponential smoothing factors
                val barAttack = 1f - exp(-28f * dtSec)
                val barDecay = 1f - exp(-9.5f * dtSec)
                val waveBlend = 1f - exp(-26f * dtSec)
                val energyAttack = 1f - exp(-22f * dtSec)
                val energyDecay = 1f - exp(-7.5f * dtSec)
                val peakDrop = 0.85f * dtSec

                var maxActive = 0f
                var maxPeak = 0f

                for (i in state.bars.indices) {
                    val raw = if (isPlaying) {
                        (targetBars.getOrElse(i) { 0f } * sens).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    val prev = state.bars[i]
                    val k = if (raw > prev) barAttack else barDecay
                    val next = prev + (raw - prev) * k
                    val clamped = if (next < 0.004f) 0f else next
                    state.bars[i] = clamped

                    val peak = state.peaks[i]
                    val nextPeak = if (clamped >= peak) clamped else (peak - peakDrop).coerceAtLeast(0f)
                    state.peaks[i] = nextPeak

                    if (clamped > maxActive) maxActive = clamped
                    if (nextPeak > maxPeak) maxPeak = nextPeak
                }

                for (i in state.wave.indices) {
                    val raw = if (isPlaying) {
                        (targetWave.getOrElse(i) { 0f } * sens).coerceIn(-1f, 1f)
                    } else {
                        0f
                    }
                    val prev = state.wave[i]
                    val next = prev + (raw - prev) * waveBlend
                    state.wave[i] = if (abs(next) < 0.003f) 0f else next
                }

                val targetBass = if (isPlaying) (curFrame.bass * sens).coerceIn(0f, 1f) else 0f
                val bassK = if (targetBass > state.bass) energyAttack else energyDecay
                state.bass = (state.bass + (targetBass - state.bass) * bassK).let { if (it < 0.003f) 0f else it }

                val targetEnergy = if (isPlaying) (curFrame.energy * sens).coerceIn(0f, 1f) else 0f
                val energyK = if (targetEnergy > state.energy) energyAttack else energyDecay
                state.energy = (state.energy + (targetEnergy - state.energy) * energyK).let { if (it < 0.003f) 0f else it }

                state.version++
                tick = state.version

                // Stop looping once all bars, peak caps, and glow have smoothly settled while paused
                if (!isPlaying && maxActive == 0f && maxPeak == 0f && state.energy < 0.004f && state.bass < 0.004f) {
                    shouldStop = true
                }
            }
            if (shouldStop) break
        }
    }

    // Touch tick so Canvas invalidates every active frame without recomposing parent layouts
    state.renderTick = tick
    return state
}

private class SmoothedVisualizerState {
    val bars = FloatArray(VisualizerFrame.BAR_COUNT)
    val peaks = FloatArray(VisualizerFrame.BAR_COUNT)
    val wave = FloatArray(VisualizerFrame.WAVE_COUNT)
    var bass: Float = 0f
    var energy: Float = 0f
    var version: Long = 0L
    var renderTick: Long = 0L
}

/**
 * Full-width real-time audio waveform visualizer supporting 4 distinct artistic styles:
 * - [VisualizerStyle.BARS]: Rounded spectrum bars with soft ambient glow & falling peak caps
 * - [VisualizerStyle.MIRROR_WAVE]: Center-symmetric mirrored pill waveform with soft aura
 * - [VisualizerStyle.RIBBON]: Smooth quadratic-interpolated dual-wave audio ribbon with glow
 * - [VisualizerStyle.RADIAL]: Mirrored waveform paired with the orbiting album disc halo
 *
 * Uses only MaterialTheme semantic colors so it adapts seamlessly across all 4 themes.
 */
@Composable
fun AudioWaveformVisualizer(
    frame: VisualizerFrame,
    isPlaying: Boolean,
    style: VisualizerStyle,
    primaryColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier,
    sensitivity: Float = 1.15f,
    barCount: Int = 32,
) {
    val smoothed = rememberSmoothedAudioState(frame, isPlaying, sensitivity)
    val phaseTransition = rememberInfiniteTransition(label = "viz_phase")
    val slowPhase by phaseTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )

    Canvas(modifier = modifier) {
        @Suppress("UNUSED_EXPRESSION")
        smoothed.renderTick

        val w = size.width
        val h = size.height
        val centerY = h / 2f
        if (w <= 0f || h <= 0f) return@Canvas

        when (style) {
            VisualizerStyle.BARS -> {
                val count = barCount.coerceIn(8, VisualizerFrame.BAR_COUNT)
                val slotW = w / count
                val barW = (slotW * 0.58f).coerceAtLeast(3f)
                val gapOffset = (slotW - barW) / 2f
                val baseY = h * 0.88f
                val usableH = h * 0.82f
                val brush = Brush.verticalGradient(
                    0f to primaryColor,
                    0.52f to secondaryColor,
                    1f to primaryColor.copy(alpha = 0.42f),
                )
                val reflectionBrush = Brush.verticalGradient(
                    0f to primaryColor.copy(alpha = 0.24f),
                    1f to Color.Transparent,
                )

                // Subtle horizon baseline
                drawLine(
                    color = primaryColor.copy(alpha = 0.16f + smoothed.energy * 0.18f),
                    start = Offset(0f, baseY),
                    end = Offset(w, baseY),
                    strokeWidth = 1.dp.toPx(),
                )

                for (i in 0 until count) {
                    val srcIdx = (i * VisualizerFrame.BAR_COUNT) / count
                    val rawLevel = smoothed.bars[srcIdx]
                    // Subtle organic shimmer during active playback so quiet passages still feel alive
                    val idleShimmer = if (isPlaying) {
                        0.05f + 0.025f * sin(slowPhase * 1.4f + i * 0.52f)
                    } else {
                        0.0f
                    }
                    val level = (rawLevel + idleShimmer * (1f - rawLevel)).coerceIn(0f, 1f)
                    val minH = (usableH * 0.07f).coerceAtLeast(3f)
                    val barH = (minH + level * (usableH - minH)).coerceAtMost(usableH)
                    val x = i * slotW + gapOffset
                    val topY = baseY - barH

                    drawRoundRect(
                        brush = brush,
                        topLeft = Offset(x, topY),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                    )

                    // Subtle mirror reflection below baseline
                    val reflH = (barH * 0.16f).coerceAtMost(h - baseY)
                    if (reflH > 1.5f) {
                        drawRoundRect(
                            brush = reflectionBrush,
                            topLeft = Offset(x, baseY + 1.5f),
                            size = Size(barW, reflH),
                            cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                        )
                    }

                    // Crisp floating peak cap
                    val peak = smoothed.peaks[srcIdx]
                    if (peak > 0.05f) {
                        val peakH = 2.5.dp.toPx().coerceAtMost(4f)
                        val peakY = (baseY - (minH + peak * (usableH - minH)) - peakH - 2.dp.toPx())
                            .coerceAtLeast(1f)
                        drawRoundRect(
                            color = primaryColor.copy(alpha = 0.94f),
                            topLeft = Offset(x, peakY),
                            size = Size(barW, peakH),
                            cornerRadius = CornerRadius(2f, 2f),
                        )
                    }
                }
            }

            VisualizerStyle.MIRROR_WAVE, VisualizerStyle.RADIAL -> {
                val count = barCount.coerceIn(12, VisualizerFrame.BAR_COUNT)
                val slotW = w / count
                val barW = (slotW * 0.50f).coerceAtLeast(2.5f)
                val gapOffset = (slotW - barW) / 2f
                val centerIndex = (count - 1) / 2f

                // Soft central ambient glow pulsing with overall energy
                if (smoothed.energy > 0.01f || isPlaying) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            0f to Color.Transparent,
                            0.5f to primaryColor.copy(alpha = 0.05f + smoothed.energy * 0.14f),
                            1f to Color.Transparent,
                        ),
                        topLeft = Offset(0f, centerY - h * 0.34f),
                        size = Size(w, h * 0.68f),
                        cornerRadius = CornerRadius(h * 0.34f, h * 0.34f),
                    )
                }

                val brush = Brush.horizontalGradient(
                    0f to secondaryColor.copy(alpha = 0.85f),
                    0.5f to primaryColor,
                    1f to secondaryColor.copy(alpha = 0.85f),
                )
                val auraBrush = Brush.horizontalGradient(
                    0f to secondaryColor.copy(alpha = 0.22f),
                    0.5f to primaryColor.copy(alpha = 0.28f),
                    1f to secondaryColor.copy(alpha = 0.22f),
                )

                for (i in 0 until count) {
                    // Symmetrical center-weighted mirror mapping for balanced stereo look
                    val dist = abs(i - centerIndex) / centerIndex.coerceAtLeast(1f)
                    val srcIdx = (dist * (VisualizerFrame.BAR_COUNT - 1)).toInt()
                        .coerceIn(0, VisualizerFrame.BAR_COUNT - 1)
                    val waveMod = abs(smoothed.wave[(i * 2) % VisualizerFrame.WAVE_COUNT])
                    val envelope = 1f - dist * 0.30f
                    val amp = ((smoothed.bars[srcIdx] * 0.72f + waveMod * 0.36f) * envelope).coerceIn(0f, 1f)
                    val idleBreathe = if (isPlaying) {
                        0.08f + 0.04f * sin(slowPhase * 1.5f + i * 0.42f)
                    } else {
                        0.05f
                    }
                    val halfH = ((idleBreathe + amp * 0.90f) * (h * 0.48f)).coerceAtLeast(2f)
                    val x = i * slotW + gapOffset

                    // Outer soft aura bar when energy is active
                    if (amp > 0.14f) {
                        val auraExpand = 2.dp.toPx()
                        drawRoundRect(
                            brush = auraBrush,
                            topLeft = Offset(x - auraExpand * 0.4f, centerY - halfH - auraExpand * 0.5f),
                            size = Size(barW + auraExpand * 0.8f, halfH * 2f + auraExpand),
                            cornerRadius = CornerRadius((barW + auraExpand) / 2f, (barW + auraExpand) / 2f),
                        )
                    }

                    drawRoundRect(
                        brush = brush,
                        topLeft = Offset(x, centerY - halfH),
                        size = Size(barW, halfH * 2f),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                    )
                }
            }

            VisualizerStyle.RIBBON -> {
                val count = VisualizerFrame.WAVE_COUNT
                val stepX = w / (count - 1).coerceAtLeast(1)
                val backPointsY = FloatArray(count)
                val frontPointsY = FloatArray(count)

                for (i in 0 until count) {
                    val window = sin(PI * i / (count - 1)).toFloat()
                    val taper = 0.20f + 0.80f * window
                    val sample = smoothed.wave[i]
                    val breath = if (isPlaying) {
                        0.07f * sin(slowPhase * 1.3f + i * 0.22f)
                    } else {
                        0.02f * sin(slowPhase + i * 0.18f)
                    }
                    backPointsY[i] = centerY + (sample * 0.82f + breath) * (h * 0.44f) * taper

                    val barIdx = (i * VisualizerFrame.BAR_COUNT / count)
                        .coerceIn(0, VisualizerFrame.BAR_COUNT - 1)
                    val harmonic = sin(slowPhase * 2f + i * 0.34f) * smoothed.bars[barIdx] * 0.42f
                    val idleWave = if (isPlaying) 0.05f * cos(slowPhase * 1.8f + i * 0.26f) else 0f
                    val combined = sample * 0.72f + harmonic + idleWave
                    frontPointsY[i] = centerY - combined * (h * 0.43f) * taper
                }

                // True midpoint quadratic Bézier interpolation for silky smooth curves
                val backPath = smoothCurvePath(backPointsY, stepX)
                val backFill = Path().apply {
                    addPath(backPath)
                    lineTo(w, centerY)
                    lineTo(0f, centerY)
                    close()
                }
                val frontPath = smoothCurvePath(frontPointsY, stepX)

                // Soft baseline glow fill under back ribbon
                drawPath(
                    path = backFill,
                    brush = Brush.verticalGradient(
                        0f to secondaryColor.copy(alpha = 0.24f + smoothed.energy * 0.10f),
                        0.5f to secondaryColor.copy(alpha = 0.06f),
                        1f to primaryColor.copy(alpha = 0.22f + smoothed.energy * 0.10f),
                    ),
                )
                // Back ribbon stroke
                drawPath(
                    path = backPath,
                    color = secondaryColor.copy(alpha = 0.62f),
                    style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round),
                )
                // Front soft halo glow stroke
                drawPath(
                    path = frontPath,
                    brush = Brush.horizontalGradient(
                        0f to secondaryColor.copy(alpha = 0.22f),
                        0.5f to primaryColor.copy(alpha = 0.34f + smoothed.energy * 0.18f),
                        1f to secondaryColor.copy(alpha = 0.22f),
                    ),
                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round),
                )
                // Front crisp core waveform ribbon
                drawPath(
                    path = frontPath,
                    brush = Brush.horizontalGradient(
                        0f to secondaryColor,
                        0.5f to primaryColor,
                        1f to secondaryColor,
                    ),
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }
    }
}

private fun smoothCurvePath(ys: FloatArray, stepX: Float): Path {
    val path = Path()
    if (ys.isEmpty()) return path
    path.moveTo(0f, ys[0])
    if (ys.size == 1) return path
    for (i in 1 until ys.size) {
        val prevX = (i - 1) * stepX
        val prevY = ys[i - 1]
        val curX = i * stepX
        val curY = ys[i]
        val midX = (prevX + curX) * 0.5f
        val midY = (prevY + curY) * 0.5f
        path.quadraticTo(prevX, prevY, midX, midY)
    }
    val lastIdx = ys.lastIndex
    path.lineTo(lastIdx * stepX, ys[lastIdx])
    return path
}

/**
 * Circular real-time audio spectrum halo that orbits smoothly around the album disc
 * in AudioPlayerSheet. Reacts directly to decoded bass & frequency bands.
 */
@Composable
fun RadialVisualizerHalo(
    frame: VisualizerFrame,
    isPlaying: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier,
    sensitivity: Float = 1.15f,
    rayCount: Int = 56,
) {
    val smoothed = rememberSmoothedAudioState(frame, isPlaying, sensitivity)
    val phaseTransition = rememberInfiniteTransition(label = "radial_phase")
    val slowSpin by phaseTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(14_000, easing = LinearEasing), RepeatMode.Restart),
        label = "radial_spin",
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        @Suppress("UNUSED_EXPRESSION")
        smoothed.renderTick

        val cx = size.width / 2f
        val cy = size.height / 2f
        val minDim = size.minDimension
        val baseRadius = minDim * 0.385f
        val maxRayLen = minDim * 0.125f

        // Bass-reactive soft ambient glow ring behind the disc
        val pulseRadius = baseRadius + smoothed.bass * (minDim * 0.05f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryColor.copy(alpha = 0.06f + smoothed.bass * 0.28f),
                    secondaryColor.copy(alpha = 0.03f + smoothed.energy * 0.14f),
                    Color.Transparent,
                ),
                center = Offset(cx, cy),
                radius = pulseRadius + maxRayLen,
            ),
            radius = pulseRadius + maxRayLen,
            center = Offset(cx, cy),
        )

        // Delicate glowing bass ring hugging the disc edge
        drawCircle(
            color = primaryColor.copy(alpha = 0.24f + smoothed.bass * 0.42f),
            radius = baseRadius - 2.dp.toPx() + smoothed.bass * 3.dp.toPx(),
            center = Offset(cx, cy),
            style = Stroke(width = 1.5.dp.toPx()),
        )

        val stepAngle = (2.0 * PI) / rayCount
        val angleOffset = if (isPlaying) slowSpin * 0.2f else 0f
        for (i in 0 until rayCount) {
            val angle = i * stepAngle - PI / 2.0 + angleOffset
            // Mirror spectrum around both halves of the circle for graceful symmetry
            val halfIdx = if (i < rayCount / 2) i else (rayCount - 1 - i)
            val srcIdx = (halfIdx * VisualizerFrame.BAR_COUNT / (rayCount / 2).coerceAtLeast(1))
                .coerceIn(0, VisualizerFrame.BAR_COUNT - 1)
            val amp = smoothed.bars[srcIdx]
            val breathe = if (isPlaying) 0.06f + 0.03f * sin(slowSpin * 3f + i * 0.4f) else 0.0f
            val rayLen = 3.dp.toPx() + ((amp + breathe * (1f - amp)).coerceIn(0f, 1f)) * maxRayLen
            val cosA = cos(angle).toFloat()
            val sinA = sin(angle).toFloat()

            val start = Offset(cx + cosA * baseRadius, cy + sinA * baseRadius)
            val end = Offset(cx + cosA * (baseRadius + rayLen), cy + sinA * (baseRadius + rayLen))
            val rayColor = if (i % 2 == 0) {
                primaryColor.copy(alpha = 0.44f + amp * 0.56f)
            } else {
                secondaryColor.copy(alpha = 0.36f + amp * 0.58f)
            }

            drawLine(
                color = rayColor,
                start = start,
                end = end,
                strokeWidth = 2.8.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

/**
 * Compact real-time spectrum strip ideal for MiniPlayerBar and hero banners.
 */
@Composable
fun LiveMiniWaveform(
    frame: VisualizerFrame,
    isPlaying: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier,
    barCount: Int = 10,
) {
    AudioWaveformVisualizer(
        frame = frame,
        isPlaying = isPlaying,
        style = VisualizerStyle.BARS,
        primaryColor = primaryColor,
        secondaryColor = secondaryColor,
        sensitivity = 1.25f,
        barCount = barCount,
        modifier = modifier
            .fillMaxWidth()
            .height(20.dp),
    )
}
