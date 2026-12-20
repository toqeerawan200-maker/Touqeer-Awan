package com.example.ui

import android.content.Context
import android.media.AudioManager
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.PlaybackProgressEntity
import com.example.data.model.AudioTapMode
import com.example.data.model.EqualizerPreset
import com.example.data.model.EqualizerPresets
import com.example.data.model.EqualizerUiState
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
import com.example.player.PlaybackUiState
import com.example.player.VisualizerFrame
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

    val equalizerState: StateFlow<EqualizerUiState> = repo.equalizerState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), EqualizerUiState())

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
            repo.visualizerEnabled.collect { enabled ->
                container.audioFxEngine.setVisualizerEnabled(enabled)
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

    fun scanMedia() {
        if (_isScanning.value) return
        viewModelScope.launch {
            _isScanning.value = true
            val videoAccumulator = ArrayList<MediaItemData>(128)
            val audioAccumulator = ArrayList<MediaItemData>(128)
            val videosJob = async(Dispatchers.IO) {
                runCatching {
                    repo.scanner.scanVideosChunked(batchSize = 40) { chunk ->
                        synchronized(videoAccumulator) {
                            videoAccumulator.addAll(chunk)
                            _rawVideos.value = videoAccumulator.toList()
                        }
                    }
                }
            }
            val audioJob = async(Dispatchers.IO) {
                runCatching {
                    repo.scanner.scanAudioChunked(batchSize = 40) { chunk ->
                        synchronized(audioAccumulator) {
                            audioAccumulator.addAll(chunk)
                            _rawAudio.value = audioAccumulator.toList()
                        }
                    }
                }
            }
            videosJob.await()
            audioJob.await()
            _isScanning.value = false
        }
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

    fun setEqualizerEnabled(enabled: Boolean) {
        val next = equalizerState.value.copy(enabled = enabled)
        container.audioFxEngine.applyState(next)
        viewModelScope.launch { repo.saveEqualizer(next) }
    }

    fun selectEqualizerPreset(preset: EqualizerPreset) {
        val next = equalizerState.value.copy(
            enabled = true,
            presetName = preset.name,
            bandLevelsDb = preset.levelsDb,
            bassBoost = preset.bassBoost,
            virtualizer = preset.virtualizer,
            preampDb = preset.preampDb,
            reverbPreset = preset.reverbPreset,
        )
        container.audioFxEngine.applyState(next)
        viewModelScope.launch { repo.saveEqualizer(next) }
    }

    fun updateEqualizerBand(bandIndex: Int, dbValue: Float) {
        val current = equalizerState.value
        val updatedBands = current.bandLevelsDb.toMutableList().apply {
            if (bandIndex in indices) set(bandIndex, dbValue.coerceIn(-15f, 15f))
        }
        val next = current.copy(enabled = true, presetName = "Custom", bandLevelsDb = updatedBands)
        container.audioFxEngine.applyState(next)
        viewModelScope.launch { repo.saveEqualizer(next) }
    }

    fun updateBassBoost(strength: Int) {
        val current = equalizerState.value
        val next = current.copy(enabled = true, presetName = "Custom", bassBoost = strength.coerceIn(0, 1000))
        container.audioFxEngine.applyState(next)
        viewModelScope.launch { repo.saveEqualizer(next) }
    }

    fun updateVirtualizer(strength: Int) {
        val current = equalizerState.value
        val next = current.copy(enabled = true, presetName = "Custom", virtualizer = strength.coerceIn(0, 1000))
        container.audioFxEngine.applyState(next)
        viewModelScope.launch { repo.saveEqualizer(next) }
    }

    fun updatePreampDb(db: Float) {
        val current = equalizerState.value
        val next = current.copy(enabled = true, presetName = "Custom", preampDb = db.coerceIn(-12f, 12f))
        container.audioFxEngine.applyState(next)
        viewModelScope.launch { repo.saveEqualizer(next) }
    }

    fun updateReverbPreset(preset: ReverbPreset) {
        val current = equalizerState.value
        val next = current.copy(enabled = true, reverbPreset = preset)
        container.audioFxEngine.applyState(next)
        viewModelScope.launch { repo.saveEqualizer(next) }
    }

    fun toggleVoiceClarity(enabled: Boolean) {
        val next = equalizerState.value.copy(voiceClarity = enabled)
        container.audioFxEngine.applyState(next)
        viewModelScope.launch { repo.saveEqualizer(next) }
    }

    fun toggleNightMode(enabled: Boolean) {
        val next = equalizerState.value.copy(nightMode = enabled)
        container.audioFxEngine.applyState(next)
        viewModelScope.launch { repo.saveEqualizer(next) }
    }

    fun setVolumeBoostPercent(percent: Int) {
        val clamped = percent.coerceIn(0, 300)
        val next = equalizerState.value.copy(volumeBoostPercent = clamped)
        container.audioFxEngine.applyState(next)
        viewModelScope.launch { repo.saveEqualizer(next) }
    }

    fun resetEqualizer() {
        val next = EqualizerUiState(
            enabled = true,
            presetName = "Flat",
            bandLevelsDb = List(EqualizerPresets.BandCount) { 0f },
            volumeBoostPercent = 100,
        )
        container.audioFxEngine.applyState(next)
        viewModelScope.launch { repo.saveEqualizer(next) }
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
