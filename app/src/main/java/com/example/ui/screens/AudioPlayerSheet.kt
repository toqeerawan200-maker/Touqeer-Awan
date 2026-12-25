package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.example.R
import com.example.data.model.AudioTapMode
import com.example.data.model.MediaItemData
import com.example.data.model.MediaKind
import com.example.data.model.MediaTagOverride
import com.example.data.model.VisualizerStyle
import com.example.player.LyricsSyncHelper
import com.example.player.PlaybackUiState
import com.example.player.VisualizerFrame
import com.example.ui.components.AudioWaveformVisualizer
import com.example.ui.components.IslamicPatternOverlay
import com.example.ui.components.MediaThumbnail
import com.example.ui.components.RadialVisualizerHalo
import com.example.ui.components.formatDuration
import com.example.ui.theme.NotoNaskhArabicFamily
import kotlinx.coroutines.delay

@Composable
fun AudioPlayerSheet(
    playbackState: PlaybackUiState,
    volumeBoostPercent: Int,
    audioTapMode: AudioTapMode,
    doubleTapSeekSec: Int,
    visualizerEnabled: Boolean,
    visualizerStyle: VisualizerStyle,
    visualizerSensitivity: Float,
    visualizerFrame: VisualizerFrame,
    tagOverride: MediaTagOverride?,
    isFavorite: Boolean,
    onClose: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: (MediaItemData) -> Unit,
    onAddToPlaylist: (MediaItemData) -> Unit,
    onToggleMute: () -> Unit,
    onSetAbLoop: () -> Unit,
    onToggleTapMode: () -> Unit,
    onCycleVisualizerStyle: () -> Unit,
    onOpenLyricsEditor: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onSwitchToVideo: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val item = playbackState.currentItem ?: return
    var sliderDragging by remember { mutableStateOf(false) }
    var dragPos by remember { mutableStateOf(0f) }
    var showLyricsOverlay by remember(item.uri) { mutableStateOf(false) }
    var tapBadgeText by remember { mutableStateOf<String?>(null) }
    var tapBadgeIsForward by remember { mutableStateOf(true) }

    BackHandler { onClose() }

    LaunchedEffect(tapBadgeText) {
        if (tapBadgeText != null) {
            delay(650L)
            tapBadgeText = null
        }
    }

    val rotationTransition = rememberInfiniteTransition(label = "vinyl")
    val angle by rotationTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(22000, easing = LinearEasing), RepeatMode.Restart),
        label = "angle",
    )

    val displayPosMs = if (sliderDragging) dragPos.toLong() else playbackState.positionMs
    val lyricsText = tagOverride?.lyrics.orEmpty()
    val syncedLyrics = remember(item.uri, lyricsText, item.filePath) {
        val fromTag = LyricsSyncHelper.parseLrc(lyricsText)
        if (fromTag.isNotEmpty()) fromTag else LyricsSyncHelper.tryLoadSidecarLrc(item.filePath)
    }
    val activeLyricIdx = if (syncedLyrics.isNotEmpty()) {
        LyricsSyncHelper.activeLineIndex(syncedLyrics, displayPosMs)
    } else -1

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surfaceContainerLowest,
                    ),
                ),
            ),
    ) {
        // Subtle geometric Mashrabiya / Khatam accent behind audio player
        IslamicPatternOverlay(
            color = MaterialTheme.colorScheme.primary,
            alpha = 0.055f,
            spacingDp = 76f,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .displayCutoutPadding()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("audio_player_close_btn"),
                ) {
                    Icon(
                        Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(30.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = if (item.kind == MediaKind.VIDEO) "PLAYING AS AUDIO" else "NOW PLAYING",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Text(
                        text = if (volumeBoostPercent > 100) "${item.folderName} • BOOST $volumeBoostPercent%" else item.folderName,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (volumeBoostPercent > 100) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                IconButton(onClick = onToggleMute) {
                    Icon(
                        imageVector = if (playbackState.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Mute",
                        tint = if (playbackState.isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onBackground,
                    )
                }
                IconButton(onClick = onOpenQueue) {
                    Icon(Icons.Rounded.QueueMusic, stringResource(R.string.cd_queue), tint = MaterialTheme.colorScheme.onBackground)
                }
            }

            Spacer(Modifier.weight(0.4f))

            val currentTapMode by androidx.compose.runtime.rememberUpdatedState(audioTapMode)
            val currentSeekSec by androidx.compose.runtime.rememberUpdatedState(doubleTapSeekSec)
            val currentLyricsOpen by androidx.compose.runtime.rememberUpdatedState(showLyricsOverlay)
            // Interactive Full-Width Disc / Lyrics Centerpiece with Video-style Left/Right Double-Tap Seek
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { offset ->
                                if (currentLyricsOpen) {
                                    showLyricsOverlay = false
                                    return@detectTapGestures
                                }
                                if (currentTapMode == AudioTapMode.NEXT_PREV) {
                                    if (offset.x < size.width / 2f) {
                                        onPrevious()
                                        tapBadgeIsForward = false
                                        tapBadgeText = "Previous"
                                    } else {
                                        onNext()
                                        tapBadgeIsForward = true
                                        tapBadgeText = "Next"
                                    }
                                } else {
                                    onTogglePlayPause()
                                }
                            },
                            onDoubleTap = { offset ->
                                val deltaMs = currentSeekSec * 1000L
                                if (offset.x < size.width / 2f) {
                                    onSeekBy(-deltaMs)
                                    tapBadgeIsForward = false
                                    tapBadgeText = "-${currentSeekSec}s"
                                } else {
                                    onSeekBy(deltaMs)
                                    tapBadgeIsForward = true
                                    tapBadgeText = "+${currentSeekSec}s"
                                }
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.76f)
                        .aspectRatio(1f),
                    contentAlignment = Alignment.Center,
                ) {
                if (showLyricsOverlay) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.94f),
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = if (lyricsText.isBlank() && syncedLyrics.isEmpty()) Arrangement.Center else Arrangement.Top,
                        ) {
                            when {
                                syncedLyrics.isNotEmpty() -> {
                                    syncedLyrics.forEachIndexed { idx, line ->
                                        val isCurrent = idx == activeLyricIdx
                                        Text(
                                            text = line.text,
                                            fontFamily = NotoNaskhArabicFamily,
                                            fontSize = if (isCurrent) 19.sp else 15.sp,
                                            lineHeight = if (isCurrent) 29.sp else 24.sp,
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(vertical = 4.dp),
                                        )
                                    }
                                }
                                lyricsText.isBlank() -> {
                                    Icon(Icons.Rounded.Lyrics, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
                                    Spacer(Modifier.height(10.dp))
                                    Text("No lyrics added yet", style = MaterialTheme.typography.titleMedium)
                                    Spacer(Modifier.height(10.dp))
                                    OutlinedButton(onClick = onOpenLyricsEditor) {
                                        Icon(Icons.Rounded.EditNote, null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Add Lyrics")
                                    }
                                }
                                else -> {
                                    Text(
                                        text = lyricsText,
                                        fontFamily = NotoNaskhArabicFamily,
                                        fontSize = 17.sp,
                                        lineHeight = 28.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (visualizerEnabled && visualizerStyle == VisualizerStyle.RADIAL) {
                            RadialVisualizerHalo(
                                frame = visualizerFrame,
                                isPlaying = playbackState.isPlaying,
                                primaryColor = MaterialTheme.colorScheme.primary,
                                secondaryColor = MaterialTheme.colorScheme.secondary,
                                sensitivity = visualizerSensitivity,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        val bassScale by animateFloatAsState(
                            targetValue = if (playbackState.isPlaying && visualizerEnabled) {
                                1f + (visualizerFrame.bass * visualizerSensitivity * 0.036f).coerceIn(0f, 0.055f)
                            } else {
                                1f
                            },
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                            label = "disc_bass_scale",
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize(if (visualizerEnabled && visualizerStyle == VisualizerStyle.RADIAL) 0.77f else 0.94f)
                                .scale(bassScale)
                                .clip(CircleShape)
                                .border(
                                    width = 3.dp,
                                    brush = Brush.sweepGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary,
                                            MaterialTheme.colorScheme.secondary,
                                            MaterialTheme.colorScheme.primary,
                                        ),
                                    ),
                                    shape = CircleShape,
                                )
                                .padding(10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            MediaThumbnail(
                                item = item,
                                cornerRadius = 180.dp,
                                showDurationBadge = false,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .rotate(if (playbackState.isPlaying) angle else 0f),
                            )
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.background)
                                    .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), CircleShape),
                            )
                        }
                    }
                }
                }

                // Animated Double-Tap / Next-Prev Gesture Badge with fade + scale spring
                androidx.compose.animation.AnimatedVisibility(
                    visible = tapBadgeText != null,
                    modifier = Modifier
                        .align(if (tapBadgeIsForward) Alignment.CenterEnd else Alignment.CenterStart)
                        .padding(horizontal = 18.dp),
                    enter = fadeIn(tween(140)) + scaleIn(
                        initialScale = 0.78f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                    ),
                    exit = fadeOut(tween(180)) + scaleOut(
                        targetScale = 0.86f,
                        animationSpec = tween(180),
                    ),
                ) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (tapBadgeIsForward) Icons.Rounded.FastForward else Icons.Rounded.FastRewind,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = tapBadgeText.orEmpty(),
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = if (audioTapMode == AudioTapMode.NEXT_PREV) {
                    "Tap L/R: Prev/Next • Double-tap: ±${doubleTapSeekSec}s"
                } else {
                    "Tap: Play/Pause • Double-tap L/R: ±${doubleTapSeekSec}s"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (visualizerEnabled) {
                val haptics = LocalHapticFeedback.current
                val energyAlpha = (0.20f + visualizerFrame.energy * 0.36f).coerceIn(0.20f, 0.56f)
                val stripStyle = if (visualizerStyle == VisualizerStyle.RADIAL) {
                    VisualizerStyle.MIRROR_WAVE
                } else {
                    visualizerStyle
                }
                Spacer(Modifier.height(10.dp))
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCycleVisualizerStyle()
                    },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.72f),
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = energyAlpha),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .testTag("audio_waveform_visualizer"),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        AudioWaveformVisualizer(
                            frame = visualizerFrame,
                            isPlaying = playbackState.isPlaying,
                            style = stripStyle,
                            primaryColor = MaterialTheme.colorScheme.primary,
                            secondaryColor = MaterialTheme.colorScheme.secondary,
                            sensitivity = visualizerSensitivity,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Row(
                            modifier = Modifier.align(Alignment.TopEnd),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (playbackState.isPlaying) {
                                            MaterialTheme.colorScheme.primary.copy(
                                                alpha = (0.55f + visualizerFrame.energy * 0.45f).coerceIn(0.55f, 1f),
                                            )
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                        },
                                    ),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = stripStyle.label.substringBefore(" "),
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.weight(0.35f))

            // Track info + Favorite
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = item.artistOrFolder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = { onToggleFavorite(item) }) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = stringResource(R.string.cd_favorite),
                        tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                    )
                }
                IconButton(onClick = { onAddToPlaylist(item) }) {
                    Icon(
                        Icons.AutoMirrored.Rounded.PlaylistAdd,
                        contentDescription = stringResource(R.string.cd_add_to_playlist),
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Progress Slider
            val maxDur = playbackState.durationMs.coerceAtLeast(1L).toFloat()
            Slider(
                value = displayPosMs.toFloat().coerceIn(0f, maxDur),
                onValueChange = {
                    sliderDragging = true
                    dragPos = it
                },
                onValueChangeFinished = {
                    sliderDragging = false
                    onSeekTo(dragPos.toLong())
                },
                valueRange = 0f..maxDur,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(formatDuration(displayPosMs), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                if (playbackState.abStartMs != null) {
                    val abText = if (playbackState.abEndMs != null) {
                        "A ${formatDuration(playbackState.abStartMs)} → B ${formatDuration(playbackState.abEndMs)}"
                    } else {
                        "A ${formatDuration(playbackState.abStartMs)} → …"
                    }
                    Text(abText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.weight(1f))
                }
                Text(formatDuration(playbackState.durationMs), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(Modifier.height(14.dp))

            // Transport Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        Icons.Rounded.Shuffle,
                        contentDescription = stringResource(R.string.cd_shuffle),
                        tint = if (playbackState.shuffleEnabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onPrevious, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, stringResource(R.string.cd_previous), tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(36.dp))
                }
                Surface(
                    onClick = onTogglePlayPause,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(72.dp)
                        .testTag("audio_play_pause_btn"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play_pause),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(40.dp),
                        )
                    }
                }
                IconButton(onClick = onNext, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Rounded.SkipNext, stringResource(R.string.cd_next), tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(36.dp))
                }
                IconButton(onClick = onCycleRepeat) {
                    val isRepeatOne = playbackState.repeatMode == Player.REPEAT_MODE_ONE
                    val isRepeatActive = playbackState.repeatMode != Player.REPEAT_MODE_OFF
                    Icon(
                        imageVector = if (isRepeatOne) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = stringResource(R.string.cd_repeat),
                        tint = if (isRepeatActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Utility Pills: Boost, EQ, Tap Mode, Lyrics, Edit Tags, A-B, Speed (up to 4x), Timer, Video
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AssistChip(
                    onClick = onOpenEqualizer,
                    label = { Text(if (volumeBoostPercent > 100) "$volumeBoostPercent%" else "Boost") },
                    leadingIcon = { Icon(Icons.Rounded.Bolt, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("audio_boost_chip"),
                )
                AssistChip(
                    onClick = onOpenEqualizer,
                    label = { Text("10-Band EQ") },
                    leadingIcon = { Icon(Icons.Rounded.Equalizer, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("audio_eq_chip"),
                )
                AssistChip(
                    onClick = onToggleTapMode,
                    label = { Text(if (audioTapMode == AudioTapMode.NEXT_PREV) "Tap: Skip" else "Tap: Play") },
                    leadingIcon = { Icon(Icons.Rounded.TouchApp, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("audio_tap_mode_chip"),
                )
                AssistChip(
                    onClick = onCycleVisualizerStyle,
                    label = { Text(if (visualizerEnabled) visualizerStyle.label.substringBefore(" ") else "Viz Off") },
                    leadingIcon = { Icon(Icons.Rounded.GraphicEq, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("audio_viz_style_chip"),
                )
                AssistChip(
                    onClick = { showLyricsOverlay = !showLyricsOverlay },
                    label = { Text("Lyrics") },
                    leadingIcon = { Icon(Icons.Rounded.Lyrics, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("audio_lyrics_chip"),
                )
                AssistChip(
                    onClick = onOpenLyricsEditor,
                    label = { Text("Tags") },
                    leadingIcon = { Icon(Icons.Rounded.EditNote, null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("audio_tags_chip"),
                )
                AssistChip(
                    onClick = onSetAbLoop,
                    label = {
                        val abLabel = when {
                            playbackState.abStartMs == null -> "A-B"
                            playbackState.abEndMs == null -> "Set B"
                            else -> "A-B On"
                        }
                        Text(abLabel)
                    },
                    leadingIcon = { Icon(Icons.Rounded.Loop, null, modifier = Modifier.size(16.dp)) },
                )
                val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f, 4.0f)
                AssistChip(
                    onClick = {
                        val nextIdx = (speeds.indexOfFirst { kotlin.math.abs(it - playbackState.playbackSpeed) < 0.05f } + 1) % speeds.size
                        onSetSpeed(speeds[nextIdx])
                    },
                    label = { Text("%.2gx".format(playbackState.playbackSpeed)) },
                    leadingIcon = { Icon(Icons.Rounded.Speed, null, modifier = Modifier.size(16.dp)) },
                )
                AssistChip(
                    onClick = onOpenSleepTimer,
                    label = {
                        val text = if (playbackState.sleepTimerRemainingSec > 0) {
                            "%02d:%02d".format(playbackState.sleepTimerRemainingSec / 60, playbackState.sleepTimerRemainingSec % 60)
                        } else "Timer"
                        Text(text)
                    },
                    leadingIcon = { Icon(Icons.Rounded.Bedtime, null, modifier = Modifier.size(16.dp)) },
                )
                if (item.kind == MediaKind.VIDEO) {
                    AssistChip(
                        onClick = onSwitchToVideo,
                        label = { Text("Video") },
                        leadingIcon = { Icon(Icons.Rounded.VideoLibrary, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp)) },
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}
