package com.example.data.repository

import com.example.data.local.FavoriteEntity
import com.example.data.local.LibraryDao
import com.example.data.local.PlaybackProgressEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistItemEntity
import com.example.data.local.SettingsStore
import com.example.data.model.EqualizerUiState
import com.example.data.model.MediaItemData
import com.example.data.model.MediaKind
import com.example.data.model.PlaylistSummary
import com.example.data.model.SubtitleSettings
import com.example.data.model.ThemeMode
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
    val defaultSpeed: Flow<Float> = settings.defaultSpeed
    val equalizerState: Flow<EqualizerUiState> = settings.equalizerState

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
        // If essentially finished (>= 96%), reset saved position so replay starts fresh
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
    suspend fun setSubtitleScale(sizeSp: Float) = settings.setSubtitleScale(sizeSp)
    suspend fun setSubtitleBgOpacity(opacity: Float) = settings.setSubtitleBgOpacity(opacity)
    suspend fun setResumeEnabled(enabled: Boolean) = settings.setResumeEnabled(enabled)
    suspend fun setDefaultSpeed(speed: Float) = settings.setDefaultSpeed(speed)
    suspend fun saveEqualizer(state: EqualizerUiState) = settings.saveEqualizer(state)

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
