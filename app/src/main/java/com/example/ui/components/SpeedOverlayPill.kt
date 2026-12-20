package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

val HoldSpeedSteps = listOf(1.5f, 2.0f, 2.5f, 3.0f, 4.0f)

/**
 * Playit-style Press-and-Hold Sliding Speed Pill.
 * Displays the active temporary speed and step dots (1.5× → 2× → 2.5× → 3× → 4×)
 * while the user slides horizontally during a long press.
 */
@Composable
fun SpeedOverlayPill(
    activeSpeed: Float,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        color = colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
        contentColor = colorScheme.onSurface,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.2.dp, colorScheme.primary.copy(alpha = 0.72f)),
        shadowElevation = 10.dp,
        modifier = modifier.testTag("video_speed_hold_pill"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.FastForward,
                    contentDescription = "Temporary speed boost",
                    tint = colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "${formatSpeedLabel(activeSpeed)} SPEED",
                    style = MaterialTheme.typography.labelLarge,
                    color = colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HoldSpeedSteps.forEach { step ->
                    val isSelected = abs(activeSpeed - step) < 0.08f
                    val bg by animateColorAsState(
                        targetValue = if (isSelected) colorScheme.primary else colorScheme.onSurface.copy(alpha = 0.14f),
                        animationSpec = tween(120),
                        label = "speed_step_bg",
                    )
                    val fg by animateColorAsState(
                        targetValue = if (isSelected) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
                        animationSpec = tween(120),
                        label = "speed_step_fg",
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(bg)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = formatSpeedLabel(step),
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = fg,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = "Slide left/right • Release to reset",
                fontSize = 10.sp,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

fun formatSpeedLabel(speed: Float): String {
    val clean = speed.coerceIn(0.25f, 4.0f)
    return if (abs(clean - clean.toInt().toFloat()) < 0.01f) {
        "${clean.toInt()}x"
    } else {
        val text = "%.2f".format(clean).trimEnd('0').trimEnd('.')
        "${text}x"
    }
}
