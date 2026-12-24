package com.example.player

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

@Immutable
sealed interface UpdateCheckResult {
    data object Idle : UpdateCheckResult
    data object NoUrlConfigured : UpdateCheckResult
    data object Checking : UpdateCheckResult
    data class UpToDate(val currentVersionName: String, val checkedAtMs: Long) : UpdateCheckResult
    data class UpdateAvailable(
        val latestVersionCode: Int,
        val latestVersionName: String,
        val releaseNotes: String,
        val downloadUrl: String,
    ) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

/**
 * Checks a real HTTPS JSON manifest for app updates.
 *
 * Expected JSON format:
 * {
 *   "versionCode": 2,
 *   "versionName": "1.1.0",
 *   "notes": "Bug fixes and improvements",
 *   "downloadUrl": "https://example.com/veloplay-1.1.0.apk"
 * }
 */
object UpdateChecker {

    suspend fun check(
        manifestUrl: String,
        currentVersionCode: Int,
        currentVersionName: String,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val trimmed = manifestUrl.trim()
        if (trimmed.isEmpty()) {
            return@withContext UpdateCheckResult.NoUrlConfigured
        }
        val parsedUrl = runCatching { URL(trimmed) }.getOrNull()
        if (parsedUrl == null || (parsedUrl.protocol != "https" && parsedUrl.protocol != "http")) {
            return@withContext UpdateCheckResult.Error("Invalid URL. Please enter a valid https:// JSON manifest URL.")
        }

        var conn: HttpURLConnection? = null
        try {
            conn = (parsedUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                return@withContext UpdateCheckResult.Error("Update server returned HTTP $code.")
            }
            val body = conn.inputStream.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(4096)
                var total = 0
                val maxBytes = 256 * 1024
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > maxBytes) {
                        return@withContext UpdateCheckResult.Error("Update manifest response is too large.")
                    }
                    out.write(buf, 0, read)
                }
                String(out.toByteArray(), Charsets.UTF_8)
            }
            val json = JSONObject(body)
            val remoteCode = json.optInt("versionCode", -1)
            val remoteName = json.optString("versionName", "").ifBlank { "v$remoteCode" }
            val notes = json.optString("notes", "").ifBlank { "Performance and stability improvements." }
            val downloadUrl = json.optString("downloadUrl", "").trim()

            if (remoteCode <= 0) {
                return@withContext UpdateCheckResult.Error("Manifest missing valid \"versionCode\" integer.")
            }
            if (remoteCode > currentVersionCode) {
                UpdateCheckResult.UpdateAvailable(
                    latestVersionCode = remoteCode,
                    latestVersionName = remoteName,
                    releaseNotes = notes,
                    downloadUrl = downloadUrl,
                )
            } else {
                UpdateCheckResult.UpToDate(
                    currentVersionName = currentVersionName,
                    checkedAtMs = System.currentTimeMillis(),
                )
            }
        } catch (t: Throwable) {
            UpdateCheckResult.Error(t.localizedMessage ?: "Unable to check for updates right now.")
        } finally {
            runCatching { conn?.disconnect() }
        }
    }
}
