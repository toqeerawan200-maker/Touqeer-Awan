package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.data.model.AudioTapMode
import com.example.data.model.PlaybackPreferences
import com.example.data.model.SubtitleSettings
import com.example.data.model.ThemeMode
import com.example.data.model.VisualizerStyle
import com.example.player.VisualizerFrame
import com.example.ui.components.AudioWaveformVisualizer
import com.example.ui.components.IslamicPatternOverlay
import com.example.ui.theme.AmoledBg
import com.example.ui.theme.ClassicLightBg
import com.example.ui.theme.ClassicLightEmerald
import com.example.ui.theme.EmeraldDeepBg
import com.example.ui.theme.ImperialGold
import com.example.ui.theme.NightBg
import com.example.ui.theme.NightGold
import com.example.ui.theme.NotoNaskhArabicFamily
import kotlin.math.abs
import kotlin.math.roundToInt

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.data.model.AppLogoOption
import com.example.data.model.DecoderMode
import com.example.data.model.HudStyle
import com.example.player.DiagnosticsHelper
import com.example.player.DiagnosticsSnapshot
import com.example.player.UpdateCheckResult
import com.example.ui.SelfTestState
import com.example.ui.components.PrivacyPolicyDialog
import com.example.ui.components.UpdateUrlConfigDialog
import com.example.ui.components.appLogoDrawableRes

private enum class SettingsCategory(val label: String) {
    ALL("All"),
    GENERAL("General"),
    PLAYBACK("Playback"),
    APPEARANCE("Appearance"),
    INFO("About & Diagnostics"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    subtitleSettings: SubtitleSettings,
    resumeEnabled: Boolean,
    defaultSpeed: Float,
    doubleTapSeekSec: Int,
    longPressSpeed: Float,
    useTextureView: Boolean,
    audioTapMode: AudioTapMode,
    visualizerEnabled: Boolean,
    visualizerStyle: VisualizerStyle,
    visualizerSensitivity: Float,
    visualizerFrame: VisualizerFrame,
    isPlaying: Boolean,
    playbackPrefs: PlaybackPreferences,
    crossfadeStatus: String,
    canPostPromotedLiveUpdates: Boolean,
    hasVaultPin: Boolean,
    vaultBiometricEnabled: Boolean,
    updateState: UpdateCheckResult,
    bottomContentPadding: Dp,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectAppLogo: (AppLogoOption) -> Unit,
    onSelectDecoderMode: (DecoderMode) -> Unit,
    onSelectHudStyle: (HudStyle) -> Unit,
    onToggleShowHiddenFiles: (Boolean) -> Unit,
    onToggleAutoCheckUpdates: (Boolean) -> Unit,
    onSaveUpdateUrl: (String) -> Unit,
    onCheckForUpdates: (String?) -> Unit,
    onToggleVisualizer: (Boolean) -> Unit,
    onSelectVisualizerStyle: (VisualizerStyle) -> Unit,
    onVisualizerSensitivityChange: (Float) -> Unit,
    onTogglePlayWithOtherApps: (Boolean) -> Unit,
    onToggleGapless: (Boolean) -> Unit,
    onToggleCrossfade: (Boolean) -> Unit,
    onCrossfadeDurationChange: (Int) -> Unit,
    onToggleLivePill: (Boolean) -> Unit,
    onToggleLiveUpdateNotif: (Boolean) -> Unit,
    onToggleCustomVolumeHud: (Boolean) -> Unit,
    onToggleShowClock: (Boolean) -> Unit,
    onOpenLiveUpdateSettings: () -> Unit,
    onSubtitleSizeChange: (Float) -> Unit,
    onSubtitleOpacityChange: (Float) -> Unit,
    onToggleResume: (Boolean) -> Unit,
    onDefaultSpeedChange: (Float) -> Unit,
    onDoubleTapSeekChange: (Int) -> Unit,
    onLongPressSpeedChange: (Float) -> Unit,
    onToggleTextureView: (Boolean) -> Unit,
    onSelectAudioTapMode: (AudioTapMode) -> Unit,
    onSetupVaultPin: () -> Unit,
    onToggleVaultBiometric: (Boolean) -> Unit,
    onClearVaultPin: () -> Unit,
    onOpenFile: () -> Unit,
    safeModeEnabled: Boolean = false,
    onToggleSafeMode: (Boolean) -> Unit = {},
    diagnosticsSnapshot: DiagnosticsSnapshot? = null,
    selfTestState: SelfTestState = SelfTestState.Idle,
    onRunPlaybackSelfTest: () -> Unit = {},
    onCopyDiagnosticsReport: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var selectedCategory by remember { mutableStateOf(SettingsCategory.ALL) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showUpdateUrlDialog by remember { mutableStateOf(false) }

    val showGeneral = selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.GENERAL
    val showPlayback = selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.PLAYBACK
    val showAppearance = selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.APPEARANCE
    val showInfo = selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.INFO

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen_list"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = bottomContentPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Clean Modern Branded Header with Version Pill
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        painter = painterResource(R.drawable.img_veloplay_logo),
                        contentDescription = "VeloPlay Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                                RoundedCornerShape(15.dp),
                            ),
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Settings",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = "v${BuildConfig.VERSION_NAME}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "جنرل، پلے بیک، ڈیکوڈر، اپ ڈیٹس اور ڈائیگناسٹکس",
                            fontFamily = NotoNaskhArabicFamily,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // Category Filter Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SettingsCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.label, maxLines = 1, softWrap = false) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("settings_cat_${cat.name.lowercase()}"),
                    )
                }
            }
        }

        // General Settings: Hidden Files, Resume, Storage
        if (showGeneral) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_general_card"),
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Visibility, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("General", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "جنرل سیٹنگز اور خفیہ فائلیں",
                                    fontFamily = NotoNaskhArabicFamily,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Show hidden files", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = if (playbackPrefs.showHiddenFiles) {
                                        "Dot-files and hidden folders included • خفیہ فائلیں شامل"
                                    } else {
                                        "Hides files/folders starting with \".\" • خفیہ فائلیں چھپی ہیں"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (playbackPrefs.showHiddenFiles) {
                                        MaterialTheme.colorScheme.primary
                                    } else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Switch(
                                checked = playbackPrefs.showHiddenFiles,
                                onCheckedChange = onToggleShowHiddenFiles,
                                modifier = Modifier.testTag("switch_show_hidden_files"),
                            )
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.HealthAndSafety,
                                contentDescription = null,
                                tint = if (safeModeEnabled) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Safe Mode (Crash-Loop Guard)", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = if (safeModeEnabled) {
                                        "ON — Live Pill, Visualizer, Crossfade, Boost >100%, Voice Clarity & Night Mode are disabled."
                                    } else {
                                        "OFF — All effects active. Turns on automatically if a crash happens."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (safeModeEnabled) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Switch(
                                checked = safeModeEnabled,
                                onCheckedChange = onToggleSafeMode,
                                modifier = Modifier.testTag("switch_safe_mode"),
                            )
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Resume Playback", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Continue videos from your last watched position",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(checked = resumeEnabled, onCheckedChange = onToggleResume)
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text("Default Speed (up to 4×)", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Text("%.2fx".format(defaultSpeed), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(
                            value = defaultSpeed,
                            onValueChange = onDefaultSpeedChange,
                            valueRange = 0.25f..4.0f,
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = onOpenFile,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Rounded.FolderOpen, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Open Local File (No Permission Needed)")
                        }
                    }
                }
            }
        }



        // Video Decoder Mode (HW+ Auto / HW / SW) + Player HUD Style
        if (showPlayback) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_decoder_hud_card"),
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Memory, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Video Decoder & HUD Style", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "SW / HW ڈیکوڈر اور والیوم/برائٹنس اسٹائل",
                                    fontFamily = NotoNaskhArabicFamily,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("Decoder Mode", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DecoderMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = playbackPrefs.decoderMode == mode,
                                    onClick = { onSelectDecoderMode(mode) },
                                    label = { Text(mode.label, maxLines = 1, softWrap = false) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("decoder_chip_${mode.name.lowercase()}"),
                                )
                            }
                        }
                        Text(
                            text = when (playbackPrefs.decoderMode) {
                                DecoderMode.AUTO -> "Prefers hardware decoding with automatic software fallback."
                                DecoderMode.HARDWARE -> "Maximum battery efficiency & 4K smoothness using GPU codecs."
                                DecoderMode.SOFTWARE -> "Uses software video decoders first (best compatibility for rare codecs)."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Tune, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Volume & Brightness HUD Style", style = MaterialTheme.typography.labelLarge)
                        }
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HudStyle.entries.forEach { style ->
                                FilterChip(
                                    selected = playbackPrefs.hudStyle == style,
                                    onClick = { onSelectHudStyle(style) },
                                    label = { Text(style.label, maxLines = 1, softWrap = false) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("hud_style_chip_${style.name.lowercase()}"),
                                )
                            }
                        }
                    }
                }
            }
        }

        // 1. Advanced Playback Settings: Play with other apps, Gapless, Crossfade (1s-12s)
        if (showPlayback) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_playback_card"),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.QueuePlayNext, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Playback Settings", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "پلے بیک اور آڈیو فوکس سیٹنگز",
                                fontFamily = NotoNaskhArabicFamily,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))

                    // Play together with other apps
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Play together with other apps", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (playbackPrefs.playWithOtherApps) {
                                    "Audio mixes with other apps • دوسری ایپس کے ساتھ آڈیو چلتا رہے گا"
                                } else {
                                    "Exclusive audio focus • عام اکیلا آڈیو فوکس"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (playbackPrefs.playWithOtherApps) {
                                    MaterialTheme.colorScheme.primary
                                } else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = playbackPrefs.playWithOtherApps,
                            onCheckedChange = onTogglePlayWithOtherApps,
                            modifier = Modifier.testTag("switch_play_with_other_apps"),
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    // Gapless Playback
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Gapless playback", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (playbackPrefs.gaplessPlayback) {
                                    "No pause between queued tracks • مسلسل پلے بیک"
                                } else {
                                    "Adds a brief 0.65s break between tracks"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = playbackPrefs.gaplessPlayback,
                            onCheckedChange = onToggleGapless,
                            modifier = Modifier.testTag("switch_gapless_playback"),
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    // Crossfade toggle + duration selector (1s..12s) + dual-player status badge
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Crossfade", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Fade out ending track into next • $crossfadeStatus",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (playbackPrefs.crossfadeEnabled) {
                                    MaterialTheme.colorScheme.secondary
                                } else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = playbackPrefs.crossfadeEnabled,
                            onCheckedChange = onToggleCrossfade,
                            modifier = Modifier.testTag("switch_crossfade"),
                        )
                    }

                    if (playbackPrefs.crossfadeEnabled) {
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text("Crossfade Duration", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                            Text(
                                "${playbackPrefs.crossfadeDurationSec}s",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Slider(
                            value = playbackPrefs.crossfadeDurationSec.toFloat(),
                            onValueChange = { onCrossfadeDurationChange(it.roundToInt().coerceIn(1, 12)) },
                            valueRange = 1f..12f,
                            steps = 10,
                            modifier = Modifier.testTag("slider_crossfade_duration"),
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(2, 4, 6, 8, 12).forEach { sec ->
                                FilterChip(
                                    selected = playbackPrefs.crossfadeDurationSec == sec,
                                    onClick = { onCrossfadeDurationChange(sec) },
                                    label = { Text("${sec}s") },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Uses a secondary ExoPlayer for equal-power audio fades; automatically falls back to a smooth software fade when unavailable (such as fullscreen video).",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    // Custom Player Volume HUD (Hardware Volume Button Override)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Custom Player Volume HUD", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (playbackPrefs.customVolumeHudEnabled) {
                                    "Hardware volume buttons show player panel (0–300%) • کسٹم والیوم اوورلے آن"
                                } else {
                                    "Uses Android default system volume popup"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (playbackPrefs.customVolumeHudEnabled) {
                                    MaterialTheme.colorScheme.primary
                                } else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = playbackPrefs.customVolumeHudEnabled,
                            onCheckedChange = onToggleCustomVolumeHud,
                            modifier = Modifier.testTag("switch_custom_volume_hud"),
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    // Show Clock in Fullscreen Video
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Show clock in fullscreen", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (playbackPrefs.showClockInFullscreen) {
                                    "Displays current time subtly in fullscreen video • فل سکرین میں گھڑی آن"
                                } else {
                                    "Pure distraction-free immersive video"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (playbackPrefs.showClockInFullscreen) {
                                    MaterialTheme.colorScheme.primary
                                } else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = playbackPrefs.showClockInFullscreen,
                            onCheckedChange = onToggleShowClock,
                            modifier = Modifier.testTag("switch_show_clock_fullscreen"),
                        )
                    }
                }
            }
        }
        }

        // 2. Live Pill / Notch Media Indicator (In-App + System Android 16+ Live Updates)
        if (showPlayback) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_live_pill_card"),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Layers, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Live Pill / Notch Indicator", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "کیمرہ ناچ کے پاس لائیو میڈیا پل",
                                fontFamily = NotoNaskhArabicFamily,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))

                    // Level 1: In-App Overlay Pill
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("In-App Live Pill", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Always works inside VeloPlay • Tap opens player, long-press expands Play/Pause/Next",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = playbackPrefs.livePillEnabled,
                            onCheckedChange = onToggleLivePill,
                            modifier = Modifier.testTag("switch_live_pill_inapp"),
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    // Level 2: System MediaSession / Android 16+ Live Updates
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("System Live Updates & Notification", style = MaterialTheme.typography.titleSmall)
                            val sysStatus = if (android.os.Build.VERSION.SDK_INT >= 36) {
                                if (canPostPromotedLiveUpdates) {
                                    "Android 16+ Live Updates enabled (shows near notch on supported launchers)"
                                } else {
                                    "Ongoing notification active • Enable promoted notifications for status chip"
                                }
                            } else {
                                "Stable MediaSession ongoing notification (Android 16+ required for notch chip)"
                            }
                            Text(
                                text = sysStatus,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = playbackPrefs.liveUpdateNotifEnabled,
                            onCheckedChange = onToggleLiveUpdateNotif,
                            modifier = Modifier.testTag("switch_live_update_notif"),
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onOpenLiveUpdateSettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("btn_open_live_update_settings"),
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (android.os.Build.VERSION.SDK_INT >= 36) {
                                "Manage Android 16+ Live Updates"
                            } else {
                                "Notification Channel Settings"
                            },
                        )
                    }
                }
            }
        }
        }

        // Real-Time Audio Waveform Visualizer Settings
        if (showAppearance) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_visualizer_card"),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.GraphicEq, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Audio Waveform Visualizer", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "ریئل ٹائم آڈیو لہر اینی میشن",
                                fontFamily = NotoNaskhArabicFamily,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = visualizerEnabled,
                            onCheckedChange = onToggleVisualizer,
                            modifier = Modifier.testTag("settings_visualizer_toggle"),
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    // Live preview strip
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(72.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (visualizerEnabled) {
                            AudioWaveformVisualizer(
                                frame = visualizerFrame,
                                isPlaying = isPlaying,
                                style = visualizerStyle,
                                primaryColor = MaterialTheme.colorScheme.primary,
                                secondaryColor = MaterialTheme.colorScheme.secondary,
                                sensitivity = visualizerSensitivity,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Text(
                                "Visualizer disabled",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text("Animation Style", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        VisualizerStyle.entries.forEach { style ->
                            FilterChip(
                                selected = style == visualizerStyle,
                                enabled = visualizerEnabled,
                                onClick = { onSelectVisualizerStyle(style) },
                                label = { Text(style.label) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("viz_style_${style.name.lowercase()}"),
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text("Sensitivity", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        Text(
                            "${(visualizerSensitivity * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Slider(
                        value = visualizerSensitivity,
                        enabled = visualizerEnabled,
                        onValueChange = onVisualizerSensitivityChange,
                        valueRange = 0.5f..2.0f,
                    )
                }
            }
        }
        }

        // 4 Islamic & Classic Theme Switcher Cards
        if (showAppearance) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Palette, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text("Islamic & Studio Themes", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            val selected = mode == themeMode
                            val (bgPreview, accentPreview) = when (mode) {
                                ThemeMode.ISLAMIC_EMERALD -> EmeraldDeepBg to ImperialGold
                                ThemeMode.ISLAMIC_NIGHT -> NightBg to NightGold
                                ThemeMode.AMOLED -> AmoledBg to ImperialGold
                                ThemeMode.LIGHT -> ClassicLightBg to ClassicLightEmerald
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                else MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(
                                    if (selected) 1.5.dp else 1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectTheme(mode) }
                                    .testTag("theme_chip_${mode.name.lowercase()}"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(bgPreview),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(accentPreview),
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(mode.label, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = mode.urduLabel,
                                            fontFamily = NotoNaskhArabicFamily,
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (selected) {
                                        Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }

        // Custom Gesture, Tap Mode & Speed Controls
        if (showPlayback) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.TouchApp, null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(10.dp))
                        Text("Gestures & Player Controls", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(12.dp))

                    Text("Audio Single-Tap Mode", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AudioTapMode.entries.forEach { mode ->
                            FilterChip(
                                selected = mode == audioTapMode,
                                onClick = { onSelectAudioTapMode(mode) },
                                label = { Text(mode.label) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text("Double-Tap Seek Duration", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 10, 15, 30).forEach { sec ->
                            FilterChip(
                                selected = sec == doubleTapSeekSec,
                                onClick = { onDoubleTapSeekChange(sec) },
                                label = { Text("±${sec}s") },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text("Video Long-Press Speed", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2.0f, 4.0f).forEach { sp ->
                            FilterChip(
                                selected = abs(longPressSpeed - sp) < 0.1f,
                                onClick = { onLongPressSpeedChange(sp) },
                                label = { Text("${sp.toInt()}× Hold") },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("TextureView Renderer", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Turn off for fastest SurfaceView HW acceleration",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = useTextureView, onCheckedChange = onToggleTextureView)
                    }
                }
            }
        }
        }

        // Private Vault Security Settings
        if (showGeneral) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text("Private Vault Security", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Biometric Unlock", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Use fingerprint or face to open locked media",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = vaultBiometricEnabled, onCheckedChange = onToggleVaultBiometric)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onSetupVaultPin,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) {
                            Text(if (hasVaultPin) "Change PIN" else "Set Vault PIN")
                        }
                        if (hasVaultPin) {
                            OutlinedButton(
                                onClick = onClearVaultPin,
                                modifier = Modifier.height(48.dp),
                            ) {
                                Text("Remove PIN")
                            }
                        }
                    }
                }
            }
        }
        }

        // Subtitle Defaults & Live Preview
        if (showAppearance) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Subtitles, null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(10.dp))
                        Text("Subtitle Styling (.srt / .ass / .vtt)", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(68.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF10131C)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Sample Subtitle Preview",
                            color = Color(subtitleSettings.textColorArgb.toInt()),
                            fontSize = subtitleSettings.fontSizeSp.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.Black.copy(alpha = subtitleSettings.bgOpacity))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text("Font Size", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        Text("${subtitleSettings.fontSizeSp.roundToInt()} sp", style = MaterialTheme.typography.labelSmall)
                    }
                    Slider(
                        value = subtitleSettings.fontSizeSp,
                        onValueChange = onSubtitleSizeChange,
                        valueRange = 12f..32f,
                    )
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text("Background Opacity", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        Text("${(subtitleSettings.bgOpacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                    }
                    Slider(
                        value = subtitleSettings.bgOpacity,
                        onValueChange = onSubtitleOpacityChange,
                        valueRange = 0f..0.95f,
                    )
                }
            }
        }
        }

        // Updates, Privacy Policy & About Cards
        if (showInfo) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_updates_card"),
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.SystemUpdate, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Check for Updates", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "نئے ورژن کی خودکار چیکنگ اور اپ ڈیٹس",
                                    fontFamily = NotoNaskhArabicFamily,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Auto-check on launch", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = if (playbackPrefs.updateManifestUrl.isBlank()) {
                                        "Set an HTTPS JSON update feed URL below to enable auto-detection."
                                    } else {
                                        "Checks automatically when opening VeloPlay"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = playbackPrefs.autoCheckUpdates,
                                onCheckedChange = onToggleAutoCheckUpdates,
                                modifier = Modifier.testTag("switch_auto_check_updates"),
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        val statusText = when (updateState) {
                            is UpdateCheckResult.Idle -> "Current version: ${BuildConfig.VERSION_NAME} (Code ${BuildConfig.VERSION_CODE})"
                            is UpdateCheckResult.NoUrlConfigured -> "No update server URL configured yet."
                            is UpdateCheckResult.Checking -> "Checking for updates..."
                            is UpdateCheckResult.UpToDate -> "You are up to date (${updateState.currentVersionName})."
                            is UpdateCheckResult.UpdateAvailable -> "New version available: ${updateState.latestVersionName}!"
                            is UpdateCheckResult.Error -> updateState.message
                        }
                        val statusColor = when (updateState) {
                            is UpdateCheckResult.UpdateAvailable -> MaterialTheme.colorScheme.primary
                            is UpdateCheckResult.Error -> MaterialTheme.colorScheme.error
                            is UpdateCheckResult.UpToDate -> MaterialTheme.colorScheme.secondary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Text(statusText, style = MaterialTheme.typography.bodySmall, color = statusColor)
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onCheckForUpdates(null) },
                                enabled = updateState !is UpdateCheckResult.Checking,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_check_for_updates"),
                            ) {
                                if (updateState is UpdateCheckResult.Checking) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text("Check Now")
                            }
                            OutlinedButton(
                                onClick = { showUpdateUrlDialog = true },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Feed URL")
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    onClick = { showPrivacyDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_privacy_policy_card"),
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Policy, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Privacy Policy", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "100% offline-friendly • Zero tracking • Local media only",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text("Read", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Image(
                            painter = painterResource(R.drawable.img_veloplay_logo),
                            contentDescription = "VeloPlay Logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp)),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "VeloPlay v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "HW+/SW Decoder • 300% Boost • 10-Band EQ • Video→Audio • Private Vault",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item {
                val diag = diagnosticsSnapshot
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_diagnostics_card"),
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.BugReport, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Diagnostics & Self-Test", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Device, permissions, signing cert SHA-256 & playback test",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        if (diag != null) {
                            DiagnosticRow("App Version", "${diag.appVersionName} (Code ${diag.appVersionCode})")
                            DiagnosticRow("Android / API", "Android ${diag.androidVersion} (API ${diag.apiLevel})")
                            DiagnosticRow("Device Model", diag.deviceModel)
                            DiagnosticRow("Safe Mode", if (diag.safeModeEnabled) "ON" else "OFF")
                            DiagnosticRow("Media Permissions", diag.grantedMediaPermissions)
                            DiagnosticRow("Notification Permission", diag.notificationPermissionState)
                            DiagnosticRow("Promoted Notifications", diag.promotedNotificationsAllowed)
                            DiagnosticRow("Media3 / ExoPlayer", diag.media3Version)
                            DiagnosticRow("Library Items", "${diag.totalLibraryItems} (${diag.videoCount} videos, ${diag.audioCount} audio)")
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Signing Certificate SHA-256",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = diag.signingCertSha256,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp, bottom = 10.dp),
                            )
                        }

                        val selfTestText = when (selfTestState) {
                            is SelfTestState.Idle -> null
                            is SelfTestState.Running -> "Testing \"${selfTestState.trackTitle}\" for 3 seconds…"
                            is SelfTestState.Success -> selfTestState.message
                            is SelfTestState.Error -> selfTestState.message
                        }
                        if (selfTestText != null) {
                            val testColor = when (selfTestState) {
                                is SelfTestState.Success -> MaterialTheme.colorScheme.primary
                                is SelfTestState.Error -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.secondary
                            }
                            Surface(
                                color = testColor.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp),
                            ) {
                                Text(
                                    text = selfTestText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = testColor,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onRunPlaybackSelfTest,
                                enabled = selfTestState !is SelfTestState.Running,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_test_playback"),
                            ) {
                                if (selfTestState is SelfTestState.Running) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                } else {
                                    Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Test playback", maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = {
                                    val crashText = DiagnosticsHelper.readLastCrashText(context)
                                    val report = diag?.buildReportText(crashText)
                                        ?: "Diagnostics unavailable\n\nLast Crash:\n${crashText ?: "None"}"
                                    clipboardManager.setText(AnnotatedString(report))
                                    onCopyDiagnosticsReport(report)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_copy_diagnostics"),
                            ) {
                                Icon(Icons.Rounded.ContentCopy, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Copy report", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPrivacyDialog) {
        PrivacyPolicyDialog(onDismiss = { showPrivacyDialog = false })
    }

    if (showUpdateUrlDialog) {
        UpdateUrlConfigDialog(
            currentUrl = playbackPrefs.updateManifestUrl,
            onSave = onSaveUpdateUrl,
            onSaveAndCheck = { url ->
                showUpdateUrlDialog = false
                onSaveUpdateUrl(url)
                onCheckForUpdates(url)
            },
            onDismiss = { showUpdateUrlDialog = false },
        )
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.46f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.54f),
        )
    }
}
