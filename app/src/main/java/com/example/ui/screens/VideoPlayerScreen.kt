package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.media.AudioManager
import android.util.TypedValue
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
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
import com.example.R
import com.example.data.model.AspectResizeMode
import com.example.data.model.SubtitleTrackInfo
import com.example.player.PlaybackUiState
import com.example.ui.components.formatDuration
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class GestureHudType {
    NONE, BRIGHTNESS, VOLUME, SEEK, DOUBLE_TAP_BACK, DOUBLE_TAP_FWD
}

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    player: Player?,
    playbackState: PlaybackUiState,
    inPipMode: Boolean,
    onBack: () -> Unit,
    onPlayAsAudio: () -> Unit,
    onEnterPip: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    onCycleAspect: () -> Unit,
    onPickSubtitleFile: () -> Unit,
    onSelectSubtitleTrack: (SubtitleTrackInfo?) -> Unit,
    onSubtitleSizeChange: (Float) -> Unit,
    onSubtitleOpacityChange: (Float) -> Unit,
    onOpenQueue: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val view = LocalView.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }

    var controlsVisible by remember { mutableStateOf(true) }
    var isScreenLocked by remember { mutableStateOf(false) }
    var isLandscapeLocked by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showSubtitleSheet by remember { mutableStateOf(false) }

    var hudType by remember { mutableStateOf(GestureHudType.NONE) }
    var hudValue by remember { mutableFloatStateOf(0f) }
    var seekPreviewMs by remember { mutableLongStateOf(0L) }
    var seekDeltaMs by remember { mutableLongStateOf(0L) }
    var sliderDragging by remember { mutableStateOf(false) }
    var sliderValue by remember { mutableFloatStateOf(0f) }

    BackHandler {
        if (!isScreenLocked) {
            onBack()
        }
    }

    // Keep screen on & enter immersive mode while video player is open
    DisposableEffect(activity) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = false
            controller?.show(WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Auto-hide controls after 3.5s while playing
    LaunchedEffect(controlsVisible, playbackState.isPlaying, isScreenLocked, showSpeedSheet, showSubtitleSheet) {
        if (controlsVisible && playbackState.isPlaying && !isScreenLocked && !showSpeedSheet && !showSubtitleSheet) {
            delay(3500L)
            controlsVisible = false
        }
    }

    // Auto-dismiss transient HUD after swipe/double-tap
    LaunchedEffect(hudType) {
        if (hudType == GestureHudType.DOUBLE_TAP_BACK || hudType == GestureHudType.DOUBLE_TAP_FWD) {
            delay(700L)
            hudType = GestureHudType.NONE
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        // Real Media3 PlayerView surface with subtitle styling
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    setShutterBackgroundColor(AndroidColor.BLACK)
                }
            },
            update = { pv ->
                if (pv.player !== player) {
                    pv.player = player
                }
                pv.resizeMode = when (playbackState.aspectMode) {
                    AspectResizeMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    AspectResizeMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    AspectResizeMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                }
                pv.subtitleView?.let { sv ->
                    val alpha = (playbackState.subtitleSettings.bgOpacity * 255).roundToInt().coerceIn(0, 255)
                    val bgColor = AndroidColor.argb(alpha, 0, 0, 0)
                    sv.setStyle(
                        CaptionStyleCompat(
                            AndroidColor.WHITE,
                            bgColor,
                            AndroidColor.TRANSPARENT,
                            CaptionStyleCompat.EDGE_TYPE_OUTLINE,
                            AndroidColor.BLACK,
                            null,
                        ),
                    )
                    sv.setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, playbackState.subtitleSettings.fontSizeSp)
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Gesture layer (disabled in PiP mode)
        if (!inPipMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(isScreenLocked, playbackState.durationMs) {
                        detectTapGestures(
                            onTap = { controlsVisible = !controlsVisible },
                            onDoubleTap = { offset ->
                                if (isScreenLocked) return@detectTapGestures
                                if (offset.x < size.width / 2f) {
                                    onSeekBy(-10_000L)
                                    hudType = GestureHudType.DOUBLE_TAP_BACK
                                } else {
                                    onSeekBy(10_000L)
                                    hudType = GestureHudType.DOUBLE_TAP_FWD
                                }
                            },
                        )
                    }
                    .pointerInput(isScreenLocked, playbackState.durationMs, playbackState.positionMs) {
                        if (isScreenLocked) return@pointerInput
                        var dragMode: GestureHudType = GestureHudType.NONE
                        var startX = 0f
                        var initialBrightness = 0.5f
                        var initialVolume = 0f
                        var startPos = 0L

                        detectDragGestures(
                            onDragStart = { offset ->
                                startX = offset.x
                                dragMode = GestureHudType.NONE
                                val lp = activity?.window?.attributes
                                initialBrightness = if (lp != null && lp.screenBrightness >= 0f) {
                                    lp.screenBrightness
                                } else 0.5f
                                initialVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume
                                startPos = playbackState.positionMs
                                seekDeltaMs = 0L
                                seekPreviewMs = startPos
                            },
                            onDragEnd = {
                                if (dragMode == GestureHudType.SEEK) {
                                    onSeekTo(seekPreviewMs)
                                }
                                dragMode = GestureHudType.NONE
                                hudType = GestureHudType.NONE
                            },
                            onDragCancel = {
                                dragMode = GestureHudType.NONE
                                hudType = GestureHudType.NONE
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                if (dragMode == GestureHudType.NONE) {
                                    dragMode = if (abs(dragAmount.x) > abs(dragAmount.y) * 1.25f) {
                                        GestureHudType.SEEK
                                    } else if (startX < size.width / 2f) {
                                        GestureHudType.BRIGHTNESS
                                    } else {
                                        GestureHudType.VOLUME
                                    }
                                }
                                when (dragMode) {
                                    GestureHudType.BRIGHTNESS -> {
                                        val delta = -dragAmount.y / (size.height.coerceAtLeast(1) * 0.7f)
                                        initialBrightness = (initialBrightness + delta).coerceIn(0.02f, 1.0f)
                                        activity?.window?.let { win ->
                                            val attrs = win.attributes
                                            attrs.screenBrightness = initialBrightness
                                            win.attributes = attrs
                                        }
                                        hudValue = initialBrightness
                                        hudType = GestureHudType.BRIGHTNESS
                                    }
                                    GestureHudType.VOLUME -> {
                                        val delta = -dragAmount.y / (size.height.coerceAtLeast(1) * 0.7f)
                                        initialVolume = (initialVolume + delta).coerceIn(0f, 1f)
                                        val targetVol = (initialVolume * maxVolume).roundToInt().coerceIn(0, maxVolume)
                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                                        hudValue = initialVolume
                                        hudType = GestureHudType.VOLUME
                                    }
                                    GestureHudType.SEEK -> {
                                        val deltaMs = (dragAmount.x / size.width.coerceAtLeast(1) * 120_000f).toLong()
                                        seekDeltaMs += deltaMs
                                        val dur = playbackState.durationMs.coerceAtLeast(1L)
                                        seekPreviewMs = (startPos + seekDeltaMs).coerceIn(0L, dur)
                                        hudType = GestureHudType.SEEK
                                    }
                                    else -> Unit
                                }
                            },
                        )
                    },
            )
        }

        // Buffering spinner
        if (playbackState.isBuffering && !inPipMode) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        // Gesture HUD indicator (Brightness / Volume / Seek / Double Tap)
        AnimatedVisibility(
            visible = hudType != GestureHudType.NONE && !inPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            when (hudType) {
                GestureHudType.BRIGHTNESS -> GestureMeterHud(
                    icon = Icons.Rounded.BrightnessHigh,
                    label = "${(hudValue * 100).roundToInt()}%",
                    progress = hudValue,
                    accent = MaterialTheme.colorScheme.tertiary,
                )
                GestureHudType.VOLUME -> GestureMeterHud(
                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                    label = "${(hudValue * 100).roundToInt()}%",
                    progress = hudValue,
                    accent = MaterialTheme.colorScheme.secondary,
                )
                GestureHudType.SEEK -> Surface(
                    color = Color.Black.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = formatDuration(seekPreviewMs),
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                        )
                        val sign = if (seekDeltaMs >= 0) "+" else "-"
                        Text(
                            text = "$sign${formatDuration(abs(seekDeltaMs))}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                GestureHudType.DOUBLE_TAP_BACK -> GestureMeterHud(
                    icon = Icons.Rounded.FastRewind,
                    label = "-10s",
                    progress = 1f,
                    accent = MaterialTheme.colorScheme.primary,
                )
                GestureHudType.DOUBLE_TAP_FWD -> GestureMeterHud(
                    icon = Icons.Rounded.FastForward,
                    label = "+10s",
                    progress = 1f,
                    accent = MaterialTheme.colorScheme.primary,
                )
                GestureHudType.NONE -> Unit
            }
        }

        // Error overlay if file cannot be played
        playbackState.errorMessage?.let { err ->
            if (!inPipMode) {
                Surface(
                    color = Color.Black.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("Playback Error", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(6.dp))
                        Text(err, style = MaterialTheme.typography.bodySmall, color = Color.White)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = onBack) { Text("Close") }
                    }
                }
            }
        }

        // Screen-lock minimal unlock chip
        if (isScreenLocked && controlsVisible && !inPipMode) {
            Surface(
                onClick = { isScreenLocked = false },
                color = Color.Black.copy(alpha = 0.72f),
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 20.dp)
                    .size(56.dp)
                    .testTag("video_unlock_btn"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.Lock,
                        contentDescription = stringResource(R.string.cd_lock_screen),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        // Full Video Controls Overlay
        AnimatedVisibility(
            visible = controlsVisible && !isScreenLocked && !inPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.72f),
                            0.25f to Color.Transparent,
                            0.7f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.82f),
                        ),
                    ),
            ) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("video_back_btn")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back), tint = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = playbackState.currentItem?.title.orEmpty(),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        playbackState.currentItem?.resolutionLabel?.let { res ->
                            Text(
                                text = "$res • ${playbackState.aspectMode.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                    IconButton(onClick = onPlayAsAudio, modifier = Modifier.testTag("video_play_as_audio_btn")) {
                        Icon(Icons.Rounded.Headphones, stringResource(R.string.action_play_as_audio), tint = Color.White)
                    }
                    IconButton(onClick = onEnterPip, modifier = Modifier.testTag("video_pip_btn")) {
                        Icon(Icons.Rounded.PictureInPictureAlt, stringResource(R.string.cd_pip), tint = Color.White)
                    }
                    IconButton(onClick = { showSubtitleSheet = true }, modifier = Modifier.testTag("video_subtitles_btn")) {
                        Icon(Icons.Rounded.Subtitles, stringResource(R.string.cd_subtitles), tint = Color.White)
                    }
                    IconButton(onClick = onOpenQueue) {
                        Icon(Icons.Rounded.QueueMusic, stringResource(R.string.cd_queue), tint = Color.White)
                    }
                }

                // Center Play / Skip Controls
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        onClick = onPrevious,
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.45f),
                        modifier = Modifier.size(54.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.SkipPrevious, stringResource(R.string.cd_previous), tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                    }
                    Surface(
                        onClick = onTogglePlayPause,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                        modifier = Modifier
                            .size(72.dp)
                            .testTag("video_play_pause_btn"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(R.string.cd_play_pause),
                                tint = Color.White,
                                modifier = Modifier.size(40.dp),
                            )
                        }
                    }
                    Surface(
                        onClick = onNext,
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.45f),
                        modifier = Modifier.size(54.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.SkipNext, stringResource(R.string.cd_next), tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                    }
                }

                // Bottom Bar: Scrubber + Quick Action Row
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    val maxDur = playbackState.durationMs.coerceAtLeast(1L).toFloat()
                    val displayPos = if (sliderDragging) sliderValue.toLong() else playbackState.positionMs
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = formatDuration(displayPos),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                        )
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
                        Text(
                            text = formatDuration(playbackState.durationMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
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
                        IconButton(onClick = { showSpeedSheet = true }, modifier = Modifier.testTag("video_speed_btn")) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Speed, stringResource(R.string.cd_speed), tint = Color.White, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(2.dp))
                                Text(
                                    text = "%.1fx".format(playbackState.playbackSpeed),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                            }
                        }
                        IconButton(onClick = onOpenSleepTimer) {
                            Icon(
                                Icons.Rounded.Bedtime,
                                contentDescription = stringResource(R.string.action_sleep_timer),
                                tint = if (playbackState.sleepTimerRemainingSec > 0) MaterialTheme.colorScheme.secondary else Color.White,
                            )
                        }
                        IconButton(onClick = onCycleAspect, modifier = Modifier.testTag("video_aspect_btn")) {
                            Icon(Icons.Rounded.AspectRatio, "Aspect ratio", tint = Color.White)
                        }
                    }
                }
            }
        }
    }

    if (showSpeedSheet) {
        SpeedPickerSheet(
            currentSpeed = playbackState.playbackSpeed,
            onSelect = {
                onSetSpeed(it)
                showSpeedSheet = false
            },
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
            onDismiss = { showSubtitleSheet = false },
        )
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
        color = Color.Black.copy(alpha = 0.78f),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(
            modifier = Modifier
                .width(156.dp)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(30.dp))
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                color = accent,
                trackColor = Color.White.copy(alpha = 0.2f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
            )
            Spacer(Modifier.height(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White)
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SpeedPickerSheet(
    currentSpeed: Float,
    onSelect: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f)
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text("Playback Speed", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(14.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                speeds.forEach { sp ->
                    val selected = abs(sp - currentSpeed) < 0.05f
                    FilterChip(
                        selected = selected,
                        onClick = { onSelect(sp) },
                        label = { Text("%.2gx".format(sp)) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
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
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text("Subtitles (.srt / .vtt)", style = MaterialTheme.typography.titleLarge)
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
                Text(
                    text = "Loaded: $lbl",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            Spacer(Modifier.height(14.dp))
            // Track list
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelectTrack(null) }
                    .padding(horizontal = 10.dp, vertical = 12.dp),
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
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(track.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    if (track.isSelected && playbackState.subtitleSettings.enabled) {
                        Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            // Live font scaling
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF0E1017)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Subtitle Scale Preview",
                    color = Color.White,
                    fontSize = playbackState.subtitleSettings.fontSizeSp.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = playbackState.subtitleSettings.bgOpacity))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Text("Text Size", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Text("${playbackState.subtitleSettings.fontSizeSp.roundToInt()} sp", style = MaterialTheme.typography.labelSmall)
            }
            Slider(
                value = playbackState.subtitleSettings.fontSizeSp,
                onValueChange = onSizeChange,
                valueRange = 12f..32f,
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                Text("Background Opacity", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Text("${(playbackState.subtitleSettings.bgOpacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
            }
            Slider(
                value = playbackState.subtitleSettings.bgOpacity,
                onValueChange = onOpacityChange,
                valueRange = 0f..0.95f,
            )
        }
    }
}
