package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import androidx.core.content.ContextCompat
import com.example.data.model.MediaItemData
import com.example.data.model.MediaKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import java.io.File
import java.util.ArrayDeque

/**
 * Discovers hidden media files (inside dot-folders or folders containing .nomedia)
 * via either:
 *   Option A: Direct File walk when All Files Access (API 30+) or legacy storage permission (API <= 29) is granted.
 *   Option B: Zero-extra-permission SAF tree URIs picked via ACTION_OPEN_DOCUMENT_TREE.
 *
 * Fully chunked, cancellable, and crash-proof against unreadable directories, symlinks, and huge libraries.
 */
object HiddenMediaScanner {

    private val VIDEO_EXTENSIONS = setOf(
        "mp4", "mkv", "avi", "mov", "webm", "flv", "wmv", "3gp", "3g2", "ts", "mts", "m2ts",
        "m4v", "mpg", "mpeg", "vob", "ogv", "asf", "divx", "f4v",
    )

    private val AUDIO_EXTENSIONS = setOf(
        "mp3", "m4a", "flac", "wav", "aac", "ogg", "opus", "wma", "amr", "mid", "midi",
        "aiff", "aif", "ape", "alac", "ac3", "eac3", "dts", "mka", "wv", "tak", "tta",
    )

    private const val MAX_DEPTH = 10
    private const val MAX_ITEMS_PER_SCAN = 25_000
    private const val CHUNK_SIZE = 200

    fun hasAllFilesAccess(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)
        } else {
            runCatching {
                ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.READ_EXTERNAL_STORAGE,
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            }.getOrDefault(false)
        }
    }

    suspend fun scanAllFilesHiddenChunked(
        context: Context,
        onVideoChunk: suspend (List<MediaItemData>) -> Unit,
        onAudioChunk: suspend (List<MediaItemData>) -> Unit,
    ) = withContext(Dispatchers.IO) {
        if (!hasAllFilesAccess(context)) return@withContext

        val roots = linkedSetOf<File>()
        runCatching {
            Environment.getExternalStorageDirectory()?.takeIf { it.exists() && it.canRead() }?.let {
                roots.add(it)
            }
        }
        // Also discover secondary SD / OTG storage volumes if mounted and readable
        runCatching {
            context.getExternalFilesDirs(null).filterNotNull().forEach { appDir ->
                val abs = appDir.absolutePath
                val marker = abs.indexOf("/Android/")
                if (marker > 0) {
                    val volRoot = File(abs.substring(0, marker))
                    if (volRoot.exists() && volRoot.canRead()) roots.add(volRoot)
                }
            }
        }

        val videoBuf = ArrayList<MediaItemData>(CHUNK_SIZE)
        val audioBuf = ArrayList<MediaItemData>(CHUNK_SIZE)
        val visitedDirs = HashSet<String>()
        val stack = ArrayDeque<Pair<File, Int>>()
        var discovered = 0

        for (root in roots) {
            stack.addLast(root to 0)
        }

        while (stack.isNotEmpty() && discovered < MAX_ITEMS_PER_SCAN) {
            currentCoroutineContext().ensureActive()
            val (dir, depth) = stack.removeLast()
            val canonical = runCatching { dir.canonicalPath }.getOrNull() ?: dir.absolutePath
            if (!visitedDirs.add(canonical)) continue
            if (shouldSkipSystemDir(canonical)) continue

            val children = runCatching { dir.listFiles() }.getOrNull() ?: continue
            val hasNoMedia = children.any { it.name.equals(".nomedia", ignoreCase = true) }
            val dirIsHidden = dir.name.startsWith(".") || hasNoMedia || isPathHidden(canonical)

            for (child in children) {
                currentCoroutineContext().ensureActive()
                if (discovered >= MAX_ITEMS_PER_SCAN) break
                if (child.isDirectory) {
                    if (depth < MAX_DEPTH && !child.name.equals("proc", true) && !child.name.equals("sys", true)) {
                        stack.addLast(child to depth + 1)
                    }
                    continue
                }
                if (!child.isFile || child.length() <= 0L) continue
                val fileIsHidden = dirIsHidden || child.name.startsWith(".")
                // Only emit hidden items here; regular files are already indexed rapidly by MediaStore
                if (!fileIsHidden) continue

                val ext = child.extension.lowercase()
                val kind = when {
                    ext in VIDEO_EXTENSIONS -> MediaKind.VIDEO
                    ext in AUDIO_EXTENSIONS -> MediaKind.AUDIO
                    else -> continue
                }
                val item = buildFileMediaItem(child, kind, ext, isHidden = true)
                discovered++
                if (kind == MediaKind.VIDEO) {
                    videoBuf.add(item)
                    if (videoBuf.size >= CHUNK_SIZE) {
                        onVideoChunk(videoBuf.toList())
                        videoBuf.clear()
                        yield()
                    }
                } else {
                    audioBuf.add(item)
                    if (audioBuf.size >= CHUNK_SIZE) {
                        onAudioChunk(audioBuf.toList())
                        audioBuf.clear()
                        yield()
                    }
                }
            }
        }

        if (videoBuf.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            onVideoChunk(videoBuf.toList())
        }
        if (audioBuf.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            onAudioChunk(audioBuf.toList())
        }
    }

    suspend fun scanSafTreesChunked(
        context: Context,
        treeUris: Set<String>,
        onVideoChunk: suspend (List<MediaItemData>) -> Unit,
        onAudioChunk: suspend (List<MediaItemData>) -> Unit,
    ) = withContext(Dispatchers.IO) {
        if (treeUris.isEmpty()) return@withContext
        val resolver = context.contentResolver
        val videoBuf = ArrayList<MediaItemData>(CHUNK_SIZE)
        val audioBuf = ArrayList<MediaItemData>(CHUNK_SIZE)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        var discovered = 0

        for (rawTree in treeUris) {
            currentCoroutineContext().ensureActive()
            val treeUri = runCatching { Uri.parse(rawTree) }.getOrNull() ?: continue
            val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: continue
            val queue = ArrayDeque<Triple<String, String, Int>>()
            val rootName = rootDocId.substringAfterLast(':').substringAfterLast('/').ifBlank { "Selected Folder" }
            queue.addLast(Triple(rootDocId, rootName, 0))
            val visited = HashSet<String>()

            while (queue.isNotEmpty() && discovered < MAX_ITEMS_PER_SCAN) {
                currentCoroutineContext().ensureActive()
                val (docId, folderName, depth) = queue.removeFirst()
                if (!visited.add(docId)) continue

                val childrenUri = runCatching {
                    DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
                }.getOrNull() ?: continue

                runCatching {
                    resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                        val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                        val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                        val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                        val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                        val modCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                        if (idCol < 0) return@use

                        while (cursor.moveToNext() && discovered < MAX_ITEMS_PER_SCAN) {
                            currentCoroutineContext().ensureActive()
                            val childId = cursor.getString(idCol) ?: continue
                            val name = if (nameCol >= 0) cursor.getString(nameCol) ?: "Media" else "Media"
                            val mime = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty() else ""
                            val size = if (sizeCol >= 0) cursor.getLong(sizeCol).coerceAtLeast(0L) else 0L
                            val lastMod = if (modCol >= 0) cursor.getLong(modCol) / 1000L else 0L

                            if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                                if (depth < MAX_DEPTH) {
                                    queue.addLast(Triple(childId, name, depth + 1))
                                }
                                continue
                            }

                            val ext = name.substringAfterLast('.', "").lowercase()
                            val kind = when {
                                mime.startsWith("video/") || ext in VIDEO_EXTENSIONS -> MediaKind.VIDEO
                                mime.startsWith("audio/") || ext in AUDIO_EXTENSIONS -> MediaKind.AUDIO
                                else -> continue
                            }
                            val docUri = runCatching {
                                DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                            }.getOrNull() ?: continue

                            val isHidden = name.startsWith(".") || folderName.startsWith(".") || childId.contains("/.")
                            val item = MediaItemData(
                                id = docUri.toString().hashCode().toLong(),
                                uri = docUri.toString(),
                                title = name.substringBeforeLast('.').ifBlank { name },
                                artistOrFolder = folderName,
                                folderName = folderName,
                                folderPath = "saf://$rawTree/$folderName",
                                mimeType = mime.ifBlank {
                                    if (kind == MediaKind.VIDEO) "video/${ext.ifBlank { "mp4" }}"
                                    else "audio/${ext.ifBlank { "mpeg" }}"
                                },
                                kind = kind,
                                durationMs = 0L,
                                sizeBytes = size,
                                dateAddedSec = lastMod,
                                isExternal = true,
                                isHidden = isHidden,
                                filePath = childId,
                            )
                            discovered++
                            if (kind == MediaKind.VIDEO) {
                                videoBuf.add(item)
                                if (videoBuf.size >= CHUNK_SIZE) {
                                    onVideoChunk(videoBuf.toList())
                                    videoBuf.clear()
                                    yield()
                                }
                            } else {
                                audioBuf.add(item)
                                if (audioBuf.size >= CHUNK_SIZE) {
                                    onAudioChunk(audioBuf.toList())
                                    audioBuf.clear()
                                    yield()
                                }
                            }
                        }
                    }
                }
            }
        }

        if (videoBuf.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            onVideoChunk(videoBuf.toList())
        }
        if (audioBuf.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            onAudioChunk(audioBuf.toList())
        }
    }

    private fun buildFileMediaItem(
        file: File,
        kind: MediaKind,
        ext: String,
        isHidden: Boolean,
    ): MediaItemData {
        val parent = file.parentFile
        val folderName = parent?.name?.ifBlank { "Hidden" } ?: "Hidden"
        val folderPath = parent?.absolutePath ?: folderName
        val uriString = Uri.fromFile(file).toString()
        val mime = when (kind) {
            MediaKind.VIDEO -> "video/${if (ext == "mkv") "x-matroska" else ext.ifBlank { "mp4" }}"
            MediaKind.AUDIO -> "audio/${if (ext == "mp3") "mpeg" else ext.ifBlank { "mpeg" }}"
        }
        return MediaItemData(
            id = uriString.hashCode().toLong(),
            uri = uriString,
            title = file.nameWithoutExtension.ifBlank { file.name },
            artistOrFolder = folderName,
            folderName = folderName,
            folderPath = folderPath,
            mimeType = mime,
            kind = kind,
            durationMs = 0L,
            sizeBytes = file.length().coerceAtLeast(0L),
            dateAddedSec = (file.lastModified() / 1000L).coerceAtLeast(0L),
            isExternal = true,
            isHidden = isHidden,
            filePath = file.absolutePath,
        )
    }

    private fun isPathHidden(path: String): Boolean {
        return path.split('/').any { seg -> seg.startsWith(".") && seg.length > 1 }
    }

    private fun shouldSkipSystemDir(path: String): Boolean {
        val lower = path.lowercase()
        return lower.endsWith("/android/data") ||
            lower.endsWith("/android/obb") ||
            lower.contains("/android/data/") ||
            lower.contains("/android/obb/") ||
            lower == "/proc" ||
            lower == "/sys" ||
            lower == "/dev"
    }

    fun normalizedDedupKey(item: MediaItemData): String {
        val p = item.filePath?.trim()?.lowercase()
        if (!p.isNullOrBlank()) return "p:$p"
        val decodedUri = runCatching { Uri.decode(item.uri).lowercase() }.getOrDefault(item.uri.lowercase())
        return if (item.sizeBytes > 0L) {
            "f:${item.title.lowercase()}|${item.sizeBytes}|${item.folderName.lowercase()}"
        } else {
            "u:$decodedUri"
        }
    }
}
