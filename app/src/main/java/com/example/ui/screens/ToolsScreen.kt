package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.EqualizerPreset
import com.example.data.model.EqualizerPresets
import com.example.data.model.EqualizerUiState
import com.example.data.model.SubtitleSettings
import com.example.data.model.ThemeMode
import com.example.player.PlaybackUiState
import kotlin.math.roundToInt

@Composable
fun ToolsScreen(
    eqState: EqualizerUiState,
    playbackState: PlaybackUiState,
    themeMode: ThemeMode,
    subtitleSettings: SubtitleSettings,
    resumeEnabled: Boolean,
    defaultSpeed: Float,
    bottomContentPadding: Dp,
    onToggleEq: (Boolean) -> Unit,
    onSelectPreset: (EqualizerPreset) -> Unit,
    onUpdateBand: (Int, Float) -> Unit,
    onUpdateBass: (Int) -> Unit,
    onUpdateVirtualizer: (Int) -> Unit,
    onResetEq: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSubtitleSizeChange: (Float) -> Unit,
    onSubtitleOpacityChange: (Float) -> Unit,
    onToggleResume: (Boolean) -> Unit,
    onDefaultSpeedChange: (Float) -> Unit,
    onOpenFile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = bottomContentPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text("Studio Tools", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Equalizer, Sleep Timer, Subtitles & Theme",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }

        // Equalizer card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.Equalizer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("5-Band Equalizer", style = MaterialTheme.typography.titleLarge)
                            Text(
                                if (eqState.enabled) "Preset: ${eqState.presetName}" else "Bypassed",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (eqState.enabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = onResetEq) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset Equalizer")
                        }
                        Switch(
                            checked = eqState.enabled,
                            onCheckedChange = onToggleEq,
                            modifier = Modifier.testTag("eq_enable_switch"),
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    // Preset chips row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        EqualizerPresets.All.forEach { preset ->
                            val selected = eqState.presetName == preset.name && eqState.enabled
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectPreset(preset) },
                                label = { Text(preset.name) },
                                modifier = Modifier.heightIn(min = 44.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // 5-band sliders with JetBrains Mono dB / Hz indicators
                    EqualizerPresets.BandLabels.forEachIndexed { idx, freq ->
                        val levelDb = eqState.bandLevelsDb.getOrElse(idx) { 0f }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = freq,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(46.dp),
                            )
                            Slider(
                                value = levelDb,
                                onValueChange = { onUpdateBand(idx, it) },
                                valueRange = -12f..12f,
                                colors = SliderDefaults.colors(
                                    thumbColor = if (eqState.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    activeTrackColor = if (eqState.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "%+d dB".format(levelDb.roundToInt()),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (eqState.enabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(48.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Bass Boost & Treble/Spatializer
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Text("Bass Boost", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                                Text(
                                    "${eqState.bassBoost / 10}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Slider(
                                value = eqState.bassBoost.toFloat(),
                                onValueChange = { onUpdateBass(it.roundToInt()) },
                                valueRange = 0f..1000f,
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary,
                                ),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Text("Treble / 3D", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                                Text(
                                    "${eqState.virtualizer / 10}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                            }
                            Slider(
                                value = eqState.virtualizer.toFloat(),
                                onValueChange = { onUpdateVirtualizer(it.roundToInt()) },
                                valueRange = 0f..1000f,
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.secondary,
                                    activeTrackColor = MaterialTheme.colorScheme.secondary,
                                ),
                            )
                        }
                    }

                    // Spectrum visualizer bar summary
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        eqState.bandLevelsDb.forEach { db ->
                            val hFrac = ((db + 12f) / 24f).coerceIn(0.12f, 1f)
                            Box(
                                modifier = Modifier
                                    .width(26.dp)
                                    .height((22f * hFrac).dp)
                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.secondary,
                                                MaterialTheme.colorScheme.primary,
                                            ),
                                        ),
                                    ),
                            )
                        }
                    }
                }
            }
        }

        // Sleep Timer Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                onClick = onOpenSleepTimer,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tools_sleep_timer_card"),
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Bedtime, null, tint = MaterialTheme.colorScheme.secondary)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Sleep Timer", style = MaterialTheme.typography.titleMedium)
                        val status = when {
                            playbackState.sleepTimerRemainingSec > 0 -> {
                                val m = playbackState.sleepTimerRemainingSec / 60
                                val s = playbackState.sleepTimerRemainingSec % 60
                                "Active • %02d:%02d remaining".format(m, s)
                            }
                            playbackState.sleepAtEndOfTrack -> "Active • End of current track"
                            else -> "Auto-pause playback after a set duration"
                        }
                        Text(
                            text = status,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (playbackState.sleepTimerRemainingSec > 0 || playbackState.sleepAtEndOfTrack) {
                                MaterialTheme.colorScheme.secondary
                            } else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text("Configure", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // Theme Mode Picker
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.DarkMode, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text("Appearance", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = mode == themeMode,
                                onClick = { onSelectTheme(mode) },
                                label = { Text(mode.label) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("theme_chip_${mode.name.lowercase()}"),
                            )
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
                        Text("Subtitle Styling (.srt / .vtt)", style = MaterialTheme.typography.titleMedium)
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
                            color = Color.White,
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Resume Playback", style = MaterialTheme.typography.titleMedium)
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
                        Text("Default Speed", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Text("%.2fx".format(defaultSpeed), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = defaultSpeed,
                        onValueChange = onDefaultSpeedChange,
                        valueRange = 0.5f..2.5f,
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
    }
}
