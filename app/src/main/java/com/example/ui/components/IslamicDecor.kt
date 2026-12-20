package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.NotoNaskhArabicFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Subtle geometric Islamic 8-point star (Khatam / Mashrabiya) lattice pattern
 * drawn on Canvas at zero bitmap cost.
 */
@Composable
fun IslamicPatternOverlay(
    color: Color = MaterialTheme.colorScheme.primary,
    alpha: Float = 0.06f,
    spacingDp: Float = 72f,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val step = spacingDp.dp.toPx()
        val radius = step * 0.34f
        val stroke = Stroke(width = 1.dp.toPx())
        val drawColor = color.copy(alpha = alpha)

        var y = 0f
        var row = 0
        while (y < size.height + step) {
            val offsetX = if (row % 2 == 1) step / 2f else 0f
            var x = -offsetX
            while (x < size.width + step) {
                drawEightPointStar(Offset(x, y), radius, drawColor, stroke)
                x += step
            }
            y += step * 0.85f
            row++
        }
    }
}

private fun DrawScope.drawEightPointStar(
    center: Offset,
    radius: Float,
    color: Color,
    stroke: Stroke,
) {
    val path = Path()
    val innerRadius = radius * 0.48f
    val points = 16
    for (i in 0 until points) {
        val r = if (i % 2 == 0) radius else innerRadius
        val angle = (i * 2.0 * PI / points) - PI / 2.0
        val px = center.x + (r * cos(angle)).toFloat()
        val py = center.y + (r * sin(angle)).toFloat()
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    drawPath(path, color = color, style = stroke)
    drawCircle(color = color.copy(alpha = color.alpha * 0.72f), radius = innerRadius * 0.45f, center = center, style = stroke)
}

/**
 * Rich, zero-bitmap atmospheric backdrop combining a luminous radial spotlight aura,
 * multi-stop depth gradient, and delicate Islamic 8-point geometric lattice so every
 * screen feels lush and crafted across Emerald & Gold, Night, AMOLED, and Light themes.
 */
@Composable
fun VeloAtmosphereBackground(
    modifier: Modifier = Modifier,
    patternAlpha: Float = 0.065f,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to colors.surfaceContainerHigh.copy(alpha = 0.58f),
                    0.30f to colors.background,
                    0.78f to colors.background,
                    1f to colors.surfaceContainerLowest,
                ),
            ),
    ) {
        // Luminous corner radial aura behind headers & cards
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colors.primary.copy(alpha = 0.14f),
                        colors.secondary.copy(alpha = 0.06f),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.85f, size.height * 0.06f),
                    radius = size.width * 0.92f,
                ),
                radius = size.width * 0.92f,
                center = Offset(size.width * 0.85f, size.height * 0.06f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colors.secondary.copy(alpha = 0.10f),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.12f, size.height * 0.82f),
                    radius = size.width * 0.75f,
                ),
                radius = size.width * 0.75f,
                center = Offset(size.width * 0.12f, size.height * 0.82f),
            )
        }
        IslamicPatternOverlay(
            color = colors.primary,
            alpha = patternAlpha,
            spacingDp = 76f,
        )
        content()
    }
}

/**
 * Branded animated Splash Screen with Islamic geometric shimmer, new Emerald & Gold logo,
 * and bilingual title. Auto-dismissed by VeloPlayRoot after ~1.1s.
 */
@Composable
fun BrandSplashScreen(modifier: Modifier = Modifier) {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }

    val scale by animateFloatAsState(
        targetValue = if (started) 1f else 0.78f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "splash_scale",
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = 500),
        label = "splash_alpha",
    )

    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        colors.surfaceContainerHigh,
                        colors.background,
                        colors.surfaceContainerLowest,
                    ),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        IslamicPatternOverlay(
            color = colors.primary,
            alpha = 0.09f,
            spacingDp = 80f,
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .scale(scale)
                .alpha(contentAlpha),
        ) {
            Box(
                modifier = Modifier
                    .size(132.dp)
                    .clip(RoundedCornerShape(32.dp))
                    .border(
                        width = 2.dp,
                        brush = Brush.linearGradient(listOf(colors.primary, colors.secondary.copy(alpha = 0.45f))),
                        shape = RoundedCornerShape(32.dp),
                    ),
            ) {
                Image(
                    painter = painterResource(R.drawable.img_islamic_logo),
                    contentDescription = "VeloPlay Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Spacer(Modifier.height(22.dp))
            Text(
                text = "VeloPlay",
                style = MaterialTheme.typography.displaySmall,
                color = colors.primary,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "ویڈیو اور آڈیو اسٹوڈیو پلیئر",
                fontFamily = NotoNaskhArabicFamily,
                fontSize = 16.sp,
                color = colors.onBackground.copy(alpha = 0.88f),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "300% BOOST • 10-BAND EQ • HD PIP",
                style = MaterialTheme.typography.labelSmall,
                color = colors.secondary,
            )
        }
    }
}
