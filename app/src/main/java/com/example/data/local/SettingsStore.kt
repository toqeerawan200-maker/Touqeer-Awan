package com.example.data.local

import android.content.Context
import android.util.Base64
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AccentColor
import com.example.data.model.AppLanguage
import com.example.data.model.AppLogoOption
import com.example.data.model.AudioTapMode
import com.example.data.model.DecoderMode
import com.example.data.model.EqualizerPresets
import com.example.data.model.EqualizerUiState
import com.example.data.model.FontSizeScale
import com.example.data.model.HdrMode
import com.example.data.model.HudStyle
import com.example.data.model.PlaybackPreferences
import com.example.data.model.ReverbPreset
import com.example.data.model.SubtitleSettings
import com.example.data.model.ThemeMode
import com.example.data.model.VisualizerStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom

private val Context.veloDataStore by preferencesDataStore(name = "veloplay_prefs")

class SettingsStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_COLOR = stringPreferencesKey("accent_color")
        val DYNAMIC_COLOR_ENABLED = booleanPreferencesKey("dynamic_color_enabled")
        val FONT_SIZE_SCALE = stringPreferencesKey("font_size_scale")
        val BOLD_TEXT_ENABLED = booleanPreferencesKey("bold_text_enabled")
        val SHOW_TAB_LABELS = booleanPreferencesKey("show_tab_labels")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val HDR_MODE = stringPreferencesKey("hdr_mode")
        val REPLAY_GAIN_ENABLED = booleanPreferencesKey("replay_gain_enabled")
        val SAF_TREE_URIS = stringSetPreferencesKey("saf_tree_uris")
        val BACKGROUND_AUDIO_ENABLED = booleanPreferencesKey("background_audio_enabled")

        val SUBTITLE_SCALE = floatPreferencesKey("subtitle_scale")
        val SUBTITLE_BG_OPACITY = floatPreferencesKey("subtitle_bg_opacity")
        val SUBTITLE_TEXT_COLOR = longPreferencesKey("subtitle_text_color")
        val SUBTITLE_DELAY_MS = longPreferencesKey("subtitle_delay_ms")
        val DEFAULT_SPEED = floatPreferencesKey("default_speed")
        val DEFAULT_PITCH = floatPreferencesKey("default_pitch")
        val RESUME_ENABLED = booleanPreferencesKey("resume_enabled")
        val SKIP_SILENCE = booleanPreferencesKey("skip_silence")
        val DOUBLE_TAP_SEEK_SEC = intPreferencesKey("double_tap_seek_sec")
        val LONG_PRESS_SPEED = floatPreferencesKey("long_press_speed")
        val USE_TEXTURE_VIEW = booleanPreferencesKey("use_texture_view")
        val AUDIO_TAP_MODE = stringPreferencesKey("audio_tap_mode")
        val VISUALIZER_ENABLED = booleanPreferencesKey("visualizer_enabled")
        val VISUALIZER_STYLE = stringPreferencesKey("visualizer_style")
        val VISUALIZER_SENSITIVITY = floatPreferencesKey("visualizer_sensitivity")
        val PLAY_WITH_OTHER_APPS = booleanPreferencesKey("play_with_other_apps")
        val GAPLESS_PLAYBACK = booleanPreferencesKey("gapless_playback")
        val CROSSFADE_ENABLED = booleanPreferencesKey("crossfade_enabled")
        val CROSSFADE_DURATION_SEC = intPreferencesKey("crossfade_duration_sec")
        val LIVE_PILL_ENABLED = booleanPreferencesKey("live_pill_enabled")
        val LIVE_UPDATE_NOTIF_ENABLED = booleanPreferencesKey("live_update_notif_enabled")
        val CUSTOM_VOLUME_HUD_ENABLED = booleanPreferencesKey("custom_volume_hud_enabled")
        val SHOW_CLOCK_IN_FULLSCREEN = booleanPreferencesKey("show_clock_in_fullscreen")
        val SHOW_HIDDEN_FILES = booleanPreferencesKey("show_hidden_files")
        val DECODER_MODE = stringPreferencesKey("decoder_mode")
        val HUD_STYLE = stringPreferencesKey("hud_style")
        val APP_LOGO_OPTION = stringPreferencesKey("app_logo_option")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val UPDATE_MANIFEST_URL = stringPreferencesKey("update_manifest_url")
        val VAULT_PIN_HASH = stringPreferencesKey("vault_pin_hash")
        val VAULT_PIN_SALT = stringPreferencesKey("vault_pin_salt")
        val VAULT_BIOMETRIC_ENABLED = booleanPreferencesKey("vault_biometric_enabled")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET = stringPreferencesKey("eq_preset")
        val EQ_BANDS = stringPreferencesKey("eq_bands_10")
        val BASS_BOOST = intPreferencesKey("bass_boost")
        val VIRTUALIZER = intPreferencesKey("virtualizer")
        val PREAMP_DB = floatPreferencesKey("preamp_db")
        val REVERB_PRESET = stringPreferencesKey("reverb_preset")
        val VOICE_CLARITY = booleanPreferencesKey("voice_clarity")
        val NIGHT_MODE = booleanPreferencesKey("night_mode")
        val VOLUME_BOOST = intPreferencesKey("volume_boost_pct")
        val SAFE_MODE_ENABLED = booleanPreferencesKey("safe_mode_enabled")
        val LAST_SUCCESSFUL_PLAYBACK_MS = longPreferencesKey("last_successful_playback_ms")
        val DEVELOPER_OPTIONS_UNLOCKED = booleanPreferencesKey("developer_options_unlocked")
        val SLOW_MAIN_THREAD_LOG_ENABLED = booleanPreferencesKey("slow_main_thread_log_enabled")
        val NEXT_EPISODE_AUTO_PLAY = booleanPreferencesKey("next_episode_auto_play")
        val SHAKE_TO_SKIP_ENABLED = booleanPreferencesKey("shake_to_skip_enabled")
        val AUTO_RESUME_HEADSET = booleanPreferencesKey("auto_resume_headset")
    }

    val themeMode: Flow<ThemeMode> = context.veloDataStore.data.map { prefs ->
        when (val raw = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name) {
            "ISLAMIC_EMERALD", "ISLAMIC_NIGHT" -> ThemeMode.DARK
            else -> runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.DARK)
        }
    }

    val subtitleSettings: Flow<SubtitleSettings> = context.veloDataStore.data.map { prefs ->
        SubtitleSettings(
            fontSizeSp = prefs[Keys.SUBTITLE_SCALE] ?: 18f,
            bgOpacity = prefs[Keys.SUBTITLE_BG_OPACITY] ?: 0.55f,
            textColorArgb = prefs[Keys.SUBTITLE_TEXT_COLOR] ?: 0xFFFFFFFFL,
            delayMs = prefs[Keys.SUBTITLE_DELAY_MS] ?: 0L,
        )
    }

    val resumeEnabled: Flow<Boolean> = context.veloDataStore.data.map { prefs ->
        prefs[Keys.RESUME_ENABLED] ?: true
    }

    val skipSilence: Flow<Boolean> = context.veloDataStore.data.map { prefs ->
        prefs[Keys.SKIP_SILENCE] ?: false
    }

    val defaultSpeed: Flow<Float> = context.veloDataStore.data.map { prefs ->
        prefs[Keys.DEFAULT_SPEED] ?: 1.0f
    }

    val defaultPitch: Flow<Float> = context.veloDataStore.data.map { prefs ->
        prefs[Keys.DEFAULT_PITCH] ?: 1.0f
    }

    val doubleTapSeekSec: Flow<Int> = context.veloDataStore.data.map { prefs ->
        (prefs[Keys.DOUBLE_TAP_SEEK_SEC] ?: 10).coerceIn(5, 30)
    }

    val longPressSpeed: Flow<Float> = context.veloDataStore.data.map { prefs ->
        if ((prefs[Keys.LONG_PRESS_SPEED] ?: 2.0f) >= 3.5f) 4.0f else 2.0f
    }

    val useTextureView: Flow<Boolean> = context.veloDataStore.data.map { prefs ->
        prefs[Keys.USE_TEXTURE_VIEW] ?: false
    }

    val audioTapMode: Flow<AudioTapMode> = context.veloDataStore.data.map { prefs ->
        val raw = prefs[Keys.AUDIO_TAP_MODE] ?: AudioTapMode.CLASSIC.name
        runCatching { AudioTapMode.valueOf(raw) }.getOrDefault(AudioTapMode.CLASSIC)
    }

    val visualizerEnabled: Flow<Boolean> = context.veloDataStore.data.map { prefs ->
        prefs[Keys.VISUALIZER_ENABLED] ?: true
    }

    val visualizerStyle: Flow<VisualizerStyle> = context.veloDataStore.data.map { prefs ->
        val raw = prefs[Keys.VISUALIZER_STYLE] ?: VisualizerStyle.RADIAL.name
        runCatching { VisualizerStyle.valueOf(raw) }.getOrDefault(VisualizerStyle.RADIAL)
    }

    val visualizerSensitivity: Flow<Float> = context.veloDataStore.data.map { prefs ->
        (prefs[Keys.VISUALIZER_SENSITIVITY] ?: 1.15f).coerceIn(0.5f, 2.0f)
    }

    val playbackPreferences: Flow<PlaybackPreferences> = context.veloDataStore.data.map { prefs ->
        val decoder = runCatching {
            DecoderMode.valueOf(prefs[Keys.DECODER_MODE] ?: DecoderMode.AUTO.name)
        }.getOrDefault(DecoderMode.AUTO)
        val hud = runCatching {
            HudStyle.valueOf(prefs[Keys.HUD_STYLE] ?: HudStyle.EDGE_CAPSULE.name)
        }.getOrDefault(HudStyle.EDGE_CAPSULE)
        val logo = runCatching {
            AppLogoOption.valueOf(prefs[Keys.APP_LOGO_OPTION] ?: AppLogoOption.EMERALD_GOLD.name)
        }.getOrDefault(AppLogoOption.EMERALD_GOLD)
        val accent = runCatching {
            AccentColor.valueOf(prefs[Keys.ACCENT_COLOR] ?: AccentColor.EMERALD.name)
        }.getOrDefault(AccentColor.EMERALD)
        val fontScale = runCatching {
            FontSizeScale.valueOf(prefs[Keys.FONT_SIZE_SCALE] ?: FontSizeScale.DEFAULT.name)
        }.getOrDefault(FontSizeScale.DEFAULT)
        val language = runCatching {
            AppLanguage.valueOf(prefs[Keys.APP_LANGUAGE] ?: AppLanguage.SYSTEM.name)
        }.getOrDefault(AppLanguage.SYSTEM)
        val hdr = runCatching {
            HdrMode.valueOf(prefs[Keys.HDR_MODE] ?: HdrMode.AUTO.name)
        }.getOrDefault(HdrMode.AUTO)

        PlaybackPreferences(
            playWithOtherApps = prefs[Keys.PLAY_WITH_OTHER_APPS] ?: false,
            gaplessPlayback = prefs[Keys.GAPLESS_PLAYBACK] ?: true,
            crossfadeEnabled = prefs[Keys.CROSSFADE_ENABLED] ?: false,
            crossfadeDurationSec = (prefs[Keys.CROSSFADE_DURATION_SEC] ?: 4).coerceIn(1, 12),
            livePillEnabled = prefs[Keys.LIVE_PILL_ENABLED] ?: true,
            liveUpdateNotifEnabled = prefs[Keys.LIVE_UPDATE_NOTIF_ENABLED] ?: true,
            customVolumeHudEnabled = prefs[Keys.CUSTOM_VOLUME_HUD_ENABLED] ?: true,
            showClockInFullscreen = prefs[Keys.SHOW_CLOCK_IN_FULLSCREEN] ?: false,
            showHiddenFiles = prefs[Keys.SHOW_HIDDEN_FILES] ?: false,
            decoderMode = decoder,
            hudStyle = hud,
            appLogoOption = logo,
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
            updateManifestUrl = prefs[Keys.UPDATE_MANIFEST_URL].orEmpty(),
            accentColor = accent,
            dynamicColorEnabled = prefs[Keys.DYNAMIC_COLOR_ENABLED] ?: false,
            fontSizeScale = fontScale,
            boldTextEnabled = prefs[Keys.BOLD_TEXT_ENABLED] ?: true,
            showTabLabels = prefs[Keys.SHOW_TAB_LABELS] ?: true,
            appLanguage = language,
            hdrMode = hdr,
            replayGainEnabled = prefs[Keys.REPLAY_GAIN_ENABLED] ?: true,
            safTreeUris = prefs[Keys.SAF_TREE_URIS] ?: emptySet(),
            backgroundAudioEnabled = prefs[Keys.BACKGROUND_AUDIO_ENABLED] ?: true,
            developerOptionsUnlocked = prefs[Keys.DEVELOPER_OPTIONS_UNLOCKED] ?: false,
            slowMainThreadLogEnabled = prefs[Keys.SLOW_MAIN_THREAD_LOG_ENABLED] ?: false,
            nextEpisodeAutoPlay = prefs[Keys.NEXT_EPISODE_AUTO_PLAY] ?: true,
            shakeToSkipEnabled = prefs[Keys.SHAKE_TO_SKIP_ENABLED] ?: false,
            autoResumeOnHeadsetReconnect = prefs[Keys.AUTO_RESUME_HEADSET] ?: false,
        )
    }

    val hasVaultPin: Flow<Boolean> = context.veloDataStore.data.map { prefs ->
        !prefs[Keys.VAULT_PIN_HASH].isNullOrBlank()
    }

    val vaultBiometricEnabled: Flow<Boolean> = context.veloDataStore.data.map { prefs ->
        prefs[Keys.VAULT_BIOMETRIC_ENABLED] ?: true
    }

    val safeModeEnabled: Flow<Boolean> = context.veloDataStore.data.map { prefs ->
        prefs[Keys.SAFE_MODE_ENABLED] ?: false
    }

    val lastSuccessfulPlaybackMs: Flow<Long> = context.veloDataStore.data.map { prefs ->
        prefs[Keys.LAST_SUCCESSFUL_PLAYBACK_MS] ?: 0L
    }

    val equalizerState: Flow<EqualizerUiState> = context.veloDataStore.data.map { prefs ->
        val rawBands = prefs[Keys.EQ_BANDS]
        val bands = rawBands
            ?.split(",")
            ?.mapNotNull { it.toFloatOrNull() }
            ?.takeIf { it.size == EqualizerPresets.BandCount }
            ?: List(EqualizerPresets.BandCount) { 0f }
        val reverb = runCatching {
            ReverbPreset.valueOf(prefs[Keys.REVERB_PRESET] ?: ReverbPreset.NONE.name)
        }.getOrDefault(ReverbPreset.NONE)
        EqualizerUiState(
            enabled = prefs[Keys.EQ_ENABLED] ?: true,
            presetName = prefs[Keys.EQ_PRESET] ?: "Flat",
            bandLevelsDb = bands,
            bassBoost = prefs[Keys.BASS_BOOST] ?: 0,
            virtualizer = prefs[Keys.VIRTUALIZER] ?: 0,
            preampDb = prefs[Keys.PREAMP_DB] ?: 0f,
            reverbPreset = reverb,
            voiceClarity = prefs[Keys.VOICE_CLARITY] ?: false,
            nightMode = prefs[Keys.NIGHT_MODE] ?: false,
            volumeBoostPercent = (prefs[Keys.VOLUME_BOOST] ?: 100).coerceIn(0, 300),
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.veloDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccentColor(color: AccentColor) {
        context.veloDataStore.edit { it[Keys.ACCENT_COLOR] = color.name }
    }

    suspend fun setDynamicColorEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.DYNAMIC_COLOR_ENABLED] = enabled }
    }

    suspend fun setFontSizeScale(scale: FontSizeScale) {
        context.veloDataStore.edit { it[Keys.FONT_SIZE_SCALE] = scale.name }
    }

    suspend fun setBoldTextEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.BOLD_TEXT_ENABLED] = enabled }
    }

    suspend fun setShowTabLabels(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.SHOW_TAB_LABELS] = enabled }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.veloDataStore.edit { it[Keys.APP_LANGUAGE] = language.name }
    }

    suspend fun setHdrMode(mode: HdrMode) {
        context.veloDataStore.edit { it[Keys.HDR_MODE] = mode.name }
    }

    suspend fun setReplayGainEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.REPLAY_GAIN_ENABLED] = enabled }
    }

    suspend fun setBackgroundAudioEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.BACKGROUND_AUDIO_ENABLED] = enabled }
    }

    suspend fun addSafTreeUri(uriString: String) {
        context.veloDataStore.edit { prefs ->
            val current = prefs[Keys.SAF_TREE_URIS].orEmpty()
            prefs[Keys.SAF_TREE_URIS] = current + uriString
        }
    }

    suspend fun removeSafTreeUri(uriString: String) {
        context.veloDataStore.edit { prefs ->
            val current = prefs[Keys.SAF_TREE_URIS].orEmpty()
            prefs[Keys.SAF_TREE_URIS] = current - uriString
        }
    }

    suspend fun setSubtitleScale(sizeSp: Float) {
        context.veloDataStore.edit { it[Keys.SUBTITLE_SCALE] = sizeSp.coerceIn(12f, 34f) }
    }

    suspend fun setSubtitleBgOpacity(opacity: Float) {
        context.veloDataStore.edit { it[Keys.SUBTITLE_BG_OPACITY] = opacity.coerceIn(0f, 0.95f) }
    }

    suspend fun setSubtitleTextColorArgb(argb: Long) {
        context.veloDataStore.edit { it[Keys.SUBTITLE_TEXT_COLOR] = argb }
    }

    suspend fun setSubtitleDelayMs(delayMs: Long) {
        context.veloDataStore.edit { it[Keys.SUBTITLE_DELAY_MS] = delayMs.coerceIn(-10_000L, 10_000L) }
    }

    suspend fun setResumeEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.RESUME_ENABLED] = enabled }
    }

    suspend fun setSkipSilence(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.SKIP_SILENCE] = enabled }
    }

    suspend fun setDefaultSpeed(speed: Float) {
        context.veloDataStore.edit { it[Keys.DEFAULT_SPEED] = speed.coerceIn(0.25f, 4.0f) }
    }

    suspend fun setDefaultPitch(pitch: Float) {
        context.veloDataStore.edit { it[Keys.DEFAULT_PITCH] = pitch.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setDoubleTapSeekSec(seconds: Int) {
        context.veloDataStore.edit { it[Keys.DOUBLE_TAP_SEEK_SEC] = seconds.coerceIn(5, 30) }
    }

    suspend fun setLongPressSpeed(speed: Float) {
        context.veloDataStore.edit { it[Keys.LONG_PRESS_SPEED] = if (speed >= 3.5f) 4.0f else 2.0f }
    }

    suspend fun setUseTextureView(useTexture: Boolean) {
        context.veloDataStore.edit { it[Keys.USE_TEXTURE_VIEW] = useTexture }
    }

    suspend fun setAudioTapMode(mode: AudioTapMode) {
        context.veloDataStore.edit { it[Keys.AUDIO_TAP_MODE] = mode.name }
    }

    suspend fun setVisualizerEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.VISUALIZER_ENABLED] = enabled }
    }

    suspend fun setVisualizerStyle(style: VisualizerStyle) {
        context.veloDataStore.edit { it[Keys.VISUALIZER_STYLE] = style.name }
    }

    suspend fun setVisualizerSensitivity(sensitivity: Float) {
        context.veloDataStore.edit { it[Keys.VISUALIZER_SENSITIVITY] = sensitivity.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setPlayWithOtherApps(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.PLAY_WITH_OTHER_APPS] = enabled }
    }

    suspend fun setGaplessPlayback(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.GAPLESS_PLAYBACK] = enabled }
    }

    suspend fun setCrossfadeEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.CROSSFADE_ENABLED] = enabled }
    }

    suspend fun setCrossfadeDurationSec(seconds: Int) {
        context.veloDataStore.edit { it[Keys.CROSSFADE_DURATION_SEC] = seconds.coerceIn(1, 12) }
    }

    suspend fun setLivePillEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.LIVE_PILL_ENABLED] = enabled }
    }

    suspend fun setLiveUpdateNotifEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.LIVE_UPDATE_NOTIF_ENABLED] = enabled }
    }

    suspend fun setCustomVolumeHudEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.CUSTOM_VOLUME_HUD_ENABLED] = enabled }
    }

    suspend fun setShowClockInFullscreen(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.SHOW_CLOCK_IN_FULLSCREEN] = enabled }
    }

    suspend fun setShowHiddenFiles(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.SHOW_HIDDEN_FILES] = enabled }
    }

    suspend fun setDecoderMode(mode: DecoderMode) {
        context.veloDataStore.edit { it[Keys.DECODER_MODE] = mode.name }
    }

    suspend fun setHudStyle(style: HudStyle) {
        context.veloDataStore.edit { it[Keys.HUD_STYLE] = style.name }
    }

    suspend fun setAppLogoOption(option: AppLogoOption) {
        context.veloDataStore.edit { it[Keys.APP_LOGO_OPTION] = option.name }
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.AUTO_CHECK_UPDATES] = enabled }
    }

    suspend fun setUpdateManifestUrl(url: String) {
        context.veloDataStore.edit { it[Keys.UPDATE_MANIFEST_URL] = url.trim() }
    }

    suspend fun setVaultBiometricEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.VAULT_BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setVaultPin(pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val hash = hashPin(pin, salt)
        context.veloDataStore.edit { prefs ->
            prefs[Keys.VAULT_PIN_SALT] = saltB64
            prefs[Keys.VAULT_PIN_HASH] = hash
        }
    }

    suspend fun verifyVaultPin(pin: String): Boolean {
        val prefs = context.veloDataStore.data.first()
        val saltB64 = prefs[Keys.VAULT_PIN_SALT] ?: return false
        val expectedHash = prefs[Keys.VAULT_PIN_HASH] ?: return false
        val salt = runCatching { Base64.decode(saltB64, Base64.NO_WRAP) }.getOrNull() ?: return false
        val actualHash = hashPin(pin, salt)
        return MessageDigest.isEqual(actualHash.toByteArray(), expectedHash.toByteArray())
    }

    suspend fun clearVaultPin() {
        context.veloDataStore.edit { prefs ->
            prefs.remove(Keys.VAULT_PIN_HASH)
            prefs.remove(Keys.VAULT_PIN_SALT)
        }
    }

    suspend fun saveEqualizer(state: EqualizerUiState) {
        context.veloDataStore.edit { prefs ->
            prefs[Keys.EQ_ENABLED] = state.enabled
            prefs[Keys.EQ_PRESET] = state.presetName
            prefs[Keys.EQ_BANDS] = state.bandLevelsDb.joinToString(",")
            prefs[Keys.BASS_BOOST] = state.bassBoost.coerceIn(0, 1000)
            prefs[Keys.VIRTUALIZER] = state.virtualizer.coerceIn(0, 1000)
            prefs[Keys.PREAMP_DB] = state.preampDb.coerceIn(-12f, 12f)
            prefs[Keys.REVERB_PRESET] = state.reverbPreset.name
            prefs[Keys.VOICE_CLARITY] = state.voiceClarity
            prefs[Keys.NIGHT_MODE] = state.nightMode
            prefs[Keys.VOLUME_BOOST] = state.volumeBoostPercent.coerceIn(0, 300)
        }
    }

    suspend fun getLastSuccessfulPlaybackMs(): Long {
        return context.veloDataStore.data.first()[Keys.LAST_SUCCESSFUL_PLAYBACK_MS] ?: 0L
    }

    suspend fun setLastSuccessfulPlaybackMs(timestampMs: Long) {
        context.veloDataStore.edit { it[Keys.LAST_SUCCESSFUL_PLAYBACK_MS] = timestampMs }
    }

    suspend fun setSafeModeEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.SAFE_MODE_ENABLED] = enabled }
    }

    suspend fun enableSafeModeAndDisableHeavyFeatures() {
        context.veloDataStore.edit { prefs ->
            prefs[Keys.SAFE_MODE_ENABLED] = true
            prefs[Keys.LIVE_PILL_ENABLED] = false
            prefs[Keys.LIVE_UPDATE_NOTIF_ENABLED] = false
            prefs[Keys.VISUALIZER_ENABLED] = false
            prefs[Keys.CROSSFADE_ENABLED] = false
            prefs[Keys.VOICE_CLARITY] = false
            prefs[Keys.NIGHT_MODE] = false
            val currentBoost = prefs[Keys.VOLUME_BOOST] ?: 100
            if (currentBoost > 100) {
                prefs[Keys.VOLUME_BOOST] = 100
            }
        }
    }

    suspend fun disableSafeModeAndRestoreDefaults(nowMs: Long) {
        context.veloDataStore.edit { prefs ->
            prefs[Keys.SAFE_MODE_ENABLED] = false
            prefs[Keys.LAST_SUCCESSFUL_PLAYBACK_MS] = nowMs
            prefs[Keys.LIVE_PILL_ENABLED] = true
            prefs[Keys.LIVE_UPDATE_NOTIF_ENABLED] = true
            prefs[Keys.VISUALIZER_ENABLED] = true
        }
    }

    suspend fun setDeveloperOptionsUnlocked(unlocked: Boolean) {
        context.veloDataStore.edit { it[Keys.DEVELOPER_OPTIONS_UNLOCKED] = unlocked }
    }

    suspend fun setSlowMainThreadLogEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.SLOW_MAIN_THREAD_LOG_ENABLED] = enabled }
    }

    suspend fun setNextEpisodeAutoPlay(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.NEXT_EPISODE_AUTO_PLAY] = enabled }
    }

    suspend fun setShakeToSkipEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.SHAKE_TO_SKIP_ENABLED] = enabled }
    }

    suspend fun setAutoResumeOnHeadsetReconnect(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.AUTO_RESUME_HEADSET] = enabled }
    }

    suspend fun resetSettingsToDefaults() {
        context.veloDataStore.edit { prefs ->
            val pinHash = prefs[Keys.VAULT_PIN_HASH]
            val pinSalt = prefs[Keys.VAULT_PIN_SALT]
            val bio = prefs[Keys.VAULT_BIOMETRIC_ENABLED]
            val lastOk = prefs[Keys.LAST_SUCCESSFUL_PLAYBACK_MS]
            prefs.clear()
            if (pinHash != null && pinSalt != null) {
                prefs[Keys.VAULT_PIN_HASH] = pinHash
                prefs[Keys.VAULT_PIN_SALT] = pinSalt
            }
            if (bio != null) prefs[Keys.VAULT_BIOMETRIC_ENABLED] = bio
            if (lastOk != null) prefs[Keys.LAST_SUCCESSFUL_PLAYBACK_MS] = lastOk
        }
    }

    private fun hashPin(pin: String, salt: ByteArray): String {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(salt)
        val digest = md.digest(pin.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(digest, Base64.NO_WRAP)
    }
}
