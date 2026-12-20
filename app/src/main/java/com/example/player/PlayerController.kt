package com.example.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.model.AspectResizeMode
import com.example.data.model.AudioTrackInfo
import com.example.data.model.MediaItemData
import com.example.data.model.MediaKind
import com.example.data.model.PlaybackPreferences
import com.example.data.model.SubtitleSettings
import com.example.data.model.SubtitleTrackInfo
import com.example.data.model.VideoFilterSettings
import com.example.data.repository.LibraryRepository
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class PlaybackUiState(
    val currentItem: MediaItemData? = null,
    val queue: List<MediaItemData> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val playbackSpeed: Float = 1.0f,
    val pitch: Float = 1.0f,
    val skipSilence: Boolean = false,
    val isMuted: Boolean = false,
    val abStartMs: Long? = null,
    val abEndMs: Long? = null,
    val isVideoSurfaceOpen: Boolean = false,
    val isFloatingPopupOpen: Boolean = false,
    val isAudioSheetOpen: Boolean = false,
    val isAudioOnlyMode: Boolean = false,
    val videoWidth: Int = 16,
    val videoHeight: Int = 9,
    val aspectMode: AspectResizeMode = AspectResizeMode.FIT,
    val videoFilters: VideoFilterSettings = VideoFilterSettings(),
    val audioTracks: List<AudioTrackInfo> = emptyList(),
    val subtitleTracks: List<SubtitleTrackInfo> = emptyList(),
    val subtitleSettings: SubtitleSettings = SubtitleSettings(),
    val sleepTimerRemainingSec: Int = 0,
    val sleepAtEndOfTrack: Boolean = false,
    val isCrossfading: Boolean = false,
    val crossfadeStatus: String = "Off",
    val errorMessage: String? = null,
) {
    val hasActiveMedia: Boolean get() = currentItem != null
    val isAbLoopActive: Boolean get() = abStartMs != null && abEndMs != null && abEndMs > abStartMs
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

@OptIn(UnstableApi::class)
class PlayerController(
    private val context: Context,
    private val repository: LibraryRepository,
    private val audioFxEngine: AudioFxEngine,
    private val audioFocusManager: AudioFocusManager,
    private val livePillNotificationManager: LivePillNotificationManager,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var localServicePlayer: Player? = null
    private var crossfadePlayer: ExoPlayer? = null

    private val _playerInstance = MutableStateFlow<Player?>(null)
    val playerInstance: StateFlow<Player?> = _playerInstance.asStateFlow()

    private val _uiState = MutableStateFlow(PlaybackUiState())
    val uiState: StateFlow<PlaybackUiState> = _uiState.asStateFlow()

    val visualizerFrames: StateFlow<VisualizerFrame> = audioFxEngine.visualizerFrames

    private var positionTickerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var crossfadeJob: Job? = null
    private var gapDelayJob: Job? = null
    private var pendingAction: ((Player) -> Unit)? = null
    private var lastSavedPosMs: Long = -1L
    private var lastNotifUpdateMs: Long = 0L
    private var activePrefs: PlaybackPreferences = PlaybackPreferences()
    private var crossfadeArmedForIndex: Int = -1
    private var isPerformingGapPause: Boolean = false
    private var rawExternalSubUri: Uri? = null
    private var rawExternalSubLabel: String? = null
    private var subtitleSyncJob: Job? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying, errorMessage = null) }
            if (isPlaying) startTicker() else stopTicker()
            syncLiveNotification(force = true)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val player = activePlayer() ?: return
            _uiState.update {
                it.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    durationMs = player.duration.takeIf { d -> d > 0L } ?: it.currentItem?.durationMs ?: 0L,
                )
            }
            if (playbackState == Player.STATE_ENDED && _uiState.value.sleepAtEndOfTrack) {
                cancelSleepTimer()
                player.pause()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val player = activePlayer() ?: return
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && _uiState.value.sleepAtEndOfTrack) {
                player.pause()
                cancelSleepTimer()
            } else if (
                reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
                !activePrefs.gaplessPlayback &&
                !activePrefs.crossfadeEnabled &&
                !isPerformingGapPause
            ) {
                // Intentional 650ms gap between tracks when Gapless Playback is toggled OFF
                isPerformingGapPause = true
                player.pause()
                gapDelayJob?.cancel()
                gapDelayJob = scope.launch {
                    delay(650L)
                    isPerformingGapPause = false
                    player.play()
                }
            }
            if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                cancelActiveCrossfade(restoreVolume = true)
            }
            crossfadeArmedForIndex = -1
            val idx = player.currentMediaItemIndex
            _uiState.update { state ->
                val item = state.queue.getOrNull(idx) ?: state.currentItem
                state.copy(
                    currentIndex = idx,
                    currentItem = item,
                    positionMs = 0L,
                    abStartMs = null,
                    abEndMs = null,
                    durationMs = player.duration.takeIf { d -> d > 0L } ?: item?.durationMs ?: 0L,
                )
            }
            syncLiveNotification(force = true)
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _uiState.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _uiState.update { it.copy(repeatMode = repeatMode) }
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            _uiState.update {
                it.copy(
                    playbackSpeed = playbackParameters.speed,
                    pitch = playbackParameters.pitch,
                )
            }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.width > 0 && videoSize.height > 0) {
                _uiState.update {
                    it.copy(videoWidth = videoSize.width, videoHeight = videoSize.height)
                }
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            val subtitleList = mutableListOf<SubtitleTrackInfo>()
            val audioList = mutableListOf<AudioTrackInfo>()
            tracks.groups.forEachIndexed { groupIdx, group ->
                when (group.type) {
                    C.TRACK_TYPE_TEXT -> {
                        for (trackIdx in 0 until group.length) {
                            val format = group.getTrackFormat(trackIdx)
                            val lang = format.language
                            val label = format.label
                                ?: lang?.uppercase()
                                ?: "Subtitle ${subtitleList.size + 1}"
                            subtitleList.add(
                                SubtitleTrackInfo(
                                    id = "${groupIdx}_$trackIdx",
                                    label = label,
                                    language = lang,
                                    groupIndex = groupIdx,
                                    trackIndex = trackIdx,
                                    isSelected = group.isTrackSelected(trackIdx),
                                ),
                            )
                        }
                    }
                    C.TRACK_TYPE_AUDIO -> {
                        for (trackIdx in 0 until group.length) {
                            val format = group.getTrackFormat(trackIdx)
                            val lang = format.language
                            val chLabel = when (format.channelCount) {
                                1 -> "Mono"
                                2 -> "Stereo"
                                6 -> "5.1"
                                8 -> "7.1"
                                else -> if (format.channelCount > 0) "${format.channelCount}ch" else ""
                            }
                            val baseLabel = format.label ?: lang?.uppercase() ?: "Audio ${audioList.size + 1}"
                            val fullLabel = if (chLabel.isNotEmpty()) "$baseLabel ($chLabel)" else baseLabel
                            audioList.add(
                                AudioTrackInfo(
                                    id = "a_${groupIdx}_$trackIdx",
                                    label = fullLabel,
                                    language = lang,
                                    channels = format.channelCount,
                                    sampleRate = format.sampleRate,
                                    groupIndex = groupIdx,
                                    trackIndex = trackIdx,
                                    isSelected = group.isTrackSelected(trackIdx),
                                ),
                            )
                        }
                    }
                }
            }
            _uiState.update { it.copy(subtitleTracks = subtitleList, audioTracks = audioList) }
        }

        override fun onPlayerError(error: PlaybackException) {
            _uiState.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = error.localizedMessage ?: "Unable to play this media file.",
                )
            }
        }
    }

    init {
        scope.launch {
            repository.subtitleSettings.collect { settings ->
                _uiState.update { state ->
                    state.copy(
                        subtitleSettings = state.subtitleSettings.copy(
                            fontSizeSp = settings.fontSizeSp,
                            bgOpacity = settings.bgOpacity,
                            textColorArgb = settings.textColorArgb,
                            delayMs = settings.delayMs,
                        ),
                    )
                }
            }
        }
        scope.launch {
            repository.equalizerState.collect { eqState ->
                audioFxEngine.applyState(eqState)
            }
        }
        scope.launch {
            repository.skipSilence.collect { enabled ->
                _uiState.update { it.copy(skipSilence = enabled) }
                (localServicePlayer as? ExoPlayer)?.skipSilenceEnabled = enabled
            }
        }
        scope.launch {
            repository.defaultPitch.collect { pitch ->
                _uiState.update { it.copy(pitch = pitch) }
                activePlayer()?.let { p ->
                    p.playbackParameters = PlaybackParameters(p.playbackParameters.speed, pitch)
                }
            }
        }
        scope.launch {
            repository.playbackPreferences.collect { prefs ->
                activePrefs = prefs
                (localServicePlayer as? ExoPlayer)?.let { exo ->
                    audioFocusManager.applyToPlayer(exo, prefs.playWithOtherApps)
                }
                if (!prefs.crossfadeEnabled) {
                    cancelActiveCrossfade(restoreVolume = true)
                }
                if (!prefs.liveUpdateNotifEnabled) {
                    livePillNotificationManager.cancel()
                } else {
                    syncLiveNotification(force = true)
                }
                updateCrossfadeStatusLabel()
            }
        }
    }

    fun connect() {
        if (controllerFuture != null) return
        val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching {
                    val controller = future.get()
                    mediaController = controller
                    controller.removeListener(playerListener)
                    controller.addListener(playerListener)
                    _playerInstance.value = localServicePlayer ?: controller
                    syncFromPlayer(controller)
                    pendingAction?.let { action ->
                        pendingAction = null
                        action(controller)
                    }
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    internal fun bindLocalPlayer(player: Player, secondaryCrossfadePlayer: ExoPlayer? = null) {
        localServicePlayer = player
        crossfadePlayer = secondaryCrossfadePlayer
        _playerInstance.value = player
        (player as? ExoPlayer)?.let { exo ->
            audioFocusManager.applyToPlayer(exo, activePrefs.playWithOtherApps)
        }
        updateCrossfadeStatusLabel()
    }

    internal fun unbindLocalPlayer() {
        cancelActiveCrossfade(restoreVolume = true)
        gapDelayJob?.cancel()
        saveCurrentProgressNow()
        livePillNotificationManager.cancel()
        localServicePlayer = null
        crossfadePlayer = null
        _playerInstance.value = mediaController
    }

    private fun activePlayer(): Player? = mediaController ?: localServicePlayer

    private fun withPlayer(action: (Player) -> Unit) {
        val player = activePlayer()
        if (player != null) {
            action(player)
        } else {
            pendingAction = action
            connect()
        }
    }

    private fun syncFromPlayer(player: Player) {
        _uiState.update { state ->
            state.copy(
                isPlaying = player.isPlaying,
                positionMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = player.duration.takeIf { d -> d > 0L } ?: state.durationMs,
                shuffleEnabled = player.shuffleModeEnabled,
                repeatMode = player.repeatMode,
                playbackSpeed = player.playbackParameters.speed,
            )
        }
        if (player.isPlaying) startTicker()
    }

    fun playQueue(
        items: List<MediaItemData>,
        startIndex: Int = 0,
        openVideoFullscreen: Boolean = items.getOrNull(startIndex)?.kind == MediaKind.VIDEO,
        openAudioSheet: Boolean = false,
    ) {
        if (items.isEmpty()) return
        val safeIdx = startIndex.coerceIn(0, items.lastIndex)
        val targetItem = items[safeIdx]

        saveCurrentProgressNow()

        _uiState.update {
            it.copy(
                queue = items,
                currentIndex = safeIdx,
                currentItem = targetItem,
                durationMs = targetItem.durationMs,
                positionMs = 0L,
                isVideoSurfaceOpen = openVideoFullscreen,
                isFloatingPopupOpen = false,
                isAudioSheetOpen = openAudioSheet,
                isAudioOnlyMode = !openVideoFullscreen && targetItem.kind == MediaKind.VIDEO,
                subtitleTracks = emptyList(),
                subtitleSettings = it.subtitleSettings.copy(externalUri = null, externalLabel = null),
                errorMessage = null,
            )
        }

        scope.launch {
            val resumeEnabled = repository.resumeEnabled.first()
            val savedPos = if (resumeEnabled && targetItem.kind == MediaKind.VIDEO) {
                repository.getSavedPosition(targetItem.uri)
            } else 0L
            val defaultSpeed = repository.defaultSpeed.first()

            withPlayer { player ->
                val mediaItems = items.map { it.toMedia3Item() }
                player.setMediaItems(mediaItems, safeIdx, savedPos)
                player.setPlaybackSpeed(defaultSpeed)
                player.prepare()
                player.playWhenReady = true
            }
        }
    }

    fun playSingle(item: MediaItemData, asAudio: Boolean = false) {
        playQueue(
            items = listOf(item),
            startIndex = 0,
            openVideoFullscreen = item.kind == MediaKind.VIDEO && !asAudio,
            openAudioSheet = item.kind == MediaKind.AUDIO || asAudio,
        )
    }

    fun addToQueue(item: MediaItemData) {
        val current = _uiState.value
        if (current.queue.isEmpty()) {
            playSingle(item)
            return
        }
        val updated = current.queue + item
        _uiState.update { it.copy(queue = updated) }
        withPlayer { player ->
            player.addMediaItem(item.toMedia3Item())
        }
    }

    fun playNextInQueue(item: MediaItemData) {
        val current = _uiState.value
        if (current.queue.isEmpty()) {
            playSingle(item)
            return
        }
        val insertIndex = (current.currentIndex + 1).coerceIn(0, current.queue.size)
        val updated = current.queue.toMutableList().apply { add(insertIndex, item) }
        _uiState.update { it.copy(queue = updated) }
        withPlayer { player ->
            player.addMediaItem(insertIndex, item.toMedia3Item())
        }
    }

    fun removeFromQueue(index: Int) {
        val current = _uiState.value
        if (index !in current.queue.indices) return
        val updated = current.queue.toMutableList().apply { removeAt(index) }
        val newIndex = when {
            updated.isEmpty() -> -1
            index < current.currentIndex -> current.currentIndex - 1
            index == current.currentIndex -> current.currentIndex.coerceAtMost(updated.lastIndex)
            else -> current.currentIndex
        }
        _uiState.update {
            it.copy(
                queue = updated,
                currentIndex = newIndex,
                currentItem = updated.getOrNull(newIndex),
            )
        }
        withPlayer { player ->
            if (index < player.mediaItemCount) {
                player.removeMediaItem(index)
            }
        }
    }

    fun jumpToQueueIndex(index: Int) {
        val current = _uiState.value
        val item = current.queue.getOrNull(index) ?: return
        _uiState.update {
            it.copy(currentIndex = index, currentItem = item, durationMs = item.durationMs, positionMs = 0L)
        }
        withPlayer { player ->
            if (index < player.mediaItemCount) {
                player.seekToDefaultPosition(index)
                player.play()
            }
        }
    }

    fun togglePlayPause() {
        withPlayer { player ->
            if (player.isPlaying) {
                player.pause()
                saveCurrentProgressNow()
            } else {
                if (player.playbackState == Player.STATE_ENDED) {
                    player.seekTo(0L)
                }
                player.play()
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceIn(0L, _uiState.value.durationMs.coerceAtLeast(0L))
        _uiState.update { it.copy(positionMs = clamped) }
        withPlayer { player -> player.seekTo(clamped) }
    }

    fun seekBy(deltaMs: Long) {
        val current = activePlayer()?.currentPosition ?: _uiState.value.positionMs
        seekTo(current + deltaMs)
    }

    fun next() {
        withPlayer { player ->
            if (player.hasNextMediaItem()) {
                player.seekToNextMediaItem()
                player.play()
            }
        }
    }

    fun previous() {
        withPlayer { player ->
            if (player.currentPosition > 4000L) {
                player.seekTo(0L)
            } else if (player.hasPreviousMediaItem()) {
                player.seekToPreviousMediaItem()
                player.play()
            }
        }
    }

    fun toggleShuffle() {
        withPlayer { player ->
            player.shuffleModeEnabled = !player.shuffleModeEnabled
        }
    }

    fun cycleRepeatMode() {
        withPlayer { player ->
            player.repeatMode = when (player.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val safeSpeed = if (speed.isFinite()) speed.coerceIn(0.25f, 4.0f) else 1.0f
        val safePitch = _uiState.value.pitch.takeIf { it.isFinite() }?.coerceIn(0.5f, 2.0f) ?: 1.0f
        _uiState.update { it.copy(playbackSpeed = safeSpeed) }
        withPlayer { player ->
            runCatching { player.playbackParameters = PlaybackParameters(safeSpeed, safePitch) }
        }
    }

    fun setPitch(pitch: Float) {
        val safePitch = if (pitch.isFinite()) pitch.coerceIn(0.5f, 2.0f) else 1.0f
        val safeSpeed = _uiState.value.playbackSpeed.takeIf { it.isFinite() }?.coerceIn(0.25f, 4.0f) ?: 1.0f
        _uiState.update { it.copy(pitch = safePitch) }
        withPlayer { player ->
            runCatching { player.playbackParameters = PlaybackParameters(safeSpeed, safePitch) }
        }
        scope.launch { repository.setDefaultPitch(safePitch) }
    }

    fun setSkipSilence(enabled: Boolean) {
        _uiState.update { it.copy(skipSilence = enabled) }
        (localServicePlayer as? ExoPlayer)?.skipSilenceEnabled = enabled
        scope.launch { repository.setSkipSilence(enabled) }
    }

    fun toggleMute() {
        val next = !_uiState.value.isMuted
        _uiState.update { it.copy(isMuted = next) }
        audioFxEngine.setMuted(next)
    }

    fun setAbLoopPoint() {
        val state = _uiState.value
        val pos = activePlayer()?.currentPosition ?: state.positionMs
        when {
            state.abStartMs == null -> _uiState.update { it.copy(abStartMs = pos, abEndMs = null) }
            state.abEndMs == null -> {
                if (pos > state.abStartMs + 500L) {
                    _uiState.update { it.copy(abEndMs = pos) }
                } else {
                    _uiState.update { it.copy(abStartMs = pos, abEndMs = null) }
                }
            }
            else -> clearAbLoop()
        }
    }

    fun clearAbLoop() {
        _uiState.update { it.copy(abStartMs = null, abEndMs = null) }
    }

    fun selectAudioTrack(track: AudioTrackInfo) {
        withPlayer { player ->
            val group = player.currentTracks.groups.getOrNull(track.groupIndex)
            if (group != null) {
                player.trackSelectionParameters = player.trackSelectionParameters
                    .buildUpon()
                    .setOverrideForType(
                        TrackSelectionOverride(group.mediaTrackGroup, listOf(track.trackIndex)),
                    )
                    .build()
            }
        }
    }

    fun updateVideoFilters(transform: (VideoFilterSettings) -> VideoFilterSettings) {
        _uiState.update { it.copy(videoFilters = transform(it.videoFilters)) }
    }

    fun resetVideoFilters() {
        _uiState.update { it.copy(videoFilters = VideoFilterSettings()) }
    }

    fun cycleAspectMode() {
        _uiState.update { state ->
            val next = when (state.aspectMode) {
                AspectResizeMode.FIT -> AspectResizeMode.ZOOM
                AspectResizeMode.ZOOM -> AspectResizeMode.FILL
                AspectResizeMode.FILL -> AspectResizeMode.RATIO_16_9
                AspectResizeMode.RATIO_16_9 -> AspectResizeMode.RATIO_4_3
                AspectResizeMode.RATIO_4_3 -> AspectResizeMode.FIT
            }
            state.copy(aspectMode = next)
        }
    }

    fun playVideoAsAudio() {
        _uiState.update {
            it.copy(
                isVideoSurfaceOpen = false,
                isFloatingPopupOpen = false,
                isAudioOnlyMode = true,
                isAudioSheetOpen = false,
            )
        }
    }

    fun openFloatingPopup() {
        if (_uiState.value.currentItem?.kind == MediaKind.VIDEO) {
            _uiState.update {
                it.copy(
                    isVideoSurfaceOpen = false,
                    isFloatingPopupOpen = true,
                    isAudioOnlyMode = false,
                    isAudioSheetOpen = false,
                )
            }
        }
    }

    fun closeFloatingPopup(pausePlayback: Boolean = true) {
        saveCurrentProgressNow()
        _uiState.update { it.copy(isFloatingPopupOpen = false) }
        if (pausePlayback) {
            withPlayer { it.pause() }
        }
    }

    fun openVideoSurface() {
        if (_uiState.value.currentItem?.kind == MediaKind.VIDEO) {
            _uiState.update {
                it.copy(
                    isVideoSurfaceOpen = true,
                    isFloatingPopupOpen = false,
                    isAudioOnlyMode = false,
                    isAudioSheetOpen = false,
                )
            }
        }
    }

    fun closeVideoSurface() {
        saveCurrentProgressNow()
        _uiState.update { it.copy(isVideoSurfaceOpen = false) }
        if (!_uiState.value.isAudioOnlyMode && !_uiState.value.isFloatingPopupOpen) {
            withPlayer { it.pause() }
        }
    }

    fun openAudioSheet() {
        if (_uiState.value.hasActiveMedia) {
            _uiState.update {
                it.copy(
                    isAudioSheetOpen = true,
                    isVideoSurfaceOpen = false,
                    isFloatingPopupOpen = false,
                )
            }
        }
    }

    fun closeAudioSheet() {
        _uiState.update { it.copy(isAudioSheetOpen = false) }
    }

    fun applyTagOverrideToCurrent(uri: String, title: String, artist: String) {
        _uiState.update { state ->
            val current = state.currentItem
            if (current != null && current.uri == uri) {
                state.copy(
                    currentItem = current.copy(
                        title = title.ifBlank { current.title },
                        artistOrFolder = artist.ifBlank { current.artistOrFolder },
                    ),
                )
            } else state
        }
    }

    fun openActiveNowPlaying() {
        val state = _uiState.value
        if (!state.hasActiveMedia) return
        if (state.currentItem?.kind == MediaKind.VIDEO && !state.isAudioOnlyMode) {
            openVideoSurface()
        } else {
            openAudioSheet()
        }
    }

    fun stopAndDismiss() {
        cancelActiveCrossfade(restoreVolume = true)
        gapDelayJob?.cancel()
        saveCurrentProgressNow()
        cancelSleepTimer()
        stopTicker()
        livePillNotificationManager.cancel()
        withPlayer { player ->
            player.stop()
            player.clearMediaItems()
        }
        _uiState.update {
            PlaybackUiState(
                subtitleSettings = it.subtitleSettings.copy(externalUri = null, externalLabel = null),
                crossfadeStatus = it.crossfadeStatus,
            )
        }
        rawExternalSubUri = null
        rawExternalSubLabel = null
    }

    fun attachExternalSubtitle(uri: Uri, displayName: String, delayOverrideMs: Long? = null) {
        val current = _uiState.value
        val item = current.currentItem ?: return
        rawExternalSubUri = uri
        rawExternalSubLabel = displayName
        val effectiveDelayMs = delayOverrideMs ?: current.subtitleSettings.delayMs
        val lowerName = displayName.lowercase()
        val mime = when {
            lowerName.endsWith(".vtt") -> MimeTypes.TEXT_VTT
            lowerName.endsWith(".ass") || lowerName.endsWith(".ssa") -> MimeTypes.TEXT_SSA
            else -> MimeTypes.APPLICATION_SUBRIP
        }

        _uiState.update {
            it.copy(
                subtitleSettings = it.subtitleSettings.copy(
                    externalUri = uri.toString(),
                    externalLabel = displayName,
                    enabled = true,
                ),
            )
        }

        subtitleSyncJob?.cancel()
        subtitleSyncJob = scope.launch {
            val resolvedUri = SubtitleSyncHelper.createShiftedSubtitleUri(
                context = context,
                sourceUri = uri,
                displayName = displayName,
                delayMs = effectiveDelayMs,
            )
            val subtitleConfig = MediaItem.SubtitleConfiguration.Builder(resolvedUri)
                .setMimeType(mime)
                .setLanguage("en")
                .setLabel(displayName.substringBeforeLast('.').ifBlank { "External Subtitle" })
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()

            val updatedMediaItem = item.toMedia3Item(subtitleConfig)
            val currentPos = activePlayer()?.currentPosition ?: _uiState.value.positionMs
            val wasPlaying = activePlayer()?.isPlaying ?: _uiState.value.isPlaying

            withPlayer { player ->
                val idx = player.currentMediaItemIndex.coerceAtLeast(0)
                if (idx < player.mediaItemCount) {
                    player.replaceMediaItem(idx, updatedMediaItem)
                } else {
                    player.setMediaItem(updatedMediaItem)
                }
                player.trackSelectionParameters = player.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .build()
                player.seekTo(idx, currentPos)
                player.prepare()
                player.playWhenReady = wasPlaying
            }
        }
    }

    fun selectSubtitleTrack(track: SubtitleTrackInfo?) {
        withPlayer { player ->
            val builder = player.trackSelectionParameters.buildUpon()
            if (track == null) {
                builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                _uiState.update { it.copy(subtitleSettings = it.subtitleSettings.copy(enabled = false)) }
            } else {
                val group = player.currentTracks.groups.getOrNull(track.groupIndex)
                if (group != null) {
                    builder
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                        .setOverrideForType(
                            TrackSelectionOverride(group.mediaTrackGroup, listOf(track.trackIndex)),
                        )
                    _uiState.update { it.copy(subtitleSettings = it.subtitleSettings.copy(enabled = true)) }
                }
            }
            player.trackSelectionParameters = builder.build()
        }
    }

    fun updateSubtitleFontSize(sizeSp: Float) {
        val clamped = sizeSp.coerceIn(12f, 34f)
        _uiState.update { it.copy(subtitleSettings = it.subtitleSettings.copy(fontSizeSp = clamped)) }
        scope.launch { repository.setSubtitleScale(clamped) }
    }

    fun updateSubtitleBgOpacity(opacity: Float) {
        val clamped = opacity.coerceIn(0f, 0.95f)
        _uiState.update { it.copy(subtitleSettings = it.subtitleSettings.copy(bgOpacity = clamped)) }
        scope.launch { repository.setSubtitleBgOpacity(clamped) }
    }

    fun updateSubtitleTextColorArgb(argb: Long) {
        _uiState.update { it.copy(subtitleSettings = it.subtitleSettings.copy(textColorArgb = argb)) }
        scope.launch { repository.setSubtitleTextColorArgb(argb) }
    }

    fun updateSubtitleDelayMs(delayMs: Long) {
        val clamped = delayMs.coerceIn(-10_000L, 10_000L)
        _uiState.update { it.copy(subtitleSettings = it.subtitleSettings.copy(delayMs = clamped)) }
        scope.launch { repository.setSubtitleDelayMs(clamped) }
        val extUri = rawExternalSubUri
        val extLabel = rawExternalSubLabel
        if (extUri != null && extLabel != null) {
            attachExternalSubtitle(extUri, extLabel, delayOverrideMs = clamped)
        }
    }

    fun startSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            cancelSleepTimer()
            return
        }
        val totalSec = minutes * 60
        _uiState.update { it.copy(sleepTimerRemainingSec = totalSec, sleepAtEndOfTrack = false) }
        sleepTimerJob = scope.launch {
            var remaining = totalSec
            while (remaining > 0) {
                delay(1000L)
                remaining--
                _uiState.update { it.copy(sleepTimerRemainingSec = remaining) }
            }
            activePlayer()?.pause()
            _uiState.update { it.copy(sleepTimerRemainingSec = 0) }
        }
    }

    fun setSleepAtEndOfTrack(enabled: Boolean) {
        sleepTimerJob?.cancel()
        _uiState.update { it.copy(sleepTimerRemainingSec = 0, sleepAtEndOfTrack = enabled) }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        _uiState.update { it.copy(sleepTimerRemainingSec = 0, sleepAtEndOfTrack = false) }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun startTicker() {
        if (positionTickerJob?.isActive == true) return
        positionTickerJob = scope.launch {
            while (true) {
                val player = activePlayer()
                if (player != null) {
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    val dur = player.duration.takeIf { d -> d > 0L } ?: _uiState.value.durationMs
                    val state = _uiState.value
                    // Enforce A-B repeat loop precisely
                    if (state.abStartMs != null && state.abEndMs != null && pos >= state.abEndMs) {
                        player.seekTo(state.abStartMs)
                    }
                    // Trigger dual-player equal-power crossfade or software fade fallback
                    maybeStartCrossfade(player, pos, dur, state)

                    _uiState.update { it.copy(positionMs = pos, durationMs = dur) }
                    if (dur > 0L && kotlin.math.abs(pos - lastSavedPosMs) > 5000L) {
                        lastSavedPosMs = pos
                        _uiState.value.currentItem?.let { item ->
                            launch { repository.saveProgress(item.uri, pos, dur) }
                        }
                    }
                    val now = System.currentTimeMillis()
                    if (now - lastNotifUpdateMs >= 1000L) {
                        syncLiveNotification(force = false)
                    }
                }
                delay(200L)
            }
        }
    }

    private fun stopTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = null
    }

    private fun maybeStartCrossfade(
        primary: Player,
        posMs: Long,
        durMs: Long,
        state: PlaybackUiState,
    ) {
        if (!activePrefs.crossfadeEnabled) return
        if (crossfadeJob?.isActive == true) return
        if (!primary.isPlaying || !primary.hasNextMediaItem()) return
        if (state.abStartMs != null && state.abEndMs != null) return
        val fadeMs = activePrefs.crossfadeDurationMs
        if (durMs <= fadeMs + 2000L) return
        // Crossfade only in audio playback or background audio mode (avoid flickering fullscreen video)
        if (state.isVideoSurfaceOpen && !state.isAudioOnlyMode) return
        val remainingMs = durMs - posMs
        val currentIdx = primary.currentMediaItemIndex
        if (remainingMs in 500L..fadeMs && crossfadeArmedForIndex != currentIdx) {
            crossfadeArmedForIndex = currentIdx
            val nextIdx = primary.nextMediaItemIndex
            val nextItem = state.queue.getOrNull(nextIdx)
            val secondary = crossfadePlayer
            if (secondary != null && nextItem != null && nextIdx != C.INDEX_UNSET) {
                startDualPlayerCrossfade(primary, secondary, nextIdx, nextItem, remainingMs)
            } else {
                startSoftwareFadeFallback(primary, remainingMs)
            }
        }
    }

    private fun startDualPlayerCrossfade(
        primary: Player,
        secondary: ExoPlayer,
        nextIndex: Int,
        nextItem: MediaItemData,
        fadeDurationMs: Long,
    ) {
        crossfadeJob?.cancel()
        _uiState.update { it.copy(isCrossfading = true, crossfadeStatus = "Dual-Player Fade (${activePrefs.crossfadeDurationSec}s)") }
        crossfadeJob = scope.launch {
            runCatching {
                secondary.stop()
                secondary.clearMediaItems()
                secondary.setMediaItem(nextItem.toMedia3Item())
                secondary.volume = 0f
                secondary.playbackParameters = PlaybackParameters(
                    _uiState.value.playbackSpeed,
                    _uiState.value.pitch,
                )
                secondary.prepare()
                secondary.playWhenReady = true

                val steps = 20
                val stepDelay = (fadeDurationMs / steps).coerceAtLeast(40L)
                for (step in 1..steps) {
                    if (!primary.isPlaying) break
                    val t = step.toFloat() / steps.toFloat()
                    // Equal-power cosine/sine curve for silky loudness continuity
                    val outVol = cos(t * PI / 2.0).toFloat().coerceIn(0f, 1f)
                    val inVol = sin(t * PI / 2.0).toFloat().coerceIn(0f, 1f)
                    primary.volume = outVol
                    secondary.volume = inVol
                    delay(stepDelay)
                }

                val handoffPos = secondary.currentPosition.coerceAtLeast(0L)
                if (nextIndex < primary.mediaItemCount) {
                    primary.seekTo(nextIndex, handoffPos)
                    primary.volume = 1f
                    primary.play()
                }
            }.onFailure {
                primary.volume = 1f
                _uiState.update { it.copy(crossfadeStatus = "Software Fade Fallback") }
            }
            runCatching {
                secondary.stop()
                secondary.clearMediaItems()
                secondary.volume = 0f
            }
            primary.volume = 1f
            _uiState.update { it.copy(isCrossfading = false) }
            updateCrossfadeStatusLabel()
        }
    }

    private fun startSoftwareFadeFallback(primary: Player, fadeDurationMs: Long) {
        crossfadeJob?.cancel()
        _uiState.update { it.copy(isCrossfading = true, crossfadeStatus = "Software Fade Fallback") }
        crossfadeJob = scope.launch {
            val steps = 12
            val stepDelay = (fadeDurationMs / steps).coerceAtLeast(40L)
            for (step in 1..steps) {
                val t = step.toFloat() / steps.toFloat()
                primary.volume = (1f - t * 0.85f).coerceIn(0.15f, 1f)
                delay(stepDelay)
            }
            primary.volume = 1f
            _uiState.update { it.copy(isCrossfading = false) }
            updateCrossfadeStatusLabel()
        }
    }

    private fun cancelActiveCrossfade(restoreVolume: Boolean) {
        crossfadeJob?.cancel()
        crossfadeJob = null
        runCatching {
            crossfadePlayer?.stop()
            crossfadePlayer?.clearMediaItems()
            crossfadePlayer?.volume = 0f
        }
        if (restoreVolume) {
            runCatching { activePlayer()?.volume = 1f }
        }
        _uiState.update { it.copy(isCrossfading = false) }
    }

    private fun updateCrossfadeStatusLabel() {
        val label = when {
            !activePrefs.crossfadeEnabled -> "Off"
            crossfadePlayer != null -> "Dual-Player Active (${activePrefs.crossfadeDurationSec}s)"
            else -> "Software Fade Fallback (${activePrefs.crossfadeDurationSec}s)"
        }
        _uiState.update { it.copy(crossfadeStatus = label) }
    }

    private fun syncLiveNotification(force: Boolean) {
        val state = _uiState.value
        val now = System.currentTimeMillis()
        if (!force && now - lastNotifUpdateMs < 950L) return
        lastNotifUpdateMs = now
        livePillNotificationManager.update(
            enabled = activePrefs.liveUpdateNotifEnabled && state.hasActiveMedia,
            item = state.currentItem,
            isPlaying = state.isPlaying,
            positionMs = state.positionMs,
            durationMs = state.durationMs,
            isAudioOnly = state.isAudioOnlyMode,
        )
    }

    private fun saveCurrentProgressNow() {
        val state = _uiState.value
        val item = state.currentItem ?: return
        val pos = activePlayer()?.currentPosition ?: state.positionMs
        val dur = activePlayer()?.duration?.takeIf { it > 0L } ?: state.durationMs
        if (dur > 0L) {
            scope.launch { repository.saveProgress(item.uri, pos, dur) }
        }
    }

    private fun MediaItemData.toMedia3Item(
        subtitleConfig: MediaItem.SubtitleConfiguration? = null,
    ): MediaItem {
        val extras = Bundle().apply {
            putString("kind", kind.name)
            putString("folder", folderName)
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artistOrFolder)
            .setArtworkUri(albumArtUri?.let(Uri::parse))
            .setExtras(extras)
            .build()

        return MediaItem.Builder()
            .setMediaId(uri)
            .setUri(Uri.parse(uri))
            .setMediaMetadata(metadata)
            .apply {
                if (subtitleConfig != null) {
                    setSubtitleConfigurations(listOf(subtitleConfig))
                }
            }
            .build()
    }
}
