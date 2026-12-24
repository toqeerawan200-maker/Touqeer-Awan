package com.example.ui

import android.content.Context
import android.media.AudioManager
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.AppContainer
import com.example.BuildConfig
import com.example.VeloPlayApp
import com.example.data.local.PlaybackProgressEntity
import com.example.data.model.AppLogoOption
import com.example.data.model.AudioTapMode
import com.example.data.model.DecoderMode
import com.example.data.model.EqualizerPreset
import com.example.data.model.EqualizerPresets
import com.example.data.model.EqualizerUiState
import com.example.data.model.HudStyle
import com.example.data.model.MediaFolder
import com.example.data.model.MediaItemData
import com.example.data.model.MediaKind
import com.example.data.model.MediaTagOverride
import com.example.data.model.PlaybackPreferences
import com.example.data.model.PlaylistSummary
import com.example.data.model.ReverbPreset
import com.example.data.model.SortOption
import com.example.data.model.SubtitleSettings
import com.example.data.model.ThemeMode
import com.example.data.model.VisualizerStyle
import com.example.player.AudioConversionResult
import com.example.player.DiagnosticsHelper
import com.example.player.DiagnosticsSnapshot
import com.example.player.PlaybackUiState
import com.example.player.UpdateCheckResult
import com.example.player.UpdateChecker
import com.example.player.VideoToAudioConverter
import com.example.player.VisualizerFrame
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppTab {
    VIDEOS,
    MUSIC,
    LIBRARY,
    TOOLS,
    SETTINGS,
}

data class LibraryUiState(
    val videos: List<MediaItemData> = emptyList(),
    val videoFolders: List<MediaFolder> = emptyList(),
    val audioTracks: List<MediaItemData> = emptyList(),
    val audioFolders: List<MediaFolder> = emptyList(),
    val isScanning: Boolean = false,
    val hasMediaPermission: Boolean = false,
    val searchQuery: String = "",
    val sortOption: SortOption = SortOption.DATE_DESC,
    val isVideoGrid: Boolean = false,
)

data class CustomVolumeHudState(
    val visible: Boolean = false,
    val systemVolume: Int = 0,
    val maxSystemVolume: Int = 15,
    val isMuted: Boolean = false,
)

sealed interface ConversionUiState {
    data object Idle : ConversionUiState
    data class Converting(val sourceTitle: String, val progress: Float) : ConversionUiState
    data class Success(val sourceTitle: String, val result: AudioConversionResult) : ConversionUiState
    data class Error(val sourceTitle: String, val message: String) : ConversionUiState
}

sealed interface SelfTestState {
    data object Idle : SelfTestState
    data class Running(val trackTitle: String) : SelfTestState
    data class Success(val message: String) : SelfTestState
    data class Error(val message: String) : SelfTestState
}

class MainViewModel(private val container: AppContainer) : ViewModel() {

    private val repo = container.libraryRepository
    val playerController = container.playerController

    private val _selectedTab = MutableStateFlow(AppTab.VIDEOS)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _rawVideos = MutableStateFlow<List<MediaItemData>>(emptyList())
    private val _rawAudio = MutableStateFlow<List<MediaItemData>>(emptyList())
    private val _isScanning = MutableStateFlow(false)
    private val _hasPermission = MutableStateFlow(false)
    private val _searchQuery = MutableStateFlow("")
    private val _sortOption = MutableStateFlow(SortOption.DATE_DESC)
    private val _isVideoGrid = MutableStateFlow(false)

    private val _isVaultUnlocked = MutableStateFlow(false)
    val isVaultUnlocked: StateFlow<Boolean> = _isVaultUnlocked.asStateFlow()

    private val _volumeHudState = MutableStateFlow(CustomVolumeHudState())
    val volumeHudState: StateFlow<CustomVolumeHudState> = _volumeHudState.asStateFlow()
    private var volumeHudHideJob: Job? = null
    private var preMuteSystemVolume: Int = 1

    val playbackState: StateFlow<PlaybackUiState> = playerController.uiState

    val themeMode: StateFlow<ThemeMode> = repo.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.ISLAMIC_EMERALD)

    val subtitleDefaults: StateFlow<SubtitleSettings> = repo.subtitleSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SubtitleSettings())

    val resumeEnabled: StateFlow<Boolean> = repo.resumeEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val defaultSpeed: StateFlow<Float> = repo.defaultSpeed
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1.0f)

    val doubleTapSeekSec: StateFlow<Int> = repo.doubleTapSeekSec
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 10)

    val longPressSpeed: StateFlow<Float> = repo.longPressSpeed
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 2.0f)

    val useTextureView: StateFlow<Boolean> = repo.useTextureView
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val audioTapMode: StateFlow<AudioTapMode> = repo.audioTapMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AudioTapMode.CLASSIC)

    val visualizerEnabled: StateFlow<Boolean> = repo.visualizerEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val visualizerStyle: StateFlow<VisualizerStyle> = repo.visualizerStyle
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), VisualizerStyle.RADIAL)

    val visualizerSensitivity: StateFlow<Float> = repo.visualizerSensitivity
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1.15f)

    val playbackPreferences: StateFlow<PlaybackPreferences> = repo.playbackPreferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PlaybackPreferences())

    val visualizerFrames: StateFlow<VisualizerFrame> = playerController.visualizerFrames

    val hasVaultPin: StateFlow<Boolean> = repo.hasVaultPin
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val vaultBiometricEnabled: StateFlow<Boolean> = repo.vaultBiometricEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val safeModeEnabled: StateFlow<Boolean> = repo.safeModeEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _liveEqualizerState = MutableStateFlow(EqualizerUiState())
    val equalizerState: StateFlow<EqualizerUiState> = _liveEqualizerState.asStateFlow()
    private var eqPersistJob: Job? = null
    @Volatile
    private var lastLocalEqMutationMs: Long = 0L

    private val _updateState = MutableStateFlow<UpdateCheckResult>(UpdateCheckResult.Idle)
    val updateState: StateFlow<UpdateCheckResult> = _updateState.asStateFlow()

    private val _showUpdateDialog = MutableStateFlow(false)
    val showUpdateDialog: StateFlow<Boolean> = _showUpdateDialog.asStateFlow()

    private val _conversionState = MutableStateFlow<ConversionUiState>(ConversionUiState.Idle)
    val conversionState: StateFlow<ConversionUiState> = _conversionState.asStateFlow()
    private var conversionJob: Job? = null

    private val _selfTestState = MutableStateFlow<SelfTestState>(SelfTestState.Idle)
    val selfTestState: StateFlow<SelfTestState> = _selfTestState.asStateFlow()
    private var selfTestJob: Job? = null
    private var scanJob: Job? = null

    private var autoUpdateChecked = false

    val favorites: StateFlow<List<MediaItemData>> = repo.favorites
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteUris: StateFlow<Set<String>> = repo.favoriteUris
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val lockedMedia: StateFlow<List<MediaItemData>> = repo.lockedMedia
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val lockedUris: StateFlow<Set<String>> = repo.lockedUris
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val mediaTagsMap: StateFlow<Map<String, MediaTagOverride>> = repo.mediaTagsMap
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val playlists: StateFlow<List<PlaylistSummary>> = repo.playlistSummaries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val progressMap: StateFlow<Map<String, PlaybackProgressEntity>> = repo.progressMap
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    // Run filtering, vault hiding, tag overrides, sorting & folder grouping off the main thread
    val libraryState: StateFlow<LibraryUiState> = combine(
        combine(_rawVideos, _rawAudio, _isScanning, _hasPermission) { v, a, s, p ->
            RawMediaSnapshot(v, a, s, p)
        },
        combine(_searchQuery, _sortOption, _isVideoGrid) { q, s, g -> Triple(q, s, g) },
        lockedUris,
        mediaTagsMap,
    ) { snapshot, (query, sort, isGrid), hiddenUris, tags ->
        val visibleVideos = snapshot.videos
            .filterNot { hiddenUris.contains(it.uri) }
            .map { item -> tags[item.uri]?.let { t -> item.copy(title = t.title.ifBlank { item.title }, artistOrFolder = t.artist.ifBlank { item.artistOrFolder }) } ?: item }
        val visibleAudio = snapshot.audio
            .filterNot { hiddenUris.contains(it.uri) }
            .map { item -> tags[item.uri]?.let { t -> item.copy(title = t.title.ifBlank { item.title }, artistOrFolder = t.artist.ifBlank { item.artistOrFolder }) } ?: item }

        val filteredVideos = applyFilterAndSort(visibleVideos, query, sort)
        val filteredAudio = applyFilterAndSort(visibleAudio, query, sort)

        LibraryUiState(
            videos = filteredVideos,
            videoFolders = repo.scanner.groupByFolder(filteredVideos, MediaKind.VIDEO),
            audioTracks = filteredAudio,
            audioFolders = repo.scanner.groupByFolder(filteredAudio, MediaKind.AUDIO),
            isScanning = snapshot.isScanning,
            hasMediaPermission = snapshot.hasPermission,
            searchQuery = query,
            sortOption = sort,
            isVideoGrid = isGrid,
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LibraryUiState())

    @Volatile
    var isRequestingPermission: Boolean = false

    @Volatile
    var hasShownSplash: Boolean = false

    private val _pendingPlaylistItem = MutableStateFlow<MediaItemData?>(null)
    val pendingPlaylistItem: StateFlow<MediaItemData?> = _pendingPlaylistItem.asStateFlow()

    init {
        playerController.connect()
        viewModelScope.launch {
            runCatching {
                val crashTs = VeloPlayApp.lastCrashTimestampMs(container.appContext)
                val lastGoodTs = repo.getLastSuccessfulPlaybackMs()
                if (crashTs > 0L && crashTs > lastGoodTs) {
                    applySafeModeEnabled()
                }
            }
        }
        viewModelScope.launch {
            repo.visualizerEnabled.collect { enabled ->
                container.audioFxEngine.setVisualizerEnabled(enabled)
            }
        }
        viewModelScope.launch {
            repo.equalizerState.collect { persisted ->
                // Ignore stale disk emissions right after a user drag/tap so sliders stay instant
                if (System.currentTimeMillis() - lastLocalEqMutationMs > 600L) {
                    _liveEqualizerState.value = persisted
                    container.audioFxEngine.applyState(persisted)
                }
            }
        }
        viewModelScope.launch {
            repo.playbackPreferences.collect { prefs ->
                if (!autoUpdateChecked && prefs.autoCheckUpdates && prefs.updateManifestUrl.isNotBlank()) {
                    autoUpdateChecked = true
                    val res = UpdateChecker.check(
                        manifestUrl = prefs.updateManifestUrl,
                        currentVersionCode = BuildConfig.VERSION_CODE,
                        currentVersionName = BuildConfig.VERSION_NAME,
                    )
                    _updateState.value = res
                    if (res is UpdateCheckResult.UpdateAvailable) {
                        _showUpdateDialog.value = true
                    }
                }
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun onPermissionStatusChanged(granted: Boolean) {
        isRequestingPermission = false
        _hasPermission.value = granted
        if (granted && _rawVideos.value.isEmpty() && _rawAudio.value.isEmpty()) {
            scanMedia()
        }
    }

    fun scanMedia(forceIncludeHiddenOverride: Boolean? = null) {
        if (forceIncludeHiddenOverride == null && _isScanning.value) return
        scanJob?.cancel()
        val includeHidden = forceIncludeHiddenOverride ?: playbackPreferences.value.showHiddenFiles
        scanJob = viewModelScope.launch {
            _isScanning.value = true
            try {
                val videoAccumulator = ArrayList<MediaItemData>(128)
                val audioAccumulator = ArrayList<MediaItemData>(128)
                if (forceIncludeHiddenOverride != null) {
                    _rawVideos.value = emptyList()
                    _rawAudio.value = emptyList()
                }
                val videosJob = async(Dispatchers.IO) {
                    runCatching {
                        repo.scanner.scanVideosChunked(batchSize = 40, includeHiddenFiles = includeHidden) { chunk ->
                            synchronized(videoAccumulator) {
                                videoAccumulator.addAll(chunk)
                                _rawVideos.value = videoAccumulator.toList()
                            }
                        }
                    }.onFailure { err -> if (err is CancellationException) throw err }
                }
                val audioJob = async(Dispatchers.IO) {
                    runCatching {
                        repo.scanner.scanAudioChunked(batchSize = 40, includeHiddenFiles = includeHidden) { chunk ->
                            synchronized(audioAccumulator) {
                                audioAccumulator.addAll(chunk)
                                _rawAudio.value = audioAccumulator.toList()
                            }
                        }
                    }.onFailure { err -> if (err is CancellationException) throw err }
                }
                videosJob.await()
                audioJob.await()
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun cancelScan() {
        scanJob?.cancel()
        scanJob = null
        _isScanning.value = false
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateSortOption(option: SortOption) {
        _sortOption.value = option
    }

    fun toggleVideoLayout() {
        _isVideoGrid.update { !it }
    }

    fun openExternalUri(uri: Uri, forceKind: MediaKind? = null) {
        viewModelScope.launch {
            val item = withContext(Dispatchers.IO) {
                repo.scanner.buildExternalMediaItem(uri, forceKind)
            }
            playerController.playSingle(item)
        }
    }

    fun openSubtitleUri(uri: Uri) {
        viewModelScope.launch {
            val displayName = withContext(Dispatchers.IO) {
                repo.scanner.resolveDocumentDisplayName(uri)
            }
            playerController.attachExternalSubtitle(uri, displayName)
        }
    }

    fun openStreamUrl(rawUrl: String) {
        val clean = rawUrl.trim()
        if (clean.isBlank()) return
        val uri = Uri.parse(clean)
        val lower = clean.lowercase()
        val kind = if (lower.endsWith(".mp3") || lower.endsWith(".m4a") || lower.endsWith(".aac") ||
            lower.endsWith(".flac") || lower.endsWith(".ogg") || lower.endsWith(".wav")
        ) {
            MediaKind.AUDIO
        } else {
            MediaKind.VIDEO
        }
        val title = uri.lastPathSegment?.substringBeforeLast('.')?.takeIf { it.isNotBlank() } ?: "Live Stream"
        val item = MediaItemData(
            id = clean.hashCode().toLong(),
            uri = clean,
            title = title,
            artistOrFolder = uri.host ?: "Network Stream",
            folderName = "Streams",
            folderPath = "network",
            mimeType = if (lower.endsWith(".m3u8")) "application/x-mpegURL" else if (kind == MediaKind.VIDEO) "video/*" else "audio/*",
            kind = kind,
            durationMs = 0L,
            sizeBytes = 0L,
            dateAddedSec = System.currentTimeMillis() / 1000L,
            isExternal = true,
        )
        playerController.playSingle(item)
    }

    fun toggleFavorite(item: MediaItemData) {
        val currentlyFav = favoriteUris.value.contains(item.uri)
        viewModelScope.launch {
            repo.toggleFavorite(item, currentlyFav)
        }
    }

    fun lockMedia(item: MediaItemData) {
        viewModelScope.launch {
            repo.lockMedia(item)
        }
    }

    fun unlockMedia(uri: String) {
        viewModelScope.launch {
            repo.unlockMedia(uri)
        }
    }

    fun saveMediaTag(tag: MediaTagOverride) {
        viewModelScope.launch {
            repo.saveMediaTag(tag)
            playerController.applyTagOverrideToCurrent(tag.uri, tag.title, tag.artist)
        }
    }

    fun setVaultUnlocked(unlocked: Boolean) {
        _isVaultUnlocked.value = unlocked
    }

    suspend fun setVaultPin(pin: String) {
        repo.setVaultPin(pin)
        _isVaultUnlocked.value = true
    }

    suspend fun verifyVaultPin(pin: String): Boolean {
        val ok = repo.verifyVaultPin(pin)
        if (ok) _isVaultUnlocked.value = true
        return ok
    }

    fun clearVaultPin() {
        viewModelScope.launch {
            repo.clearVaultPin()
            _isVaultUnlocked.value = false
        }
    }

    fun setVaultBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setVaultBiometricEnabled(enabled) }
    }

    fun requestAddToPlaylist(item: MediaItemData) {
        _pendingPlaylistItem.value = item
    }

    fun dismissAddToPlaylist() {
        _pendingPlaylistItem.value = null
    }

    fun createPlaylist(name: String, initialItem: MediaItemData? = null) {
        viewModelScope.launch {
            val id = repo.createPlaylist(name)
            if (id > 0L && initialItem != null) {
                repo.addToPlaylist(id, initialItem)
            }
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch { repo.deletePlaylist(playlistId) }
    }

    fun addItemToPlaylist(playlistId: Long, item: MediaItemData) {
        viewModelScope.launch {
            repo.addToPlaylist(playlistId, item)
            _pendingPlaylistItem.value = null
        }
    }

    fun removeItemFromPlaylist(playlistId: Long, uri: String) {
        viewModelScope.launch { repo.removeFromPlaylist(playlistId, uri) }
    }

    fun observePlaylistItems(playlistId: Long): Flow<List<MediaItemData>> {
        return repo.observePlaylistItems(playlistId)
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repo.setThemeMode(mode) }
    }

    fun setResumeEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setResumeEnabled(enabled) }
    }

    fun setDefaultSpeed(speed: Float) {
        viewModelScope.launch {
            repo.setDefaultSpeed(speed)
            playerController.setPlaybackSpeed(speed)
        }
    }

    fun setDoubleTapSeekSec(sec: Int) {
        viewModelScope.launch { repo.setDoubleTapSeekSec(sec) }
    }

    fun setLongPressSpeed(speed: Float) {
        viewModelScope.launch { repo.setLongPressSpeed(speed) }
    }

    fun setUseTextureView(useTexture: Boolean) {
        viewModelScope.launch { repo.setUseTextureView(useTexture) }
    }

    fun setAudioTapMode(mode: AudioTapMode) {
        viewModelScope.launch { repo.setAudioTapMode(mode) }
    }

    fun setVisualizerEnabled(enabled: Boolean) {
        container.audioFxEngine.setVisualizerEnabled(enabled)
        viewModelScope.launch { repo.setVisualizerEnabled(enabled) }
    }

    fun setVisualizerStyle(style: VisualizerStyle) {
        viewModelScope.launch { repo.setVisualizerStyle(style) }
    }

    fun setVisualizerSensitivity(sensitivity: Float) {
        viewModelScope.launch { repo.setVisualizerSensitivity(sensitivity) }
    }

    fun setPlayWithOtherApps(enabled: Boolean) {
        viewModelScope.launch { repo.setPlayWithOtherApps(enabled) }
    }

    fun setGaplessPlayback(enabled: Boolean) {
        viewModelScope.launch { repo.setGaplessPlayback(enabled) }
    }

    fun setCrossfadeEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setCrossfadeEnabled(enabled) }
    }

    fun setCrossfadeDurationSec(seconds: Int) {
        viewModelScope.launch { repo.setCrossfadeDurationSec(seconds) }
    }

    fun setLivePillEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setLivePillEnabled(enabled) }
    }

    fun setLiveUpdateNotifEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setLiveUpdateNotifEnabled(enabled) }
    }

    fun setCustomVolumeHudEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setCustomVolumeHudEnabled(enabled) }
        if (!enabled) {
            volumeHudHideJob?.cancel()
            _volumeHudState.update { it.copy(visible = false) }
        }
    }

    fun setShowClockInFullscreen(enabled: Boolean) {
        viewModelScope.launch { repo.setShowClockInFullscreen(enabled) }
    }

    fun setShowHiddenFiles(enabled: Boolean) {
        viewModelScope.launch {
            repo.setShowHiddenFiles(enabled)
            if (_hasPermission.value) {
                scanMedia(forceIncludeHiddenOverride = enabled)
            }
        }
    }

    fun setDecoderMode(mode: DecoderMode) {
        viewModelScope.launch { repo.setDecoderMode(mode) }
    }

    fun cycleDecoderMode() {
        val next = when (playbackPreferences.value.decoderMode) {
            DecoderMode.AUTO -> DecoderMode.SOFTWARE
            DecoderMode.SOFTWARE -> DecoderMode.HARDWARE
            DecoderMode.HARDWARE -> DecoderMode.AUTO
        }
        setDecoderMode(next)
    }

    fun setHudStyle(style: HudStyle) {
        viewModelScope.launch { repo.setHudStyle(style) }
    }

    fun setAppLogoOption(option: AppLogoOption) {
        viewModelScope.launch { repo.setAppLogoOption(option) }
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch { repo.setAutoCheckUpdates(enabled) }
    }

    fun setUpdateManifestUrl(url: String) {
        viewModelScope.launch {
            repo.setUpdateManifestUrl(url.trim())
            autoUpdateChecked = false
        }
    }

    fun checkForUpdates(urlOverride: String? = null) {
        val targetUrl = (urlOverride ?: playbackPreferences.value.updateManifestUrl).trim()
        viewModelScope.launch {
            _updateState.value = UpdateCheckResult.Checking
            val result = UpdateChecker.check(
                manifestUrl = targetUrl,
                currentVersionCode = BuildConfig.VERSION_CODE,
                currentVersionName = BuildConfig.VERSION_NAME,
            )
            _updateState.value = result
            if (result is UpdateCheckResult.UpdateAvailable) {
                _showUpdateDialog.value = true
            }
        }
    }

    fun dismissUpdateDialog() {
        _showUpdateDialog.value = false
    }

    fun startVideoToAudioConversion(context: Context, item: MediaItemData) {
        conversionJob?.cancel()
        val uri = runCatching { Uri.parse(item.uri) }.getOrNull() ?: return
        _conversionState.value = ConversionUiState.Converting(item.title, 0f)
        conversionJob = viewModelScope.launch {
            try {
                val res = VideoToAudioConverter.extractAudio(
                    context = context.applicationContext,
                    sourceUri = uri,
                    baseTitle = item.title,
                    onProgress = { frac ->
                        _conversionState.value = ConversionUiState.Converting(item.title, frac)
                    },
                )
                res.onSuccess { audioResult ->
                    _conversionState.value = ConversionUiState.Success(item.title, audioResult)
                    if (_hasPermission.value) scanMedia()
                }.onFailure { err ->
                    _conversionState.value = ConversionUiState.Error(
                        item.title,
                        err.localizedMessage ?: "Extraction failed.",
                    )
                }
            } catch (_: CancellationException) {
                _conversionState.value = ConversionUiState.Idle
            }
        }
    }

    fun cancelConversion() {
        conversionJob?.cancel()
        conversionJob = null
        _conversionState.value = ConversionUiState.Idle
    }

    fun resetConversionState() {
        _conversionState.value = ConversionUiState.Idle
    }

    fun onHardwareVolumeKey(context: Context, delta: Int) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val current = am.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, max)
        val boost = equalizerState.value.volumeBoostPercent

        if (delta > 0 && current >= max) {
            // Smoothly step into 100%-300% DSP boost when system volume is already maxed
            setVolumeBoostPercent((boost + 10).coerceAtMost(300))
            showVolumeHud(max, max, isMuted = false)
            return
        }
        if (delta < 0 && boost > 100) {
            setVolumeBoostPercent((boost - 10).coerceAtLeast(100))
            showVolumeHud(current, max, isMuted = false)
            return
        }

        val target = (current + delta).coerceIn(0, max)
        runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
        if (target > 0 && playbackState.value.isMuted) {
            playerController.toggleMute()
        }
        showVolumeHud(target, max, isMuted = target == 0)
    }

    fun setCustomSystemVolume(context: Context, level: Int) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = level.coerceIn(0, max)
        runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
        if (target > 0 && playbackState.value.isMuted) {
            playerController.toggleMute()
        }
        showVolumeHud(target, max, isMuted = target == 0)
    }

    fun toggleCustomVolumeMute(context: Context) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val current = am.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, max)
        val currentlyMuted = playbackState.value.isMuted || current == 0
        if (!currentlyMuted) {
            preMuteSystemVolume = current.coerceAtLeast(1)
            runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0) }
            if (!playbackState.value.isMuted) playerController.toggleMute()
            showVolumeHud(0, max, isMuted = true)
        } else {
            val restore = preMuteSystemVolume.coerceIn(1, max)
            runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, restore, 0) }
            if (playbackState.value.isMuted) playerController.toggleMute()
            showVolumeHud(restore, max, isMuted = false)
        }
    }

    private fun showVolumeHud(volume: Int, max: Int, isMuted: Boolean) {
        _volumeHudState.value = CustomVolumeHudState(
            visible = true,
            systemVolume = volume,
            maxSystemVolume = max,
            isMuted = isMuted,
        )
        volumeHudHideJob?.cancel()
        volumeHudHideJob = viewModelScope.launch {
            delay(2400L)
            _volumeHudState.update { it.copy(visible = false) }
        }
    }

    fun canPostPromotedLiveUpdates(): Boolean {
        return container.livePillNotificationManager.canPostPromotedNotifications()
    }

    fun openLiveUpdateSettings(context: android.content.Context): Boolean {
        return container.livePillNotificationManager.openPromotionSettings(context)
    }

    fun audioFocusStatusLabel(): String = container.audioFocusManager.statusLabel()

    fun setSafeMode(enabled: Boolean) {
        viewModelScope.launch {
            if (enabled) {
                applySafeModeEnabled()
            } else {
                turnFeaturesBackOnInternal()
            }
        }
    }

    fun turnFeaturesBackOn() {
        viewModelScope.launch {
            turnFeaturesBackOnInternal()
        }
    }

    private suspend fun applySafeModeEnabled() {
        repo.enableSafeModeAndDisableHeavyFeatures()
        container.audioFxEngine.setVisualizerEnabled(false)
        container.livePillNotificationManager.cancel()
        val currentEq = _liveEqualizerState.value
        val safeEq = currentEq.copy(
            voiceClarity = false,
            nightMode = false,
            volumeBoostPercent = currentEq.volumeBoostPercent.coerceAtMost(100),
        )
        lastLocalEqMutationMs = System.currentTimeMillis()
        _liveEqualizerState.value = safeEq
        runCatching { container.audioFxEngine.applyState(safeEq) }
    }

    private suspend fun turnFeaturesBackOnInternal() {
        VeloPlayApp.clearLastCrash(container.appContext)
        repo.disableSafeModeAndRestoreDefaults(System.currentTimeMillis())
        container.audioFxEngine.setVisualizerEnabled(true)
    }

    fun collectDiagnostics(context: Context): DiagnosticsSnapshot {
        val currentLib = libraryState.value
        return DiagnosticsHelper.collectSnapshot(
            context = context,
            videoCount = currentLib.videos.size,
            audioCount = currentLib.audioTracks.size,
            safeModeEnabled = safeModeEnabled.value,
            canPostPromotedNotifications = canPostPromotedLiveUpdates(),
        )
    }

    fun runPlaybackSelfTest(context: Context) {
        selfTestJob?.cancel()
        val target = _rawAudio.value.firstOrNull() ?: libraryState.value.audioTracks.firstOrNull()
        if (target == null) {
            _selfTestState.value = SelfTestState.Error("No audio items found in library to test.")
            return
        }
        _selfTestState.value = SelfTestState.Running(target.title)
        selfTestJob = viewModelScope.launch(Dispatchers.Main) {
            var testPlayer: ExoPlayer? = null
            try {
                val uri = Uri.parse(target.uri)
                val player = ExoPlayer.Builder(context.applicationContext).build()
                testPlayer = player
                val outcome = CompletableDeferred<Throwable?>()
                player.addListener(object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        if (!outcome.isCompleted) outcome.complete(error)
                    }
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_READY && !outcome.isCompleted) {
                            outcome.complete(null)
                        }
                    }
                })
                player.setMediaItem(MediaItem.fromUri(uri))
                player.prepare()
                player.playWhenReady = true

                // Wait up to 3 seconds for playback start / error, then keep playing briefly to verify audio pipeline
                val startTime = System.currentTimeMillis()
                while (!outcome.isCompleted && System.currentTimeMillis() - startTime < 3_000L) {
                    delay(100L)
                }
                val err = if (outcome.isCompleted) outcome.await() else null
                if (err != null) {
                    _selfTestState.value = SelfTestState.Error(
                        "Failed on \"${target.title}\": ${err.javaClass.simpleName}: ${err.localizedMessage ?: err.message ?: "unknown"}",
                    )
                } else {
                    val remaining = (3_000L - (System.currentTimeMillis() - startTime)).coerceAtLeast(0L)
                    if (remaining > 0L) delay(remaining)
                    if (outcome.isCompleted) {
                        val lateErr = outcome.await()
                        if (lateErr != null) {
                            _selfTestState.value = SelfTestState.Error(
                                "Failed on \"${target.title}\": ${lateErr.javaClass.simpleName}: ${lateErr.localizedMessage ?: lateErr.message ?: "unknown"}",
                            )
                            return@launch
                        }
                    }
                    _selfTestState.value = SelfTestState.Success(
                        "Passed: \"${target.title}\" played cleanly for 3 seconds (Media3 OK).",
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                _selfTestState.value = SelfTestState.Error(
                    "Exception on \"${target.title}\": ${t.javaClass.simpleName}: ${t.localizedMessage ?: t.message ?: "unknown"}",
                )
            } finally {
                runCatching { testPlayer?.stop() }
                runCatching { testPlayer?.release() }
            }
        }
    }

    override fun onCleared() {
        scanJob?.cancel()
        selfTestJob?.cancel()
        conversionJob?.cancel()
        eqPersistJob?.cancel()
        super.onCleared()
    }

    private fun commitEqualizerState(next: EqualizerUiState, immediatePersist: Boolean = false) {
        lastLocalEqMutationMs = System.currentTimeMillis()
        _liveEqualizerState.value = next
        container.audioFxEngine.applyState(next)
        eqPersistJob?.cancel()
        if (immediatePersist) {
            eqPersistJob = viewModelScope.launch(Dispatchers.IO) { repo.saveEqualizer(next) }
        } else {
            eqPersistJob = viewModelScope.launch(Dispatchers.IO) {
                delay(220L)
                repo.saveEqualizer(next)
            }
        }
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        commitEqualizerState(_liveEqualizerState.value.copy(enabled = enabled), immediatePersist = true)
    }

    fun selectEqualizerPreset(preset: EqualizerPreset) {
        val next = _liveEqualizerState.value.copy(
            enabled = true,
            presetName = preset.name,
            bandLevelsDb = preset.levelsDb,
            bassBoost = preset.bassBoost,
            virtualizer = preset.virtualizer,
            preampDb = preset.preampDb,
            reverbPreset = preset.reverbPreset,
        )
        commitEqualizerState(next, immediatePersist = true)
    }

    fun updateEqualizerBand(bandIndex: Int, dbValue: Float) {
        val current = _liveEqualizerState.value
        val updatedBands = current.bandLevelsDb.toMutableList().apply {
            if (bandIndex in indices) set(bandIndex, dbValue.coerceIn(-15f, 15f))
        }
        commitEqualizerState(current.copy(enabled = true, presetName = "Custom", bandLevelsDb = updatedBands))
    }

    fun updateBassBoost(strength: Int) {
        val current = _liveEqualizerState.value
        commitEqualizerState(current.copy(enabled = true, presetName = "Custom", bassBoost = strength.coerceIn(0, 1000)))
    }

    fun updateVirtualizer(strength: Int) {
        val current = _liveEqualizerState.value
        commitEqualizerState(current.copy(enabled = true, presetName = "Custom", virtualizer = strength.coerceIn(0, 1000)))
    }

    fun updatePreampDb(db: Float) {
        val current = _liveEqualizerState.value
        commitEqualizerState(current.copy(enabled = true, presetName = "Custom", preampDb = db.coerceIn(-12f, 12f)))
    }

    fun updateReverbPreset(preset: ReverbPreset) {
        val current = _liveEqualizerState.value
        commitEqualizerState(current.copy(enabled = true, reverbPreset = preset), immediatePersist = true)
    }

    fun toggleVoiceClarity(enabled: Boolean) {
        commitEqualizerState(_liveEqualizerState.value.copy(voiceClarity = enabled), immediatePersist = true)
    }

    fun toggleNightMode(enabled: Boolean) {
        commitEqualizerState(_liveEqualizerState.value.copy(nightMode = enabled), immediatePersist = true)
    }

    fun setVolumeBoostPercent(percent: Int) {
        val clamped = percent.coerceIn(0, 300)
        commitEqualizerState(_liveEqualizerState.value.copy(volumeBoostPercent = clamped))
    }

    fun resetEqualizer() {
        val next = EqualizerUiState(
            enabled = true,
            presetName = "Flat",
            bandLevelsDb = List(EqualizerPresets.BandCount) { 0f },
            volumeBoostPercent = 100,
        )
        commitEqualizerState(next, immediatePersist = true)
    }

    private fun applyFilterAndSort(
        items: List<MediaItemData>,
        query: String,
        sort: SortOption,
    ): List<MediaItemData> {
        val q = query.trim().lowercase()
        val filtered = if (q.isEmpty()) items else items.filter {
            it.title.lowercase().contains(q) ||
                it.artistOrFolder.lowercase().contains(q) ||
                it.folderName.lowercase().contains(q)
        }
        return when (sort) {
            SortOption.DATE_DESC -> filtered.sortedByDescending { it.dateAddedSec }
            SortOption.DATE_ASC -> filtered.sortedBy { it.dateAddedSec }
            SortOption.NAME_ASC -> filtered.sortedBy { it.title.lowercase() }
            SortOption.DURATION_DESC -> filtered.sortedByDescending { it.durationMs }
            SortOption.SIZE_DESC -> filtered.sortedByDescending { it.sizeBytes }
        }
    }

    private data class RawMediaSnapshot(
        val videos: List<MediaItemData>,
        val audio: List<MediaItemData>,
        val isScanning: Boolean,
        val hasPermission: Boolean,
    )

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(container) as T
        }
    }
}
