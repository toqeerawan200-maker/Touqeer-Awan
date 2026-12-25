package com.example.player

import android.content.Context
import android.net.Uri
import com.example.data.model.MediaItemData
import com.example.data.model.MediaKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Parses and exports standard M3U/M3U8 playlists completely off the main thread.
 */
object M3uPlaylistHelper {

    suspend fun exportToUri(
        context: Context,
        destUri: Uri,
        items: List<MediaItemData>,
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val content = buildString {
                appendLine("#EXTM3U")
                for (item in items) {
                    val secs = (item.durationMs / 1000L).coerceAtLeast(0L)
                    val safeTitle = item.title.replace('\n', ' ').replace('\r', ' ')
                    appendLine("#EXTINF:$secs,$safeTitle")
                    appendLine(item.uri)
                }
            }
            context.contentResolver.openOutputStream(destUri)?.bufferedWriter(Charsets.UTF_8)?.use { writer ->
                writer.write(content)
            } ?: error("Cannot open destination stream")
            items.size
        }
    }

    suspend fun importFromUri(
        context: Context,
        sourceUri: Uri,
    ): Result<List<MediaItemData>> = withContext(Dispatchers.IO) {
        runCatching {
            val text = context.contentResolver.openInputStream(sourceUri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: error("Cannot open playlist stream")
            parseM3u(text)
        }
    }

    fun parseM3u(rawText: String): List<MediaItemData> {
        val result = ArrayList<MediaItemData>()
        var pendingTitle: String? = null
        var pendingDurationMs = 0L

        for (rawLine in rawText.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            if (line.startsWith("#EXTINF:", ignoreCase = true)) {
                val payload = line.substringAfter(':', "")
                val durToken = payload.substringBefore(',').trim().toLongOrNull() ?: 0L
                pendingDurationMs = (durToken * 1000L).coerceAtLeast(0L)
                pendingTitle = payload.substringAfter(',', "").trim().ifBlank { null }
                continue
            }
            if (line.startsWith("#")) continue

            val parsedUri = runCatching { Uri.parse(line) }.getOrNull() ?: continue
            val scheme = parsedUri.scheme?.lowercase().orEmpty()
            if (scheme.isBlank() && !line.startsWith("/")) continue
            val lower = line.lowercase()
            val isVideo = lower.endsWith(".mp4") || lower.endsWith(".mkv") || lower.endsWith(".m3u8") ||
                lower.endsWith(".webm") || lower.endsWith(".mov") || lower.endsWith(".avi")
            val kind = if (isVideo) MediaKind.VIDEO else MediaKind.AUDIO
            val displayTitle = pendingTitle
                ?: parsedUri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.')
                    ?.takeIf { it.isNotBlank() }
                ?: "Stream ${result.size + 1}"

            result.add(
                MediaItemData(
                    id = line.hashCode().toLong(),
                    uri = line,
                    title = displayTitle,
                    artistOrFolder = if (scheme.startsWith("http")) "Stream" else "Imported Playlist",
                    folderName = if (scheme.startsWith("http")) "Streams" else "Imported",
                    folderPath = scheme.ifBlank { "file" },
                    mimeType = when {
                        lower.endsWith(".m3u8") -> "application/x-mpegURL"
                        isVideo -> "video/*"
                        else -> "audio/*"
                    },
                    kind = kind,
                    durationMs = pendingDurationMs,
                    sizeBytes = 0L,
                    dateAddedSec = System.currentTimeMillis() / 1000L,
                    isExternal = true,
                ),
            )
            pendingTitle = null
            pendingDurationMs = 0L
        }
        return result
    }
}
