package com.example.player

import android.app.ForegroundServiceStartNotAllowedException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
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
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.VeloPlayApp
import com.example.data.model.AspectResizeMode
import com.example.data.model.AudioTrackInfo
import com.example.data.model.DecoderMode
import com.example.data.model.MediaItemData
import com.example.data.model.MediaKind
import com.example.data.model.PlaybackPreferences
import com.example.data.model.SubtitleSettings
import com.example.data.model.SubtitleTrackInfo
import com.example.data.model.VideoFilterSettings
import com.example.data.repository.LibraryRepository
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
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
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Immutable
data class PlaybackPositionState(
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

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
    val isCurrentVideoHdr: Boolean = false,
    val hdrFormatLabel: String? = null,
    val activeVideoCodec: String? = null,
    val activeAudioCodec: String? = null,
    val activeBitrateKbps: Int = 0,
    val audioDisabledForCompat: Boolean = false,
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
    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        if (throwable is CancellationException) return@CoroutineExceptionHandler
        Log.e(TAG, "Unhandled playback coroutine exception", throwable)
        DiagnosticsHelper.recordPlaybackError("${throwable.javaClass.simpleName}: ${throwable.localizedMessage ?: "unknown"}")
        _uiState.update {
            it.copy(
                isPlaying = false,
                isBuffering = false,
                isVideoSurfaceOpen = false,
                isAudioSheetOpen = false,
                errorMessage = "Playback could not continue. Please try again.",
            )
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + exceptionHandler)

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var localServicePlayer: Player? = null
    private var crossfadePlayer: ExoPlayer? = null

    private val _playerInstance = MutableStateFlow<Player?>(null)
    val playerInstance: StateFlow<Player?> = _playerInstance.asStateFlow()

    var onDecoderModeRequested: ((DecoderMode) -> Unit)? = null
    var onPlaybackItemStarted: ((MediaItemData) -> Unit)? = null
    var onLookupSavedSpeed: (suspend (String) -> Float?)? = null

    private val _uiState = MutableStateFlow(PlaybackUiState())
    val uiState: StateFlow<PlaybackUiState> = _uiState.asStateFlow()

    // Lightweight position flow so list screens never recompose on playback ticks
    private val _positionState = MutableStateFlow(PlaybackPositionState())
    val positionState: StateFlow<PlaybackPositionState> = _positionState.asStateFlow()

    val visualizerFrames: StateFlow<VisualizerFrame> = audioFxEngine.visualizerFrames

    private var positionTickerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var crossfadeJob: Job? = null
    private var gapDelayJob: Job? = null
    private var activePlayJob: Job? = null
    private var extendWindowJob: Job? = null
    private var pendingAction: ((Player) -> Unit)? = null
    private var lastSavedPosMs: Long = -1L
    private var lastNotifUpdateMs: Long = 0L
    private var lastUiPosPushMs: Long = 0L
    private var activePrefs: PlaybackPreferences = PlaybackPreferences()
    private var crossfadeArmedForIndex: Int = -1
    private var isPerformingGapPause: Boolean = false
    private var rawExternalSubUri: Uri? = null
    private var rawExternalSubLabel: String? = null
    private var subtitleSyncJob: Job? = null
    private var swFallbackTriedForUri: String? = null
    private var audioDisableTriedForUri: String? = null

    // Full source list + sliding window bounds (max 100 items sent to ExoPlayer / Binder IPC)
    private var fullLibraryQueue: List<MediaItemData> = emptyList()
    private var windowStartIdx: Int = 0
    private var windowEndIdxExclusive: Int = 0
    private var consecutiveErrorCount: Int = 0
    private var continuousPlaybackStartElapsedMs: Long = 0L
    private var healthyPlaybackMarkedForSession: Boolean = false

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                consecutiveErrorCount = 0
                if (continuousPlaybackStartElapsedMs == 0L) {
                    continuousPlaybackStartElapsedMs = SystemClock.elapsedRealtime()
                }
            } else {
                continuousPlaybackStartElapsedMs = 0L
            }
            _uiState.update { it.copy(isPlaying = isPlaying, errorMessage = if (isPlaying) null else it.errorMessage) }
            if (isPlaying) startTicker() else stopTicker()
            syncLiveNotification(force = true)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            try {
                val player = activePlayer() ?: return
                if (playbackState == Player.STATE_READY) {
                    consecutiveErrorCount = 0
                }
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
            } catch (t: Throwable) {
                Log.w(TAG, "onPlaybackStateChanged error", t)
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            try {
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
                        try {
                            delay(650L)
                            isPerformingGapPause = false
                            activePlayer()?.play()
                        } catch (ce: CancellationException) {
                            isPerformingGapPause = false
                            throw ce
                        } catch (t: Throwable) {
                            isPerformingGapPause = false
                            Log.w(TAG, "Gap delay resume failed", t)
                        }
                    }
                }
                if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                    cancelActiveCrossfade(restoreVolume = true)
                }
                crossfadeArmedForIndex = -1
                continuousPlaybackStartElapsedMs = 0L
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
                maybeExtendWindow(idx)
                syncLiveNotification(force = true)
            } catch (t: Throwable) {
                Log.w(TAG, "onMediaItemTransition error", t)
            }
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
            try {
                val subtitleList = mutableListOf<SubtitleTrackInfo>()
                val audioList = mutableListOf<AudioTrackInfo>()
                var isHdr = false
                var hdrLabel: String? = null
                var videoCodec: String? = null
                var audioCodec: String? = null
                var totalBitrateBps = 0

                tracks.groups.forEachIndexed { groupIdx, group ->
                    when (group.type) {
                        C.TRACK_TYPE_VIDEO -> {
                            for (trackIdx in 0 until group.length) {
                                val format = group.getTrackFormat(trackIdx)
                                if (group.isTrackSelected(trackIdx) || videoCodec == null) {
                                    videoCodec = format.sampleMimeType
                                        ?.substringAfter("/")
                                        ?.uppercase()
                                        ?: format.codecs
                                    if (format.bitrate > 0) totalBitrateBps += format.bitrate
                                    val colorInfo = format.colorInfo
                                    val isDv = format.sampleMimeType?.contains("dolby-vision", true) == true ||
                                        format.codecs?.startsWith("dvhe", true) == true ||
                                        format.codecs?.startsWith("dvh1", true) == true
                                    val transfer = colorInfo?.colorTransfer ?: androidx.media3.common.Format.NO_VALUE
                                    when {
                                        isDv -> {
                                            isHdr = true
                                            hdrLabel = "Dolby Vision"
                                        }
                                        transfer == C.COLOR_TRANSFER_ST2084 -> {
                                            isHdr = true
                                            hdrLabel = "HDR10"
                                        }
                                        transfer == C.COLOR_TRANSFER_HLG -> {
                                            isHdr = true
                                            hdrLabel = "HLG"
                                        }
                                        colorInfo != null && androidx.media3.common.ColorInfo.isTransferHdr(colorInfo) -> {
                                            isHdr = true
                                            hdrLabel = "HDR"
                                        }
                                    }
                                }
                            }
                        }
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
                                if (group.isTrackSelected(trackIdx) || audioCodec == null) {
                                    audioCodec = format.sampleMimeType
                                        ?.substringAfter("/")
                                        ?.uppercase()
                                        ?: format.codecs
                                    if (format.bitrate > 0) totalBitrateBps += format.bitrate
                                }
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
                _uiState.update {
                    it.copy(
                        subtitleTracks = subtitleList,
                        audioTracks = audioList,
                        isCurrentVideoHdr = isHdr,
                        hdrFormatLabel = hdrLabel,
                        activeVideoCodec = videoCodec ?: it.activeVideoCodec,
                        activeAudioCodec = audioCodec ?: it.activeAudioCodec,
                        activeBitrateKbps = if (totalBitrateBps > 0) totalBitrateBps / 1000 else it.activeBitrateKbps,
                    )
                }
            } catch (t: Throwable) {
                Log.w(TAG, "onTracksChanged error", t)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            try {
                val currentUri = _uiState.value.currentItem?.uri
                val exactDetail = "${error.errorCodeName}: ${error.localizedMessage ?: error.message ?: "unknown"} (cause=${error.cause?.javaClass?.simpleName}: ${error.cause?.message})"
                DiagnosticsHelper.recordPlaybackError("${_uiState.value.currentItem?.title ?: "Media"} → $exactDetail")

                val isPermissionError = hasCauseOfType<SecurityException>(error)
                val isDecoderError = error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ||
                    error.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED
                val isAudioInitError = error.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED ||
                    (error.message?.contains("audio", ignoreCase = true) == true && isDecoderError)

                val player = activePlayer()

                // 1) Auto-retry once with Software Decoder on codec errors
                if (isDecoderError && !isPermissionError && currentUri != null &&
                    swFallbackTriedForUri != currentUri && activePrefs.decoderMode != DecoderMode.SOFTWARE
                ) {
                    swFallbackTriedForUri = currentUri
                    onDecoderModeRequested?.invoke(DecoderMode.SOFTWARE)
                    _uiState.update {
                        it.copy(
                            isBuffering = true,
                            errorMessage = "Codec error — retrying with Software Decoder (SW)…",
                        )
                    }
                    runCatching {
                        val pos = player?.currentPosition?.coerceAtLeast(0L) ?: 0L
                        player?.prepare()
                        if (pos > 0L) player?.seekTo(pos)
                        player?.playWhenReady = true
                    }
                    return
                }

                // 2) Auto-retry silently (video only) if audio codec (DTS/AC3/TrueHD) is unsupported
                if (isAudioInitError && !isPermissionError && currentUri != null &&
                    audioDisableTriedForUri != currentUri &&
                    _uiState.value.currentItem?.kind == MediaKind.VIDEO && player != null
                ) {
                    audioDisableTriedForUri = currentUri
                    _uiState.update {
                        it.copy(
                            isBuffering = true,
                            audioDisabledForCompat = true,
                            errorMessage = "Unsupported audio codec — playing video without audio.",
                        )
                    }
                    runCatching {
                        player.trackSelectionParameters = player.trackSelectionParameters
                            .buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                            .build()
                        player.prepare()
                        player.playWhenReady = true
                    }
                    return
                }

                val friendlyMessage = when {
                    isPermissionError -> "Permission denied for this file. Please re-grant media access."
                    error.errorCode == PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ->
                        "File not found or was moved."
                    error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
                        error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ->
                        "Corrupt or unsupported file format."
                    isDecoderError ->
                        "Codec error playing this file. Check Diagnostics for details."
                    else -> error.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Unable to play this media file."
                }
                Log.e(TAG, "Player error ($exactDetail)", error)

                consecutiveErrorCount++
                val maxSkips = minOf(MAX_CONSECUTIVE_ERRORS, _uiState.value.queue.size.coerceAtLeast(1))
                val canSkip = player != null &&
                    !isPermissionError &&
                    player.hasNextMediaItem() &&
                    consecutiveErrorCount < maxSkips

                if (canSkip && player != null) {
                    _uiState.update {
                        it.copy(
                            isBuffering = false,
                            errorMessage = "$friendlyMessage Skipping to next…",
                        )
                    }
                    runCatching {
                        player.seekToNextMediaItem()
                        player.prepare()
                        player.playWhenReady = true
                    }
                } else {
                    runCatching { player?.stop() }
                    continuousPlaybackStartElapsedMs = 0L
                    _uiState.update {
                        it.copy(
                            isPlaying = false,
                            isBuffering = false,
                            errorMessage = friendlyMessage,
                        )
                    }
                    syncLiveNotification(force = true)
                }
            } catch (t: Throwable) {
                Log.e(TAG, "onPlayerError handler failed", t)
                _uiState.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        errorMessage = "Unable to play this media file.",
                    )
                }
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
                runCatching { audioFxEngine.applyState(eqState) }
            }
        }
        scope.launch {
            repository.skipSilence.collect { enabled ->
                _uiState.update { it.copy(skipSilence = enabled) }
                runCatching { (localServicePlayer as? ExoPlayer)?.skipSilenceEnabled = enabled }
            }
        }
        scope.launch {
            repository.defaultPitch.collect { pitch ->
                val safePitch = if (pitch.isFinite()) pitch.coerceIn(0.5f, 2.0f) else 1.0f
                _uiState.update { it.copy(pitch = safePitch) }
                runCatching {
                    activePlayer()?.let { p ->
                        val safeSpeed = p.playbackParameters.speed.takeIf { it.isFinite() }?.coerceIn(0.25f, 4.0f) ?: 1.0f
                        p.playbackParameters = PlaybackParameters(safeSpeed, safePitch)
                    }
                }
            }
        }
        scope.launch {
            repository.playbackPreferences.collect { prefs ->
                activePrefs = prefs
                runCatching {
                    (localServicePlayer as? ExoPlayer)?.let { exo ->
                        audioFocusManager.applyToPlayer(exo, prefs.playWithOtherApps)
                    }
                }
                if (!prefs.crossfadeEnabled) {
                    cancelActiveCrossfade(restoreVolume = true)
                }
                if (!prefs.liveUpdateNotifEnabled) {
                    livePillNotificationManager.cancel()
                } else {
                    syncLiveNotification(force = true)
                }
                runCatching { onDecoderModeRequested?.invoke(prefs.decoderMode) }
                updateCrossfadeStatusLabel()
            }
        }
    }

    fun connect() {
        try {
            if (controllerFuture != null) return
            ensureServiceStartedSafely()
            val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
            val future = MediaController.Builder(context, sessionToken).buildAsync()
            controllerFuture = future
            future.addListener(
                {
                    try {
                        val controller = future.get()
                        mediaController = controller
                        controller.removeListener(playerListener)
                        controller.addListener(playerListener)
                        _playerInstance.value = localServicePlayer ?: controller
                        syncFromPlayer(controller)
                        val action = pendingAction
                        pendingAction = null
                        if (action != null) {
                            runCatching { action(controller) }
                                .onFailure { err ->
                                    Log.e(TAG, "Pending player action failed", err)
                                    DiagnosticsHelper.recordPlaybackError("${err.javaClass.simpleName}: ${err.localizedMessage ?: "unknown"}")
                                    _uiState.update {
                                        it.copy(
                                            isPlaying = false,
                                            isBuffering = false,
                                            errorMessage = "Unable to start playback. Please tap again.",
                                        )
                                    }
                                }
                        }
                    } catch (t: Throwable) {
                        Log.e(TAG, "MediaController connection failed", t)
                        controllerFuture = null
                        val local = localServicePlayer
                        if (local != null) {
                            pendingAction?.let { action ->
                                pendingAction = null
                                runCatching { action(local) }
                            }
                        } else {
                            _uiState.update {
                                it.copy(
                                    isPlaying = false,
                                    isBuffering = false,
                                    errorMessage = "Audio/video service unavailable. Please tap again.",
                                )
                            }
                        }
                    }
                },
                ContextCompat.getMainExecutor(context),
            )
        } catch (t: Throwable) {
            Log.e(TAG, "connect() failed", t)
            controllerFuture = null
        }
    }

    private fun ensureServiceStartedSafely() {
        val intent = Intent(context, PlaybackService::class.java)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (!VeloPlayApp.isInForeground) {
                    Log.w(TAG, "Skipping foreground service start while app is backgrounded")
                    return
                }
                context.startForegroundService(intent)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startService(intent)
            } else {
                context.startService(intent)
            }
        } catch (ise: IllegalStateException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && ise is ForegroundServiceStartNotAllowedException) {
                Log.w(TAG, "ForegroundServiceStartNotAllowedException caught safely", ise)
            } else {
                Log.w(TAG, "Service start deferred (IllegalStateException)", ise)
            }
        } catch (se: SecurityException) {
            Log.w(TAG, "Service start blocked by SecurityException", se)
        } catch (t: Throwable) {
            Log.w(TAG, "Service start failed safely", t)
        }
    }

    internal fun bindLocalPlayer(player: Player, secondaryCrossfadePlayer: ExoPlayer? = null) {
        try {
            localServicePlayer = player
            crossfadePlayer = secondaryCrossfadePlayer
            _playerInstance.value = player
            (player as? ExoPlayer)?.let { exo ->
                runCatching { audioFocusManager.applyToPlayer(exo, activePrefs.playWithOtherApps) }
            }
            runCatching { onDecoderModeRequested?.invoke(activePrefs.decoderMode) }
            updateCrossfadeStatusLabel()
        } catch (t: Throwable) {
            Log.w(TAG, "bindLocalPlayer failed", t)
        }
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
            try {
                action(player)
            } catch (t: Throwable) {
                Log.e(TAG, "Player action failed", t)
                DiagnosticsHelper.recordPlaybackError("${t.javaClass.simpleName}: ${t.localizedMessage ?: "unknown"}")
                _uiState.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        errorMessage = if (hasCauseOfType<SecurityException>(t)) {
                            "Permission denied for this media file."
                        } else {
                            "Unable to complete playback action."
                        },
                    )
                }
            }
        } else {
            // Drop any stale pending action on a newer tap/request
            pendingAction = action
            connect()
        }
    }

    private fun syncFromPlayer(player: Player) {
        runCatching {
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
    }

    fun playQueue(
        items: List<MediaItemData>,
        startIndex: Int = 0,
        openVideoFullscreen: Boolean = items.getOrNull(startIndex)?.kind == MediaKind.VIDEO,
        openAudioSheet: Boolean = false,
    ) {
        try {
            if (items.isEmpty()) return
            val clampedRawIdx = startIndex.coerceIn(0, items.lastIndex)
            val targetPreview = items[clampedRawIdx]

            saveCurrentProgressNow()
            activePlayJob?.cancel()
            extendWindowJob?.cancel()
            consecutiveErrorCount = 0

            // Immediately reflect the tapped item in UI without blocking Main thread
            _uiState.update {
                it.copy(
                    currentItem = targetPreview,
                    durationMs = targetPreview.durationMs,
                    positionMs = 0L,
                    isVideoSurfaceOpen = openVideoFullscreen,
                    isFloatingPopupOpen = false,
                    isAudioSheetOpen = openAudioSheet,
                    isAudioOnlyMode = !openVideoFullscreen && targetPreview.kind == MediaKind.VIDEO,
                    subtitleTracks = emptyList(),
                    subtitleSettings = it.subtitleSettings.copy(externalUri = null, externalLabel = null),
                    errorMessage = null,
                    isBuffering = true,
                )
            }

            activePlayJob = scope.launch {
                try {
                    // Filter, slice 100-item window, and parse Media3 URIs entirely on Dispatchers.Default
                    val prepared = withContext(Dispatchers.Default) {
                        val validItems = ArrayList<MediaItemData>(items.size)
                        var adjustedStart = 0
                        for (i in items.indices) {
                            val candidate = items[i]
                            if (!isValidItem(candidate)) continue
                            if (i == clampedRawIdx) adjustedStart = validItems.size
                            validItems.add(candidate)
                        }
                        if (validItems.isEmpty()) return@withContext null

                        val safeIdx = adjustedStart.coerceIn(0, validItems.lastIndex)
                        val winStart = (safeIdx - WINDOW_RADIUS).coerceAtLeast(0)
                        val winEnd = (winStart + MAX_WINDOW_SIZE).coerceAtMost(validItems.size)
                        val windowStartAdjusted = (winEnd - MAX_WINDOW_SIZE).coerceAtLeast(0)
                        val windowItems = validItems.subList(windowStartAdjusted, winEnd).toList()
                        val windowStartIndex = (safeIdx - windowStartAdjusted).coerceIn(0, windowItems.lastIndex)

                        val mappedItems = ArrayList<MediaItem>(windowItems.size)
                        val cleanWindow = ArrayList<MediaItemData>(windowItems.size)
                        var mappedStart = 0
                        for (i in windowItems.indices) {
                            val data = windowItems[i]
                            val m3 = data.toMedia3ItemOrNull() ?: continue
                            if (i == windowStartIndex) mappedStart = mappedItems.size
                            mappedItems.add(m3)
                            cleanWindow.add(data)
                        }
                        if (mappedItems.isEmpty()) return@withContext null

                        val targetItem = cleanWindow.getOrNull(mappedStart) ?: validItems[safeIdx]
                        PreparedQueue(
                            validItems = validItems,
                            windowStartAdjusted = windowStartAdjusted,
                            windowEndExclusive = winEnd,
                            cleanWindow = cleanWindow,
                            mediaItems = mappedItems,
                            startIdx = mappedStart.coerceIn(0, mappedItems.lastIndex),
                            targetItem = targetItem,
                        )
                    }

                    if (prepared == null) {
                        _uiState.update {
                            it.copy(
                                isPlaying = false,
                                isBuffering = false,
                                isVideoSurfaceOpen = false,
                                isAudioSheetOpen = false,
                                errorMessage = "Unable to open this media file.",
                            )
                        }
                        return@launch
                    }

                    // All DataStore / Room reads execute strictly on Dispatchers.IO
                    val ioParams = withContext(Dispatchers.IO) {
                        val resumeEnabled = runCatching { repository.resumeEnabled.first() }.getOrDefault(true)
                        val savedPos = if (resumeEnabled && prepared.targetItem.kind == MediaKind.VIDEO) {
                            runCatching { repository.getSavedPosition(prepared.targetItem.uri) }.getOrDefault(0L)
                        } else 0L
                        val rememberedSpeed = runCatching { onLookupSavedSpeed?.invoke(prepared.targetItem.uri) }.getOrNull()
                        val defaultSpeed = rememberedSpeed
                            ?: runCatching { repository.defaultSpeed.first() }.getOrDefault(1.0f)
                        val safeSpeed = defaultSpeed.takeIf { it.isFinite() }?.coerceIn(0.25f, 4.0f) ?: 1.0f
                        savedPos to safeSpeed
                    }

                    fullLibraryQueue = prepared.validItems
                    windowStartIdx = prepared.windowStartAdjusted
                    windowEndIdxExclusive = prepared.windowEndExclusive

                    _uiState.update {
                        it.copy(
                            queue = prepared.cleanWindow,
                            currentIndex = prepared.startIdx,
                            currentItem = prepared.targetItem,
                            durationMs = prepared.targetItem.durationMs,
                            positionMs = ioParams.first,
                        )
                    }

                    runCatching { onPlaybackItemStarted?.invoke(prepared.targetItem) }

                    withPlayer { player ->
                        player.setMediaItems(prepared.mediaItems, prepared.startIdx, ioParams.first.coerceAtLeast(0L))
                        player.setPlaybackSpeed(ioParams.second)
                        player.prepare()
                        player.playWhenReady = true
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    Log.e(TAG, "playQueue failed", t)
                    DiagnosticsHelper.recordPlaybackError("${t.javaClass.simpleName}: ${t.localizedMessage ?: "unknown"}")
                    _uiState.update {
                        it.copy(
                            isPlaying = false,
                            isBuffering = false,
                            isVideoSurfaceOpen = false,
                            isAudioSheetOpen = false,
                            errorMessage = if (hasCauseOfType<SecurityException>(t)) {
                                "Permission denied for this media file."
                            } else {
                                "Unable to start playback."
                            },
                        )
                    }
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "playQueue outer guard caught error", t)
            DiagnosticsHelper.recordPlaybackError("${t.javaClass.simpleName}: ${t.localizedMessage ?: "unknown"}")
            _uiState.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = "Unable to open media.",
                )
            }
        }
    }

    private data class PreparedQueue(
        val validItems: List<MediaItemData>,
        val windowStartAdjusted: Int,
        val windowEndExclusive: Int,
        val cleanWindow: List<MediaItemData>,
        val mediaItems: List<MediaItem>,
        val startIdx: Int,
        val targetItem: MediaItemData,
    )

    private fun maybeExtendWindow(currentIndexInWindow: Int) {
        try {
            val currentWindowSize = _uiState.value.queue.size
            if (currentWindowSize == 0) return
            if (windowEndIdxExclusive >= fullLibraryQueue.size) return
            if (currentWindowSize - 1 - currentIndexInWindow > WINDOW_EXTEND_THRESHOLD) return
            if (extendWindowJob?.isActive == true) return

            val sliceStart = windowEndIdxExclusive
            val sliceEnd = (sliceStart + WINDOW_EXTEND_CHUNK).coerceAtMost(fullLibraryQueue.size)
            val chunk = fullLibraryQueue.subList(sliceStart, sliceEnd).toList()

            extendWindowJob = scope.launch {
                try {
                    val mapped = withContext(Dispatchers.Default) {
                        val validChunk = ArrayList<MediaItemData>(chunk.size)
                        val m3Chunk = ArrayList<MediaItem>(chunk.size)
                        for (item in chunk) {
                            val m3 = item.toMedia3ItemOrNull() ?: continue
                            validChunk.add(item)
                            m3Chunk.add(m3)
                        }
                        validChunk to m3Chunk
                    }
                    windowEndIdxExclusive = sliceEnd
                    if (mapped.first.isNotEmpty()) {
                        _uiState.update { state ->
                            state.copy(queue = state.queue + mapped.first)
                        }
                        withPlayer { player ->
                            player.addMediaItems(mapped.second)
                        }
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    Log.w(TAG, "Lazy queue extend failed", t)
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "maybeExtendWindow guard caught error", t)
        }
    }

    fun playSingle(item: MediaItemData, asAudio: Boolean = false) {
        try {
            if (!isValidItem(item)) {
                _uiState.update { it.copy(errorMessage = "Invalid media URI.") }
                return
            }
            playQueue(
                items = listOf(item),
                startIndex = 0,
                openVideoFullscreen = item.kind == MediaKind.VIDEO && !asAudio,
                openAudioSheet = item.kind == MediaKind.AUDIO || asAudio,
            )
        } catch (t: Throwable) {
            Log.e(TAG, "playSingle failed", t)
            DiagnosticsHelper.recordPlaybackError("${t.javaClass.simpleName}: ${t.localizedMessage ?: "unknown"}")
            _uiState.update { it.copy(errorMessage = "Unable to play this item.") }
        }
    }

    fun addToQueue(item: MediaItemData) {
        try {
            if (!isValidItem(item)) return
            val current = _uiState.value
            if (current.queue.isEmpty()) {
                playSingle(item)
                return
            }
            val media3Item = item.toMedia3ItemOrNull() ?: return
            fullLibraryQueue = fullLibraryQueue + item
            if (windowEndIdxExclusive >= fullLibraryQueue.size - 1) {
                windowEndIdxExclusive = fullLibraryQueue.size
            }
            val updated = current.queue + item
            _uiState.update { it.copy(queue = updated) }
            withPlayer { player ->
                player.addMediaItem(media3Item)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "addToQueue failed", t)
        }
    }

    fun playNextInQueue(item: MediaItemData) {
        try {
            if (!isValidItem(item)) return
            val current = _uiState.value
            if (current.queue.isEmpty()) {
                playSingle(item)
                return
            }
            val media3Item = item.toMedia3ItemOrNull() ?: return
            val insertIndex = (current.currentIndex + 1).coerceIn(0, current.queue.size)
            val fullInsert = (windowStartIdx + insertIndex).coerceIn(0, fullLibraryQueue.size)
            fullLibraryQueue = fullLibraryQueue.toMutableList().apply { add(fullInsert, item) }
            windowEndIdxExclusive = (windowEndIdxExclusive + 1).coerceAtMost(fullLibraryQueue.size)
            val updated = current.queue.toMutableList().apply { add(insertIndex, item) }
            _uiState.update { it.copy(queue = updated) }
            withPlayer { player ->
                val targetIdx = insertIndex.coerceIn(0, player.mediaItemCount)
                player.addMediaItem(targetIdx, media3Item)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "playNextInQueue failed", t)
        }
    }

    fun removeFromQueue(index: Int) {
        try {
            val current = _uiState.value
            if (index !in current.queue.indices) return
            val updated = current.queue.toMutableList().apply { removeAt(index) }
            val fullRemove = windowStartIdx + index
            if (fullRemove in fullLibraryQueue.indices) {
                fullLibraryQueue = fullLibraryQueue.toMutableList().apply { removeAt(fullRemove) }
                windowEndIdxExclusive = (windowEndIdxExclusive - 1).coerceAtLeast(windowStartIdx)
            }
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
        } catch (t: Throwable) {
            Log.w(TAG, "removeFromQueue failed", t)
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        try {
            val current = _uiState.value
            if (fromIndex !in current.queue.indices || toIndex !in current.queue.indices || fromIndex == toIndex) return
            val updated = current.queue.toMutableList()
            val moved = updated.removeAt(fromIndex)
            updated.add(toIndex, moved)
            val newIndex = when {
                current.currentIndex == fromIndex -> toIndex
                fromIndex < current.currentIndex && toIndex >= current.currentIndex -> current.currentIndex - 1
                fromIndex > current.currentIndex && toIndex <= current.currentIndex -> current.currentIndex + 1
                else -> current.currentIndex
            }
            _uiState.update { it.copy(queue = updated, currentIndex = newIndex) }
            withPlayer { player ->
                if (fromIndex < player.mediaItemCount && toIndex < player.mediaItemCount) {
                    player.moveMediaItem(fromIndex, toIndex)
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "moveQueueItem failed", t)
        }
    }

    fun stepFrame(forward: Boolean) {
        try {
            val player = activePlayer() ?: return
            player.pause()
            val delta = if (forward) 33L else -33L
            val dur = player.duration.takeIf { it > 0L } ?: _positionState.value.durationMs
            val target = (player.currentPosition + delta).coerceIn(0L, dur.coerceAtLeast(0L))
            player.seekTo(target)
            _positionState.value = PlaybackPositionState(target, dur)
            _uiState.update { it.copy(positionMs = target, isPlaying = false) }
        } catch (t: Throwable) {
            Log.w(TAG, "stepFrame failed", t)
        }
    }

    fun jumpToQueueIndex(index: Int) {
        try {
            val current = _uiState.value
            val item = current.queue.getOrNull(index) ?: return
            consecutiveErrorCount = 0
            _uiState.update {
                it.copy(currentIndex = index, currentItem = item, durationMs = item.durationMs, positionMs = 0L)
            }
            withPlayer { player ->
                if (index < player.mediaItemCount) {
                    player.seekToDefaultPosition(index)
                    player.play()
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "jumpToQueueIndex failed", t)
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
        val current = runCatching { activePlayer()?.currentPosition }.getOrNull() ?: _uiState.value.positionMs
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
        runCatching { (localServicePlayer as? ExoPlayer)?.skipSilenceEnabled = enabled }
        scope.launch { repository.setSkipSilence(enabled) }
    }

    fun toggleMute() {
        val next = !_uiState.value.isMuted
        _uiState.update { it.copy(isMuted = next) }
        runCatching { audioFxEngine.setMuted(next) }
    }

    fun setAbLoopPoint() {
        val state = _uiState.value
        val pos = runCatching { activePlayer()?.currentPosition }.getOrNull() ?: state.positionMs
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
        try {
            activePlayJob?.cancel()
            extendWindowJob?.cancel()
            cancelActiveCrossfade(restoreVolume = true)
            gapDelayJob?.cancel()
            saveCurrentProgressNow()
            cancelSleepTimer()
            stopTicker()
            livePillNotificationManager.cancel()
            fullLibraryQueue = emptyList()
            windowStartIdx = 0
            windowEndIdxExclusive = 0
            consecutiveErrorCount = 0
            continuousPlaybackStartElapsedMs = 0L
            healthyPlaybackMarkedForSession = false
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
        } catch (t: Throwable) {
            Log.w(TAG, "stopAndDismiss failed", t)
        }
    }

    fun attachExternalSubtitle(uri: Uri, displayName: String, delayOverrideMs: Long? = null) {
        try {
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
                try {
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

                    val updatedMediaItem = item.toMedia3ItemOrNull(subtitleConfig) ?: return@launch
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
                        player.seekTo(idx, currentPos.coerceAtLeast(0L))
                        player.prepare()
                        player.playWhenReady = wasPlaying
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    Log.w(TAG, "attachExternalSubtitle failed", t)
                    _uiState.update { it.copy(errorMessage = "Could not load subtitle file.") }
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "attachExternalSubtitle outer error", t)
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
            try {
                var remaining = totalSec
                while (remaining > 0) {
                    delay(1000L)
                    remaining--
                    _uiState.update { it.copy(sleepTimerRemainingSec = remaining) }
                    // Smooth fade-out during the final 10 seconds before pausing
                    if (remaining in 1..10) {
                        val fadeVol = (remaining.toFloat() / 10f).coerceIn(0.05f, 1f)
                        runCatching { activePlayer()?.volume = fadeVol }
                    }
                }
                activePlayer()?.let { p ->
                    p.pause()
                    p.volume = 1f
                }
                _uiState.update { it.copy(sleepTimerRemainingSec = 0) }
            } catch (ce: CancellationException) {
                runCatching { activePlayer()?.volume = 1f }
                throw ce
            } catch (t: Throwable) {
                runCatching { activePlayer()?.volume = 1f }
                Log.w(TAG, "Sleep timer error", t)
            }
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
                try {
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

                        // Always emit to lightweight positionState (only player chrome observes this)
                        _positionState.value = PlaybackPositionState(pos, dur)
                        val now = System.currentTimeMillis()
                        // Throttle _uiState position sync to 1/sec so list/mini-player stay at 60fps
                        if (now - lastUiPosPushMs >= 1000L) {
                            lastUiPosPushMs = now
                            _uiState.update { it.copy(positionMs = pos, durationMs = dur) }
                        }
                        if (dur > 0L && kotlin.math.abs(pos - lastSavedPosMs) > 5000L) {
                            lastSavedPosMs = pos
                            _uiState.value.currentItem?.let { item ->
                                launch {
                                    runCatching { repository.saveProgress(item.uri, pos, dur) }
                                }
                            }
                        }
                        if (now - lastNotifUpdateMs >= NOTIF_THROTTLE_MS) {
                            syncLiveNotification(force = false)
                        }
                        if (player.isPlaying && !healthyPlaybackMarkedForSession) {
                            val nowElapsed = SystemClock.elapsedRealtime()
                            if (continuousPlaybackStartElapsedMs == 0L) {
                                continuousPlaybackStartElapsedMs = nowElapsed
                            } else if (nowElapsed - continuousPlaybackStartElapsedMs >= HEALTHY_PLAYBACK_MS) {
                                healthyPlaybackMarkedForSession = true
                                launch {
                                    runCatching {
                                        VeloPlayApp.clearLastCrash(context)
                                        repository.setLastSuccessfulPlaybackMs(System.currentTimeMillis())
                                    }
                                }
                            }
                        }
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    Log.w(TAG, "Ticker iteration error", t)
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
        val nextMedia3 = nextItem.toMedia3ItemOrNull() ?: run {
            startSoftwareFadeFallback(primary, fadeDurationMs)
            return
        }
        _uiState.update { it.copy(isCrossfading = true, crossfadeStatus = "Dual-Player Fade (${activePrefs.crossfadeDurationSec}s)") }
        crossfadeJob = scope.launch {
            try {
                secondary.stop()
                secondary.clearMediaItems()
                secondary.setMediaItem(nextMedia3)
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
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Log.w(TAG, "Dual-player crossfade failed", t)
                runCatching { primary.volume = 1f }
                _uiState.update { it.copy(crossfadeStatus = "Software Fade Fallback") }
            } finally {
                runCatching {
                    secondary.stop()
                    secondary.clearMediaItems()
                    secondary.volume = 0f
                }
                runCatching { primary.volume = 1f }
                _uiState.update { it.copy(isCrossfading = false) }
                updateCrossfadeStatusLabel()
            }
        }
    }

    private fun startSoftwareFadeFallback(primary: Player, fadeDurationMs: Long) {
        crossfadeJob?.cancel()
        _uiState.update { it.copy(isCrossfading = true, crossfadeStatus = "Software Fade Fallback") }
        crossfadeJob = scope.launch {
            try {
                val steps = 12
                val stepDelay = (fadeDurationMs / steps).coerceAtLeast(40L)
                for (step in 1..steps) {
                    val t = step.toFloat() / steps.toFloat()
                    primary.volume = (1f - t * 0.85f).coerceIn(0.15f, 1f)
                    delay(stepDelay)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Log.w(TAG, "Software fade failed", t)
            } finally {
                runCatching { primary.volume = 1f }
                _uiState.update { it.copy(isCrossfading = false) }
                updateCrossfadeStatusLabel()
            }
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
        try {
            val state = _uiState.value
            val now = System.currentTimeMillis()
            if (!force && now - lastNotifUpdateMs < NOTIF_THROTTLE_MS) return
            lastNotifUpdateMs = now
            livePillNotificationManager.update(
                enabled = activePrefs.liveUpdateNotifEnabled && state.hasActiveMedia,
                item = state.currentItem,
                isPlaying = state.isPlaying,
                positionMs = state.positionMs,
                durationMs = state.durationMs,
                isAudioOnly = state.isAudioOnlyMode,
            )
        } catch (t: Throwable) {
            Log.w(TAG, "syncLiveNotification failed", t)
        }
    }

    private fun saveCurrentProgressNow() {
        runCatching {
            val state = _uiState.value
            val item = state.currentItem ?: return
            val pos = runCatching { activePlayer()?.currentPosition }.getOrNull() ?: state.positionMs
            val dur = runCatching { activePlayer()?.duration?.takeIf { it > 0L } }.getOrNull() ?: state.durationMs
            if (dur > 0L) {
                scope.launch {
                    runCatching { repository.saveProgress(item.uri, pos, dur) }
                }
            }
        }
    }

    private fun isValidItem(item: MediaItemData): Boolean {
        return item.uri.isNotBlank() && safeParseUri(item.uri) != null
    }

    private fun safeParseUri(raw: String?): Uri? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val parsed = Uri.parse(raw)
            if (parsed.toString().isBlank()) null else parsed
        }.getOrNull()
    }

    private fun MediaItemData.toMedia3ItemOrNull(
        subtitleConfig: MediaItem.SubtitleConfiguration? = null,
    ): MediaItem? {
        val parsedUri = safeParseUri(uri) ?: return null
        return runCatching {
            val extras = Bundle().apply {
                putString("kind", kind.name)
                putString("folder", folderName)
            }
            val parsedArt = safeParseUri(albumArtUri)
            val metadata = MediaMetadata.Builder()
                .setTitle(title.ifBlank { "Untitled" })
                .setArtist(artistOrFolder.ifBlank { "VeloPlay" })
                .apply { if (parsedArt != null) setArtworkUri(parsedArt) }
                .setExtras(extras)
                .build()

            MediaItem.Builder()
                .setMediaId(uri)
                .setUri(parsedUri)
                .setMediaMetadata(metadata)
                .apply {
                    if (subtitleConfig != null) {
                        setSubtitleConfigurations(listOf(subtitleConfig))
                    }
                }
                .build()
        }.getOrNull()
    }

    private inline fun <reified T : Throwable> hasCauseOfType(throwable: Throwable?): Boolean {
        var cursor = throwable
        var depth = 0
        while (cursor != null && depth < 8) {
            if (cursor is T) return true
            cursor = cursor.cause
            depth++
        }
        return false
    }

    private companion object {
        const val TAG = "PlayerController"
        const val WINDOW_RADIUS = 50
        const val MAX_WINDOW_SIZE = 100
        const val WINDOW_EXTEND_THRESHOLD = 10
        const val WINDOW_EXTEND_CHUNK = 50
        const val NOTIF_THROTTLE_MS = 1000L
        const val HEALTHY_PLAYBACK_MS = 10_000L
        const val MAX_CONSECUTIVE_ERRORS = 5
    }
}
