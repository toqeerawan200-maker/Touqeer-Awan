package com.example.player

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer

data class AudioConversionResult(
    val outputUri: String,
    val outputDisplayName: String,
    val mimeType: String,
    val durationMs: Long,
    val sizeBytes: Long,
)

/**
 * Fast, real on-device Video -> Audio extractor using Android's native
 * MediaExtractor + MediaMuxer (zero external native libraries).
 *
 * Extracts the audio stream losslessly into an .m4a (AAC) file saved inside
 * Music/VeloPlay so it immediately appears in the user's Music library.
 */
object VideoToAudioConverter {

    suspend fun extractAudio(
        context: Context,
        sourceUri: Uri,
        baseTitle: String,
        onProgress: (Float) -> Unit,
    ): Result<AudioConversionResult> = withContext(Dispatchers.IO) {
        runCatching {
            val safeBase = baseTitle
                .replace(Regex("[^a-zA-Z0-9_\\- ]"), "")
                .trim()
                .take(40)
                .ifBlank { "VeloAudio" }
            val fileName = "${safeBase}_${System.currentTimeMillis() % 100000}.m4a"
            val tempFile = File(context.cacheDir, "conv_${System.currentTimeMillis()}.m4a")

            val extractor = MediaExtractor()
            var muxer: MediaMuxer? = null
            var muxerStarted = false
            var durationUs = 0L

            try {
                extractor.setDataSource(context, sourceUri, null)

                var audioTrackIndex = -1
                var selectedFormat: MediaFormat? = null
                for (i in 0 until extractor.trackCount) {
                    val format = extractor.getTrackFormat(i)
                    val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (mime.startsWith("audio/")) {
                        // Prefer AAC/MP4-compatible stream first when multiple tracks exist
                        if (audioTrackIndex == -1 || mime == MediaFormat.MIMETYPE_AUDIO_AAC) {
                            audioTrackIndex = i
                            selectedFormat = format
                            if (mime == MediaFormat.MIMETYPE_AUDIO_AAC) break
                        }
                    }
                }

                require(audioTrackIndex >= 0 && selectedFormat != null) {
                    "No compatible audio track found in this video."
                }

                val mime = selectedFormat.getString(MediaFormat.KEY_MIME).orEmpty()
                require(mime == MediaFormat.MIMETYPE_AUDIO_AAC || mime == "audio/mp4a-latm" || mime == "audio/mpeg") {
                    "Audio codec ($mime) is not supported for direct lossless extraction."
                }

                extractor.selectTrack(audioTrackIndex)
                if (selectedFormat.containsKey(MediaFormat.KEY_DURATION)) {
                    durationUs = selectedFormat.getLong(MediaFormat.KEY_DURATION).coerceAtLeast(1L)
                }

                muxer = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                val outTrackIndex = muxer.addTrack(selectedFormat)
                muxer.start()
                muxerStarted = true

                val maxInputSize = if (selectedFormat.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                    selectedFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE).coerceIn(64 * 1024, 2 * 1024 * 1024)
                } else {
                    512 * 1024
                }
                var buffer = ByteBuffer.allocate(maxInputSize)
                val bufferInfo = MediaCodec.BufferInfo()
                var lastProgressPct = -1

                while (true) {
                    currentCoroutineContext().ensureActive()
                    val upcomingSize = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        extractor.sampleSize
                    } else -1L
                    if (upcomingSize > buffer.capacity() && upcomingSize <= 8L * 1024L * 1024L) {
                        buffer = ByteBuffer.allocate(upcomingSize.toInt() + 16 * 1024)
                    }
                    buffer.clear()
                    bufferInfo.offset = 0
                    val sampleSize = extractor.readSampleData(buffer, 0)
                    if (sampleSize < 0) break

                    bufferInfo.size = sampleSize
                    bufferInfo.presentationTimeUs = extractor.sampleTime.coerceAtLeast(0L)
                    @Suppress("WrongConstant")
                    bufferInfo.flags = extractor.sampleFlags

                    muxer.writeSampleData(outTrackIndex, buffer, bufferInfo)
                    extractor.advance()

                    if (durationUs > 0L) {
                        val frac = (bufferInfo.presentationTimeUs.toFloat() / durationUs.toFloat()).coerceIn(0f, 1f)
                        val pct = (frac * 100).toInt()
                        if (pct != lastProgressPct) {
                            lastProgressPct = pct
                            onProgress(frac)
                        }
                    }
                }

                onProgress(1f)
                muxer.stop()
                muxerStarted = false
                muxer.release()
                muxer = null

                // Publish cleanly into MediaStore Music/VeloPlay
                val outSize = tempFile.length()
                val values = ContentValues().apply {
                    put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Audio.Media.TITLE, safeBase)
                    put(MediaStore.Audio.Media.MIME_TYPE, "audio/mp4")
                    put(MediaStore.Audio.Media.IS_MUSIC, 1)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(
                            MediaStore.Audio.Media.RELATIVE_PATH,
                            "${Environment.DIRECTORY_MUSIC}/VeloPlay",
                        )
                        put(MediaStore.Audio.Media.IS_PENDING, 1)
                    }
                }

                val resolver = context.contentResolver
                val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                }
                val destUri = resolver.insert(collection, values)
                    ?: error("Could not create destination audio file in Music/VeloPlay.")

                try {
                    resolver.openOutputStream(destUri)?.use { out ->
                        FileInputStream(tempFile).use { input ->
                            input.copyTo(out)
                        }
                    } ?: error("Could not write extracted audio file.")

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        values.clear()
                        values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                        resolver.update(destUri, values, null, null)
                    }
                } catch (writeErr: Throwable) {
                    runCatching { resolver.delete(destUri, null, null) }
                    throw writeErr
                }

                AudioConversionResult(
                    outputUri = destUri.toString(),
                    outputDisplayName = fileName,
                    mimeType = "audio/mp4",
                    durationMs = durationUs / 1000L,
                    sizeBytes = outSize,
                )
            } finally {
                if (muxerStarted) {
                    runCatching { muxer?.stop() }
                }
                runCatching { muxer?.release() }
                runCatching { extractor.release() }
                runCatching { if (tempFile.exists()) tempFile.delete() }
            }
        }
    }
}
