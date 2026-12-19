package com.example.data.model

import androidx.compose.runtime.Immutable

enum class MediaKind {
    VIDEO,
    AUDIO,
}

enum class ThemeMode(val label: String) {
    AMOLED("AMOLED"),
    DARK("Dark"),
    LIGHT("Light"),
}

enum class SortOption(val label: String) {
    DATE_DESC("Newest"),
    DATE_ASC("Oldest"),
    NAME_ASC("Name A–Z"),
    DURATION_DESC("Longest"),
    SIZE_DESC("Largest"),
}

enum class AspectResizeMode(val label: String) {
    FIT("Fit"),
    FILL("Stretch"),
    ZOOM("Crop"),
}

@Immutable
data class MediaItemData(
    val id: Long,
    val uri: String,
    val title: String,
    val artistOrFolder: String,
    val folderName: String,
    val folderPath: String,
    val mimeType: String,
    val kind: MediaKind,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val width: Int = 0,
    val height: Int = 0,
    val albumId: Long = 0L,
    val albumArtUri: String? = null,
    val isExternal: Boolean = false,
) {
    val resolutionLabel: String?
        get() = when {
            width >= 3840 || height >= 2160 -> "4K"
            width >= 1920 || height >= 1080 -> "1080p"
            width >= 1280 || height >= 720 -> "720p"
            width > 0 && height > 0 -> "${height}p"
            else -> null
        }

    val extensionLabel: String
        get() = mimeType.substringAfter("/", "").uppercase().takeIf { it.isNotBlank() && it != "*" }
            ?: if (kind == MediaKind.VIDEO) "VIDEO" else "AUDIO"
}

@Immutable
data class MediaFolder(
    val name: String,
    val path: String,
    val items: List<MediaItemData>,
    val kind: MediaKind,
) {
    val count: Int get() = items.size
    val totalSizeBytes: Long get() = items.sumOf { it.sizeBytes }
    val previewUri: String? get() = items.firstOrNull()?.uri
}

@Immutable
data class PlaylistSummary(
    val id: Long,
    val name: String,
    val itemCount: Int,
    val previewUri: String?,
    val createdAt: Long,
)

@Immutable
data class SubtitleTrackInfo(
    val id: String,
    val label: String,
    val language: String?,
    val groupIndex: Int,
    val trackIndex: Int,
    val isSelected: Boolean,
)

@Immutable
data class SubtitleSettings(
    val fontSizeSp: Float = 18f,
    val bgOpacity: Float = 0.55f,
    val bottomPaddingDp: Float = 32f,
    val externalUri: String? = null,
    val externalLabel: String? = null,
    val enabled: Boolean = true,
)

@Immutable
data class EqualizerPreset(
    val name: String,
    val levelsDb: List<Float>, // 5 bands: 60Hz, 230Hz, 910Hz, 3.6kHz, 14kHz (-12..+12)
    val bassBoost: Int, // 0..1000
    val virtualizer: Int, // 0..1000 (clarity/treble spatializer)
)

object EqualizerPresets {
    val BandLabels = listOf("60Hz", "230Hz", "910Hz", "3.6k", "14k")

    val All = listOf(
        EqualizerPreset("Flat", listOf(0f, 0f, 0f, 0f, 0f), 0, 0),
        EqualizerPreset("Bass Boost", listOf(8f, 5f, 0f, 1f, 2f), 700, 220),
        EqualizerPreset("Cinema", listOf(6f, 3f, 2f, 4f, 6f), 520, 680),
        EqualizerPreset("Vocal", listOf(-2f, 1f, 6f, 5f, 2f), 120, 260),
        EqualizerPreset("Rock", listOf(5f, 3f, -1f, 4f, 6f), 450, 320),
        EqualizerPreset("Pop", listOf(-1f, 3f, 5f, 4f, 2f), 300, 250),
        EqualizerPreset("Classical", listOf(4f, 2f, -2f, 3f, 5f), 180, 500),
        EqualizerPreset("Electronic", listOf(7f, 4f, 0f, 3f, 7f), 620, 560),
    )
}

@Immutable
data class EqualizerUiState(
    val enabled: Boolean = false,
    val presetName: String = "Flat",
    val bandLevelsDb: List<Float> = listOf(0f, 0f, 0f, 0f, 0f),
    val bassBoost: Int = 0,
    val virtualizer: Int = 0,
    val hardwareSupported: Boolean = true,
)
