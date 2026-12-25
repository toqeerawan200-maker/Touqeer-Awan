package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.FontSizeScale

val InterFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold),
)

val SpaceGroteskFamily = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.Medium),
    Font(R.font.space_grotesk, FontWeight.SemiBold),
    Font(R.font.space_grotesk, FontWeight.Bold),
)

val PlusJakartaSansFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
)

val JetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.Bold),
)

val NotoNaskhArabicFamily = FontFamily(
    Font(R.font.noto_naskh_arabic, FontWeight.Normal),
    Font(R.font.noto_naskh_arabic, FontWeight.Medium),
    Font(R.font.noto_naskh_arabic, FontWeight.SemiBold),
    Font(R.font.noto_naskh_arabic, FontWeight.Bold),
)

fun buildVeloTypography(
    fontScale: FontSizeScale = FontSizeScale.DEFAULT,
    boldText: Boolean = true,
    useArabicScript: Boolean = false,
): Typography {
    val s = fontScale.scale
    val displayFamily = if (useArabicScript) NotoNaskhArabicFamily else InterFamily
    val bodyFamily = if (useArabicScript) NotoNaskhArabicFamily else InterFamily
    val monoFamily = if (useArabicScript) NotoNaskhArabicFamily else JetBrainsMonoFamily

    val wRegular = if (boldText) FontWeight.Medium else FontWeight.Normal
    val wMedium = if (boldText) FontWeight.SemiBold else FontWeight.Medium
    val wSemi = if (boldText) FontWeight.Bold else FontWeight.SemiBold
    val wBold = FontWeight.Bold

    return Typography(
        displaySmall = TextStyle(
            fontFamily = displayFamily,
            fontWeight = wBold,
            fontSize = (32f * s).sp,
            lineHeight = (38f * s).sp,
            letterSpacing = (-0.5).sp,
        ),
        headlineMedium = TextStyle(
            fontFamily = displayFamily,
            fontWeight = wBold,
            fontSize = (26f * s).sp,
            lineHeight = (32f * s).sp,
            letterSpacing = (-0.3).sp,
        ),
        headlineSmall = TextStyle(
            fontFamily = displayFamily,
            fontWeight = wBold,
            fontSize = (22f * s).sp,
            lineHeight = (28f * s).sp,
        ),
        titleLarge = TextStyle(
            fontFamily = displayFamily,
            fontWeight = wBold,
            fontSize = (19f * s).sp,
            lineHeight = (25f * s).sp,
        ),
        titleMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = wSemi,
            fontSize = (16f * s).sp,
            lineHeight = (22f * s).sp,
        ),
        titleSmall = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = wSemi,
            fontSize = (14f * s).sp,
            lineHeight = (20f * s).sp,
        ),
        bodyLarge = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = wRegular,
            fontSize = (15.5f * s).sp,
            lineHeight = (22.5f * s).sp,
        ),
        bodyMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = wRegular,
            fontSize = (13.5f * s).sp,
            lineHeight = (19.5f * s).sp,
        ),
        bodySmall = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = wRegular,
            fontSize = (12f * s).sp,
            lineHeight = (17f * s).sp,
        ),
        labelLarge = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = wSemi,
            fontSize = (14f * s).sp,
            lineHeight = (19f * s).sp,
        ),
        labelMedium = TextStyle(
            fontFamily = monoFamily,
            fontWeight = wMedium,
            fontSize = (11.5f * s).sp,
            lineHeight = (15f * s).sp,
            letterSpacing = 0.2.sp,
        ),
        labelSmall = TextStyle(
            fontFamily = monoFamily,
            fontWeight = wMedium,
            fontSize = (10.5f * s).sp,
            lineHeight = (13.5f * s).sp,
            letterSpacing = 0.3.sp,
        ),
    )
}

val VeloTypography = buildVeloTypography()
