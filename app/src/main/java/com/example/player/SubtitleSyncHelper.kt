package com.example.player

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/**
 * Shifts external SRT / WebVTT subtitle timestamps by [delayMs] off the main thread
 * and writes a cached synced file that ExoPlayer can reload immediately so timing
 * adjustments truly shift cues earlier or later.
 */
object SubtitleSyncHelper {

    private val srtTimeRegex = Regex(
        """(\d{2}):(\d{2}):(\d{2}),(\d{3})\s*-->\s*(\d{2}):(\d{2}):(\d{2}),(\d{3})""",
    )
    private val vttTimeRegex = Regex(
        """(\d{2}):(\d{2}):(\d{2})\.(\d{3})\s*-->\s*(\d{2}):(\d{2}):(\d{2})\.(\d{3})""",
    )
    private val vttShortTimeRegex = Regex(
        """(?<!\d:)(\d{2}):(\d{2})\.(\d{3})\s*-->\s*(\d{2}):(\d{2})\.(\d{3})""",
    )

    suspend fun createShiftedSubtitleUri(
        context: Context,
        sourceUri: Uri,
        displayName: String,
        delayMs: Long,
    ): Uri = withContext(Dispatchers.IO) {
        if (delayMs == 0L) return@withContext sourceUri
        val lower = displayName.lowercase(Locale.US)
        val isVtt = lower.endsWith(".vtt")
        val isSrt = lower.endsWith(".srt")
        if (!isVtt && !isSrt) return@withContext sourceUri

        runCatching {
            val bytes = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                val maxBytes = 4 * 1024 * 1024
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > maxBytes) return@withContext sourceUri
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            } ?: return@withContext sourceUri
            val raw = String(bytes, Charsets.UTF_8)

            val shifted = if (isVtt) shiftVtt(raw, delayMs) else shiftSrt(raw, delayMs)
            val cacheDir = File(context.cacheDir, "subtitles").apply { mkdirs() }
            val ext = if (isVtt) "vtt" else "srt"
            val outFile = File(cacheDir, "synced_${sourceUri.hashCode()}_$delayMs.$ext")
            outFile.writeText(shifted, Charsets.UTF_8)
            Uri.fromFile(outFile)
        }.getOrDefault(sourceUri)
    }

    private fun shiftSrt(input: String, delayMs: Long): String {
        return srtTimeRegex.replace(input) { m ->
            val start = toMs(m.groupValues[1], m.groupValues[2], m.groupValues[3], m.groupValues[4]) + delayMs
            val end = toMs(m.groupValues[5], m.groupValues[6], m.groupValues[7], m.groupValues[8]) + delayMs
            "${formatSrt(start)} --> ${formatSrt(end)}"
        }
    }

    private fun shiftVtt(input: String, delayMs: Long): String {
        val fullShifted = vttTimeRegex.replace(input) { m ->
            val start = toMs(m.groupValues[1], m.groupValues[2], m.groupValues[3], m.groupValues[4]) + delayMs
            val end = toMs(m.groupValues[5], m.groupValues[6], m.groupValues[7], m.groupValues[8]) + delayMs
            "${formatVtt(start)} --> ${formatVtt(end)}"
        }
        return vttShortTimeRegex.replace(fullShifted) { m ->
            val start = toMs("0", m.groupValues[1], m.groupValues[2], m.groupValues[3]) + delayMs
            val end = toMs("0", m.groupValues[4], m.groupValues[5], m.groupValues[6]) + delayMs
            "${formatVtt(start)} --> ${formatVtt(end)}"
        }
    }

    private fun toMs(h: String, m: String, s: String, ms: String): Long {
        return (h.toLongOrNull() ?: 0L) * 3_600_000L +
            (m.toLongOrNull() ?: 0L) * 60_000L +
            (s.toLongOrNull() ?: 0L) * 1_000L +
            (ms.toLongOrNull() ?: 0L)
    }

    private fun formatSrt(rawMs: Long): String {
        val clamped = rawMs.coerceAtLeast(0L)
        val h = clamped / 3_600_000L
        val m = (clamped % 3_600_000L) / 60_000L
        val s = (clamped % 60_000L) / 1_000L
        val ms = clamped % 1_000L
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", h, m, s, ms)
    }

    private fun formatVtt(rawMs: Long): String {
        val clamped = rawMs.coerceAtLeast(0L)
        val h = clamped / 3_600_000L
        val m = (clamped % 3_600_000L) / 60_000L
        val s = (clamped % 60_000L) / 1_000L
        val ms = clamped % 1_000L
        return String.format(Locale.US, "%02d:%02d:%02d.%03d", h, m, s, ms)
    }
}
