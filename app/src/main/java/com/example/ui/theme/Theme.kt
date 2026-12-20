package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.ThemeMode

private val IslamicEmeraldGoldScheme = darkColorScheme(
    primary = ImperialGold,
    onPrimary = Color(0xFF1F1600),
    primaryContainer = ImperialGoldContainer,
    onPrimaryContainer = ImperialGoldBright,
    secondary = EmeraldMintAccent,
    onSecondary = Color(0xFF002418),
    secondaryContainer = EmeraldMintContainer,
    onSecondaryContainer = EmeraldMintAccent,
    tertiary = ImperialGoldBright,
    onTertiary = Color(0xFF281D00),
    background = EmeraldDeepBg,
    onBackground = WarmIvoryText,
    surface = EmeraldSurface,
    onSurface = WarmIvoryText,
    surfaceVariant = EmeraldSurfaceHigh,
    onSurfaceVariant = WarmSageSecondaryText,
    surfaceContainerLowest = Color(0xFF02110C),
    surfaceContainerLow = EmeraldSurface,
    surfaceContainer = EmeraldSurfaceHigh,
    surfaceContainerHigh = EmeraldSurfaceHighest,
    surfaceContainerHighest = Color(0xFF195343),
    outline = EmeraldOutline,
    outlineVariant = EmeraldOutlineSubtle,
    error = ErrorRed,
    onError = Color.White,
)

private val IslamicNightMashrabiyaScheme = darkColorScheme(
    primary = NightGold,
    onPrimary = Color(0xFF241A00),
    primaryContainer = Color(0xFF33290C),
    onPrimaryContainer = ImperialGoldBright,
    secondary = NightSapphire,
    onSecondary = Color(0xFF002235),
    secondaryContainer = NightSapphireContainer,
    onSecondaryContainer = NightSapphire,
    tertiary = WarmAmber,
    onTertiary = Color(0xFF281900),
    background = NightBg,
    onBackground = NightTextPrimary,
    surface = NightSurface,
    onSurface = NightTextPrimary,
    surfaceVariant = NightSurfaceHigh,
    onSurfaceVariant = NightTextSecondary,
    surfaceContainerLowest = Color(0xFF050A16),
    surfaceContainerLow = NightSurface,
    surfaceContainer = NightSurfaceHigh,
    surfaceContainerHigh = NightSurfaceHighest,
    surfaceContainerHighest = Color(0xFF283B68),
    outline = NightOutline,
    outlineVariant = NightOutlineSubtle,
    error = ErrorRed,
    onError = Color.White,
)

private val AmoledDarkScheme = darkColorScheme(
    primary = ImperialGold,
    onPrimary = Color(0xFF1F1600),
    primaryContainer = Color(0xFF2D2308),
    onPrimaryContainer = ImperialGoldBright,
    secondary = AmoledTeal,
    onSecondary = Color(0xFF002420),
    secondaryContainer = Color(0xFF0A2925),
    onSecondaryContainer = AmoledTeal,
    tertiary = WarmAmber,
    onTertiary = Color(0xFF281900),
    background = AmoledBg,
    onBackground = WarmIvoryText,
    surface = AmoledSurface,
    onSurface = WarmIvoryText,
    surfaceVariant = AmoledSurfaceHigh,
    onSurfaceVariant = WarmSageSecondaryText,
    surfaceContainerLowest = AmoledBg,
    surfaceContainerLow = AmoledSurface,
    surfaceContainer = AmoledSurfaceHigh,
    surfaceContainerHigh = AmoledSurfaceHighest,
    surfaceContainerHighest = Color(0xFF262E2B),
    outline = AmoledOutline,
    outlineVariant = Color(0xFF19211E),
    error = ErrorRed,
    onError = Color.White,
)

private val ClassicLightScheme = lightColorScheme(
    primary = ClassicLightEmerald,
    onPrimary = Color.White,
    primaryContainer = ClassicLightEmeraldContainer,
    onPrimaryContainer = Color(0xFF023828),
    secondary = ClassicLightGold,
    onSecondary = Color.White,
    secondaryContainer = ClassicLightGoldContainer,
    onSecondaryContainer = Color(0xFF473102),
    tertiary = Color(0xFFC27803),
    onTertiary = Color.White,
    background = ClassicLightBg,
    onBackground = ClassicLightTextPrimary,
    surface = ClassicLightSurface,
    onSurface = ClassicLightTextPrimary,
    surfaceVariant = ClassicLightSurfaceHigh,
    onSurfaceVariant = ClassicLightTextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = ClassicLightBg,
    surfaceContainer = ClassicLightSurfaceHigh,
    surfaceContainerHigh = ClassicLightSurfaceHighest,
    surfaceContainerHighest = Color(0xFFDAD4C2),
    outline = ClassicLightOutline,
    outlineVariant = Color(0xFFE7E2D4),
    error = Color(0xFFDC2626),
    onError = Color.White,
)

val VeloShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun VeloPlayTheme(
    themeMode: ThemeMode = ThemeMode.ISLAMIC_EMERALD,
    content: @Composable () -> Unit,
) {
    val colorScheme = when (themeMode) {
        ThemeMode.ISLAMIC_EMERALD -> IslamicEmeraldGoldScheme
        ThemeMode.ISLAMIC_NIGHT -> IslamicNightMashrabiyaScheme
        ThemeMode.AMOLED -> AmoledDarkScheme
        ThemeMode.LIGHT -> ClassicLightScheme
    }

    val isLight = themeMode == ThemeMode.LIGHT
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = isLight
            insetsController.isAppearanceLightNavigationBars = isLight
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = VeloTypography,
        shapes = VeloShapes,
        content = content,
    )
}
