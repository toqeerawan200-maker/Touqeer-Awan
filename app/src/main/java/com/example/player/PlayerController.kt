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
import com.example.data.model.AspectResizeMode
import com.example.data.model.MediaItemData
import com.example.data.model.MediaKind
import com.example.data.model.SubtitleSettings
import com.example.data.model.SubtitleTrackInfo
import com.example.data.repository.LibraryRepository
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
    val isVideoSurfaceOpen: Boolean = false,
    val isAudioSheetOpen: Boolean = false,
    val isAudioOnlyMode: Boolean = false,
    val videoWidth: Int = 16,
    val videoHeight: Int = 9,
    val aspectMode: AspectResizeMode = AspectResizeMode.FIT,
    val subtitleTracks: List<SubtitleTrackInfo> = emptyList(),
    val subtitleSettings: SubtitleSettings = SubtitleSettings(),
    val sleepTimerRemainingSec: Int = 0,
    val sleepAtEndOfTrack: Boolean = false,
    val errorMessage: String? = null,
) {
    val hasActiveMedia: Boolean get() = currentItem != null
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

@OptIn(UnstableApi::class)
class PlayerController(
    private val context: Context,
    private val repository: LibraryRepository,
    private val audioFxEngine: AudioFxEngine,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var localServicePlayer: Player? = null

    private val _playerInstance = MutableStateFlow<Player?>(null)
    val playerInstance: StateFlow<Player?> = _playerInstance.asStateFlow()

    private val _uiState = MutableStateFlow(PlaybackUiState())
    val uiState: StateFlow<PlaybackUiState> = _uiState.asStateFlow()

    private var positionTickerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var pendingAction: ((Player) -> Unit)? = null
    private var lastSavedPosMs: Long = -1L

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying, errorMessage = null) }
            if (isPlaying) startTicker() else stopTicker()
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
            }
            val idx = player.currentMediaItemIndex
            _uiState.update { state ->
                val item = state.queue.getOrNull(idx) ?: state.currentItem
                state.copy(
                    currentIndex = idx,
                    currentItem = item,
                    positionMs = 0L,
                    durationMs = player.duration.takeIf { d -> d > 0L } ?: item?.durationMs ?: 0L,
                )
            }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _uiState.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _uiState.update { it.copy(repeatMode = repeatMode) }
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            _uiState.update { it.copy(playbackSpeed = playbackParameters.speed) }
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
            tracks.groups.forEachIndexed { groupIdx, group ->
                if (group.type == C.TRACK_TYPE_TEXT) {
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
            }
            _uiState.update { it.copy(subtitleTracks = subtitleList) }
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

    internal fun bindLocalPlayer(player: Player) {
        localServicePlayer = player
        _playerInstance.value = player
    }

    internal fun unbindLocalPlayer() {
        saveCurrentProgressNow()
        localServicePlayer = null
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
        val clamped = speed.coerceIn(0.25f, 3.0f)
        _uiState.update { it.copy(playbackSpeed = clamped) }
        withPlayer { player -> player.setPlaybackSpeed(clamped) }
    }

    fun cycleAspectMode() {
        _uiState.update { state ->
            val next = when (state.aspectMode) {
                AspectResizeMode.FIT -> AspectResizeMode.ZOOM
                AspectResizeMode.ZOOM -> AspectResizeMode.FILL
                AspectResizeMode.FILL -> AspectResizeMode.FIT
            }
            state.copy(aspectMode = next)
        }
    }

    fun playVideoAsAudio() {
        _uiState.update {
            it.copy(
                isVideoSurfaceOpen = false,
                isAudioOnlyMode = true,
                isAudioSheetOpen = false,
            )
        }
    }

    fun openVideoSurface() {
        if (_uiState.value.currentItem?.kind == MediaKind.VIDEO) {
            _uiState.update {
                it.copy(isVideoSurfaceOpen = true, isAudioOnlyMode = false, isAudioSheetOpen = false)
            }
        }
    }

    fun closeVideoSurface() {
        saveCurrentProgressNow()
        _uiState.update { it.copy(isVideoSurfaceOpen = false) }
        if (!_uiState.value.isAudioOnlyMode) {
            withPlayer { it.pause() }
        }
    }

    fun openAudioSheet() {
        if (_uiState.value.hasActiveMedia) {
            _uiState.update { it.copy(isAudioSheetOpen = true, isVideoSurfaceOpen = false) }
        }
    }

    fun closeAudioSheet() {
        _uiState.update { it.copy(isAudioSheetOpen = false) }
    }

    fun stopAndDismiss() {
        saveCurrentProgressNow()
        cancelSleepTimer()
        stopTicker()
        withPlayer { player ->
            player.stop()
            player.clearMediaItems()
        }
        _uiState.update {
            PlaybackUiState(subtitleSettings = it.subtitleSettings.copy(externalUri = null, externalLabel = null))
        }
    }

    fun attachExternalSubtitle(uri: Uri, displayName: String) {
        val current = _uiState.value
        val item = current.currentItem ?: return
        val mime = if (displayName.lowercase().endsWith(".vtt")) {
            MimeTypes.TEXT_VTT
        } else {
            MimeTypes.APPLICATION_SUBRIP
        }
        val subtitleConfig = MediaItem.SubtitleConfiguration.Builder(uri)
            .setMimeType(mime)
            .setLanguage("en")
            .setLabel(displayName.substringBeforeLast('.').ifBlank { "External Subtitle" })
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()

        val updatedMediaItem = item.toMedia3Item(subtitleConfig)
        val currentPos = activePlayer()?.currentPosition ?: current.positionMs
        val wasPlaying = activePlayer()?.isPlaying ?: current.isPlaying

        _uiState.update {
            it.copy(
                subtitleSettings = it.subtitleSettings.copy(
                    externalUri = uri.toString(),
                    externalLabel = displayName,
                    enabled = true,
                ),
            )
        }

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
                    _uiState.update { it.copy(positionMs = pos, durationMs = dur) }
                    if (dur > 0L && kotlin.math.abs(pos - lastSavedPosMs) > 5000L) {
                        lastSavedPosMs = pos
                        _uiState.value.currentItem?.let { item ->
                            launch { repository.saveProgress(item.uri, pos, dur) }
                        }
                    }
                }
                delay(350L)
            }
        }
    }

    private fun stopTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = null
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
