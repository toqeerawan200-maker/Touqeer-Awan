package com.example.player

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.example.data.model.MediaItemData
import java.io.File

/**
 * Helper for Share, Delete, and Rename actions respecting Android Scoped Storage (API 30+ IntentSender requests)
 * with graceful fallbacks on older versions and direct File URIs.
 */
object MediaFileOperations {

    fun shareMedia(context: Context, item: MediaItemData): Boolean {
        return runCatching {
            val uri = Uri.parse(item.uri)
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = item.mimeType.ifBlank {
                    if (item.kind == com.example.data.model.MediaKind.VIDEO) "video/*" else "audio/*"
                }
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, item.title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "Share ${item.title}")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    /**
     * Returns an IntentSender to request user-confirmed deletion on API 30+ MediaStore URIs,
     * or null if direct deletion succeeded or wasn't supported.
     */
    fun deleteMedia(
        context: Context,
        item: MediaItemData,
    ): DeleteOutcome {
        val uri = runCatching { Uri.parse(item.uri) }.getOrNull() ?: return DeleteOutcome.Failed("Invalid URI")
        if (uri.scheme.equals("file", ignoreCase = true)) {
            val path = uri.path ?: item.filePath
            if (path.isNullOrBlank()) return DeleteOutcome.Failed("Missing file path")
            val ok = runCatching { File(path).delete() }.getOrDefault(false)
            return if (ok) DeleteOutcome.Deleted else DeleteOutcome.Failed("Could not delete file")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && uri.authority == MediaStore.AUTHORITY) {
            return runCatching {
                val pi = MediaStore.createDeleteRequest(context.contentResolver, listOf(uri))
                DeleteOutcome.NeedsUserConfirmation(pi.intentSender)
            }.getOrElse { err ->
                DeleteOutcome.Failed(err.localizedMessage ?: "Delete request failed")
            }
        }
        return runCatching {
            val rows = context.contentResolver.delete(uri, null, null)
            if (rows > 0) DeleteOutcome.Deleted else DeleteOutcome.Failed("Permission required to delete this item")
        }.getOrElse { err ->
            DeleteOutcome.Failed(err.localizedMessage ?: "Delete failed")
        }
    }

    fun renameMedia(
        context: Context,
        item: MediaItemData,
        newBaseName: String,
    ): RenameOutcome {
        val clean = newBaseName.trim().replace(Regex("[\\\\/:*?\"<>|]"), "")
        if (clean.isBlank()) return RenameOutcome.Failed("Enter a valid name")
        val uri = runCatching { Uri.parse(item.uri) }.getOrNull() ?: return RenameOutcome.Failed("Invalid URI")

        if (uri.scheme.equals("file", ignoreCase = true)) {
            val file = uri.path?.let { File(it) } ?: return RenameOutcome.Failed("Missing file")
            val ext = file.extension
            val targetName = if (ext.isNotBlank()) "$clean.$ext" else clean
            val target = File(file.parentFile ?: return RenameOutcome.Failed("Invalid folder"), targetName)
            val ok = runCatching { file.renameTo(target) }.getOrDefault(false)
            return if (ok) RenameOutcome.Renamed(clean) else RenameOutcome.Failed("Rename failed")
        }

        val ext = item.extensionLabel.lowercase().takeIf { it.length in 2..5 && it != "video" && it != "audio" }
        val displayName = if (ext != null) "$clean.$ext" else clean
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
        }
        return try {
            val updated = context.contentResolver.update(uri, values, null, null)
            if (updated > 0) RenameOutcome.Renamed(clean)
            else RenameOutcome.Failed("Could not rename item")
        } catch (sec: SecurityException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && uri.authority == MediaStore.AUTHORITY) {
                runCatching {
                    val pi = MediaStore.createWriteRequest(context.contentResolver, listOf(uri))
                    RenameOutcome.NeedsUserConfirmation(pi.intentSender, displayName)
                }.getOrElse { RenameOutcome.Failed(sec.localizedMessage ?: "Permission denied") }
            } else {
                RenameOutcome.Failed("Permission denied to rename this file")
            }
        } catch (t: Throwable) {
            RenameOutcome.Failed(t.localizedMessage ?: "Rename failed")
        }
    }

    fun applyConfirmedRename(context: Context, uri: Uri, displayName: String): Boolean {
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            }
            context.contentResolver.update(uri, values, null, null) > 0
        }.getOrDefault(false)
    }

    sealed interface DeleteOutcome {
        data object Deleted : DeleteOutcome
        data class NeedsUserConfirmation(val intentSender: IntentSender) : DeleteOutcome
        data class Failed(val reason: String) : DeleteOutcome
    }

    sealed interface RenameOutcome {
        data class Renamed(val newTitle: String) : RenameOutcome
        data class NeedsUserConfirmation(val intentSender: IntentSender, val pendingDisplayName: String) : RenameOutcome
        data class Failed(val reason: String) : RenameOutcome
    }
}
