package com.example.player

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import com.example.data.model.AppLanguage
import java.util.Locale

/**
 * Applies per-app language seamlessly across Android 7–16+:
 * - On Android 13+ (API 33+): updates system LocaleManager.applicationLocales
 * - On all versions: creates a localized Configuration Context for immediate in-process Compose updates
 */
object LocaleHelper {

    fun applySystemLocaleIfSupported(context: Context, language: AppLanguage) {
        runCatching {
            val tag = language.tag
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val lm = context.getSystemService(LocaleManager::class.java)
                val targetList = if (tag.isBlank()) {
                    LocaleList.getEmptyLocaleList()
                } else {
                    LocaleList.forLanguageTags(tag)
                }
                if (lm != null && lm.applicationLocales != targetList) {
                    lm.applicationLocales = targetList
                }
            }
            val locale = if (tag.isBlank()) {
                Locale.getDefault()
            } else {
                Locale.forLanguageTag(tag)
            }
            Locale.setDefault(locale)
        }
    }

    fun wrapContext(base: Context, language: AppLanguage): Context {
        val tag = language.tag
        if (tag.isBlank()) return base
        return runCatching {
            val locale = Locale.forLanguageTag(tag)
            val config = Configuration(base.resources.configuration)
            config.setLocale(locale)
            config.setLayoutDirection(locale)
            base.createConfigurationContext(config)
        }.getOrDefault(base)
    }

    fun isRtlLanguage(language: AppLanguage): Boolean {
        return when (language) {
            AppLanguage.UR, AppLanguage.AR -> true
            AppLanguage.EN, AppLanguage.HI -> false
            AppLanguage.SYSTEM -> {
                val sys = Locale.getDefault().language.lowercase()
                sys == "ur" || sys == "ar" || sys == "fa" || sys == "he"
            }
        }
    }

    fun isArabicScript(language: AppLanguage): Boolean {
        return when (language) {
            AppLanguage.UR, AppLanguage.AR -> true
            AppLanguage.EN, AppLanguage.HI -> false
            AppLanguage.SYSTEM -> {
                val sys = Locale.getDefault().language.lowercase()
                sys == "ur" || sys == "ar" || sys == "fa"
            }
        }
    }
}
