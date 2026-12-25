package com.example.ui.screens

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.TextureView
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FilterNone
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.ScreenLockRotation
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.foundation.layout.fillMaxHeight
import android.hardware.display.DisplayManager
import android.view.Display
import androidx.compose.material.icons.rounded.Info
import com.example.R
import com.example.data.model.AspectResizeMode
import com.example.data.model.AudioTrackInfo
import com.example.data.model.DecoderMode
import com.example.data.model.HdrMode
import com.example.data.model.HudStyle
import com.example.data.model.SubtitleTrackInfo
import com.example.data.model.VideoFilterSettings
import com.example.data.model.VisualizerStyle
import com.example.player.PlaybackUiState
import com.example.player.VisualizerFrame
import com.example.ui.components.AudioWaveformVisualizer
import com.example.ui.components.PlayerGestureLayer
import com.example.ui.components.SpeedOverlayPill
import com.example.ui.components.formatDuration
import com.example.ui.components.formatSpeedLabel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class GestureHudType {
    NONE, BRIGHTNESS, VOLUME, SEEK, DOUBLE_TAP_BACK, DOUBLE_TAP_FWD, HOLD_FAST, SCREENSHOT
}

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    player: Player?,
    playbackState: PlaybackUiState,
    volumeBoostPercent: Int,
    doubleTapSeekSec: Int,
    longPressSpeed: Float,
    useTextureView: Boolean,
    visualizerEnabled: Boolean,
    visualizerStyle: VisualizerStyle,
    visualizerSensitivity: Float,
    visualizerFrame: VisualizerFrame,
    showClockInFullscreen: Boolean,
    hudStyle: HudStyle,
    decoderMode: DecoderMode,
    hdrMode: HdrMode = HdrMode.AUTO,
    inPipMode: Boolean,
    onCycleDecoderMode: () -> Unit,
    onStepFrame: (Boolean) -> Unit = {},
    onShowMediaInfo: () -> Unit = {},
    onBack: () -> Unit,
    onPlayAsAudio: () -> Unit,
    onOpenFloatingPopup: () -> Unit,
    onEnterPip: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSetPitch: (Float) -> Unit,
    onSetLongPressSpeed: (Float) -> Unit,
    onVolumeBoostChange: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onSetAbLoop: () -> Unit,
    onSelectAudioTrack: (AudioTrackInfo) -> Unit,
    onUpdateVideoFilters: ((VideoFilterSettings) -> VideoFilterSettings) -> Unit,
    onResetVideoFilters: () -> Unit,
    onCycleAspect: () -> Unit,
    onPickSubtitleFile: () -> Unit,
    onSelectSubtitleTrack: (SubtitleTrackInfo?) -> Unit,
    onSubtitleSizeChange: (Float) -> Unit,
    onSubtitleOpacityChange: (Float) -> Unit,
    onSubtitleColorChange: (Long) -> Unit,
    onSubtitleDelayChange: (Long) -> Unit,
    onOpenProAudio: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onScreenshotResult: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val view = LocalView.current
    val audioManager = remember(context) {
        runCatching { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }.getOrNull()
    }
    val maxVolume = remember(audioManager) {
        runCatching { audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15 }.getOrDefault(15).coerceAtLeast(1)
    }

    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
    var controlsVisible by remember { mutableStateOf(true) }
    var isScreenLocked by remember { mutableStateOf(false) }
    var isLandscapeLocked by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showSubtitleSheet by remember { mutableStateOf(false) }
    var showAudioTrackSheet by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }

    var hudType by remember { mutableStateOf(GestureHudType.NONE) }
    var hudValue by remember { mutableFloatStateOf(0f) }
    var hudVolumePercent by remember { mutableStateOf(100) }
    var seekPreviewMs by remember { mutableLongStateOf(0L) }
    var seekDeltaMs by remember { mutableLongStateOf(0L) }
    var sliderDragging by remember { mutableStateOf(false) }
    var sliderValue by remember { mutableFloatStateOf(0f) }
    var activeHoldSpeed by remember { mutableFloatStateOf(2.0f) }
    var clockText by remember { mutableStateOf("") }

    LaunchedEffect(showClockInFullscreen) {
        if (!showClockInFullscreen) {
            clockText = ""
            return@LaunchedEffect
        }
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (true) {
            clockText = fmt.format(Date())
            delay(15_000L)
        }
    }

    BackHandler {
        if (!isScreenLocked) onBack()
    }

    DisposableEffect(activity) {
        val window = activity?.window
        val controller = runCatching { window?.let { WindowCompat.getInsetsController(it, view) } }.getOrNull()
        runCatching {
            controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())
            view.keepScreenOn = true
        }
        onDispose {
            runCatching { playerViewRef?.player = null }
            runCatching { view.keepScreenOn = false }
            runCatching { controller?.show(WindowInsetsCompat.Type.systemBars()) }
            runCatching { activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
        }
    }

    // HDR window color mode: Auto enables COLOR_MODE_HDR only when display reports HDR support.
    DisposableEffect(activity, playbackState.isCurrentVideoHdr, hdrMode) {
        val window = activity?.window
        val previousColorMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && window != null) {
            runCatching { window.colorMode }.getOrDefault(ActivityInfo.COLOR_MODE_DEFAULT)
        } else {
            ActivityInfo.COLOR_MODE_DEFAULT
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && window != null) {
            runCatching {
                val dm = context.getSystemService(DisplayManager::class.java)
                val displaySupportsHdr = dm?.getDisplay(Display.DEFAULT_DISPLAY)?.isHdr ?: false
                val targetMode = when (hdrMode) {
                    HdrMode.AUTO -> if (playbackState.isCurrentVideoHdr && displaySupportsHdr) {
                        ActivityInfo.COLOR_MODE_HDR
                    } else {
                        ActivityInfo.COLOR_MODE_DEFAULT
                    }
                    HdrMode.FORCE_SDR, HdrMode.OFF -> ActivityInfo.COLOR_MODE_DEFAULT
                }
                window.colorMode = targetMode
            }
        }
        onDispose {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && window != null) {
                runCatching { window.colorMode = previousColorMode }
            }
        }
    }

    LaunchedEffect(
        controlsVisible,
        playbackState.isPlaying,
        isScreenLocked,
        showSpeedSheet,
        showSubtitleSheet,
        showAudioTrackSheet,
        showFilterSheet,
    ) {
        if (controlsVisible && playbackState.isPlaying && !isScreenLocked &&
            !showSpeedSheet && !showSubtitleSheet && !showAudioTrackSheet && !showFilterSheet
        ) {
            delay(3500L)
            controlsVisible = false
        }
    }

    LaunchedEffect(hudType) {
        if (hudType == GestureHudType.DOUBLE_TAP_BACK || hudType == GestureHudType.DOUBLE_TAP_FWD || hudType == GestureHudType.SCREENSHOT) {
            delay(750L)
            hudType = GestureHudType.NONE
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        // Real Media3 PlayerView with HW-accelerated SurfaceView (default) or optional TextureView
        val videoFrameModifier = when (playbackState.aspectMode) {
            AspectResizeMode.RATIO_16_9 -> Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f, matchHeightConstraintsFirst = false)
                .align(Alignment.Center)
            AspectResizeMode.RATIO_4_3 -> Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f, matchHeightConstraintsFirst = false)
                .align(Alignment.Center)
            else -> Modifier.fillMaxSize()
        }
        androidx.compose.runtime.key(useTextureView) {
            AndroidView(
                factory = { ctx ->
                    val pv = if (useTextureView) {
                        runCatching {
                            LayoutInflater.from(ctx).inflate(R.layout.player_view_texture, null) as PlayerView
                        }.getOrElse {
                            PlayerView(ctx).apply {
                                useController = false
                                setShutterBackgroundColor(AndroidColor.BLACK)
                            }
                        }
                    } else {
                        PlayerView(ctx).apply {
                            useController = false
                            setShutterBackgroundColor(AndroidColor.BLACK)
                        }
                    }
                    pv.apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                    }.also { playerViewRef = it }
                },
                update = { pv ->
                    playerViewRef = pv
                    if (pv.player !== player) pv.player = player
                    pv.resizeMode = when (playbackState.aspectMode) {
                        AspectResizeMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                        AspectResizeMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        AspectResizeMode.FILL,
                        AspectResizeMode.RATIO_16_9,
                        AspectResizeMode.RATIO_4_3,
                        -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    }
                    pv.subtitleView?.let { sv ->
                        val alpha = (playbackState.subtitleSettings.bgOpacity * 255).roundToInt().coerceIn(0, 255)
                        val bgColor = AndroidColor.argb(alpha, 0, 0, 0)
                        val textColor = playbackState.subtitleSettings.textColorArgb.toInt()
                        runCatching {
                            sv.setStyle(
                                CaptionStyleCompat(
                                    textColor,
                                    bgColor,
                                    AndroidColor.TRANSPARENT,
                                    CaptionStyleCompat.EDGE_TYPE_OUTLINE,
                                    AndroidColor.BLACK,
                                    null,
                                ),
                            )
                            sv.setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, playbackState.subtitleSettings.fontSizeSp)
                        }
                    }
                },
                onRelease = { pv ->
                    runCatching { pv.player = null }
                },
                modifier = videoFrameModifier.graphicsLayer {
                    scaleX = if (playbackState.videoFilters.mirrored) -1f else 1f
                },
            )
        }

        // Video Filter Overlays (Software Brightness Lift/Dim + Warm Night Eye-Care)
        val br = playbackState.videoFilters.brightnessAdjust
        if (br > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = (br * 0.45f).coerceIn(0f, 0.25f))),
            )
        } else if (br < -0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = (-br * 0.9f).coerceIn(0f, 0.65f))),
            )
        }
        val warmth = playbackState.videoFilters.warmthFilter
        if (warmth > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFFF9800).copy(alpha = warmth.coerceIn(0f, 0.42f))),
            )
        }

        // Bulletproof unified gesture layer (rememberUpdatedState, no mid-drag cancels)
        if (!inPipMode) {
            PlayerGestureLayer(
                isScreenLocked = isScreenLocked,
                activity = activity,
                audioManager = audioManager,
                maxVolume = maxVolume,
                durationMs = playbackState.durationMs,
                positionMs = playbackState.positionMs,
                playbackSpeed = playbackState.playbackSpeed,
                longPressSpeed = longPressSpeed,
                doubleTapSeekSec = doubleTapSeekSec,
                volumeBoostPercent = volumeBoostPercent,
                onToggleControls = { controlsVisible = !controlsVisible },
                onSeekBy = onSeekBy,
                onSeekTo = onSeekTo,
                onSetSpeed = onSetSpeed,
                onVolumeBoostChange = onVolumeBoostChange,
                onBrightnessHud = { br ->
                    hudValue = br
                    hudType = GestureHudType.BRIGHTNESS
                },
                onVolumeHud = { pct, norm ->
                    hudVolumePercent = pct
                    hudValue = norm
                    hudType = GestureHudType.VOLUME
                },
                onSeekHud = { preview, delta ->
                    seekPreviewMs = preview
                    seekDeltaMs = delta
                    hudType = GestureHudType.SEEK
                },
                onDoubleTapHud = { isFwd ->
                    hudType = if (isFwd) GestureHudType.DOUBLE_TAP_FWD else GestureHudType.DOUBLE_TAP_BACK
                },
                onHoldSpeedHud = { speed ->
                    activeHoldSpeed = speed
                    hudType = GestureHudType.HOLD_FAST
                },
                onGestureEnded = {
                    hudType = GestureHudType.NONE
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Optional subtle live clock pill when fullscreen clock setting is enabled
        if (showClockInFullscreen && clockText.isNotEmpty() && !controlsVisible && !inPipMode) {
            Surface(
                color = Color.Black.copy(alpha = 0.42f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .displayCutoutPadding()
                    .statusBarsPadding()
                    .padding(top = 14.dp, end = 16.dp)
                    .testTag("video_fullscreen_clock"),
            ) {
                Text(
                    text = clockText,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.9f),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                )
            }
        }

        if (playbackState.isBuffering && !inPipMode) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        // Double-Tap ±10s Curved Side Ripple Overlay (YouTube / MX modern style)
        AnimatedVisibility(
            visible = hudType == GestureHudType.DOUBLE_TAP_BACK && !inPipMode,
            enter = fadeIn(tween(140)) + scaleIn(initialScale = 0.88f, transformOrigin = TransformOrigin(0f, 0.5f)),
            exit = fadeOut(tween(240)),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .width(196.dp),
        ) {
            DoubleTapRippleArc(
                isForward = false,
                seconds = doubleTapSeekSec,
                accent = MaterialTheme.colorScheme.primary,
            )
        }
        AnimatedVisibility(
            visible = hudType == GestureHudType.DOUBLE_TAP_FWD && !inPipMode,
            enter = fadeIn(tween(140)) + scaleIn(initialScale = 0.88f, transformOrigin = TransformOrigin(1f, 0.5f)),
            exit = fadeOut(tween(240)),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(196.dp),
        ) {
            DoubleTapRippleArc(
                isForward = true,
                seconds = doubleTapSeekSec,
                accent = MaterialTheme.colorScheme.primary,
            )
        }

        // Edge-Capsule Vertical HUD (Brightness on Left Edge, Volume/Boost on Right Edge)
        AnimatedVisibility(
            visible = hudStyle == HudStyle.EDGE_CAPSULE && hudType == GestureHudType.BRIGHTNESS && !inPipMode,
            enter = fadeIn(tween(130)) + scaleIn(initialScale = 0.86f),
            exit = fadeOut(tween(190)),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .displayCutoutPadding()
                .padding(start = 22.dp),
        ) {
            VerticalEdgeCapsuleHud(
                icon = Icons.Rounded.BrightnessHigh,
                label = "${(hudValue * 100).roundToInt()}%",
                progress = hudValue,
                accent = MaterialTheme.colorScheme.tertiary,
            )
        }
        AnimatedVisibility(
            visible = hudStyle == HudStyle.EDGE_CAPSULE && hudType == GestureHudType.VOLUME && !inPipMode,
            enter = fadeIn(tween(130)) + scaleIn(initialScale = 0.86f),
            exit = fadeOut(tween(190)),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .displayCutoutPadding()
                .padding(end = 22.dp),
        ) {
            val isTurbo = hudVolumePercent > 100
            val accent = when {
                hudVolumePercent >= 250 -> MaterialTheme.colorScheme.error
                isTurbo -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.secondary
            }
            VerticalEdgeCapsuleHud(
                icon = if (isTurbo) Icons.Rounded.Bolt else Icons.AutoMirrored.Rounded.VolumeUp,
                label = if (isTurbo) "$hudVolumePercent%" else "$hudVolumePercent%",
                progress = hudValue,
                accent = accent,
                isTurbo = isTurbo,
            )
        }

        // Speed / Seek / Screenshot / Minimal Pill / Classic Center HUD
        val showPrimaryHud = !inPipMode && when (hudType) {
            GestureHudType.HOLD_FAST, GestureHudType.SEEK, GestureHudType.SCREENSHOT -> true
            GestureHudType.BRIGHTNESS, GestureHudType.VOLUME -> hudStyle != HudStyle.EDGE_CAPSULE
            else -> false
        }
        AnimatedVisibility(
            visible = showPrimaryHud,
            enter = fadeIn(animationSpec = tween(140)) + scaleIn(
                initialScale = 0.86f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            ),
            exit = fadeOut(animationSpec = tween(170)) + scaleOut(
                targetScale = 0.90f,
                animationSpec = tween(170),
            ),
            modifier = Modifier.align(
                if (hudType == GestureHudType.HOLD_FAST || hudStyle == HudStyle.MINIMAL_PILL &&
                    (hudType == GestureHudType.BRIGHTNESS || hudType == GestureHudType.VOLUME)
                ) Alignment.TopCenter else Alignment.Center,
            ),
        ) {
            when (hudType) {
                GestureHudType.BRIGHTNESS -> if (hudStyle == HudStyle.MINIMAL_PILL) {
                    MinimalPillHud(
                        icon = Icons.Rounded.BrightnessHigh,
                        label = "${(hudValue * 100).roundToInt()}%",
                        progress = hudValue,
                        accent = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.displayCutoutPadding().statusBarsPadding().padding(top = 24.dp),
                    )
                } else {
                    GestureMeterHud(
                        icon = Icons.Rounded.BrightnessHigh,
                        label = "${(hudValue * 100).roundToInt()}%",
                        progress = hudValue,
                        accent = MaterialTheme.colorScheme.tertiary,
                    )
                }
                GestureHudType.VOLUME -> {
                    val isTurbo = hudVolumePercent > 100
                    val accent = when {
                        hudVolumePercent >= 250 -> MaterialTheme.colorScheme.error
                        isTurbo -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.secondary
                    }
                    val label = if (isTurbo) "BOOST $hudVolumePercent%" else "$hudVolumePercent%"
                    if (hudStyle == HudStyle.MINIMAL_PILL) {
                        MinimalPillHud(
                            icon = if (isTurbo) Icons.Rounded.Bolt else Icons.AutoMirrored.Rounded.VolumeUp,
                            label = label,
                            progress = hudValue,
                            accent = accent,
                            modifier = Modifier.displayCutoutPadding().statusBarsPadding().padding(top = 24.dp),
                        )
                    } else {
                        GestureMeterHud(
                            icon = if (isTurbo) Icons.Rounded.Bolt else Icons.AutoMirrored.Rounded.VolumeUp,
                            label = label,
                            progress = hudValue,
                            accent = accent,
                        )
                    }
                }
                GestureHudType.HOLD_FAST -> SpeedOverlayPill(
                    activeSpeed = activeHoldSpeed,
                    modifier = Modifier
                        .displayCutoutPadding()
                        .statusBarsPadding()
                        .padding(top = 20.dp),
                )
                GestureHudType.SEEK -> Surface(
                    color = Color.Black.copy(alpha = 0.80f),
                    shape = RoundedCornerShape(18.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(formatDuration(seekPreviewMs), style = MaterialTheme.typography.headlineSmall, color = Color.White, fontWeight = FontWeight.Bold)
                        val sign = if (seekDeltaMs >= 0) "+" else "-"
                        Text("$sign${formatDuration(abs(seekDeltaMs))}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
                GestureHudType.SCREENSHOT -> GestureMeterHud(Icons.Rounded.CameraAlt, "Saved!", 1f, MaterialTheme.colorScheme.secondary)
                else -> Unit
            }
        }

        // Error overlay
        playbackState.errorMessage?.let { err ->
            if (!inPipMode) {
                Surface(
                    color = Color.Black.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                ) {
                    Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Playback Error", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(6.dp))
                        Text(err, style = MaterialTheme.typography.bodySmall, color = Color.White)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = onBack) { Text("Close") }
                    }
                }
            }
        }

        // Screen-lock minimal unlock chip with smooth fade + scale
        AnimatedVisibility(
            visible = isScreenLocked && controlsVisible && !inPipMode,
            enter = fadeIn(animationSpec = tween(200)) + scaleIn(
                initialScale = 0.72f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ),
            exit = fadeOut(animationSpec = tween(160)) + scaleOut(
                targetScale = 0.78f,
                animationSpec = tween(160),
            ),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .displayCutoutPadding()
                .padding(start = 20.dp),
        ) {
            Surface(
                onClick = { isScreenLocked = false },
                color = Color.Black.copy(alpha = 0.72f),
                shape = CircleShape,
                modifier = Modifier
                    .size(56.dp)
                    .testTag("video_unlock_btn"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Lock, stringResource(R.string.cd_lock_screen), tint = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // Full Video Controls Overlay with smooth fade scrim + per-group scale/fade transitions
        AnimatedVisibility(
            visible = controlsVisible && !isScreenLocked && !inPipMode,
            enter = fadeIn(animationSpec = tween(220)),
            exit = fadeOut(animationSpec = tween(200)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.78f),
                            0.25f to Color.Transparent,
                            0.68f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.86f),
                        ),
                    ),
            ) {
                // Top Bar with smooth fade + downward scale anchor
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .animateEnterExit(
                            enter = fadeIn(animationSpec = tween(220)) + scaleIn(
                                initialScale = 0.94f,
                                transformOrigin = TransformOrigin(0.5f, 0f),
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                            ),
                            exit = fadeOut(animationSpec = tween(160)) + scaleOut(
                                targetScale = 0.95f,
                                transformOrigin = TransformOrigin(0.5f, 0f),
                                animationSpec = tween(160),
                            ),
                        )
                        .displayCutoutPadding()
                        .statusBarsPadding()
                        .padding(start = 10.dp, end = 10.dp, top = 14.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Surface(
                        onClick = onBack,
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.44f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("video_back_btn"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back), tint = Color.White)
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = playbackState.currentItem?.title.orEmpty(),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val infoParts = buildList {
                            playbackState.currentItem?.resolutionLabel?.let(::add)
                            if (playbackState.isCurrentVideoHdr) {
                                add(playbackState.hdrFormatLabel ?: "HDR")
                            }
                            if (useTextureView) add("TEX")
                            add(playbackState.aspectMode.label)
                            if (volumeBoostPercent > 100) add("BOOST $volumeBoostPercent%")
                        }
                        Text(
                            text = infoParts.joinToString(" • "),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (volumeBoostPercent > 100) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    // Interactive HW+ / HW / SW Decoder Badge
                    val decLabel = when (decoderMode) {
                        DecoderMode.AUTO -> "HW+"
                        DecoderMode.HARDWARE -> "HW"
                        DecoderMode.SOFTWARE -> "SW"
                    }
                    Surface(
                        onClick = onCycleDecoderMode,
                        shape = RoundedCornerShape(10.dp),
                        color = if (decoderMode == DecoderMode.SOFTWARE) {
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f)
                        } else Color.Black.copy(alpha = 0.48f),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (decoderMode == DecoderMode.SOFTWARE) MaterialTheme.colorScheme.secondary
                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("video_decoder_toggle_btn"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 10.dp),
                        ) {
                            Text(
                                text = decLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (decoderMode == DecoderMode.SOFTWARE) {
                                    MaterialTheme.colorScheme.secondary
                                } else MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                    if (showClockInFullscreen && clockText.isNotEmpty()) {
                        Surface(
                            color = Color.White.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.padding(end = 4.dp),
                        ) {
                            Text(
                                text = clockText,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    }
                    Surface(
                        onClick = onOpenProAudio,
                        shape = CircleShape,
                        color = if (volumeBoostPercent > 100) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                        } else Color.Black.copy(alpha = 0.44f),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (volumeBoostPercent > 100) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                            else Color.White.copy(alpha = 0.14f),
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("video_eq_btn"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (volumeBoostPercent > 100) Icons.Rounded.Bolt else Icons.Rounded.Equalizer,
                                contentDescription = "300% Boost & EQ",
                                tint = if (volumeBoostPercent > 100) MaterialTheme.colorScheme.primary else Color.White,
                            )
                        }
                    }
                    Surface(
                        onClick = { showSubtitleSheet = true },
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.44f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("video_subtitles_btn"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Subtitles, stringResource(R.string.cd_subtitles), tint = Color.White)
                        }
                    }
                    Surface(
                        onClick = onPlayAsAudio,
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.44f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("video_play_as_audio_btn"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Headphones, stringResource(R.string.action_play_as_audio), tint = Color.White)
                        }
                    }
                    Surface(
                        onClick = onShowMediaInfo,
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.44f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("video_info_btn"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Info, stringResource(R.string.label_media_info), tint = Color.White)
                        }
                    }
                    Surface(
                        onClick = onEnterPip,
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.44f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("video_pip_btn"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.PictureInPictureAlt, stringResource(R.string.cd_pip), tint = Color.White)
                        }
                    }
                }

                // Center Play / Skip Controls with smooth staggered spring scale + fade
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        onClick = onPrevious,
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.56f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                        modifier = Modifier
                            .animateEnterExit(
                                enter = fadeIn(animationSpec = tween(220, delayMillis = 30)) + scaleIn(
                                    initialScale = 0.76f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                ),
                                exit = fadeOut(animationSpec = tween(150)) + scaleOut(
                                    targetScale = 0.78f,
                                    animationSpec = tween(150),
                                ),
                            )
                            .size(54.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.SkipPrevious, stringResource(R.string.cd_previous), tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                    }
                    Surface(
                        onClick = onTogglePlayPause,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        shadowElevation = 12.dp,
                        border = androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.85f)),
                        modifier = Modifier
                            .animateEnterExit(
                                enter = fadeIn(animationSpec = tween(200)) + scaleIn(
                                    initialScale = 0.68f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                ),
                                exit = fadeOut(animationSpec = tween(160)) + scaleOut(
                                    targetScale = 0.72f,
                                    animationSpec = tween(160),
                                ),
                            )
                            .size(72.dp)
                            .testTag("video_play_pause_btn"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(R.string.cd_play_pause),
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(38.dp),
                            )
                        }
                    }
                    Surface(
                        onClick = onNext,
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.56f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                        modifier = Modifier
                            .animateEnterExit(
                                enter = fadeIn(animationSpec = tween(220, delayMillis = 30)) + scaleIn(
                                    initialScale = 0.76f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                ),
                                exit = fadeOut(animationSpec = tween(150)) + scaleOut(
                                    targetScale = 0.78f,
                                    animationSpec = tween(150),
                                ),
                            )
                            .size(54.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.SkipNext, stringResource(R.string.cd_next), tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                    }
                }

                // Frame-step controls when paused
                if (!playbackState.isPlaying) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(top = 132.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            onClick = { onStepFrame(false) },
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.62f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("video_frame_step_back_btn"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.KeyboardArrowLeft,
                                    contentDescription = stringResource(R.string.cd_frame_step_back),
                                    tint = Color.White,
                                )
                            }
                        }
                        Surface(
                            onClick = { onStepFrame(true) },
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.62f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("video_frame_step_forward_btn"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.KeyboardArrowRight,
                                    contentDescription = stringResource(R.string.cd_frame_step_forward),
                                    tint = Color.White,
                                )
                            }
                        }
                    }
                }

                // Bottom Bar: Scrubber + Pro Action Row with smooth fade + upward scale anchor
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .animateEnterExit(
                            enter = fadeIn(animationSpec = tween(220)) + scaleIn(
                                initialScale = 0.94f,
                                transformOrigin = TransformOrigin(0.5f, 1f),
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                            ),
                            exit = fadeOut(animationSpec = tween(160)) + scaleOut(
                                targetScale = 0.95f,
                                transformOrigin = TransformOrigin(0.5f, 1f),
                                animationSpec = tween(160),
                            ),
                        )
                        .displayCutoutPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    if (visualizerEnabled) {
                        AudioWaveformVisualizer(
                            frame = visualizerFrame,
                            isPlaying = playbackState.isPlaying,
                            style = if (visualizerStyle == VisualizerStyle.RADIAL) VisualizerStyle.MIRROR_WAVE else visualizerStyle,
                            primaryColor = MaterialTheme.colorScheme.primary,
                            secondaryColor = MaterialTheme.colorScheme.secondary,
                            sensitivity = visualizerSensitivity,
                            barCount = 32,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(30.dp)
                                .padding(horizontal = 8.dp)
                                .testTag("video_waveform_visualizer"),
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                    val maxDur = playbackState.durationMs.coerceAtLeast(1L).toFloat()
                    val displayPos = if (sliderDragging) sliderValue.toLong() else playbackState.positionMs
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(formatDuration(displayPos), style = MaterialTheme.typography.labelMedium, color = Color.White)
                        Slider(
                            value = displayPos.toFloat().coerceIn(0f, maxDur),
                            onValueChange = {
                                sliderDragging = true
                                sliderValue = it
                            },
                            onValueChangeFinished = {
                                sliderDragging = false
                                onSeekTo(sliderValue.toLong())
                            },
                            valueRange = 0f..maxDur,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = Color.White.copy(alpha = 0.3f),
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp),
                        )
                        Text(formatDuration(playbackState.durationMs), style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Single-line pill for Speed so labels like "2.0x" or "1.25x" NEVER wrap onto 2 lines
                        Surface(
                            onClick = { showSpeedSheet = true },
                            color = Color.White.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (abs(playbackState.playbackSpeed - 1f) > 0.01f) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
                                } else Color.White.copy(alpha = 0.2f),
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("video_speed_btn"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Speed,
                                    contentDescription = stringResource(R.string.cd_speed),
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = formatSpeedLabel(playbackState.playbackSpeed),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (abs(playbackState.playbackSpeed - 1f) > 0.01f) {
                                        MaterialTheme.colorScheme.primary
                                    } else Color.White,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                        IconButton(onClick = { isScreenLocked = true }, modifier = Modifier.testTag("video_lock_btn")) {
                            Icon(Icons.Rounded.LockOpen, stringResource(R.string.cd_lock_screen), tint = Color.White)
                        }
                        IconButton(
                            onClick = {
                                isLandscapeLocked = !isLandscapeLocked
                                activity?.requestedOrientation = if (isLandscapeLocked) {
                                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                } else {
                                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                }
                            },
                            modifier = Modifier.testTag("video_rotate_btn"),
                        ) {
                            Icon(
                                imageVector = if (isLandscapeLocked) Icons.Rounded.ScreenLockRotation else Icons.Rounded.ScreenRotation,
                                contentDescription = stringResource(R.string.cd_rotate_screen),
                                tint = if (isLandscapeLocked) MaterialTheme.colorScheme.secondary else Color.White,
                            )
                        }
                        IconButton(onClick = onCycleAspect, modifier = Modifier.testTag("video_aspect_btn")) {
                            Icon(Icons.Rounded.AspectRatio, "Aspect ratio", tint = Color.White)
                        }
                        IconButton(onClick = { showAudioTrackSheet = true }, modifier = Modifier.testTag("video_audio_track_btn")) {
                            Icon(Icons.Rounded.Audiotrack, "Audio track", tint = Color.White)
                        }
                        IconButton(onClick = onSetAbLoop) {
                            Icon(
                                Icons.Rounded.Loop,
                                contentDescription = "A-B loop",
                                tint = if (playbackState.abStartMs != null) MaterialTheme.colorScheme.secondary else Color.White,
                            )
                        }
                        IconButton(
                            onClick = {
                                captureVideoScreenshot(
                                    context = context,
                                    playerView = playerViewRef,
                                    videoTitle = playbackState.currentItem?.title ?: "veloplay",
                                ) { msg ->
                                    hudType = GestureHudType.SCREENSHOT
                                    onScreenshotResult(msg)
                                }
                            },
                            modifier = Modifier.testTag("video_screenshot_btn"),
                        ) {
                            Icon(Icons.Rounded.CameraAlt, "Take screenshot", tint = Color.White)
                        }
                        IconButton(onClick = onOpenFloatingPopup, modifier = Modifier.testTag("video_popup_btn")) {
                            Icon(Icons.Rounded.FilterNone, "Floating popup window", tint = Color.White)
                        }
                        IconButton(onClick = onToggleMute) {
                            Icon(
                                imageVector = if (playbackState.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "Mute",
                                tint = if (playbackState.isMuted) MaterialTheme.colorScheme.error else Color.White,
                            )
                        }
                        IconButton(onClick = { showFilterSheet = true }, modifier = Modifier.testTag("video_filter_btn")) {
                            Icon(
                                Icons.Rounded.Tune,
                                contentDescription = "Picture filters",
                                tint = if (playbackState.videoFilters != VideoFilterSettings()) MaterialTheme.colorScheme.tertiary else Color.White,
                            )
                        }
                        IconButton(onClick = onOpenSleepTimer) {
                            Icon(
                                Icons.Rounded.Bedtime,
                                contentDescription = stringResource(R.string.action_sleep_timer),
                                tint = if (playbackState.sleepTimerRemainingSec > 0) MaterialTheme.colorScheme.secondary else Color.White,
                            )
                        }
                        IconButton(onClick = onOpenQueue) {
                            Icon(Icons.Rounded.QueueMusic, stringResource(R.string.cd_queue), tint = Color.White)
                        }
                    }
                }
            }
        }
    }

    if (showSpeedSheet) {
        SpeedPitchPickerSheet(
            currentSpeed = playbackState.playbackSpeed,
            currentPitch = playbackState.pitch,
            longPressSpeed = longPressSpeed,
            onSelectSpeed = onSetSpeed,
            onPitchChange = onSetPitch,
            onSelectLongPressSpeed = onSetLongPressSpeed,
            onDismiss = { showSpeedSheet = false },
        )
    }

    if (showSubtitleSheet) {
        SubtitleControlSheet(
            playbackState = playbackState,
            onPickFile = onPickSubtitleFile,
            onSelectTrack = onSelectSubtitleTrack,
            onSizeChange = onSubtitleSizeChange,
            onOpacityChange = onSubtitleOpacityChange,
            onColorChange = onSubtitleColorChange,
            onDelayChange = onSubtitleDelayChange,
            onDismiss = { showSubtitleSheet = false },
        )
    }

    if (showAudioTrackSheet) {
        AudioTrackPickerSheet(
            tracks = playbackState.audioTracks,
            onSelect = {
                onSelectAudioTrack(it)
                showAudioTrackSheet = false
            },
            onOpenBoostEq = {
                showAudioTrackSheet = false
                onOpenProAudio()
            },
            onDismiss = { showAudioTrackSheet = false },
        )
    }

    if (showFilterSheet) {
        VideoFilterSheet(
            filters = playbackState.videoFilters,
            onUpdate = onUpdateVideoFilters,
            onReset = onResetVideoFilters,
            onDismiss = { showFilterSheet = false },
        )
    }
}

private fun captureVideoScreenshot(
    context: Context,
    playerView: PlayerView?,
    videoTitle: String,
    onResult: (String) -> Unit,
) {
    val pv = playerView ?: run {
        onResult("Video surface not ready")
        return
    }
    val surfaceView = pv.videoSurfaceView
    fun saveBitmap(bmp: Bitmap) {
        runCatching {
            val safeName = videoTitle.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32).ifBlank { "shot" }
            val filename = "VeloPlay_${safeName}_${System.currentTimeMillis()}.png"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/VeloPlay")
                }
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
                }
                onResult("Screenshot saved to Pictures/VeloPlay")
            } else {
                onResult("Could not save screenshot")
            }
        }.onFailure {
            onResult("Screenshot failed")
        }
    }

    when {
        surfaceView is TextureView -> {
            val bmp = surfaceView.bitmap
            if (bmp != null) saveBitmap(bmp) else onResult("No frame available")
        }
        surfaceView is SurfaceView && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N -> {
            val w = surfaceView.width.coerceAtLeast(1)
            val h = surfaceView.height.coerceAtLeast(1)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            PixelCopy.request(
                surfaceView,
                bmp,
                { code ->
                    if (code == PixelCopy.SUCCESS) {
                        saveBitmap(bmp)
                    } else {
                        onResult("Unable to capture protected/DRM frame")
                    }
                },
                Handler(Looper.getMainLooper()),
            )
        }
        else -> onResult("Screenshot unsupported on this surface")
    }
}

@Composable
private fun VerticalEdgeCapsuleHud(
    icon: ImageVector,
    label: String,
    progress: Float,
    accent: Color,
    isTurbo: Boolean = false,
) {
    Surface(
        color = Color.Black.copy(alpha = 0.72f),
        shape = RoundedCornerShape(28.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        shadowElevation = 10.dp,
    ) {
        Column(
            modifier = Modifier
                .width(56.dp)
                .padding(vertical = 14.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (isTurbo) accent else Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
            )
            Box(
                modifier = Modifier
                    .width(10.dp)
                    .height(128.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.16f)),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(progress.coerceIn(0.03f, 1f))
                        .clip(CircleShape)
                        .background(
                            Brush.verticalGradient(
                                listOf(accent, accent.copy(alpha = 0.65f)),
                            ),
                        ),
                )
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun MinimalPillHud(
    icon: ImageVector,
    label: String,
    progress: Float,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = Color.Black.copy(alpha = 0.78f),
        shape = CircleShape,
        border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        shadowElevation = 8.dp,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                color = accent,
                trackColor = Color.White.copy(alpha = 0.22f),
                modifier = Modifier
                    .width(96.dp)
                    .height(6.dp)
                    .clip(CircleShape),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun DoubleTapRippleArc(
    isForward: Boolean,
    seconds: Int,
    accent: Color,
) {
    val shape = if (isForward) {
        RoundedCornerShape(topStart = 180.dp, bottomStart = 180.dp)
    } else {
        RoundedCornerShape(topEnd = 180.dp, bottomEnd = 180.dp)
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    colors = if (isForward) {
                        listOf(Color.Transparent, accent.copy(alpha = 0.20f), Color.Black.copy(alpha = 0.50f))
                    } else {
                        listOf(Color.Black.copy(alpha = 0.50f), accent.copy(alpha = 0.20f), Color.Transparent)
                    },
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val chevron = if (isForward) Icons.Rounded.KeyboardArrowRight else Icons.Rounded.KeyboardArrowLeft
                val alphas = if (isForward) listOf(0.38f, 0.72f, 1.0f) else listOf(1.0f, 0.72f, 0.38f)
                alphas.forEach { a ->
                    Icon(
                        imageVector = chevron,
                        contentDescription = null,
                        tint = accent.copy(alpha = a),
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
            Text(
                text = if (isForward) "+${seconds}s" else "-${seconds}s",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun GestureMeterHud(
    icon: ImageVector,
    label: String,
    progress: Float,
    accent: Color,
) {
    Surface(
        color = Color.Black.copy(alpha = 0.84f),
        shape = RoundedCornerShape(22.dp),
        shadowElevation = 10.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.52f)),
    ) {
        Column(
            modifier = Modifier
                .width(184.dp)
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                color = accent,
                trackColor = Color.White.copy(alpha = 0.2f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape),
            )
            Spacer(Modifier.height(8.dp))
            Text(label, style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SpeedPitchPickerSheet(
    currentSpeed: Float,
    currentPitch: Float,
    longPressSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    onPitchChange: (Float) -> Unit,
    onSelectLongPressSpeed: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val speeds = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 3.0f, 4.0f)
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text("Speed (0.25× – 4×) & Pitch", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(14.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                speeds.forEach { sp ->
                    FilterChip(
                        selected = abs(sp - currentSpeed) < 0.05f,
                        onClick = { onSelectSpeed(sp) },
                        label = { Text("%.2gx".format(sp)) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("Long-Press Hold Speed", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(2.0f, 4.0f).forEach { sp ->
                    FilterChip(
                        selected = abs(longPressSpeed - sp) < 0.1f,
                        onClick = { onSelectLongPressSpeed(sp) },
                        label = { Text("Hold ${sp.toInt()}×") },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Text("Pitch", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Text("%.2fx".format(currentPitch), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            }
            Slider(value = currentPitch, onValueChange = onPitchChange, valueRange = 0.5f..2.0f)
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AudioTrackPickerSheet(
    tracks: List<AudioTrackInfo>,
    onSelect: (AudioTrackInfo) -> Unit,
    onOpenBoostEq: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text("Audio Tracks", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onOpenBoostEq,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Icon(Icons.Rounded.Bolt, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Open 300% Boost & 10-Band EQ")
            }
            Spacer(Modifier.height(12.dp))
            if (tracks.isEmpty()) {
                Text(
                    text = "Default audio stream active.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else {
                tracks.forEach { track ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(track) }
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(track.label, style = MaterialTheme.typography.bodyLarge)
                            if (track.sampleRate > 0) {
                                Text(
                                    "${track.sampleRate / 1000} kHz",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (track.isSelected) {
                            Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VideoFilterSheet(
    filters: VideoFilterSettings,
    onUpdate: ((VideoFilterSettings) -> VideoFilterSettings) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Video Picture Filters", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = onReset) { Text("Reset") }
            }
            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Text("Brightness Lift / Dim", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Text("%+d%%".format((filters.brightnessAdjust * 100).roundToInt()), style = MaterialTheme.typography.labelSmall)
            }
            Slider(
                value = filters.brightnessAdjust,
                onValueChange = { v -> onUpdate { it.copy(brightnessAdjust = v) } },
                valueRange = -0.5f..0.5f,
            )
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Text("Night Eye-Care Warmth", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Text("${(filters.warmthFilter * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
            }
            Slider(
                value = filters.warmthFilter,
                onValueChange = { v -> onUpdate { it.copy(warmthFilter = v) } },
                valueRange = 0f..0.42f,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Flip, null, tint = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.width(10.dp))
                Text("Mirror Video Horizontally", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Switch(
                    checked = filters.mirrored,
                    onCheckedChange = { m -> onUpdate { it.copy(mirrored = m) } },
                )
            }
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubtitleControlSheet(
    playbackState: PlaybackUiState,
    onPickFile: () -> Unit,
    onSelectTrack: (SubtitleTrackInfo?) -> Unit,
    onSizeChange: (Float) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onColorChange: (Long) -> Unit,
    onDelayChange: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text("Subtitles (.srt / .ass / .vtt)", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = onPickFile,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Icon(Icons.Rounded.Subtitles, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Load External Subtitle File")
            }
            playbackState.subtitleSettings.externalLabel?.let { lbl ->
                Spacer(Modifier.height(6.dp))
                Text("Loaded: $lbl", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelectTrack(null) }
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Off", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                if (!playbackState.subtitleSettings.enabled) {
                    Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary)
                }
            }
            playbackState.subtitleTracks.forEach { track ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectTrack(track) }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(track.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    if (track.isSelected && playbackState.subtitleSettings.enabled) {
                        Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF0E1017)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Subtitle Scale Preview",
                    color = Color(playbackState.subtitleSettings.textColorArgb.toInt()),
                    fontSize = playbackState.subtitleSettings.fontSizeSp.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = playbackState.subtitleSettings.bgOpacity))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            Text("Subtitle Color", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            val colorOptions = remember {
                listOf(
                    "White" to 0xFFFFFFFFL,
                    "Gold" to 0xFFD4AF37L,
                    "Yellow" to 0xFFFFEB3BL,
                    "Cyan" to 0xFF4DD0E1L,
                    "Emerald" to 0xFF69F0AEL,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                colorOptions.forEach { (label, argb) ->
                    val isSelected = playbackState.subtitleSettings.textColorArgb == argb
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onColorChange(argb) }
                            .testTag("subtitle_color_${label.lowercase()}"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(argb.toInt()))
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.45f),
                                    shape = CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "$label selected",
                                    tint = Color.Black,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Text("Text Size", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Text("${playbackState.subtitleSettings.fontSizeSp.roundToInt()} sp", style = MaterialTheme.typography.labelSmall)
            }
            Slider(value = playbackState.subtitleSettings.fontSizeSp, onValueChange = onSizeChange, valueRange = 12f..32f)
            Row(modifier = Modifier.fillMaxWidth()) {
                Text("Background Opacity", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Text("${(playbackState.subtitleSettings.bgOpacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
            }
            Slider(value = playbackState.subtitleSettings.bgOpacity, onValueChange = onOpacityChange, valueRange = 0f..0.95f)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Timing Sync: %+.1fs".format(playbackState.subtitleSettings.delayMs / 1000f),
                    style = MaterialTheme.typography.labelLarge,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onDelayChange(playbackState.subtitleSettings.delayMs - 500L) }) { Text("-0.5s") }
                    OutlinedButton(onClick = { onDelayChange(0L) }) { Text("0s") }
                    OutlinedButton(onClick = { onDelayChange(playbackState.subtitleSettings.delayMs + 500L) }) { Text("+0.5s") }
                }
            }
        }
    }
}
