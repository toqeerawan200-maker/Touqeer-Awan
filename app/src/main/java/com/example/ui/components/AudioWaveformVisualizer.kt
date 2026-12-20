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
import kotlin.math.sin

/**
 * Smooths real-time VisualizerFrame bars and waveform samples at display frame rate
 * so the animation stays fluid even between audio buffer updates and gently decays
 * to calm silence when playback pauses.
 */
@Composable
private fun rememberSmoothedAudioState(
    frame: VisualizerFrame,
    isPlaying: Boolean,
    sensitivity: Float,
): SmoothedVisualizerState {
    val state = remember { SmoothedVisualizerState() }
    var tick by remember { mutableLongStateOf(0L) }

    LaunchedEffect(isPlaying, sensitivity) {
        while (true) {
            withFrameNanos {
                val sens = sensitivity.coerceIn(0.4f, 2.2f)
                val targetBars = frame.bars
                val targetWave = frame.waveform
                var maxActive = 0f

                for (i in state.bars.indices) {
                    val raw = if (isPlaying) (targetBars.getOrElse(i) { 0f } * sens).coerceIn(0f, 1f) else 0f
                    val prev = state.bars[i]
                    val next = if (raw > prev) prev * 0.30f + raw * 0.70f else prev * 0.84f + raw * 0.16f
                    state.bars[i] = if (next < 0.004f) 0f else next
                    // Peak hold marker with gentle gravity fall
                    val peak = state.peaks[i]
                    state.peaks[i] = if (next >= peak) next else (peak - 0.014f).coerceAtLeast(0f)
                    if (next > maxActive) maxActive = next
                }

                for (i in state.wave.indices) {
                    val raw = if (isPlaying) (targetWave.getOrElse(i) { 0f } * sens).coerceIn(-1f, 1f) else 0f
                    val prev = state.wave[i]
                    val next = prev * 0.45f + raw * 0.55f
                    state.wave[i] = if (abs(next) < 0.003f) 0f else next
                }

                val targetBass = if (isPlaying) (frame.bass * sens).coerceIn(0f, 1f) else 0f
                state.bass = if (targetBass > state.bass) {
                    state.bass * 0.38f + targetBass * 0.62f
                } else {
                    state.bass * 0.86f + targetBass * 0.14f
                }

                val targetEnergy = if (isPlaying) (frame.energy * sens).coerceIn(0f, 1f) else 0f
                state.energy = if (targetEnergy > state.energy) {
                    state.energy * 0.38f + targetEnergy * 0.62f
                } else {
                    state.energy * 0.86f + targetEnergy * 0.14f
                }

                state.version++
                tick = state.version

                // Stop spinning at full 60fps once completely settled while paused
                if (!isPlaying && maxActive == 0f && state.energy < 0.005f) {
                    return@withFrameNanos
                }
            }
            if (!isPlaying && state.energy < 0.005f) break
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
 * Full-width real-time audio waveform visualizer supporting 4 distinct artistic styles.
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
                val brush = Brush.verticalGradient(
                    0f to primaryColor,
                    0.55f to secondaryColor,
                    1f to primaryColor.copy(alpha = 0.35f),
                )
                for (i in 0 until count) {
                    val srcIdx = (i * VisualizerFrame.BAR_COUNT) / count
                    val level = smoothed.bars[srcIdx]
                    val minH = (h * 0.08f).coerceAtLeast(3f)
                    val barH = (minH + level * (h - minH)).coerceAtMost(h)
                    val x = i * slotW + gapOffset
                    val topY = h - barH
                    drawRoundRect(
                        brush = brush,
                        topLeft = Offset(x, topY),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                    )
                    // Crisp floating peak cap
                    val peak = smoothed.peaks[srcIdx]
                    if (peak > 0.06f) {
                        val peakY = (h - (minH + peak * (h - minH)) - 4f).coerceAtLeast(2f)
                        drawRoundRect(
                            color = primaryColor.copy(alpha = 0.92f),
                            topLeft = Offset(x, peakY),
                            size = Size(barW, 2.5f.dp.toPx().coerceAtMost(4f)),
                            cornerRadius = CornerRadius(2f, 2f),
                        )
                    }
                }
            }

            VisualizerStyle.MIRROR_WAVE, VisualizerStyle.RADIAL -> {
                val count = barCount.coerceIn(12, VisualizerFrame.BAR_COUNT)
                val slotW = w / count
                val barW = (slotW * 0.52f).coerceAtLeast(2.5f)
                val gapOffset = (slotW - barW) / 2f
                val centerIndex = (count - 1) / 2f
                val brush = Brush.horizontalGradient(
                    0f to secondaryColor,
                    0.5f to primaryColor,
                    1f to secondaryColor,
                )
                for (i in 0 until count) {
                    // Symmetrical center-weighted mirror mapping for balanced stereo look
                    val dist = abs(i - centerIndex) / centerIndex.coerceAtLeast(1f)
                    val srcIdx = (dist * (VisualizerFrame.BAR_COUNT - 1)).toInt().coerceIn(0, VisualizerFrame.BAR_COUNT - 1)
                    val waveMod = abs(smoothed.wave[(i * 2) % VisualizerFrame.WAVE_COUNT])
                    val amp = ((smoothed.bars[srcIdx] * 0.72f + waveMod * 0.38f)).coerceIn(0f, 1f)
                    val idleBreathe = if (isPlaying) 0.08f + 0.03f * sin(slowPhase + i * 0.45f) else 0.06f
                    val halfH = ((idleBreathe + amp * 0.92f) * (h * 0.48f)).coerceAtLeast(2f)
                    val x = i * slotW + gapOffset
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

                // Back soft translucent ribbon (secondary color)
                val backPath = Path()
                val backFill = Path()
                for (i in 0 until count) {
                    val x = i * stepX
                    val window = sin(PI * i / (count - 1)).toFloat()
                    val sample = smoothed.wave[i]
                    val breath = if (isPlaying) 0.08f * sin(slowPhase + i * 0.22f) else 0.03f * sin(slowPhase + i * 0.18f)
                    val y = centerY + (sample * 0.85f + breath) * (h * 0.46f) * (0.28f + 0.72f * window)
                    if (i == 0) {
                        backPath.moveTo(x, y)
                        backFill.moveTo(x, centerY)
                        backFill.lineTo(x, y)
                    } else {
                        val prevX = (i - 1) * stepX
                        val midX = (prevX + x) / 2f
                        backPath.quadraticTo(prevX, centerY, midX, y)
                        backFill.lineTo(x, y)
                    }
                }
                backFill.lineTo(w, centerY)
                backFill.close()

                drawPath(
                    path = backFill,
                    brush = Brush.verticalGradient(
                        0f to secondaryColor.copy(alpha = 0.26f),
                        0.5f to secondaryColor.copy(alpha = 0.06f),
                        1f to primaryColor.copy(alpha = 0.22f),
                    ),
                )
                drawPath(
                    path = backPath,
                    color = secondaryColor.copy(alpha = 0.65f),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                )

                // Front crisp waveform line (primary color)
                val frontPath = Path()
                for (i in 0 until count) {
                    val x = i * stepX
                    val window = sin(PI * i / (count - 1)).toFloat()
                    val barIdx = (i * VisualizerFrame.BAR_COUNT / count).coerceIn(0, VisualizerFrame.BAR_COUNT - 1)
                    val combined = smoothed.wave[i] * 0.75f +
                        sin(slowPhase * 2f + i * 0.35f) * smoothed.bars[barIdx] * 0.38f
                    val y = centerY - combined * (h * 0.44f) * (0.22f + 0.78f * window)
                    if (i == 0) {
                        frontPath.moveTo(x, y)
                    } else {
                        frontPath.lineTo(x, y)
                    }
                }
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
    rayCount: Int = 48,
) {
    val smoothed = rememberSmoothedAudioState(frame, isPlaying, sensitivity)

    Canvas(modifier = modifier.fillMaxSize()) {
        @Suppress("UNUSED_EXPRESSION")
        smoothed.renderTick

        val cx = size.width / 2f
        val cy = size.height / 2f
        val minDim = size.minDimension
        val baseRadius = minDim * 0.385f
        val maxRayLen = minDim * 0.115f

        // Bass-reactive soft ambient glow ring behind the disc
        val glowRadius = baseRadius + smoothed.bass * (minDim * 0.045f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryColor.copy(alpha = 0.04f + smoothed.bass * 0.22f),
                    secondaryColor.copy(alpha = 0.02f + smoothed.energy * 0.10f),
                    Color.Transparent,
                ),
                center = Offset(cx, cy),
                radius = glowRadius + maxRayLen,
            ),
            radius = glowRadius + maxRayLen,
            center = Offset(cx, cy),
        )

        val stepAngle = (2.0 * PI) / rayCount
        for (i in 0 until rayCount) {
            val angle = i * stepAngle - PI / 2.0
            // Mirror spectrum around both halves of the circle for graceful symmetry
            val halfIdx = if (i < rayCount / 2) i else (rayCount - 1 - i)
            val srcIdx = (halfIdx * VisualizerFrame.BAR_COUNT / (rayCount / 2).coerceAtLeast(1))
                .coerceIn(0, VisualizerFrame.BAR_COUNT - 1)
            val amp = smoothed.bars[srcIdx]
            val rayLen = 3.dp.toPx() + amp * maxRayLen
            val cosA = cos(angle).toFloat()
            val sinA = sin(angle).toFloat()

            val start = Offset(cx + cosA * baseRadius, cy + sinA * baseRadius)
            val end = Offset(cx + cosA * (baseRadius + rayLen), cy + sinA * (baseRadius + rayLen))
            val rayColor = if (i % 2 == 0) {
                primaryColor.copy(alpha = 0.45f + amp * 0.55f)
            } else {
                secondaryColor.copy(alpha = 0.38f + amp * 0.55f)
            }

            drawLine(
                color = rayColor,
                start = start,
                end = end,
                strokeWidth = 3.dp.toPx(),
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
