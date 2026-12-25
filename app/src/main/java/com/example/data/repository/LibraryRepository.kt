package com.example.data.repository

import com.example.data.local.FavoriteEntity
import com.example.data.local.FolderPrefEntity
import com.example.data.local.LibraryDao
import com.example.data.local.LockedMediaEntity
import com.example.data.local.MediaTagEntity
import com.example.data.local.PlaybackHistoryEntity
import com.example.data.local.PlaybackProgressEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistItemEntity
import com.example.data.local.RecycleBinEntity
import com.example.data.local.SettingsStore
import com.example.data.local.StreamHistoryEntity
import com.example.data.local.VideoBookmarkEntity
import com.example.data.local.VideoTrackPrefsEntity
import com.example.data.model.AppLogoOption
import com.example.data.model.AudioTapMode
import com.example.data.model.DecoderMode
import com.example.data.model.EqualizerUiState
import com.example.data.model.HudStyle
import com.example.data.model.MediaItemData
import com.example.data.model.MediaKind
import com.example.data.model.MediaTagOverride
import com.example.data.model.PlaybackPreferences
import com.example.data.model.PlaylistSummary
import com.example.data.model.SubtitleSettings
import com.example.data.model.ThemeMode
import com.example.data.model.VisualizerStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class LibraryRepository(
    private val dao: LibraryDao,
    val settings: SettingsStore,
    val scanner: MediaStoreScanner,
) {
    val favorites: Flow<List<MediaItemData>> = dao.observeFavorites().map { rows ->
        rows.map { it.toMediaItem() }
    }

    val favoriteUris: Flow<Set<String>> = dao.observeFavorites().map { rows ->
        rows.mapTo(mutableSetOf()) { it.uri }
    }

    val lockedMedia: Flow<List<MediaItemData>> = dao.observeLockedMedia().map { rows ->
        rows.map { it.toMediaItem() }
    }

    val lockedUris: Flow<Set<String>> = dao.observeLockedMedia().map { rows ->
        rows.mapTo(mutableSetOf()) { it.uri }
    }

    val mediaTagsMap: Flow<Map<String, MediaTagOverride>> = dao.observeAllMediaTags().map { rows ->
        rows.associate { row ->
            row.uri to MediaTagOverride(
                uri = row.uri,
                title = row.title,
                artist = row.artist,
                album = row.album,
                lyrics = row.lyrics,
            )
        }
    }

    val playlistSummaries: Flow<List<PlaylistSummary>> = combine(
        dao.observePlaylists(),
        dao.observeAllPlaylistItems(),
    ) { playlists, items ->
        val grouped = items.groupBy { it.playlistId }
        playlists.map { pl ->
            val plItems = grouped[pl.id].orEmpty()
            PlaylistSummary(
                id = pl.id,
                name = pl.name,
                itemCount = plItems.size,
                previewUri = plItems.firstOrNull()?.uri,
                createdAt = pl.createdAt,
            )
        }
    }

    val progressMap: Flow<Map<String, PlaybackProgressEntity>> = dao.observeAllProgress().map { rows ->
        rows.associateBy { it.uri }
    }

    val themeMode: Flow<ThemeMode> = settings.themeMode
    val subtitleSettings: Flow<SubtitleSettings> = settings.subtitleSettings
    val resumeEnabled: Flow<Boolean> = settings.resumeEnabled
    val skipSilence: Flow<Boolean> = settings.skipSilence
    val defaultSpeed: Flow<Float> = settings.defaultSpeed
    val defaultPitch: Flow<Float> = settings.defaultPitch
    val doubleTapSeekSec: Flow<Int> = settings.doubleTapSeekSec
    val longPressSpeed: Flow<Float> = settings.longPressSpeed
    val useTextureView: Flow<Boolean> = settings.useTextureView
    val audioTapMode: Flow<AudioTapMode> = settings.audioTapMode
    val visualizerEnabled: Flow<Boolean> = settings.visualizerEnabled
    val visualizerStyle: Flow<VisualizerStyle> = settings.visualizerStyle
    val visualizerSensitivity: Flow<Float> = settings.visualizerSensitivity
    val playbackPreferences: Flow<PlaybackPreferences> = settings.playbackPreferences
    val hasVaultPin: Flow<Boolean> = settings.hasVaultPin
    val vaultBiometricEnabled: Flow<Boolean> = settings.vaultBiometricEnabled
    val equalizerState: Flow<EqualizerUiState> = settings.equalizerState
    val safeModeEnabled: Flow<Boolean> = settings.safeModeEnabled
    val lastSuccessfulPlaybackMs: Flow<Long> = settings.lastSuccessfulPlaybackMs
    val recycleBinItems: Flow<List<RecycleBinEntity>> = dao.observeRecycleBin()
    val recycleBinUris: Flow<Set<String>> = dao.observeRecycleBin().map { rows ->
        rows.mapTo(mutableSetOf()) { it.uri }
    }
    val playbackHistory: Flow<List<PlaybackHistoryEntity>> = dao.observeHistory()
    val streamHistory: Flow<List<StreamHistoryEntity>> = dao.observeStreamHistory()
    val folderPrefs: Flow<Map<String, FolderPrefEntity>> = dao.observeFolderPrefs().map { rows ->
        rows.associateBy { it.key }
    }

    fun observePlaylistItems(playlistId: Long): Flow<List<MediaItemData>> {
        return dao.observePlaylistItems(playlistId).map { rows ->
            rows.map { it.toMediaItem() }
        }
    }

    suspend fun toggleFavorite(item: MediaItemData, currentlyFavorite: Boolean) {
        if (currentlyFavorite) {
            dao.deleteFavorite(item.uri)
        } else {
            dao.upsertFavorite(
                FavoriteEntity(
                    uri = item.uri,
                    title = item.title,
                    subtitle = item.artistOrFolder,
                    kind = item.kind.name,
                    durationMs = item.durationMs,
                ),
            )
        }
    }

    suspend fun lockMedia(item: MediaItemData) {
        dao.upsertLockedMedia(
            LockedMediaEntity(
                uri = item.uri,
                title = item.title,
                subtitle = item.artistOrFolder,
                kind = item.kind.name,
                durationMs = item.durationMs,
            ),
        )
    }

    suspend fun unlockMedia(uri: String) {
        dao.deleteLockedMedia(uri)
    }

    suspend fun saveMediaTag(tag: MediaTagOverride) {
        dao.upsertMediaTag(
            MediaTagEntity(
                uri = tag.uri,
                title = tag.title.trim(),
                artist = tag.artist.trim(),
                album = tag.album.trim(),
                lyrics = tag.lyrics,
            ),
        )
    }

    suspend fun createPlaylist(name: String): Long {
        val clean = name.trim().ifBlank { return -1L }
        return dao.insertPlaylist(PlaylistEntity(name = clean))
    }

    suspend fun deletePlaylist(playlistId: Long) {
        dao.deletePlaylist(playlistId)
    }

    suspend fun renamePlaylist(playlistId: Long, newName: String) {
        val clean = newName.trim().ifBlank { return }
        dao.renamePlaylist(playlistId, clean)
    }

    suspend fun addToPlaylist(playlistId: Long, item: MediaItemData) {
        dao.upsertPlaylistItem(
            PlaylistItemEntity(
                playlistId = playlistId,
                uri = item.uri,
                title = item.title,
                subtitle = item.artistOrFolder,
                kind = item.kind.name,
                durationMs = item.durationMs,
            ),
        )
    }

    suspend fun removeFromPlaylist(playlistId: Long, uri: String) {
        dao.deletePlaylistItem(playlistId, uri)
    }

    suspend fun saveProgress(uri: String, positionMs: Long, durationMs: Long) {
        if (durationMs <= 0L) return
        val normalizedPos = if (positionMs >= (durationMs * 0.96).toLong()) 0L else positionMs.coerceAtLeast(0L)
        dao.upsertProgress(
            PlaybackProgressEntity(
                uri = uri,
                positionMs = normalizedPos,
                durationMs = durationMs,
            ),
        )
    }

    suspend fun getSavedPosition(uri: String): Long {
        return dao.getProgressPosition(uri) ?: 0L
    }

    suspend fun setThemeMode(mode: ThemeMode) = settings.setThemeMode(mode)
    suspend fun setAccentColor(color: com.example.data.model.AccentColor) = settings.setAccentColor(color)
    suspend fun setDynamicColorEnabled(enabled: Boolean) = settings.setDynamicColorEnabled(enabled)
    suspend fun setFontSizeScale(scale: com.example.data.model.FontSizeScale) = settings.setFontSizeScale(scale)
    suspend fun setBoldTextEnabled(enabled: Boolean) = settings.setBoldTextEnabled(enabled)
    suspend fun setShowTabLabels(enabled: Boolean) = settings.setShowTabLabels(enabled)
    suspend fun setAppLanguage(language: com.example.data.model.AppLanguage) = settings.setAppLanguage(language)
    suspend fun setHdrMode(mode: com.example.data.model.HdrMode) = settings.setHdrMode(mode)
    suspend fun setReplayGainEnabled(enabled: Boolean) = settings.setReplayGainEnabled(enabled)
    suspend fun setBackgroundAudioEnabled(enabled: Boolean) = settings.setBackgroundAudioEnabled(enabled)
    suspend fun addSafTreeUri(uriString: String) = settings.addSafTreeUri(uriString)
    suspend fun removeSafTreeUri(uriString: String) = settings.removeSafTreeUri(uriString)
    suspend fun resetSettingsToDefaults() = settings.resetSettingsToDefaults()
    suspend fun setSubtitleScale(sizeSp: Float) = settings.setSubtitleScale(sizeSp)
    suspend fun setSubtitleBgOpacity(opacity: Float) = settings.setSubtitleBgOpacity(opacity)
    suspend fun setSubtitleTextColorArgb(argb: Long) = settings.setSubtitleTextColorArgb(argb)
    suspend fun setSubtitleDelayMs(delayMs: Long) = settings.setSubtitleDelayMs(delayMs)
    suspend fun setResumeEnabled(enabled: Boolean) = settings.setResumeEnabled(enabled)
    suspend fun setSkipSilence(enabled: Boolean) = settings.setSkipSilence(enabled)
    suspend fun setDefaultSpeed(speed: Float) = settings.setDefaultSpeed(speed)
    suspend fun setDefaultPitch(pitch: Float) = settings.setDefaultPitch(pitch)
    suspend fun setDoubleTapSeekSec(sec: Int) = settings.setDoubleTapSeekSec(sec)
    suspend fun setLongPressSpeed(speed: Float) = settings.setLongPressSpeed(speed)
    suspend fun setUseTextureView(useTexture: Boolean) = settings.setUseTextureView(useTexture)
    suspend fun setAudioTapMode(mode: AudioTapMode) = settings.setAudioTapMode(mode)
    suspend fun setVisualizerEnabled(enabled: Boolean) = settings.setVisualizerEnabled(enabled)
    suspend fun setVisualizerStyle(style: VisualizerStyle) = settings.setVisualizerStyle(style)
    suspend fun setVisualizerSensitivity(sensitivity: Float) = settings.setVisualizerSensitivity(sensitivity)
    suspend fun setPlayWithOtherApps(enabled: Boolean) = settings.setPlayWithOtherApps(enabled)
    suspend fun setGaplessPlayback(enabled: Boolean) = settings.setGaplessPlayback(enabled)
    suspend fun setCrossfadeEnabled(enabled: Boolean) = settings.setCrossfadeEnabled(enabled)
    suspend fun setCrossfadeDurationSec(seconds: Int) = settings.setCrossfadeDurationSec(seconds)
    suspend fun setLivePillEnabled(enabled: Boolean) = settings.setLivePillEnabled(enabled)
    suspend fun setLiveUpdateNotifEnabled(enabled: Boolean) = settings.setLiveUpdateNotifEnabled(enabled)
    suspend fun setCustomVolumeHudEnabled(enabled: Boolean) = settings.setCustomVolumeHudEnabled(enabled)
    suspend fun setShowClockInFullscreen(enabled: Boolean) = settings.setShowClockInFullscreen(enabled)
    suspend fun setShowHiddenFiles(enabled: Boolean) = settings.setShowHiddenFiles(enabled)
    suspend fun setDecoderMode(mode: DecoderMode) = settings.setDecoderMode(mode)
    suspend fun setHudStyle(style: HudStyle) = settings.setHudStyle(style)
    suspend fun setAppLogoOption(option: AppLogoOption) = settings.setAppLogoOption(option)
    suspend fun setAutoCheckUpdates(enabled: Boolean) = settings.setAutoCheckUpdates(enabled)
    suspend fun setUpdateManifestUrl(url: String) = settings.setUpdateManifestUrl(url)
    suspend fun setVaultBiometricEnabled(enabled: Boolean) = settings.setVaultBiometricEnabled(enabled)
    suspend fun setVaultPin(pin: String) = settings.setVaultPin(pin)
    suspend fun verifyVaultPin(pin: String): Boolean = settings.verifyVaultPin(pin)
    suspend fun clearVaultPin() = settings.clearVaultPin()
    suspend fun saveEqualizer(state: EqualizerUiState) = settings.saveEqualizer(state)
    suspend fun getLastSuccessfulPlaybackMs(): Long = settings.getLastSuccessfulPlaybackMs()
    suspend fun setLastSuccessfulPlaybackMs(timestampMs: Long) = settings.setLastSuccessfulPlaybackMs(timestampMs)
    suspend fun setSafeModeEnabled(enabled: Boolean) = settings.setSafeModeEnabled(enabled)
    suspend fun enableSafeModeAndDisableHeavyFeatures() = settings.enableSafeModeAndDisableHeavyFeatures()
    suspend fun disableSafeModeAndRestoreDefaults(nowMs: Long) = settings.disableSafeModeAndRestoreDefaults(nowMs)
    suspend fun setDeveloperOptionsUnlocked(unlocked: Boolean) = settings.setDeveloperOptionsUnlocked(unlocked)
    suspend fun setSlowMainThreadLogEnabled(enabled: Boolean) = settings.setSlowMainThreadLogEnabled(enabled)
    suspend fun setNextEpisodeAutoPlay(enabled: Boolean) = settings.setNextEpisodeAutoPlay(enabled)
    suspend fun setShakeToSkipEnabled(enabled: Boolean) = settings.setShakeToSkipEnabled(enabled)
    suspend fun setAutoResumeOnHeadsetReconnect(enabled: Boolean) = settings.setAutoResumeOnHeadsetReconnect(enabled)

    // Recycle Bin (30-day retention)
    suspend fun moveToRecycleBin(item: MediaItemData) {
        dao.upsertRecycleBinItem(
            RecycleBinEntity(
                uri = item.uri,
                title = item.title,
                subtitle = item.artistOrFolder,
                folderName = item.folderName,
                kind = item.kind.name,
                durationMs = item.durationMs,
                sizeBytes = item.sizeBytes,
            ),
        )
    }

    suspend fun restoreFromRecycleBin(uri: String) = dao.deleteFromRecycleBin(uri)
    suspend fun emptyRecycleBin() = dao.emptyRecycleBin()
    suspend fun purgeExpiredRecycleBin() {
        val thirtyDaysMs = 30L * 24L * 60L * 60L * 1000L
        dao.purgeExpiredRecycleBin(System.currentTimeMillis() - thirtyDaysMs)
    }

    // Video Bookmarks
    fun observeBookmarks(uri: String): Flow<List<VideoBookmarkEntity>> = dao.observeBookmarksForUri(uri)
    suspend fun addBookmark(uri: String, positionMs: Long, label: String) {
        dao.insertBookmark(VideoBookmarkEntity(uri = uri, positionMs = positionMs.coerceAtLeast(0L), label = label.trim().ifBlank { "Bookmark" }))
    }
    suspend fun deleteBookmark(id: Long) = dao.deleteBookmark(id)

    // Playback History
    suspend fun recordHistory(item: MediaItemData) {
        dao.upsertHistory(
            PlaybackHistoryEntity(
                uri = item.uri,
                title = item.title,
                subtitle = item.artistOrFolder,
                folderName = item.folderName,
                kind = item.kind.name,
                durationMs = item.durationMs,
            ),
        )
    }
    suspend fun clearHistory() = dao.clearHistory()

    // Network Stream History
    suspend fun recordStreamHistory(url: String, title: String) {
        val cleanUrl = url.trim()
        if (cleanUrl.isBlank()) return
        dao.upsertStreamHistory(StreamHistoryEntity(url = cleanUrl, title = title.trim().ifBlank { cleanUrl }))
    }
    suspend fun deleteStreamHistory(url: String) = dao.deleteStreamHistory(url)

    // Per-video remembered speed/subtitle/audio
    suspend fun getVideoTrackPrefs(uri: String): VideoTrackPrefsEntity? = dao.getVideoTrackPrefs(uri)
    suspend fun saveVideoSpeed(uri: String, speed: Float) {
        val prev = dao.getVideoTrackPrefs(uri)
        dao.upsertVideoTrackPrefs(
            (prev ?: VideoTrackPrefsEntity(uri = uri)).copy(
                speed = speed.coerceIn(0.25f, 4.0f),
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    // Per-folder sort & EQ preset
    suspend fun saveFolderSort(folderKey: String, sortName: String) {
        val prev = dao.getFolderPref(folderKey)
        dao.upsertFolderPref(
            (prev ?: FolderPrefEntity(key = folderKey)).copy(
                sortOption = sortName,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }
    suspend fun saveFolderEqPreset(folderKey: String, presetName: String) {
        val prev = dao.getFolderPref(folderKey)
        dao.upsertFolderPref(
            (prev ?: FolderPrefEntity(key = folderKey)).copy(
                eqPresetName = presetName,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    private fun FavoriteEntity.toMediaItem(): MediaItemData {
        val mediaKind = runCatching { MediaKind.valueOf(kind) }.getOrDefault(MediaKind.AUDIO)
        return MediaItemData(
            id = uri.hashCode().toLong(),
            uri = uri,
            title = title,
            artistOrFolder = subtitle,
            folderName = "Favorites",
            folderPath = "favorites",
            mimeType = if (mediaKind == MediaKind.VIDEO) "video/*" else "audio/*",
            kind = mediaKind,
            durationMs = durationMs,
            sizeBytes = 0L,
            dateAddedSec = addedAt / 1000L,
        )
    }

    private fun LockedMediaEntity.toMediaItem(): MediaItemData {
        val mediaKind = runCatching { MediaKind.valueOf(kind) }.getOrDefault(MediaKind.VIDEO)
        return MediaItemData(
            id = ("vault_$uri").hashCode().toLong(),
            uri = uri,
            title = title,
            artistOrFolder = subtitle,
            folderName = "Private Vault",
            folderPath = "vault",
            mimeType = if (mediaKind == MediaKind.VIDEO) "video/*" else "audio/*",
            kind = mediaKind,
            durationMs = durationMs,
            sizeBytes = 0L,
            dateAddedSec = lockedAt / 1000L,
        )
    }

    private fun PlaylistItemEntity.toMediaItem(): MediaItemData {
        val mediaKind = runCatching { MediaKind.valueOf(kind) }.getOrDefault(MediaKind.AUDIO)
        return MediaItemData(
            id = (playlistId * 31L + uri.hashCode()),
            uri = uri,
            title = title,
            artistOrFolder = subtitle,
            folderName = "Playlist",
            folderPath = "playlist/$playlistId",
            mimeType = if (mediaKind == MediaKind.VIDEO) "video/*" else "audio/*",
            kind = mediaKind,
            durationMs = durationMs,
            sizeBytes = 0L,
            dateAddedSec = addedAt / 1000L,
        )
    }
}
