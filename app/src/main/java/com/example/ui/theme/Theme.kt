package com.example.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.AccentColor
import com.example.data.model.AppLanguage
import com.example.data.model.FontSizeScale
import com.example.data.model.ThemeMode
import com.example.player.LocaleHelper

private data class AccentTokens(
    val darkPrimary: Color,
    val darkOnPrimary: Color,
    val darkContainer: Color,
    val darkOnContainer: Color,
    val darkSecondary: Color,
    val lightPrimary: Color,
    val lightContainer: Color,
    val lightOnContainer: Color,
    val lightSecondary: Color,
)

private fun accentTokensFor(accent: AccentColor): AccentTokens = when (accent) {
    AccentColor.EMERALD -> AccentTokens(
        darkPrimary = Color(0xFF34D399),
        darkOnPrimary = Color(0xFF002116),
        darkContainer = Color(0xFF0B3B2D),
        darkOnContainer = Color(0xFF9EF5D1),
        darkSecondary = Color(0xFFD4AF37),
        lightPrimary = Color(0xFF047857),
        lightContainer = Color(0xFFD1FAE5),
        lightOnContainer = Color(0xFF023828),
        lightSecondary = Color(0xFFB4841E),
    )
    AccentColor.TEAL -> AccentTokens(
        darkPrimary = Color(0xFF2DD4BF),
        darkOnPrimary = Color(0xFF00201D),
        darkContainer = Color(0xFF0A3A36),
        darkOnContainer = Color(0xFF99F6E4),
        darkSecondary = Color(0xFF38BDF8),
        lightPrimary = Color(0xFF0F766E),
        lightContainer = Color(0xFFCCFBF1),
        lightOnContainer = Color(0xFF042F2E),
        lightSecondary = Color(0xFF0284C7),
    )
    AccentColor.GOLD -> AccentTokens(
        darkPrimary = Color(0xFFE5C158),
        darkOnPrimary = Color(0xFF261C00),
        darkContainer = Color(0xFF3E3008),
        darkOnContainer = Color(0xFFFFE594),
        darkSecondary = Color(0xFF34D399),
        lightPrimary = Color(0xFFA16207),
        lightContainer = Color(0xFFFEF3C7),
        lightOnContainer = Color(0xFF422006),
        lightSecondary = Color(0xFF059669),
    )
    AccentColor.BLUE -> AccentTokens(
        darkPrimary = Color(0xFF60A5FA),
        darkOnPrimary = Color(0xFF001C3B),
        darkContainer = Color(0xFF102A54),
        darkOnContainer = Color(0xFFBFDBFE),
        darkSecondary = Color(0xFF38BDF8),
        lightPrimary = Color(0xFF1D4ED8),
        lightContainer = Color(0xFFDBEAFE),
        lightOnContainer = Color(0xFF1E3A8A),
        lightSecondary = Color(0xFF0284C7),
    )
    AccentColor.ROSE -> AccentTokens(
        darkPrimary = Color(0xFFFB7185),
        darkOnPrimary = Color(0xFF32000E),
        darkContainer = Color(0xFF4C1124),
        darkOnContainer = Color(0xFFFECDD3),
        darkSecondary = Color(0xFFF59E0B),
        lightPrimary = Color(0xFFBE123C),
        lightContainer = Color(0xFFFFE4E6),
        lightOnContainer = Color(0xFF4C0519),
        lightSecondary = Color(0xFFD97706),
    )
}

private fun buildColorScheme(
    isLight: Boolean,
    isAmoled: Boolean,
    accent: AccentColor,
    dynamicColor: Boolean,
    context: android.content.Context,
): ColorScheme {
    if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val base = if (isLight) dynamicLightColorScheme(context) else dynamicDarkColorScheme(context)
        return if (isAmoled && !isLight) {
            base.copy(
                background = Color.Black,
                surface = Color(0xFF08090A),
                surfaceContainerLowest = Color.Black,
                surfaceContainerLow = Color(0xFF0C0E10),
                surfaceContainer = Color(0xFF131619),
                surfaceContainerHigh = Color(0xFF1B1F24),
                surfaceContainerHighest = Color(0xFF242930),
            )
        } else {
            base
        }
    }

    val tokens = accentTokensFor(accent)
    return if (isLight) {
        lightColorScheme(
            primary = tokens.lightPrimary,
            onPrimary = Color.White,
            primaryContainer = tokens.lightContainer,
            onPrimaryContainer = tokens.lightOnContainer,
            secondary = tokens.lightSecondary,
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFECEFF3),
            onSecondaryContainer = Color(0xFF1B2430),
            tertiary = tokens.lightSecondary,
            onTertiary = Color.White,
            background = Color(0xFFF7F8FA),
            onBackground = Color(0xFF11171D),
            surface = Color.White,
            onSurface = Color(0xFF11171D),
            surfaceVariant = Color(0xFFECEFF4),
            onSurfaceVariant = Color(0xFF4B5666),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color(0xFFF3F5F8),
            surfaceContainer = Color(0xFFECEFF4),
            surfaceContainerHigh = Color(0xFFE3E7EE),
            surfaceContainerHighest = Color(0xFFD7DDE7),
            outline = Color(0xFFB8C2D1),
            outlineVariant = Color(0xFFDFE5EE),
            error = Color(0xFFDC2626),
            onError = Color.White,
        )
    } else if (isAmoled) {
        darkColorScheme(
            primary = tokens.darkPrimary,
            onPrimary = tokens.darkOnPrimary,
            primaryContainer = tokens.darkContainer,
            onPrimaryContainer = tokens.darkOnContainer,
            secondary = tokens.darkSecondary,
            onSecondary = Color(0xFF001C16),
            secondaryContainer = Color(0xFF171C22),
            onSecondaryContainer = Color(0xFFE5ECF4),
            tertiary = tokens.darkSecondary,
            onTertiary = Color(0xFF14181F),
            background = Color.Black,
            onBackground = Color(0xFFF5F7FA),
            surface = Color(0xFF080A0C),
            onSurface = Color(0xFFF5F7FA),
            surfaceVariant = Color(0xFF13161A),
            onSurfaceVariant = Color(0xFFA7B2C2),
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF0B0D10),
            surfaceContainer = Color(0xFF121519),
            surfaceContainerHigh = Color(0xFF1B1F25),
            surfaceContainerHighest = Color(0xFF242931),
            outline = Color(0xFF333B46),
            outlineVariant = Color(0xFF1F242C),
            error = ErrorRed,
            onError = Color.White,
        )
    } else {
        darkColorScheme(
            primary = tokens.darkPrimary,
            onPrimary = tokens.darkOnPrimary,
            primaryContainer = tokens.darkContainer,
            onPrimaryContainer = tokens.darkOnContainer,
            secondary = tokens.darkSecondary,
            onSecondary = Color(0xFF0B1C16),
            secondaryContainer = Color(0xFF1B2432),
            onSecondaryContainer = Color(0xFFE4ECF7),
            tertiary = tokens.darkSecondary,
            onTertiary = Color(0xFF1A1E26),
            background = Color(0xFF0B0F14),
            onBackground = Color(0xFFF3F6FA),
            surface = Color(0xFF11161D),
            onSurface = Color(0xFFF3F6FA),
            surfaceVariant = Color(0xFF19212B),
            onSurfaceVariant = Color(0xFFA4B1C4),
            surfaceContainerLowest = Color(0xFF080B0F),
            surfaceContainerLow = Color(0xFF11161D),
            surfaceContainer = Color(0xFF161D26),
            surfaceContainerHigh = Color(0xFF1E2733),
            surfaceContainerHighest = Color(0xFF263140),
            outline = Color(0xFF334155),
            outlineVariant = Color(0xFF222C3A),
            error = ErrorRed,
            onError = Color.White,
        )
    }
}

val VeloShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun VeloPlayTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    accentColor: AccentColor = AccentColor.EMERALD,
    dynamicColorEnabled: Boolean = false,
    fontSizeScale: FontSizeScale = FontSizeScale.DEFAULT,
    boldTextEnabled: Boolean = true,
    appLanguage: AppLanguage = AppLanguage.SYSTEM,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val isLight = when (themeMode) {
        ThemeMode.LIGHT -> true
        ThemeMode.DARK, ThemeMode.AMOLED -> false
        ThemeMode.SYSTEM -> !systemDark
    }
    val isAmoled = themeMode == ThemeMode.AMOLED
    val baseContext = LocalContext.current
    val localizedContext = remember(baseContext, appLanguage) {
        LocaleHelper.wrapContext(baseContext, appLanguage)
    }
    val layoutDirection = if (LocaleHelper.isRtlLanguage(appLanguage)) {
        LayoutDirection.Rtl
    } else {
        LayoutDirection.Ltr
    }
    val useArabicScript = LocaleHelper.isArabicScript(appLanguage)

    val colorScheme = remember(isLight, isAmoled, accentColor, dynamicColorEnabled, localizedContext) {
        buildColorScheme(isLight, isAmoled, accentColor, dynamicColorEnabled, localizedContext)
    }
    val typography = remember(fontSizeScale, boldTextEnabled, useArabicScript) {
        buildVeloTypography(fontSizeScale, boldTextEnabled, useArabicScript)
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = isLight
            insetsController.isAppearanceLightNavigationBars = isLight
        }
    }

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalLayoutDirection provides layoutDirection,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = VeloShapes,
            content = content,
        )
    }
}
