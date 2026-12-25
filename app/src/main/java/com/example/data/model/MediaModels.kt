package com.example.data.model

import androidx.compose.runtime.Immutable

enum class MediaKind {
    VIDEO,
    AUDIO,
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED"),
}

enum class AccentColor(val label: String, val swatchArgb: Long) {
    EMERALD("Emerald", 0xFF10B981L),
    TEAL("Teal", 0xFF14B8A6L),
    GOLD("Gold", 0xFFD4AF37L),
    BLUE("Blue", 0xFF3B82F6L),
    ROSE("Rose", 0xFFF43F5EL),
}

enum class FontSizeScale(val label: String, val scale: Float) {
    SMALL("Small", 0.90f),
    DEFAULT("Default", 1.00f),
    LARGE("Large", 1.12f),
    EXTRA_LARGE("Extra Large", 1.24f),
}

enum class AppLanguage(val label: String, val nativeLabel: String, val tag: String) {
    SYSTEM("System Default", "System", ""),
    EN("English", "English", "en"),
    UR("Urdu", "اردو", "ur"),
    AR("Arabic", "العربية", "ar"),
    HI("Hindi", "हिन्दी", "hi"),
}

enum class HdrMode(val label: String) {
    AUTO("Auto"),
    FORCE_SDR("Always tone-map to SDR"),
    OFF("Off"),
}

enum class AudioTapMode(val label: String) {
    CLASSIC("Play / Pause"),
    NEXT_PREV("Next / Prev Tap"),
}

enum class VisualizerStyle(val label: String, val urduLabel: String) {
    RADIAL("Radial Halo", "Radial Halo"),
    BARS("Spectrum Bars", "Spectrum Bars"),
    MIRROR_WAVE("Mirror Wave", "Mirror Wave"),
    RIBBON("Smooth Ribbon", "Smooth Ribbon"),
}

enum class DecoderMode(val label: String, val urduLabel: String) {
    AUTO("HW+ Auto", "HW+ Auto"),
    HARDWARE("Hardware (HW)", "Hardware (HW)"),
    SOFTWARE("Software (SW)", "Software (SW)"),
}

enum class HudStyle(val label: String, val urduLabel: String) {
    EDGE_CAPSULE("Edge Capsules", "Edge Capsules"),
    MINIMAL_PILL("Minimal Pill", "Minimal Pill"),
    CLASSIC_CENTER("Classic Center", "Classic Center"),
}

enum class AppLogoOption(val label: String, val urduLabel: String, val subtitle: String) {
    EMERALD_GOLD("Emerald & Gold", "Emerald & Gold", "Modern acoustic mark"),
    OBSIDIAN_PRISM("Obsidian Prism", "Obsidian Prism", "Glass prism equalizer"),
    SAPPHIRE_WAVE("Sapphire Wave", "Sapphire Wave", "Acoustic aperture ring"),
    LEGACY_CRESCENT("Classic Emblem", "Classic Emblem", "Original VeloPlay mark"),
}

@Immutable
data class PlaybackPreferences(
    val playWithOtherApps: Boolean = false,
    val gaplessPlayback: Boolean = true,
    val crossfadeEnabled: Boolean = false,
    val crossfadeDurationSec: Int = 4, // 1..12s
    val livePillEnabled: Boolean = true,
    val liveUpdateNotifEnabled: Boolean = true,
    val customVolumeHudEnabled: Boolean = true,
    val showClockInFullscreen: Boolean = false,
    val showHiddenFiles: Boolean = false,
    val decoderMode: DecoderMode = DecoderMode.AUTO,
    val hudStyle: HudStyle = HudStyle.EDGE_CAPSULE,
    val appLogoOption: AppLogoOption = AppLogoOption.EMERALD_GOLD,
    val autoCheckUpdates: Boolean = true,
    val updateManifestUrl: String = "",
    // New M3 redesign / Language / HDR / Library preferences
    val accentColor: AccentColor = AccentColor.EMERALD,
    val dynamicColorEnabled: Boolean = false,
    val fontSizeScale: FontSizeScale = FontSizeScale.DEFAULT,
    val boldTextEnabled: Boolean = true,
    val showTabLabels: Boolean = true,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val hdrMode: HdrMode = HdrMode.AUTO,
    val replayGainEnabled: Boolean = true,
    val safTreeUris: Set<String> = emptySet(),
    val backgroundAudioEnabled: Boolean = true,
    // ANR diagnostics & hidden developer options
    val developerOptionsUnlocked: Boolean = false,
    val slowMainThreadLogEnabled: Boolean = false,
    // Phase 5 playback ergonomics
    val nextEpisodeAutoPlay: Boolean = true,
    val shakeToSkipEnabled: Boolean = false,
    val autoResumeOnHeadsetReconnect: Boolean = false,
) {
    val crossfadeDurationMs: Long get() = crossfadeDurationSec.coerceIn(1, 12) * 1000L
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
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3"),
}

enum class ReverbPreset(val label: String, val presetId: Short) {
    NONE("Off", 0),
    SMALL_ROOM("Room", 1),
    MEDIUM_ROOM("Studio", 2),
    LARGE_ROOM("Hall", 3),
    LARGE_HALL("Arena", 5),
    PLATE("Plate", 6),
}

@Immutable
data class MediaTagOverride(
    val uri: String,
    val title: String,
    val artist: String,
    val album: String,
    val lyrics: String,
)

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
    val isHidden: Boolean = false,
    val isHdr: Boolean = false,
    val hdrLabel: String? = null,
    val bitrateKbps: Int = 0,
    val codecLabel: String? = null,
    val filePath: String? = null,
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
        get() {
            val fromPath = filePath?.substringAfterLast('.', "")?.uppercase()?.takeIf { it.length in 2..5 }
            val fromMime = mimeType.substringAfter("/", "").uppercase().takeIf { it.isNotBlank() && it != "*" }
            return fromPath ?: fromMime ?: if (kind == MediaKind.VIDEO) "VIDEO" else "AUDIO"
        }
}

@Immutable
data class MediaFolder(
    val name: String,
    val path: String,
    val items: List<MediaItemData>,
    val kind: MediaKind,
    val containsHidden: Boolean = false,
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
data class AudioTrackInfo(
    val id: String,
    val label: String,
    val language: String?,
    val channels: Int,
    val sampleRate: Int,
    val groupIndex: Int,
    val trackIndex: Int,
    val isSelected: Boolean,
)

@Immutable
data class SubtitleSettings(
    val fontSizeSp: Float = 18f,
    val bgOpacity: Float = 0.55f,
    val textColorArgb: Long = 0xFFFFFFFFL,
    val bottomPaddingDp: Float = 32f,
    val delayMs: Long = 0L,
    val externalUri: String? = null,
    val externalLabel: String? = null,
    val enabled: Boolean = true,
)

@Immutable
data class VideoFilterSettings(
    val brightnessAdjust: Float = 0f, // -0.5 .. +0.5 overlay lift/dim
    val warmthFilter: Float = 0f,     // 0f .. 0.42f night eye-care amber tint
    val mirrored: Boolean = false,
)

@Immutable
data class EqualizerPreset(
    val name: String,
    // 10 bands: 31Hz, 62Hz, 125Hz, 250Hz, 500Hz, 1k, 2k, 4k, 8k, 16k (-15..+15 dB)
    val levelsDb: List<Float>,
    val bassBoost: Int,    // 0..1000
    val virtualizer: Int,  // 0..1000
    val preampDb: Float = 0f,
    val reverbPreset: ReverbPreset = ReverbPreset.NONE,
)

object EqualizerPresets {
    val BandLabels = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")
    val BandCount = BandLabels.size

    val All = listOf(
        EqualizerPreset("Flat", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f), 0, 0, 0f),
        EqualizerPreset("Ultra Bass", listOf(12f, 11f, 9f, 5f, 1f, 0f, 1f, 2f, 3f, 4f), 950, 320, 2f),
        EqualizerPreset("Cinema 3D", listOf(9f, 8f, 5f, 2f, 1f, 3f, 6f, 7f, 8f, 9f), 760, 880, 2.5f, ReverbPreset.LARGE_ROOM),
        EqualizerPreset("Loudness MAX", listOf(10f, 9f, 7f, 5f, 5f, 6f, 7f, 8f, 10f, 11f), 820, 560, 6f),
        EqualizerPreset("Turbo Vocal", listOf(-4f, -3f, -1f, 2f, 6f, 9f, 10f, 8f, 4f, 1f), 150, 340, 2f),
        EqualizerPreset("Naat / Recitation", listOf(-2f, -1f, 1f, 3f, 6f, 8f, 7f, 5f, 3f, 2f), 200, 620, 1.5f, ReverbPreset.MEDIUM_ROOM),
        EqualizerPreset("Rock", listOf(7f, 6f, 4f, 1f, -2f, -1f, 3f, 6f, 8f, 9f), 620, 420, 1.5f),
        EqualizerPreset("Pop", listOf(-1f, 2f, 5f, 6f, 5f, 3f, 1f, 3f, 5f, 6f), 420, 360, 1f),
        EqualizerPreset("Hip-Hop", listOf(11f, 10f, 7f, 3f, -1f, 0f, 2f, 5f, 6f, 7f), 900, 380, 2f),
        EqualizerPreset("Electronic", listOf(10f, 8f, 5f, 1f, -2f, 1f, 4f, 7f, 9f, 11f), 780, 740, 2f, ReverbPreset.PLATE),
        EqualizerPreset("Classical", listOf(5f, 4f, 3f, 1f, -1f, -1f, 2f, 4f, 6f, 7f), 240, 680, 0.5f, ReverbPreset.LARGE_HALL),
        EqualizerPreset("Jazz", listOf(4f, 3f, 2f, 3f, -1f, -1f, 2f, 4f, 5f, 6f), 320, 520, 1f, ReverbPreset.SMALL_ROOM),
        EqualizerPreset("Night Movie", listOf(-2f, 0f, 3f, 5f, 7f, 8f, 7f, 4f, 1f, -2f), 280, 440, 3f),
    )
}

@Immutable
data class EqualizerUiState(
    val enabled: Boolean = true,
    val presetName: String = "Flat",
    val bandLevelsDb: List<Float> = List(EqualizerPresets.BandCount) { 0f },
    val bassBoost: Int = 0,
    val virtualizer: Int = 0,
    val preampDb: Float = 0f,
    val reverbPreset: ReverbPreset = ReverbPreset.NONE,
    val voiceClarity: Boolean = false,
    val nightMode: Boolean = false,
    val volumeBoostPercent: Int = 100, // 0..300%
    val replayGainDb: Float = 0f,
    val hardwareSupported: Boolean = true,
) {
    val isBoostedOver100: Boolean get() = volumeBoostPercent > 100
}
