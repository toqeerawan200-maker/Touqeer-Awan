package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.EqualizerUiState
import com.example.data.model.SubtitleSettings
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.veloDataStore by preferencesDataStore(name = "veloplay_prefs")

class SettingsStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SUBTITLE_SCALE = floatPreferencesKey("subtitle_scale")
        val SUBTITLE_BG_OPACITY = floatPreferencesKey("subtitle_bg_opacity")
        val DEFAULT_SPEED = floatPreferencesKey("default_speed")
        val RESUME_ENABLED = booleanPreferencesKey("resume_enabled")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET = stringPreferencesKey("eq_preset")
        val EQ_BANDS = stringPreferencesKey("eq_bands")
        val BASS_BOOST = intPreferencesKey("bass_boost")
        val VIRTUALIZER = intPreferencesKey("virtualizer")
    }

    val themeMode: Flow<ThemeMode> = context.veloDataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE] ?: ThemeMode.AMOLED.name
        runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.AMOLED)
    }

    val subtitleSettings: Flow<SubtitleSettings> = context.veloDataStore.data.map { prefs ->
        SubtitleSettings(
            fontSizeSp = prefs[Keys.SUBTITLE_SCALE] ?: 18f,
            bgOpacity = prefs[Keys.SUBTITLE_BG_OPACITY] ?: 0.55f,
        )
    }

    val resumeEnabled: Flow<Boolean> = context.veloDataStore.data.map { prefs ->
        prefs[Keys.RESUME_ENABLED] ?: true
    }

    val defaultSpeed: Flow<Float> = context.veloDataStore.data.map { prefs ->
        prefs[Keys.DEFAULT_SPEED] ?: 1.0f
    }

    val equalizerState: Flow<EqualizerUiState> = context.veloDataStore.data.map { prefs ->
        val rawBands = prefs[Keys.EQ_BANDS]
        val bands = rawBands
            ?.split(",")
            ?.mapNotNull { it.toFloatOrNull() }
            ?.takeIf { it.size == 5 }
            ?: listOf(0f, 0f, 0f, 0f, 0f)
        EqualizerUiState(
            enabled = prefs[Keys.EQ_ENABLED] ?: false,
            presetName = prefs[Keys.EQ_PRESET] ?: "Flat",
            bandLevelsDb = bands,
            bassBoost = prefs[Keys.BASS_BOOST] ?: 0,
            virtualizer = prefs[Keys.VIRTUALIZER] ?: 0,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.veloDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setSubtitleScale(sizeSp: Float) {
        context.veloDataStore.edit { it[Keys.SUBTITLE_SCALE] = sizeSp.coerceIn(12f, 34f) }
    }

    suspend fun setSubtitleBgOpacity(opacity: Float) {
        context.veloDataStore.edit { it[Keys.SUBTITLE_BG_OPACITY] = opacity.coerceIn(0f, 0.95f) }
    }

    suspend fun setResumeEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.RESUME_ENABLED] = enabled }
    }

    suspend fun setDefaultSpeed(speed: Float) {
        context.veloDataStore.edit { it[Keys.DEFAULT_SPEED] = speed.coerceIn(0.25f, 3.0f) }
    }

    suspend fun saveEqualizer(state: EqualizerUiState) {
        context.veloDataStore.edit { prefs ->
            prefs[Keys.EQ_ENABLED] = state.enabled
            prefs[Keys.EQ_PRESET] = state.presetName
            prefs[Keys.EQ_BANDS] = state.bandLevelsDb.joinToString(",")
            prefs[Keys.BASS_BOOST] = state.bassBoost.coerceIn(0, 1000)
            prefs[Keys.VIRTUALIZER] = state.virtualizer.coerceIn(0, 1000)
        }
    }
}
