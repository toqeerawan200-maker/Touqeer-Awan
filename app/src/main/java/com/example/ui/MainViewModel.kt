package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.PlaybackProgressEntity
import com.example.data.model.EqualizerPreset
import com.example.data.model.EqualizerPresets
import com.example.data.model.EqualizerUiState
import com.example.data.model.MediaFolder
import com.example.data.model.MediaItemData
import com.example.data.model.MediaKind
import com.example.data.model.PlaylistSummary
import com.example.data.model.SortOption
import com.example.data.model.SubtitleSettings
import com.example.data.model.ThemeMode
import com.example.player.PlaybackUiState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppTab {
    VIDEOS,
    MUSIC,
    LIBRARY,
    TOOLS,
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

    val playbackState: StateFlow<PlaybackUiState> = playerController.uiState

    val themeMode: StateFlow<ThemeMode> = repo.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.AMOLED)

    val subtitleDefaults: StateFlow<SubtitleSettings> = repo.subtitleSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SubtitleSettings())

    val resumeEnabled: StateFlow<Boolean> = repo.resumeEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val defaultSpeed: StateFlow<Float> = repo.defaultSpeed
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1.0f)

    val equalizerState: StateFlow<EqualizerUiState> = repo.equalizerState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), EqualizerUiState())

    val favorites: StateFlow<List<MediaItemData>> = repo.favorites
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteUris: StateFlow<Set<String>> = repo.favoriteUris
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val playlists: StateFlow<List<PlaylistSummary>> = repo.playlistSummaries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val progressMap: StateFlow<Map<String, PlaybackProgressEntity>> = repo.progressMap
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val libraryState: StateFlow<LibraryUiState> = combine(
        _rawVideos,
        _rawAudio,
        _isScanning,
        _hasPermission,
        combine(_searchQuery, _sortOption, _isVideoGrid) { q, s, g -> Triple(q, s, g) },
    ) { videos, audio, scanning, hasPerm, (query, sort, isGrid) ->
        val filteredVideos = applyFilterAndSort(videos, query, sort)
        val filteredAudio = applyFilterAndSort(audio, query, sort)
        LibraryUiState(
            videos = filteredVideos,
            videoFolders = repo.scanner.groupByFolder(filteredVideos, MediaKind.VIDEO),
            audioTracks = filteredAudio,
            audioFolders = repo.scanner.groupByFolder(filteredAudio, MediaKind.AUDIO),
            isScanning = scanning,
            hasMediaPermission = hasPerm,
            searchQuery = query,
            sortOption = sort,
            isVideoGrid = isGrid,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LibraryUiState())

    private val _pendingPlaylistItem = MutableStateFlow<MediaItemData?>(null)
    val pendingPlaylistItem: StateFlow<MediaItemData?> = _pendingPlaylistItem.asStateFlow()

    init {
        playerController.connect()
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun onPermissionStatusChanged(granted: Boolean) {
        _hasPermission.value = granted
        if (granted) {
            scanMedia()
        }
    }

    fun scanMedia() {
        if (_isScanning.value) return
        viewModelScope.launch {
            _isScanning.value = true
            val videos = repo.scanner.scanVideos()
            val audio = repo.scanner.scanAudio()
            _rawVideos.value = videos
            _rawAudio.value = audio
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
        val item = repo.scanner.buildExternalMediaItem(uri, forceKind)
        playerController.playSingle(item)
    }

    fun openSubtitleUri(uri: Uri) {
        val displayName = repo.scanner.resolveDocumentDisplayName(uri)
        playerController.attachExternalSubtitle(uri, displayName)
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
        )
        container.audioFxEngine.applyState(next)
        viewModelScope.launch { repo.saveEqualizer(next) }
    }

    fun updateEqualizerBand(bandIndex: Int, dbValue: Float) {
        val current = equalizerState.value
        val updatedBands = current.bandLevelsDb.toMutableList().apply {
            if (bandIndex in indices) set(bandIndex, dbValue.coerceIn(-12f, 12f))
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

    fun resetEqualizer() {
        selectEqualizerPreset(EqualizerPresets.All.first())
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

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(container) as T
        }
    }
}
