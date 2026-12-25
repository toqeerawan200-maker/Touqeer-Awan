package com.example.player

import androidx.compose.runtime.Immutable
import java.io.File

@Immutable
data class SyncedLyricLine(
    val timestampMs: Long,
    val text: String,
)

/**
 * Lightweight, crash-proof LRC synced lyrics parser.
 * Parses standard [mm:ss.xx] or [mm:ss.xxx] tags and supports optional sidecar .lrc discovery.
 */
object LyricsSyncHelper {

    private val TIME_TAG_REGEX = Regex("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]")
    private const val MAX_LYRICS_BYTES = 512 * 1024L

    fun parseLrc(raw: String?): List<SyncedLyricLine> {
        if (raw.isNullOrBlank()) return emptyList()
        val results = mutableListOf<SyncedLyricLine>()
        raw.lineSequence().take(2000).forEach { line ->
            val matches = TIME_TAG_REGEX.findAll(line).toList()
            if (matches.isEmpty()) return@forEach
            val text = line.replace(TIME_TAG_REGEX, "").trim()
            if (text.isEmpty()) return@forEach
            for (m in matches) {
                val mins = m.groupValues[1].toLongOrNull() ?: continue
                val secs = m.groupValues[2].toLongOrNull() ?: continue
                val fracRaw = m.groupValues.getOrNull(3).orEmpty()
                val ms = when (fracRaw.length) {
                    0 -> 0L
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    else -> (fracRaw.take(3).toLongOrNull() ?: 0L)
                }
                val totalMs = mins * 60_000L + secs * 1_000L + ms
                results.add(SyncedLyricLine(totalMs, text))
            }
        }
        return results.sortedBy { it.timestampMs }
    }

    fun tryLoadSidecarLrc(filePath: String?): List<SyncedLyricLine> {
        if (filePath.isNullOrBlank()) return emptyList()
        return runCatching {
            val mediaFile = File(filePath)
            val parent = mediaFile.parentFile ?: return@runCatching emptyList()
            val lrcFile = File(parent, "${mediaFile.nameWithoutExtension}.lrc")
            if (!lrcFile.exists() || !lrcFile.canRead() || lrcFile.length() > MAX_LYRICS_BYTES) {
                return@runCatching emptyList()
            }
            parseLrc(lrcFile.readText(Charsets.UTF_8))
        }.getOrDefault(emptyList())
    }

    fun activeLineIndex(lines: List<SyncedLyricLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var lo = 0
        var hi = lines.lastIndex
        var ans = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (lines[mid].timestampMs <= positionMs) {
                ans = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return ans
    }
}
