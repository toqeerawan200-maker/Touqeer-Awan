package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.EqualizerPreset
import com.example.data.model.EqualizerPresets
import com.example.data.model.EqualizerUiState
import com.example.data.model.ReverbPreset
import kotlin.math.roundToInt

/**
 * Shared 300% Turbo Volume Boost + 10-Band High Equalizer DSP rack composable,
 * used inside Studio Tools AND as an instant overlay sheet over Video/Audio players.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VolumeBoostCard(
    boostPercent: Int,
    isMuted: Boolean,
    onBoostChange: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onPersistEqNow: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val isHighBoost = boostPercent > 150
    val isMaxBoost = boostPercent >= 250
    val colorScheme = MaterialTheme.colorScheme
    val accentColor = when {
        isMaxBoost -> colorScheme.error
        isHighBoost -> colorScheme.primary
        boostPercent > 100 -> colorScheme.tertiary
        else -> colorScheme.secondary
    }
    val onAccentColor = when {
        isMaxBoost -> colorScheme.onError
        isHighBoost -> colorScheme.onPrimary
        boostPercent > 100 -> colorScheme.onTertiary
        else -> colorScheme.onSecondary
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(
            width = if (boostPercent > 100) 1.5.dp else 1.dp,
            color = if (boostPercent > 100) accentColor.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accentColor.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("300% Volume Boost", style = MaterialTheme.typography.titleLarge)
                        if (boostPercent > 100) {
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(accentColor)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = "TURBO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = onAccentColor,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    Text(
                        text = when {
                            isMuted -> "Muted"
                            boostPercent > 200 -> "Extreme DSP + Soft Limiter • Watch speaker volume"
                            boostPercent > 100 -> "PCM Gain + Hardware Loudness Enhancer active"
                            else -> "Normal 0–100% output range"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isHighBoost) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier.testTag("boost_mute_btn"),
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Toggle mute",
                        tint = if (isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Big Mono Readout + Meter Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isMuted) "0%" else "$boostPercent%",
                    style = MaterialTheme.typography.displaySmall,
                    color = accentColor,
                )
                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                ) {
                    val frac = if (isMuted) 0f else (boostPercent / 300f).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(frac)
                            .height(14.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.secondary,
                                        MaterialTheme.colorScheme.tertiary,
                                        colorScheme.primary,
                                        colorScheme.error,
                                    ),
                                ),
                            ),
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Slider(
                value = boostPercent.toFloat(),
                onValueChange = { onBoostChange(it.roundToInt()) },
                onValueChangeFinished = onPersistEqNow,
                valueRange = 0f..300f,
                colors = SliderDefaults.colors(
                    thumbColor = accentColor,
                    activeTrackColor = accentColor,
                    inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("volume_boost_slider"),
            )

            // Quick Boost Preset Chips
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(100, 150, 200, 250, 300).forEach { target ->
                    val selected = boostPercent == target && !isMuted
                    FilterChip(
                        selected = selected,
                        onClick = { onBoostChange(target) },
                        label = {
                            Text(
                                text = if (target == 300) "300% MAX" else "$target%",
                                fontWeight = if (target >= 250) FontWeight.Bold else FontWeight.Medium,
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .testTag("boost_chip_$target"),
                    )
                }
            }
        }
    }
}

@Composable
fun HighEqualizerCard(
    eqState: EqualizerUiState,
    skipSilence: Boolean,
    pitch: Float,
    onToggleEq: (Boolean) -> Unit,
    onSelectPreset: (EqualizerPreset) -> Unit,
    onUpdateBand: (Int, Float) -> Unit,
    onUpdateBass: (Int) -> Unit,
    onUpdateVirtualizer: (Int) -> Unit,
    onUpdatePreamp: (Float) -> Unit,
    onSelectReverb: (ReverbPreset) -> Unit,
    onToggleVoiceClarity: (Boolean) -> Unit,
    onToggleNightMode: (Boolean) -> Unit,
    onToggleSkipSilence: (Boolean) -> Unit,
    onPitchChange: (Float) -> Unit,
    onResetEq: () -> Unit,
    onPersistEqNow: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth(),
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
                    Text("10-Band High EQ", style = MaterialTheme.typography.titleLarge)
                    Text(
                        if (eqState.enabled) "Preset: ${eqState.presetName} • ±15 dB Pro Range" else "Bypassed",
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

            // 12 Studio Presets row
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

            // Live EQ Response Curve Visualizer Canvas
            val curvePrimary = MaterialTheme.colorScheme.primary
            val curveSecondary = MaterialTheme.colorScheme.secondary
            val nodeHaloColor = MaterialTheme.colorScheme.surface
            val gridLine = MaterialTheme.colorScheme.outlineVariant
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(82.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val midY = size.height / 2f
                    // Zero dB center line
                    drawLine(
                        color = gridLine,
                        start = Offset(0f, midY),
                        end = Offset(size.width, midY),
                        strokeWidth = 1.5f,
                    )
                    val levels = if (eqState.bandLevelsDb.size == EqualizerPresets.BandCount) {
                        eqState.bandLevelsDb
                    } else List(EqualizerPresets.BandCount) { 0f }

                    val stepX = size.width / (levels.size - 1).coerceAtLeast(1)
                    val points = levels.mapIndexed { idx, db ->
                        val norm = if (eqState.enabled) (db / 15f).coerceIn(-1f, 1f) else 0f
                        Offset(idx * stepX, midY - norm * (size.height * 0.44f))
                    }

                    // Draw vertical glowing bars
                    points.forEach { pt ->
                        drawLine(
                            brush = Brush.verticalGradient(listOf(curveSecondary, curvePrimary)),
                            start = Offset(pt.x, size.height),
                            end = pt,
                            strokeWidth = 8f,
                            cap = StrokeCap.Round,
                            alpha = 0.25f,
                        )
                    }

                    // Draw smooth curve path
                    val path = Path().apply {
                        moveTo(points.first().x, points.first().y)
                        for (i in 0 until points.lastIndex) {
                            val p0 = points[i]
                            val p1 = points[i + 1]
                            val cx = (p0.x + p1.x) / 2f
                            cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                        }
                    }
                    drawPath(
                        path = path,
                        brush = Brush.horizontalGradient(listOf(curveSecondary, curvePrimary)),
                        style = Stroke(width = 5f, cap = StrokeCap.Round),
                    )
                    points.forEach { pt ->
                        drawCircle(color = nodeHaloColor, radius = 5f, center = pt)
                        drawCircle(color = curvePrimary, radius = 3f, center = pt)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // 10-band precision sliders (-15dB .. +15dB)
            EqualizerPresets.BandLabels.forEachIndexed { idx, freq ->
                val levelDb = eqState.bandLevelsDb.getOrElse(idx) { 0f }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (freq.endsWith("k")) freq else "${freq}Hz",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(46.dp),
                    )
                    Slider(
                        value = levelDb,
                        onValueChange = { onUpdateBand(idx, it) },
                        onValueChangeFinished = onPersistEqNow,
                        valueRange = -15f..15f,
                        colors = SliderDefaults.colors(
                            thumbColor = if (eqState.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            activeTrackColor = if (eqState.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "%+d dB".format(levelDb.roundToInt()),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (eqState.enabled && levelDb != 0f) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(46.dp),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Preamp Gain
            Row(modifier = Modifier.fillMaxWidth()) {
                Text("Preamp Gain", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Text(
                    "%+.1f dB".format(eqState.preampDb),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
            Slider(
                value = eqState.preampDb,
                onValueChange = onUpdatePreamp,
                onValueChangeFinished = onPersistEqNow,
                valueRange = -12f..12f,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.tertiary,
                    activeTrackColor = MaterialTheme.colorScheme.tertiary,
                ),
            )

            // Bass Boost & 3D Virtualizer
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
                        onValueChangeFinished = onPersistEqNow,
                        valueRange = 0f..1000f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text("3D Surround", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        Text(
                            "${eqState.virtualizer / 10}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    Slider(
                        value = eqState.virtualizer.toFloat(),
                        onValueChange = { onUpdateVirtualizer(it.roundToInt()) },
                        onValueChangeFinished = onPersistEqNow,
                        valueRange = 0f..1000f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.secondary,
                            activeTrackColor = MaterialTheme.colorScheme.secondary,
                        ),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Reverb Space Presets
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.SurroundSound, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Reverb Space", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ReverbPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = eqState.reverbPreset == preset && eqState.enabled,
                        onClick = { onSelectReverb(preset) },
                        label = { Text(preset.label) },
                        modifier = Modifier.heightIn(min = 42.dp),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Pro Audio Switches: Voice Clarity, Night Mode DRC, Skip Silence
            ProToggleRow(
                title = "Voice Clarity / Dialogue Boost",
                subtitle = "Cuts muddy bass rumble & sharpens speech/vocals",
                checked = eqState.voiceClarity,
                onCheckedChange = onToggleVoiceClarity,
            )
            ProToggleRow(
                title = "Night Mode (Dynamic Limiter)",
                subtitle = "Tames loud explosions & lifts quiet whispers",
                checked = eqState.nightMode,
                onCheckedChange = onToggleNightMode,
            )
            ProToggleRow(
                title = "Skip Silence",
                subtitle = "Automatically skip dead air in podcasts & lectures",
                checked = skipSilence,
                onCheckedChange = onToggleSkipSilence,
            )

            Spacer(Modifier.height(10.dp))

            // Pitch control
            Row(modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.GraphicEq, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Audio Pitch", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Text("%.2fx".format(pitch), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            Slider(
                value = pitch,
                onValueChange = onPitchChange,
                valueRange = 0.5f..2.0f,
            )
        }
    }
}

@Composable
private fun ProToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProAudioBottomSheet(
    eqState: EqualizerUiState,
    isMuted: Boolean,
    skipSilence: Boolean,
    pitch: Float,
    onBoostChange: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onToggleEq: (Boolean) -> Unit,
    onSelectPreset: (EqualizerPreset) -> Unit,
    onUpdateBand: (Int, Float) -> Unit,
    onUpdateBass: (Int) -> Unit,
    onUpdateVirtualizer: (Int) -> Unit,
    onUpdatePreamp: (Float) -> Unit,
    onSelectReverb: (ReverbPreset) -> Unit,
    onToggleVoiceClarity: (Boolean) -> Unit,
    onToggleNightMode: (Boolean) -> Unit,
    onToggleSkipSilence: (Boolean) -> Unit,
    onPitchChange: (Float) -> Unit,
    onResetEq: () -> Unit,
    onPersistEqNow: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Pro Audio & 300% Boost",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            VolumeBoostCard(
                boostPercent = eqState.volumeBoostPercent,
                isMuted = isMuted,
                onBoostChange = onBoostChange,
                onToggleMute = onToggleMute,
                onPersistEqNow = onPersistEqNow,
            )
            HighEqualizerCard(
                eqState = eqState,
                skipSilence = skipSilence,
                pitch = pitch,
                onToggleEq = onToggleEq,
                onSelectPreset = onSelectPreset,
                onUpdateBand = onUpdateBand,
                onUpdateBass = onUpdateBass,
                onUpdateVirtualizer = onUpdateVirtualizer,
                onUpdatePreamp = onUpdatePreamp,
                onSelectReverb = onSelectReverb,
                onToggleVoiceClarity = onToggleVoiceClarity,
                onToggleNightMode = onToggleNightMode,
                onToggleSkipSilence = onToggleSkipSilence,
                onPitchChange = onPitchChange,
                onResetEq = onResetEq,
                onPersistEqNow = onPersistEqNow,
            )
        }
    }
}
