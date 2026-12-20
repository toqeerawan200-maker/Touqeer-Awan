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
    bottomContentPadding: Dp,
    onSelectTheme: (ThemeMode) -> Unit,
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
    modifier: Modifier = Modifier,
) {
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
        // Branded Header
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box {
                    IslamicPatternOverlay(
                        color = MaterialTheme.colorScheme.primary,
                        alpha = 0.08f,
                        spacingDp = 52f,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Image(
                            painter = painterResource(R.drawable.img_islamic_logo),
                            contentDescription = "VeloPlay Logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    1.2.dp,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                                    RoundedCornerShape(14.dp),
                                ),
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Settings", style = MaterialTheme.typography.headlineSmall)
                            Text(
                                text = "ایپ سیٹنگز • پلے بیک، لائیو پل، ویژولائزر، تھیم",
                                fontFamily = NotoNaskhArabicFamily,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                }
            }
        }

        // 1. Advanced Playback Settings: Play with other apps, Gapless, Crossfade (1s-12s)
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

        // 2. Live Pill / Notch Media Indicator (In-App + System Android 16+ Live Updates)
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

        // Real-Time Audio Waveform Visualizer Settings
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

        // 4 Islamic & Classic Theme Switcher Cards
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

        // Custom Gesture, Tap Mode & Speed Controls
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

        // Private Vault Security Settings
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

        // Subtitle Defaults & Live Preview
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

        // Playback Preferences & Zero-Permission File Opener
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.PlayCircleOutline, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text("Playback & Storage", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(12.dp))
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
                    Spacer(Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text("Default Speed (up to 4×)", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Text("%.2fx".format(defaultSpeed), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = defaultSpeed,
                        onValueChange = onDefaultSpeedChange,
                        valueRange = 0.25f..4.0f,
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onOpenFile,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                    ) {
                        Icon(Icons.Rounded.FolderOpen, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Open Local File (No Permission Needed)")
                    }
                }
            }
        }

        // About Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Info, null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("VeloPlay v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Real-time PCM Waveform • 300% Boost • 10-Band EQ • Private Vault",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
