package com.example.data.repository

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.example.data.model.MediaFolder
import com.example.data.model.MediaItemData
import com.example.data.model.MediaKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield

class MediaStoreScanner(private val context: Context) {

    suspend fun scanVideos(includeHiddenFiles: Boolean = false): List<MediaItemData> {
        val all = mutableListOf<MediaItemData>()
        scanVideosChunked(includeHiddenFiles = includeHiddenFiles) { batch -> all.addAll(batch) }
        return all
    }

    suspend fun scanVideosChunked(
        batchSize: Int = 200,
        includeHiddenFiles: Boolean = false,
        onChunk: suspend (List<MediaItemData>) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val safeBatch = batchSize.coerceIn(20, 250)
        val buffer = ArrayList<MediaItemData>(safeBatch)
        val collection: Uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.TITLE)
            add(MediaStore.Video.Media.DURATION)
            add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.DATE_ADDED)
            add(MediaStore.Video.Media.MIME_TYPE)
            add(MediaStore.Video.Media.WIDTH)
            add(MediaStore.Video.Media.HEIGHT)
            add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Video.Media.DATA)
            }
        }.toTypedArray()

        val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"

        runCatching {
            context.contentResolver.query(collection, projection, null, null, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndex(MediaStore.Video.Media._ID)
                if (idCol < 0) return@use
                val nameCol = cursor.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
                val titleCol = cursor.getColumnIndex(MediaStore.Video.Media.TITLE)
                val durCol = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndex(MediaStore.Video.Media.SIZE)
                val dateCol = cursor.getColumnIndex(MediaStore.Video.Media.DATE_ADDED)
                val mimeCol = cursor.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
                val widthCol = cursor.getColumnIndex(MediaStore.Video.Media.WIDTH)
                val heightCol = cursor.getColumnIndex(MediaStore.Video.Media.HEIGHT)
                val bucketCol = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
                } else {
                    @Suppress("DEPRECATION")
                    cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                }

                while (cursor.moveToNext()) {
                    currentCoroutineContext().ensureActive()
                    val item = runCatching {
                        val id = cursor.getLong(idCol)
                        if (id <= 0L) return@runCatching null
                        val contentUri = ContentUris.withAppendedId(
                            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                            id,
                        )
                        val uriString = contentUri.toString()
                        if (uriString.isBlank()) return@runCatching null
                        val displayName = if (nameCol >= 0) cursor.getString(nameCol) else null
                        val rawTitle = if (titleCol >= 0) cursor.getString(titleCol) else null
                        val title = displayName?.substringBeforeLast(".")
                            ?.takeIf { it.isNotBlank() }
                            ?: rawTitle?.takeIf { it.isNotBlank() }
                            ?: "Video $id"
                        val rawPath = if (pathCol >= 0) cursor.getString(pathCol).orEmpty() else ""
                        val hiddenEntry = isHiddenMediaEntry(displayName, rawTitle, rawPath)
                        if (!includeHiddenFiles && hiddenEntry) {
                            return@runCatching null
                        }
                        val folderPath = rawPath.trimEnd('/').ifBlank { "Internal Storage" }
                        val bucket = if (bucketCol >= 0) cursor.getString(bucketCol) else null
                        val folderName = bucket?.takeIf { it.isNotBlank() }
                            ?: folderPath.substringAfterLast('/').ifBlank { "Videos" }

                        val duration = if (durCol >= 0) cursor.getLong(durCol).coerceAtLeast(0L) else 0L
                        val size = if (sizeCol >= 0) cursor.getLong(sizeCol).coerceAtLeast(0L) else 0L
                        val dateAdded = if (dateCol >= 0) cursor.getLong(dateCol) else 0L
                        val mime = if (mimeCol >= 0) cursor.getString(mimeCol) ?: "video/mp4" else "video/mp4"
                        val width = if (widthCol >= 0) cursor.getInt(widthCol).coerceAtLeast(0) else 0
                        val height = if (heightCol >= 0) cursor.getInt(heightCol).coerceAtLeast(0) else 0

                        MediaItemData(
                            id = id,
                            uri = uriString,
                            title = title,
                            artistOrFolder = folderName,
                            folderName = folderName,
                            folderPath = folderPath,
                            mimeType = mime,
                            kind = MediaKind.VIDEO,
                            durationMs = duration,
                            sizeBytes = size,
                            dateAddedSec = dateAdded,
                            width = width,
                            height = height,
                            isHidden = hiddenEntry,
                            filePath = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) rawPath.takeIf { it.isNotBlank() } else "$folderPath/${displayName.orEmpty()}".takeIf { it.isNotBlank() },
                        )
                    }.getOrNull() ?: continue

                    buffer.add(item)
                    if (buffer.size >= safeBatch) {
                        onChunk(buffer.toList())
                        buffer.clear()
                        yield()
                    }
                }
            }
        }.onFailure { err ->
            if (err is kotlinx.coroutines.CancellationException) throw err
        }
        if (buffer.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            onChunk(buffer.toList())
        }
    }

    suspend fun scanAudio(includeHiddenFiles: Boolean = false): List<MediaItemData> {
        val all = mutableListOf<MediaItemData>()
        scanAudioChunked(includeHiddenFiles = includeHiddenFiles) { batch -> all.addAll(batch) }
        return all
    }

    suspend fun scanAudioChunked(
        batchSize: Int = 200,
        includeHiddenFiles: Boolean = false,
        onChunk: suspend (List<MediaItemData>) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val safeBatch = batchSize.coerceIn(20, 250)
        val buffer = ArrayList<MediaItemData>(safeBatch)
        val collection: Uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Audio.Media.DATA)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.DURATION} > 10000"
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        runCatching {
            context.contentResolver.query(collection, projection, selection, null, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndex(MediaStore.Audio.Media._ID)
                if (idCol < 0) return@use
                val nameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                val albumIdCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
                val durCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
                val dateCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                val mimeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                val bucketCol = cursor.getColumnIndex(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
                val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else {
                    @Suppress("DEPRECATION")
                    cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                }

                while (cursor.moveToNext()) {
                    currentCoroutineContext().ensureActive()
                    val item = runCatching {
                        val id = cursor.getLong(idCol)
                        if (id <= 0L) return@runCatching null
                        val contentUri = ContentUris.withAppendedId(
                            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                            id,
                        )
                        val uriString = contentUri.toString()
                        if (uriString.isBlank()) return@runCatching null
                        val rawTitle = if (titleCol >= 0) cursor.getString(titleCol) else null
                        val displayName = if (nameCol >= 0) cursor.getString(nameCol) else null
                        val title = rawTitle?.takeIf { it.isNotBlank() && it != "<unknown>" }
                            ?: displayName?.substringBeforeLast(".")?.takeIf { it.isNotBlank() }
                            ?: "Track $id"
                        val rawArtist = if (artistCol >= 0) cursor.getString(artistCol) else null
                        val artist = rawArtist?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Unknown Artist"
                        val albumId = if (albumIdCol >= 0) cursor.getLong(albumIdCol).coerceAtLeast(0L) else 0L
                        val albumArtUri = if (albumId > 0L) {
                            runCatching {
                                ContentUris.withAppendedId(
                                    Uri.parse("content://media/external/audio/albumart"),
                                    albumId,
                                ).toString()
                            }.getOrNull()
                        } else null

                        val rawPath = if (pathCol >= 0) cursor.getString(pathCol).orEmpty() else ""
                        val hiddenEntry = isHiddenMediaEntry(displayName, rawTitle, rawPath)
                        if (!includeHiddenFiles && hiddenEntry) {
                            return@runCatching null
                        }
                        val folderPath = rawPath.trimEnd('/').ifBlank { "Music" }
                        val bucket = if (bucketCol >= 0) cursor.getString(bucketCol) else null
                        val folderName = bucket?.takeIf { it.isNotBlank() }
                            ?: folderPath.substringAfterLast('/').ifBlank { "Music" }

                        val duration = if (durCol >= 0) cursor.getLong(durCol).coerceAtLeast(0L) else 0L
                        val size = if (sizeCol >= 0) cursor.getLong(sizeCol).coerceAtLeast(0L) else 0L
                        val dateAdded = if (dateCol >= 0) cursor.getLong(dateCol) else 0L
                        val mime = if (mimeCol >= 0) cursor.getString(mimeCol) ?: "audio/mpeg" else "audio/mpeg"

                        MediaItemData(
                            id = id,
                            uri = uriString,
                            title = title,
                            artistOrFolder = artist,
                            folderName = folderName,
                            folderPath = folderPath,
                            mimeType = mime,
                            kind = MediaKind.AUDIO,
                            durationMs = duration,
                            sizeBytes = size,
                            dateAddedSec = dateAdded,
                            albumId = albumId,
                            albumArtUri = albumArtUri,
                            isHidden = hiddenEntry,
                            filePath = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) rawPath.takeIf { it.isNotBlank() } else "$folderPath/${displayName.orEmpty()}".takeIf { it.isNotBlank() },
                        )
                    }.getOrNull() ?: continue

                    buffer.add(item)
                    if (buffer.size >= safeBatch) {
                        onChunk(buffer.toList())
                        buffer.clear()
                        yield()
                    }
                }
            }
        }.onFailure { err ->
            if (err is kotlinx.coroutines.CancellationException) throw err
        }
        if (buffer.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            onChunk(buffer.toList())
        }
    }

    private fun isHiddenMediaEntry(displayName: String?, title: String?, rawPath: String): Boolean {
        if (displayName?.startsWith(".") == true) return true
        if (title?.startsWith(".") == true) return true
        if (rawPath.startsWith(".") || rawPath.contains("/.")) return true
        return false
    }

    fun groupByFolder(items: List<MediaItemData>, kind: MediaKind): List<MediaFolder> {
        return items
            .groupBy { it.folderName }
            .map { (name, list) ->
                MediaFolder(
                    name = name,
                    path = list.firstOrNull()?.folderPath ?: name,
                    items = list,
                    kind = kind,
                    containsHidden = list.any { it.isHidden },
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    fun resolveDocumentDisplayName(uri: Uri): String {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = c.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "Media File"
    }

    fun buildExternalMediaItem(uri: Uri, forceKind: MediaKind? = null): MediaItemData {
        val name = runCatching { resolveDocumentDisplayName(uri) }.getOrDefault("Media File")
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
            ?: when (name.substringAfterLast('.', "").lowercase()) {
                "mp3", "m4a", "wav", "flac", "aac", "ogg", "opus" -> "audio/*"
                "m3u8" -> "application/x-mpegURL"
                else -> "video/*"
            }
        val kind = forceKind ?: if (mime.startsWith("audio/")) MediaKind.AUDIO else MediaKind.VIDEO
        return MediaItemData(
            id = uri.toString().hashCode().toLong(),
            uri = uri.toString(),
            title = name.substringBeforeLast('.').ifBlank { name },
            artistOrFolder = if (uri.scheme?.startsWith("http") == true) "Network Stream" else "Opened File",
            folderName = if (uri.scheme?.startsWith("http") == true) "Streams" else "Opened Files",
            folderPath = uri.scheme ?: "external",
            mimeType = mime,
            kind = kind,
            durationMs = 0L,
            sizeBytes = 0L,
            dateAddedSec = System.currentTimeMillis() / 1000L,
            isExternal = true,
        )
    }
}
