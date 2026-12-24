package com.example.ui.components

import android.app.Activity
import android.media.AudioManager
import android.os.SystemClock
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Bulletproof unified gesture surface for VideoPlayerScreen.
 *
 * Guarantees:
 * 1. Vertical volume / brightness swipes NEVER accidentally trigger 2x hold-speed:
 *    - Tight directional drag slop locks BRIGHTNESS / VOLUME / SEEK immediately.
 *    - Hold-speed requires strict finger stillness for >= 650ms.
 *    - Even if hold-speed activates, a vertical swipe immediately cancels hold-speed,
 *      restores previous speed, and seamlessly transitions into volume/brightness.
 * 2. Never hangs or sticks on OEM devices:
 *    - AudioManager.setStreamVolume runs asynchronously on Dispatchers.IO.
 *    - try/finally + DisposableEffect guarantee speed & HUD always reset on release/cancel/exit.
 * 3. Uses rememberUpdatedState keyed ONLY on [isScreenLocked] so active drags never cancel mid-move.
 */
@Composable
fun PlayerGestureLayer(
    isScreenLocked: Boolean,
    activity: Activity?,
    audioManager: AudioManager?,
    maxVolume: Int,
    durationMs: Long,
    positionMs: Long,
    playbackSpeed: Float,
    longPressSpeed: Float,
    doubleTapSeekSec: Int,
    volumeBoostPercent: Int,
    onToggleControls: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onVolumeBoostChange: (Int) -> Unit,
    onBrightnessHud: (Float) -> Unit,
    onVolumeHud: (percent: Int, normalized: Float) -> Unit,
    onSeekHud: (previewMs: Long, deltaMs: Long) -> Unit,
    onDoubleTapHud: (isForward: Boolean) -> Unit,
    onHoldSpeedHud: (activeSpeed: Float) -> Unit,
    onGestureEnded: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val ioScope = rememberCoroutineScope()

    val currentDuration by rememberUpdatedState(durationMs)
    val currentPosition by rememberUpdatedState(positionMs)
    val currentSpeed by rememberUpdatedState(playbackSpeed)
    val currentLongPressSpeed by rememberUpdatedState(longPressSpeed)
    val currentDoubleTapSec by rememberUpdatedState(doubleTapSeekSec)
    val currentBoostPct by rememberUpdatedState(volumeBoostPercent)
    val cbToggleControls by rememberUpdatedState(onToggleControls)
    val cbSeekBy by rememberUpdatedState(onSeekBy)
    val cbSeekTo by rememberUpdatedState(onSeekTo)
    val cbSetSpeed by rememberUpdatedState(onSetSpeed)
    val cbBoost by rememberUpdatedState(onVolumeBoostChange)
    val cbBrightnessHud by rememberUpdatedState(onBrightnessHud)
    val cbVolumeHud by rememberUpdatedState(onVolumeHud)
    val cbSeekHud by rememberUpdatedState(onSeekHud)
    val cbDoubleTapHud by rememberUpdatedState(onDoubleTapHud)
    val cbHoldSpeedHud by rememberUpdatedState(onHoldSpeedHud)
    val cbEnded by rememberUpdatedState(onGestureEnded)

    // Track last non-hold speed so disposing mid-hold can always restore cleanly
    val lastActiveHold = androidx.compose.runtime.remember { booleanArrayOf(false) }
    val savedSpeedBeforeHold = androidx.compose.runtime.remember { floatArrayOf(1.0f) }

    DisposableEffect(Unit) {
        onDispose {
            if (lastActiveHold[0]) {
                lastActiveHold[0] = false
                cbSetSpeed(savedSpeedBeforeHold[0])
                cbEnded()
            }
        }
    }

    Box(
        modifier = modifier.pointerInput(isScreenLocked) {
            var lastTapTimeMs = 0L
            var lastTapX = 0f
            val doubleTapSlopPx = viewConfiguration.touchSlop * 6f
            val baseDragSlopPx = viewConfiguration.touchSlop
            val dragTriggerPx = (baseDragSlopPx * 0.65f).coerceAtLeast(10f)
            val stillnessMaxPx = (baseDragSlopPx * 0.50f).coerceAtLeast(8f)
            val holdPressDelayMs = maxOf(viewConfiguration.longPressTimeoutMillis, 650L)
            val doubleTapTimeoutMs = viewConfiguration.doubleTapTimeoutMillis
            val safeMaxVol = maxVolume.coerceAtLeast(1)

            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val downTime = SystemClock.uptimeMillis()
                val startX = down.position.x
                val startY = down.position.y
                val widthPx = size.width.coerceAtLeast(1).toFloat()
                val heightPx = size.height.coerceAtLeast(1).toFloat()

                // If screen is locked, only allow single tap to reveal/hide the unlock chip
                if (isScreenLocked) {
                    var moved = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        if (abs(change.position.x - startX) > baseDragSlopPx ||
                            abs(change.position.y - startY) > baseDragSlopPx
                        ) {
                            moved = true
                        }
                    }
                    if (!moved) cbToggleControls()
                    return@awaitEachGesture
                }

                var mode = InternalGestureMode.UNDECIDED
                var lastBrightness = readCurrentBrightness(activity)
                var lastCombinedVol = readCurrentCombinedVolume(audioManager, safeMaxVol, currentBoostPct)
                val startSeekPos = currentPosition
                var seekDeltaMs = 0L
                var seekPreviewMs = startSeekPos
                var lastVolumeDispatchMs = 0L
                var maxDriftPx = 0f
                var lastDx = 0f
                var lastDy = 0f

                var speedBeforeHold = currentSpeed.coerceIn(0.25f, 4.0f)
                var activeHoldSpeed = currentLongPressSpeed
                var holdStartX = startX
                var lastStepIndex = HoldSpeedSteps.indexOfFirst { abs(it - activeHoldSpeed) < 0.08f }.coerceAtLeast(1)

                fun classifyDrag(dx: Float, dy: Float): InternalGestureMode {
                    return if (abs(dx) > abs(dy) * 1.3f) {
                        InternalGestureMode.SEEK
                    } else if (startX < widthPx / 2f) {
                        InternalGestureMode.BRIGHTNESS
                    } else {
                        InternalGestureMode.VOLUME
                    }
                }

                try {
                    val eventBeforeTimeout = withTimeoutOrNull(holdPressDelayMs) {
                        while (true) {
                            val event = awaitPointerEvent()
                            // Multi-touch cancels single-finger gesture safely
                            if (event.changes.count { it.pressed } > 1) {
                                return@withTimeoutOrNull null
                            }
                            val change = event.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull null
                            if (!change.pressed) return@withTimeoutOrNull change

                            val dx = change.position.x - startX
                            val dy = change.position.y - startY
                            lastDx = dx
                            lastDy = dy
                            val drift = hypot(dx, dy)
                            if (drift > maxDriftPx) maxDriftPx = drift

                            if (abs(dx) > dragTriggerPx || abs(dy) > dragTriggerPx) {
                                mode = classifyDrag(dx, dy)
                                change.consume()
                                return@withTimeoutOrNull change
                            }
                        }
                        @Suppress("UNREACHABLE_CODE")
                        null
                    }

                    // Finger lifted before timeout and without dragging -> tap or double-tap
                    if (eventBeforeTimeout != null && !eventBeforeTimeout.pressed && mode == InternalGestureMode.UNDECIDED) {
                        val now = SystemClock.uptimeMillis()
                        val isDoubleTap = (now - lastTapTimeMs) <= doubleTapTimeoutMs &&
                            abs(startX - lastTapX) <= doubleTapSlopPx
                        if (isDoubleTap && (now - downTime) <= holdPressDelayMs) {
                            lastTapTimeMs = 0L
                            val stepMs = currentDoubleTapSec * 1000L
                            val isFwd = startX >= widthPx / 2f
                            cbSeekBy(if (isFwd) stepMs else -stepMs)
                            cbDoubleTapHud(isFwd)
                        } else {
                            lastTapTimeMs = now
                            lastTapX = startX
                            cbToggleControls()
                        }
                        return@awaitEachGesture
                    }

                    // If pointer ended or multi-touch cancelled during timeout without drag
                    if (eventBeforeTimeout == null && currentEvent.changes.none { it.id == down.id && it.pressed }) {
                        return@awaitEachGesture
                    }
                    if (currentEvent.changes.count { it.pressed } > 1) {
                        return@awaitEachGesture
                    }

                    // Timeout reached: only activate Playit-style hold-speed if finger stayed genuinely still!
                    if (mode == InternalGestureMode.UNDECIDED) {
                        if (maxDriftPx > stillnessMaxPx) {
                            // User was gently starting a swipe — NEVER trigger 2x speed!
                            mode = classifyDrag(lastDx, lastDy)
                        } else {
                            mode = InternalGestureMode.HOLD_SPEED
                            speedBeforeHold = currentSpeed.coerceIn(0.25f, 4.0f)
                            savedSpeedBeforeHold[0] = speedBeforeHold
                            lastActiveHold[0] = true
                            activeHoldSpeed = HoldSpeedSteps.minByOrNull { abs(it - currentLongPressSpeed) } ?: 2.0f
                            lastStepIndex = HoldSpeedSteps.indexOf(activeHoldSpeed).coerceAtLeast(1)
                            holdStartX = startX
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            cbSetSpeed(activeHoldSpeed)
                            cbHoldSpeedHud(activeHoldSpeed)
                        }
                    }

                    // Active tracking loop for HOLD_SPEED, BRIGHTNESS, VOLUME, or SEEK
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.changes.count { it.pressed } > 1) break
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        val delta = change.positionChange()
                        val totalDx = change.position.x - startX
                        val totalDy = change.position.y - startY
                        change.consume()

                        when (mode) {
                            InternalGestureMode.HOLD_SPEED -> {
                                // Fail-safe: if user clearly drags vertically, cancel 2x and switch to Brightness/Volume!
                                if (abs(totalDy) > baseDragSlopPx * 1.4f && abs(totalDy) > abs(totalDx) * 1.3f) {
                                    lastActiveHold[0] = false
                                    cbSetSpeed(speedBeforeHold)
                                    mode = if (startX < widthPx / 2f) {
                                        InternalGestureMode.BRIGHTNESS
                                    } else {
                                        InternalGestureMode.VOLUME
                                    }
                                    continue
                                }
                                // Tight horizontal slide while holding steps smoothly through 1.5x..4x
                                // so users easily reach 4x without running off the screen edge
                                val offsetX = change.position.x - holdStartX
                                val stepWidth = (widthPx * 0.065f).coerceIn(32f, 58f)
                                val baseIndex = HoldSpeedSteps.indexOfFirst { abs(it - currentLongPressSpeed) < 0.08f }.coerceAtLeast(1)
                                val deltaSteps = (offsetX / stepWidth).toInt()
                                val targetIndex = (baseIndex + deltaSteps).coerceIn(0, HoldSpeedSteps.lastIndex)
                                if (targetIndex != lastStepIndex) {
                                    lastStepIndex = targetIndex
                                    activeHoldSpeed = HoldSpeedSteps[targetIndex]
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    cbSetSpeed(activeHoldSpeed)
                                    cbHoldSpeedHud(activeHoldSpeed)
                                }
                            }
                            InternalGestureMode.BRIGHTNESS -> {
                                val brDelta = -delta.y / (heightPx * 0.72f)
                                lastBrightness = (lastBrightness + brDelta).coerceIn(0.02f, 1.0f)
                                applyWindowBrightness(activity, lastBrightness)
                                cbBrightnessHud(lastBrightness)
                            }
                            InternalGestureMode.VOLUME -> {
                                val volDelta = -delta.y / (heightPx * 0.68f) * 300f
                                lastCombinedVol = (lastCombinedVol + volDelta).coerceIn(0f, 300f)
                                val pct = lastCombinedVol.roundToInt()
                                val nowMs = SystemClock.uptimeMillis()
                                if (nowMs - lastVolumeDispatchMs >= 40L) {
                                    lastVolumeDispatchMs = nowMs
                                    ioScope.launch(Dispatchers.IO) {
                                        applySystemVolumeSafe(audioManager, safeMaxVol, pct)
                                    }
                                    cbBoost(if (pct > 100) pct else 100)
                                }
                                cbVolumeHud(pct, (pct / 300f).coerceIn(0f, 1f))
                            }
                            InternalGestureMode.SEEK -> {
                                val msDelta = (delta.x / widthPx * 120_000f).toLong()
                                seekDeltaMs += msDelta
                                val dur = currentDuration.coerceAtLeast(1L)
                                seekPreviewMs = (startSeekPos + seekDeltaMs).coerceIn(0L, dur)
                                cbSeekHud(seekPreviewMs, seekDeltaMs)
                            }
                            InternalGestureMode.UNDECIDED -> Unit
                        }
                    }

                    // Final commit on release
                    when (mode) {
                        InternalGestureMode.VOLUME -> {
                            val finalPct = lastCombinedVol.roundToInt()
                            ioScope.launch(Dispatchers.IO) {
                                applySystemVolumeSafe(audioManager, safeMaxVol, finalPct)
                            }
                            cbBoost(if (finalPct > 100) finalPct else 100)
                        }
                        InternalGestureMode.SEEK -> {
                            cbSeekTo(seekPreviewMs)
                        }
                        else -> Unit
                    }
                } finally {
                    // GUARANTEED restore so speed or HUD never gets stuck!
                    if (lastActiveHold[0] || mode == InternalGestureMode.HOLD_SPEED) {
                        lastActiveHold[0] = false
                        cbSetSpeed(speedBeforeHold)
                    }
                    if (mode != InternalGestureMode.UNDECIDED) {
                        cbEnded()
                    }
                }
            }
        },
    )
}

private enum class InternalGestureMode {
    UNDECIDED,
    HOLD_SPEED,
    BRIGHTNESS,
    VOLUME,
    SEEK,
}

private fun readCurrentBrightness(activity: Activity?): Float {
    val lp = runCatching { activity?.window?.attributes }.getOrNull()
    return if (lp != null && lp.screenBrightness in 0f..1f) lp.screenBrightness else 0.5f
}

private fun applyWindowBrightness(activity: Activity?, brightness: Float) {
    runCatching {
        activity?.window?.let { win ->
            val attrs = win.attributes
            attrs.screenBrightness = brightness.coerceIn(0.02f, 1.0f)
            win.attributes = attrs
        }
    }
}

private fun readCurrentCombinedVolume(
    audioManager: AudioManager?,
    maxVolume: Int,
    boostPct: Int,
): Float {
    val cur = runCatching { audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: (maxVolume / 2) }.getOrDefault(maxVolume / 2)
    val sysPct = (cur.toFloat() / maxVolume.coerceAtLeast(1).toFloat()) * 100f
    return if (boostPct > 100 && sysPct >= 99f) boostPct.toFloat().coerceIn(100f, 300f) else sysPct.coerceIn(0f, 100f)
}

private fun applySystemVolumeSafe(
    audioManager: AudioManager?,
    maxVolume: Int,
    pct: Int,
) {
    val mgr = audioManager ?: return
    runCatching {
        val clamped = pct.coerceIn(0, 300)
        if (clamped <= 100) {
            val sysTarget = ((clamped / 100f) * maxVolume).roundToInt().coerceIn(0, maxVolume)
            mgr.setStreamVolume(AudioManager.STREAM_MUSIC, sysTarget, 0)
        } else {
            mgr.setStreamVolume(AudioManager.STREAM_MUSIC, maxVolume, 0)
        }
    }
}
