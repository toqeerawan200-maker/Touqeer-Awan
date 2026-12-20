package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeMute
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/**
 * Custom player volume overlay shown when hardware volume buttons are pressed
 * inside Video or Audio player screens, replacing the system volume popup.
 * Controls AudioManager STREAM_MUSIC directly and reflects 0..300% boost state.
 */
@Composable
fun CustomVolumeHud(
    visible: Boolean,
    systemVolume: Int,
    maxSystemVolume: Int,
    isMuted: Boolean,
    volumeBoostPercent: Int,
    onVolumeChange: (Int) -> Unit,
    onBoostChange: (Int) -> Unit,
    onToggleMute: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val safeMax = maxSystemVolume.coerceAtLeast(1)
    val sysPercent = if (isMuted || systemVolume <= 0) {
        0
    } else {
        ((systemVolume.toFloat() / safeMax.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
    }
    val effectivePercent = if (isMuted || sysPercent == 0) {
        0
    } else if (volumeBoostPercent > 100 && sysPercent >= 100) {
        volumeBoostPercent.coerceIn(100, 300)
    } else {
        ((sysPercent * volumeBoostPercent.coerceIn(0, 300)) / 100f).roundToInt()
    }
    val isBoostActive = !isMuted && effectivePercent > 100

    val colorScheme = MaterialTheme.colorScheme
    val accentColor = when {
        isMuted || sysPercent == 0 -> colorScheme.error
        isBoostActive -> colorScheme.secondary
        else -> colorScheme.primary
    }

    val icon = when {
        isMuted || sysPercent == 0 -> Icons.Rounded.VolumeOff
        isBoostActive -> Icons.Rounded.Bolt
        sysPercent < 25 -> Icons.Rounded.VolumeMute
        sysPercent < 60 -> Icons.Rounded.VolumeDown
        else -> Icons.Rounded.VolumeUp
    }

    // Combined 0..1 progress visual (fills 0..100% sys vol, glows gold above 100% boost)
    val sliderFraction = if (isMuted) 0f else (systemVolume.toFloat() / safeMax.toFloat()).coerceIn(0f, 1f)
    val animatedBoostFrac by animateFloatAsState(
        targetValue = ((volumeBoostPercent - 100).coerceIn(0, 200) / 200f),
        animationSpec = tween(durationMillis = 150),
        label = "hud_boost_frac",
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150)) + scaleIn(
            initialScale = 0.88f,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
        ),
        exit = fadeOut(tween(190)) + scaleOut(
            targetScale = 0.90f,
            animationSpec = tween(170),
        ),
        modifier = modifier,
    ) {
        Surface(
            color = colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
            contentColor = colorScheme.onSurface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
            shadowElevation = 12.dp,
            modifier = Modifier
                .widthIn(min = 240.dp, max = 336.dp)
                .testTag("custom_volume_hud"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    IconButton(
                        onClick = onToggleMute,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.16f))
                            .testTag("custom_volume_mute_btn"),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = if (isMuted) "Unmute volume" else "Mute volume",
                            tint = accentColor,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = when {
                                    isMuted -> "Muted"
                                    isBoostActive -> "Turbo Boost"
                                    else -> "Media Volume"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.onSurface.copy(alpha = 0.9f),
                            )
                            Text(
                                text = "$effectivePercent%",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = accentColor,
                                modifier = Modifier.testTag("custom_volume_percent"),
                            )
                        }
                        Slider(
                            value = sliderFraction,
                            onValueChange = { frac ->
                                val target = (frac * safeMax).roundToInt().coerceIn(0, safeMax)
                                onVolumeChange(target)
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = accentColor,
                                activeTrackColor = accentColor,
                                inactiveTrackColor = colorScheme.onSurface.copy(alpha = 0.2f),
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(32.dp)
                                .testTag("custom_volume_slider"),
                        )
                    }
                }

                // Seamless 100%-300% DSP Boost bar when volume is maxed or boost > 100%
                if (!isMuted && (sysPercent >= 95 || volumeBoostPercent > 100)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 6.dp, end = 6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = "Software boost",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Boost",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(colorScheme.onSurface.copy(alpha = 0.14f)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(animatedBoostFrac.coerceIn(0f, 1f))
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.primary,
                                                MaterialTheme.colorScheme.secondary,
                                            ),
                                        ),
                                    ),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Slider(
                            value = volumeBoostPercent.toFloat(),
                            onValueChange = { onBoostChange(it.roundToInt().coerceIn(100, 300)) },
                            valueRange = 100f..300f,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.secondary,
                                activeTrackColor = Color.Transparent,
                                inactiveTrackColor = Color.Transparent,
                            ),
                            modifier = Modifier
                                .width(72.dp)
                                .height(24.dp),
                        )
                    }
                }
            }
        }
    }
}
