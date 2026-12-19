package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.ThemeMode

private val ObsidianDarkScheme = darkColorScheme(
    primary = PulseCoral,
    onPrimary = Color.White,
    primaryContainer = PulseCoralContainerDark,
    onPrimaryContainer = PulseCoralLight,
    secondary = WaveCyan,
    onSecondary = Color(0xFF002026),
    secondaryContainer = WaveCyanContainerDark,
    onSecondaryContainer = WaveCyan,
    tertiary = WarmAmber,
    onTertiary = Color(0xFF281900),
    background = ObsidianBg,
    onBackground = ObsidianTextPrimary,
    surface = ObsidianSurface,
    onSurface = ObsidianTextPrimary,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = ObsidianTextSecondary,
    surfaceContainerLowest = Color(0xFF07080B),
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    surfaceContainerHighest = Color(0xFF2C3142),
    outline = ObsidianOutline,
    outlineVariant = Color(0xFF202432),
    error = ErrorRed,
    onError = Color.White,
)

private val AmoledDarkScheme = darkColorScheme(
    primary = PulseCoral,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF33130C),
    onPrimaryContainer = PulseCoralLight,
    secondary = WaveCyan,
    onSecondary = Color(0xFF002026),
    secondaryContainer = Color(0xFF082228),
    onSecondaryContainer = WaveCyan,
    tertiary = WarmAmber,
    onTertiary = Color(0xFF281900),
    background = AmoledBg,
    onBackground = ObsidianTextPrimary,
    surface = AmoledSurface,
    onSurface = ObsidianTextPrimary,
    surfaceVariant = AmoledSurfaceHigh,
    onSurfaceVariant = ObsidianTextSecondary,
    surfaceContainerLowest = AmoledBg,
    surfaceContainerLow = AmoledSurface,
    surfaceContainer = AmoledSurfaceHigh,
    surfaceContainerHigh = AmoledSurfaceHighest,
    surfaceContainerHighest = Color(0xFF262630),
    outline = AmoledOutline,
    outlineVariant = Color(0xFF1A1A22),
    error = ErrorRed,
    onError = Color.White,
)

private val StudioLightScheme = lightColorScheme(
    primary = PulseCoral,
    onPrimary = Color.White,
    primaryContainer = PulseCoralContainerLight,
    onPrimaryContainer = Color(0xFF5A1607),
    secondary = WaveCyanDark,
    onSecondary = Color.White,
    secondaryContainer = WaveCyanContainerLight,
    onSecondaryContainer = Color(0xFF043440),
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    background = StudioLightBg,
    onBackground = StudioLightTextPrimary,
    surface = StudioLightSurface,
    onSurface = StudioLightTextPrimary,
    surfaceVariant = StudioLightSurfaceHigh,
    onSurfaceVariant = StudioLightTextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = StudioLightBg,
    surfaceContainer = StudioLightSurfaceHigh,
    surfaceContainerHigh = StudioLightSurfaceHighest,
    surfaceContainerHighest = Color(0xFFDADEEB),
    outline = StudioLightOutline,
    outlineVariant = Color(0xFFE5E8F0),
    error = Color(0xFFDC2626),
    onError = Color.White,
)

val VeloShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun VeloPlayTheme(
    themeMode: ThemeMode = ThemeMode.AMOLED,
    content: @Composable () -> Unit,
) {
    val colorScheme = when (themeMode) {
        ThemeMode.LIGHT -> StudioLightScheme
        ThemeMode.DARK -> ObsidianDarkScheme
        ThemeMode.AMOLED -> AmoledDarkScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = VeloTypography,
        shapes = VeloShapes,
        content = content,
    )
}
