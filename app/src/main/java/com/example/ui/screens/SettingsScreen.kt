package com.example.ui.screens

import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HdrOn
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.data.model.AccentColor
import com.example.data.model.AppLanguage
import com.example.data.model.AppLogoOption
import com.example.data.model.AudioTapMode
import com.example.data.model.DecoderMode
import com.example.data.model.FontSizeScale
import com.example.data.model.HdrMode
import com.example.data.model.HudStyle
import com.example.data.model.PlaybackPreferences
import com.example.data.model.SubtitleSettings
import com.example.data.model.ThemeMode
import com.example.data.model.VisualizerStyle
import com.example.player.DiagnosticsHelper
import com.example.player.DiagnosticsSnapshot
import com.example.player.UpdateCheckResult
import com.example.player.VisualizerFrame
import com.example.ui.SelfTestState
import com.example.ui.components.AudioWaveformVisualizer
import com.example.ui.components.PrivacyPolicyDialog
import com.example.ui.components.UpdateUrlConfigDialog
import com.example.ui.components.appLogoDrawableRes
import com.example.ui.components.formatFileSize
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class SettingsGroup(val label: String) {
    ALL("All"),
    APPEARANCE("Appearance"),
    LIBRARY("Library"),
    PLAYBACK("Playback"),
    SYSTEM("System"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    subtitleSettings: SubtitleSettings,
    resumeEnabled: Boolean,
    defaultSpeed: Float,
    doubleTapSeekSec: Int,
    longPressSpeed: Float,
    useTextureView: Boolean,
    audioTapMode: AudioTapMode,
    visualizerEnabled: Boolean,
    visualizerStyle: VisualizerStyle,
    visualizerSensitivity: Float,
    visualizerFrame: VisualizerFrame,
    isPlaying: Boolean,
    playbackPrefs: PlaybackPreferences,
    crossfadeStatus: String,
    canPostPromotedLiveUpdates: Boolean,
    hasVaultPin: Boolean,
    vaultBiometricEnabled: Boolean,
    updateState: UpdateCheckResult,
    thumbnailCacheBytes: Long = 0L,
    bottomContentPadding: Dp,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectAccentColor: (AccentColor) -> Unit = {},
    onToggleDynamicColor: (Boolean) -> Unit = {},
    onSelectFontSizeScale: (FontSizeScale) -> Unit = {},
    onToggleBoldText: (Boolean) -> Unit = {},
    onToggleShowTabLabels: (Boolean) -> Unit = {},
    onSelectAppLanguage: (AppLanguage) -> Unit = {},
    onSelectAppLogo: (AppLogoOption) -> Unit,
    onSelectHdrMode: (HdrMode) -> Unit = {},
    onSelectDecoderMode: (DecoderMode) -> Unit,
    onSelectHudStyle: (HudStyle) -> Unit,
    onToggleShowHiddenFiles: (Boolean) -> Unit,
    onOpenAllFilesAccess: () -> Unit = {},
    onAddSafFolder: () -> Unit = {},
    onRemoveSafFolder: (String) -> Unit = {},
    onRescanLibrary: () -> Unit = {},
    onToggleBackgroundAudio: (Boolean) -> Unit = {},
    onToggleReplayGain: (Boolean) -> Unit = {},
    onToggleAutoCheckUpdates: (Boolean) -> Unit,
    onSaveUpdateUrl: (String) -> Unit,
    onCheckForUpdates: (String?) -> Unit,
    onToggleVisualizer: (Boolean) -> Unit,
    onSelectVisualizerStyle: (VisualizerStyle) -> Unit,
    onVisualizerSensitivityChange: (Float) -> Unit,
    onTogglePlayWithOtherApps: (Boolean) -> Unit,
    onToggleGapless: (Boolean) -> Unit,
    onToggleCrossfade: (Boolean) -> Unit,
    onCrossfadeDurationChange: (Int) -> Unit,
    onToggleLivePill: (Boolean) -> Unit,
    onToggleLiveUpdateNotif: (Boolean) -> Unit,
    onToggleCustomVolumeHud: (Boolean) -> Unit,
    onToggleShowClock: (Boolean) -> Unit,
    onOpenLiveUpdateSettings: () -> Unit,
    onSubtitleSizeChange: (Float) -> Unit,
    onSubtitleOpacityChange: (Float) -> Unit,
    onToggleResume: (Boolean) -> Unit,
    onDefaultSpeedChange: (Float) -> Unit,
    onDoubleTapSeekChange: (Int) -> Unit,
    onLongPressSpeedChange: (Float) -> Unit,
    onToggleTextureView: (Boolean) -> Unit,
    onSelectAudioTapMode: (AudioTapMode) -> Unit,
    onSetupVaultPin: () -> Unit,
    onToggleVaultBiometric: (Boolean) -> Unit,
    onClearVaultPin: () -> Unit,
    onOpenFile: () -> Unit,
    onClearThumbnailCache: () -> Unit = {},
    onResetSettingsToDefaults: () -> Unit = {},
    safeModeEnabled: Boolean = false,
    onToggleSafeMode: (Boolean) -> Unit = {},
    diagnosticsSnapshot: DiagnosticsSnapshot? = null,
    selfTestState: SelfTestState = SelfTestState.Idle,
    onRunPlaybackSelfTest: () -> Unit = {},
    onCopyDiagnosticsReport: (String) -> Unit = {},
    onSetDeveloperOptionsUnlocked: (Boolean) -> Unit = {},
    onToggleSlowMainThreadLog: (Boolean) -> Unit = {},
    onToggleNextEpisodeAutoPlay: (Boolean) -> Unit = {},
    onToggleShakeToSkip: (Boolean) -> Unit = {},
    onToggleAutoResumeHeadset: (Boolean) -> Unit = {},
    onOpenNetworkStream: () -> Unit = {},
    onImportM3u: () -> Unit = {},
    onExportM3u: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenRecycleBin: () -> Unit = {},
    onOpenDuplicateFinder: () -> Unit = {},
    onOpenCarMode: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf(SettingsGroup.ALL) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showUpdateUrlDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showDiagnosticsDialog by remember { mutableStateOf(false) }
    var versionTapCount by remember { mutableIntStateOf(0) }
    var lastVersionTapMs by remember { mutableLongStateOf(0L) }

    val q = searchQuery.trim().lowercase()
    fun matches(group: SettingsGroup, keywords: String): Boolean {
        if (q.isNotEmpty()) return keywords.lowercase().contains(q)
        return selectedGroup == SettingsGroup.ALL || selectedGroup == group
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen_list"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = bottomContentPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Branded Header
        item(key = "settings_header") {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        painter = painterResource(appLogoDrawableRes(playbackPrefs.appLogoOption)),
                        contentDescription = stringResource(R.string.app_name),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp)),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.nav_settings),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "v${BuildConfig.VERSION_NAME} • ${playbackPrefs.appLanguage.nativeLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Search Settings Bar
        item(key = "settings_search") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.label_search_settings)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_clear_search))
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_search_input"),
            )
        }

        // Category Filter Chips
        if (q.isEmpty()) {
            item(key = "settings_chips") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SettingsGroup.entries.forEach { group ->
                        FilterChip(
                            selected = selectedGroup == group,
                            onClick = { selectedGroup = group },
                            label = { Text(group.label, maxLines = 1, softWrap = false) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("settings_cat_${group.name.lowercase()}"),
                        )
                    }
                }
            }
        }

        // 1. APPEARANCE
        if (matches(SettingsGroup.APPEARANCE, "appearance theme dark light amoled system accent color dynamic font bold tab labels logo icon")) {
            item(key = "sec_appearance") {
                SettingsSectionCard(
                    icon = Icons.Rounded.Palette,
                    title = stringResource(R.string.settings_appearance),
                    subtitle = "Theme, accent color, font scale, bold text, app logo",
                ) {
                    Text("Theme", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = mode == themeMode,
                                onClick = { onSelectTheme(mode) },
                                label = { Text(mode.label, maxLines = 1, softWrap = false) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("theme_chip_${mode.name.lowercase()}"),
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text("Accent Color", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AccentColor.entries.forEach { accent ->
                            val selected = playbackPrefs.accentColor == accent && !playbackPrefs.dynamicColorEnabled
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { onSelectAccentColor(accent) }
                                    .testTag("accent_chip_${accent.name.lowercase()}"),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color(accent.swatchArgb))
                                        .border(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                                            shape = CircleShape,
                                        ),
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = accent.label,
                                            tint = MaterialTheme.colorScheme.surface,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        SettingsDivider()
                        SettingsSwitchRow(
                            title = "Dynamic Color (Material You)",
                            subtitle = "Match colors to your wallpaper on Android 12+",
                            checked = playbackPrefs.dynamicColorEnabled,
                            onCheckedChange = onToggleDynamicColor,
                            testTag = "switch_dynamic_color",
                        )
                    }

                    SettingsDivider()
                    Text("Font Size", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FontSizeScale.entries.forEach { scale ->
                            FilterChip(
                                selected = playbackPrefs.fontSizeScale == scale,
                                onClick = { onSelectFontSizeScale(scale) },
                                label = { Text(scale.label, maxLines = 1, softWrap = false) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("font_scale_${scale.name.lowercase()}"),
                            )
                        }
                    }

                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Bold Text",
                        subtitle = "Higher legibility typography across all screens",
                        checked = playbackPrefs.boldTextEnabled,
                        onCheckedChange = onToggleBoldText,
                        testTag = "switch_bold_text",
                    )

                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Show Bottom Tab Labels",
                        subtitle = "Display text labels beneath navigation bar icons",
                        checked = playbackPrefs.showTabLabels,
                        onCheckedChange = onToggleShowTabLabels,
                        testTag = "switch_tab_labels",
                    )

                    SettingsDivider()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Apps, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Brand Logo Style", style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AppLogoOption.entries.forEach { opt ->
                            val selected = playbackPrefs.appLogoOption == opt
                            Surface(
                                onClick = { onSelectAppLogo(opt) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                else MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                ),
                                modifier = Modifier.testTag("logo_opt_${opt.name.lowercase()}"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Image(
                                        painter = painterResource(appLogoDrawableRes(opt)),
                                        contentDescription = opt.label,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp)),
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = opt.label.substringBefore(" "),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. LANGUAGE
        if (matches(SettingsGroup.APPEARANCE, "language locale urdu arabic hindi english rtl translation")) {
            item(key = "sec_language") {
                SettingsSectionCard(
                    icon = Icons.Rounded.Language,
                    title = stringResource(R.string.settings_language),
                    subtitle = "App language & automatic RTL layout support",
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = playbackPrefs.appLanguage == lang,
                                onClick = { onSelectAppLanguage(lang) },
                                label = { Text(lang.nativeLabel, maxLines = 1, softWrap = false) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("lang_chip_${lang.name.lowercase()}"),
                            )
                        }
                    }
                }
            }
        }

        // 3. LIBRARY & HIDDEN FILES
        if (matches(SettingsGroup.LIBRARY, "library hidden files nomedia folder saf all files access manage storage rescan local file")) {
            item(key = "sec_library") {
                SettingsSectionCard(
                    icon = Icons.Rounded.Visibility,
                    title = stringResource(R.string.settings_library),
                    subtitle = "Hidden files, .nomedia folders, SAF directories & rescan",
                    testTag = "settings_general_card",
                ) {
                    SettingsSwitchRow(
                        title = "Show hidden files & folders",
                        subtitle = if (playbackPrefs.showHiddenFiles) {
                            "Includes dot-folders and .nomedia media via All Files Access or SAF."
                        } else {
                            "Hides dot-files and .nomedia folders from the library."
                        },
                        checked = playbackPrefs.showHiddenFiles,
                        onCheckedChange = onToggleShowHiddenFiles,
                        testTag = "switch_show_hidden_files",
                    )

                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onOpenAllFilesAccess,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_all_files_access"),
                        ) {
                            Icon(Icons.Rounded.Security, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (diagnosticsSnapshot?.allFilesAccessGranted == true) "All Files OK" else "All Files Access",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        OutlinedButton(
                            onClick = onAddSafFolder,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_add_saf_folder"),
                        ) {
                            Icon(Icons.Rounded.CreateNewFolder, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Folder", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    if (playbackPrefs.safTreeUris.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text("Added SAF Folders", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(4.dp))
                        playbackPrefs.safTreeUris.forEach { uriStr ->
                            val label = runCatching {
                                Uri.parse(uriStr).lastPathSegment?.substringAfter(':') ?: uriStr
                            }.getOrDefault(uriStr)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.FolderOpen, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(onClick = { onRemoveSafFolder(uriStr) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove folder", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    SettingsDivider()
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onOpenFile,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Rounded.FolderOpen, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open File", maxLines = 1, softWrap = false)
                        }
                        Button(
                            onClick = onRescanLibrary,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_rescan_library"),
                        ) {
                            Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_rescan), maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }

        // 4. PLAYBACK & GESTURES
        if (matches(SettingsGroup.PLAYBACK, "playback resume background audio mixing focus gapless crossfade speed gesture double tap long press")) {
            item(key = "sec_playback") {
                SettingsSectionCard(
                    icon = Icons.Rounded.QueuePlayNext,
                    title = stringResource(R.string.settings_playback),
                    subtitle = "Resume, background play, focus, gapless, crossfade & gestures",
                    testTag = "settings_playback_card",
                ) {
                    SettingsSwitchRow(
                        title = "Resume Playback",
                        subtitle = "Continue videos from your last watched position",
                        checked = resumeEnabled,
                        onCheckedChange = onToggleResume,
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Background Audio",
                        subtitle = "Keep audio playing when switching apps or locking screen",
                        checked = playbackPrefs.backgroundAudioEnabled,
                        onCheckedChange = onToggleBackgroundAudio,
                        testTag = "switch_background_audio",
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Play with other apps",
                        subtitle = if (playbackPrefs.playWithOtherApps) {
                            "Mixes audio with other active apps"
                        } else {
                            "Requests exclusive audio focus"
                        },
                        checked = playbackPrefs.playWithOtherApps,
                        onCheckedChange = onTogglePlayWithOtherApps,
                        testTag = "switch_play_with_other_apps",
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Gapless playback",
                        subtitle = if (playbackPrefs.gaplessPlayback) "Seamless transitions between tracks" else "Adds a brief pause between tracks",
                        checked = playbackPrefs.gaplessPlayback,
                        onCheckedChange = onToggleGapless,
                        testTag = "switch_gapless_playback",
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Crossfade",
                        subtitle = "Fade smoothly into next track • $crossfadeStatus",
                        checked = playbackPrefs.crossfadeEnabled,
                        onCheckedChange = onToggleCrossfade,
                        testTag = "switch_crossfade",
                    )
                    if (playbackPrefs.crossfadeEnabled) {
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text("Duration", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                            Text("${playbackPrefs.crossfadeDurationSec}s", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(
                            value = playbackPrefs.crossfadeDurationSec.toFloat(),
                            onValueChange = { onCrossfadeDurationChange(it.roundToInt().coerceIn(1, 12)) },
                            valueRange = 1f..12f,
                            steps = 10,
                            modifier = Modifier.testTag("slider_crossfade_duration"),
                        )
                    }
                    SettingsDivider()
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text("Default Speed", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        Text("%.2fx".format(defaultSpeed), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = defaultSpeed,
                        onValueChange = onDefaultSpeedChange,
                        valueRange = 0.25f..4.0f,
                    )
                    SettingsDivider()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.TouchApp, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Audio Single-Tap Mode", style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AudioTapMode.entries.forEach { mode ->
                            FilterChip(
                                selected = mode == audioTapMode,
                                onClick = { onSelectAudioTapMode(mode) },
                                label = { Text(mode.label, maxLines = 1, softWrap = false) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Double-Tap Seek Duration", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 10, 15, 30).forEach { sec ->
                            FilterChip(
                                selected = sec == doubleTapSeekSec,
                                onClick = { onDoubleTapSeekChange(sec) },
                                label = { Text("±${sec}s") },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Video Long-Press Speed", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2.0f, 4.0f).forEach { sp ->
                            FilterChip(
                                selected = abs(longPressSpeed - sp) < 0.1f,
                                onClick = { onLongPressSpeedChange(sp) },
                                label = { Text("${sp.toInt()}× Hold") },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                            )
                        }
                    }
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Auto-play next episode",
                        subtitle = "Continue automatically with the next video in the same folder",
                        checked = playbackPrefs.nextEpisodeAutoPlay,
                        onCheckedChange = onToggleNextEpisodeAutoPlay,
                        testTag = "switch_next_episode_autoplay",
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Shake to skip",
                        subtitle = "Gently shake your phone to jump to the next track",
                        checked = playbackPrefs.shakeToSkipEnabled,
                        onCheckedChange = onToggleShakeToSkip,
                        testTag = "switch_shake_to_skip",
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Auto-resume on headset reconnect",
                        subtitle = "Resume paused playback when headphones reconnect",
                        checked = playbackPrefs.autoResumeOnHeadsetReconnect,
                        onCheckedChange = onToggleAutoResumeHeadset,
                        testTag = "switch_auto_resume_headset",
                    )
                }
            }
        }

        // 5. VIDEO (HDR, Decoder, HUD, TextureView, Clock, Subtitles)
        if (matches(SettingsGroup.PLAYBACK, "video hdr tone map sdr decoder hw sw hud style textureview clock subtitles")) {
            item(key = "sec_video") {
                SettingsSectionCard(
                    icon = Icons.Rounded.Memory,
                    title = stringResource(R.string.settings_video),
                    subtitle = "HDR mode, HW+/SW decoder, HUD style & subtitles",
                    testTag = "settings_decoder_hud_card",
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.HdrOn, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("HDR Mode", style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HdrMode.entries.forEach { mode ->
                            FilterChip(
                                selected = playbackPrefs.hdrMode == mode,
                                onClick = { onSelectHdrMode(mode) },
                                label = { Text(mode.label, maxLines = 1, softWrap = false) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("hdr_mode_chip_${mode.name.lowercase()}"),
                            )
                        }
                    }
                    Text(
                        text = "True HDR output depends on your device display and video decoder. Auto uses COLOR_MODE_HDR only on HDR-capable screens.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    SettingsDivider()
                    Text("Decoder Mode", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DecoderMode.entries.forEach { mode ->
                            FilterChip(
                                selected = playbackPrefs.decoderMode == mode,
                                onClick = { onSelectDecoderMode(mode) },
                                label = { Text(mode.label, maxLines = 1, softWrap = false) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("decoder_chip_${mode.name.lowercase()}"),
                            )
                        }
                    }

                    SettingsDivider()
                    Text("Volume & Brightness HUD Style", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HudStyle.entries.forEach { style ->
                            FilterChip(
                                selected = playbackPrefs.hudStyle == style,
                                onClick = { onSelectHudStyle(style) },
                                label = { Text(style.label, maxLines = 1, softWrap = false) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("hud_style_chip_${style.name.lowercase()}"),
                            )
                        }
                    }

                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "TextureView Renderer",
                        subtitle = "Off uses SurfaceView for fastest hardware rendering",
                        checked = useTextureView,
                        onCheckedChange = onToggleTextureView,
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Show clock in fullscreen",
                        subtitle = "Displays current time subtly while watching videos",
                        checked = playbackPrefs.showClockInFullscreen,
                        onCheckedChange = onToggleShowClock,
                        testTag = "switch_show_clock_fullscreen",
                    )

                    SettingsDivider()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Subtitles, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Subtitle Styling", style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text("Font Size", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Text("${subtitleSettings.fontSizeSp.roundToInt()} sp", style = MaterialTheme.typography.labelSmall)
                    }
                    Slider(
                        value = subtitleSettings.fontSizeSp,
                        onValueChange = onSubtitleSizeChange,
                        valueRange = 12f..32f,
                    )
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text("Background Opacity", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Text("${(subtitleSettings.bgOpacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                    }
                    Slider(
                        value = subtitleSettings.bgOpacity,
                        onValueChange = onSubtitleOpacityChange,
                        valueRange = 0f..0.95f,
                    )
                }
            }
        }

        // 6. AUDIO & VISUALIZER
        if (matches(SettingsGroup.PLAYBACK, "audio replaygain visualizer spectrum waveform sensitivity")) {
            item(key = "sec_audio") {
                SettingsSectionCard(
                    icon = Icons.Rounded.GraphicEq,
                    title = stringResource(R.string.settings_audio),
                    subtitle = "ReplayGain normalization & real-time spectrum visualizer",
                    testTag = "settings_visualizer_card",
                ) {
                    SettingsSwitchRow(
                        title = "ReplayGain Loudness Normalization",
                        subtitle = "Balances volume automatically across quiet and loud tracks",
                        checked = playbackPrefs.replayGainEnabled,
                        onCheckedChange = onToggleReplayGain,
                        testTag = "switch_replay_gain",
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Audio Waveform Visualizer",
                        subtitle = "Animated spectrum rendered only while player is visible",
                        checked = visualizerEnabled,
                        onCheckedChange = onToggleVisualizer,
                        testTag = "settings_visualizer_toggle",
                    )
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (visualizerEnabled) {
                            AudioWaveformVisualizer(
                                frame = visualizerFrame,
                                isPlaying = isPlaying,
                                style = visualizerStyle,
                                primaryColor = MaterialTheme.colorScheme.primary,
                                secondaryColor = MaterialTheme.colorScheme.secondary,
                                sensitivity = visualizerSensitivity,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Text("Visualizer disabled", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        VisualizerStyle.entries.forEach { style ->
                            FilterChip(
                                selected = style == visualizerStyle,
                                enabled = visualizerEnabled,
                                onClick = { onSelectVisualizerStyle(style) },
                                label = { Text(style.label, maxLines = 1, softWrap = false) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("viz_style_${style.name.lowercase()}"),
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text("Sensitivity", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Text("${(visualizerSensitivity * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = visualizerSensitivity,
                        enabled = visualizerEnabled,
                        onValueChange = onVisualizerSensitivityChange,
                        valueRange = 0.5f..2.0f,
                    )
                }
            }
        }

        // 7. NOTIFICATIONS
        if (matches(SettingsGroup.SYSTEM, "notifications live pill notch android 16 promoted volume hud")) {
            item(key = "sec_notifications") {
                SettingsSectionCard(
                    icon = Icons.Rounded.Layers,
                    title = stringResource(R.string.settings_notifications),
                    subtitle = "Live Pill, Android 16 Live Updates & volume HUD",
                    testTag = "settings_live_pill_card",
                ) {
                    SettingsSwitchRow(
                        title = "In-App Live Pill",
                        subtitle = "Floating notch media chip inside VeloPlay",
                        checked = playbackPrefs.livePillEnabled,
                        onCheckedChange = onToggleLivePill,
                        testTag = "switch_live_pill_inapp",
                    )
                    SettingsDivider()
                    val sysStatus = if (Build.VERSION.SDK_INT >= 36) {
                        if (canPostPromotedLiveUpdates) "Live status-bar updates allowed"
                        else "Enable promoted updates in system settings for status-bar chip"
                    } else {
                        "Shows ongoing playback controls in your notification shade"
                    }
                    SettingsSwitchRow(
                        title = "System Live Updates",
                        subtitle = sysStatus,
                        checked = playbackPrefs.liveUpdateNotifEnabled,
                        onCheckedChange = onToggleLiveUpdateNotif,
                        testTag = "switch_live_update_notif",
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Custom Volume HUD",
                        subtitle = "Show 0–300% boost slider when pressing hardware volume buttons",
                        checked = playbackPrefs.customVolumeHudEnabled,
                        onCheckedChange = onToggleCustomVolumeHud,
                        testTag = "switch_custom_volume_hud",
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onOpenLiveUpdateSettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_open_live_update_settings"),
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (Build.VERSION.SDK_INT >= 36) "Manage Live Updates" else "Notification Settings")
                    }
                }
            }
        }

        // 8. PRIVACY & VAULT
        if (matches(SettingsGroup.SYSTEM, "privacy vault pin biometric fingerprint lock security")) {
            item(key = "sec_vault") {
                SettingsSectionCard(
                    icon = Icons.Rounded.Lock,
                    title = stringResource(R.string.settings_privacy_vault),
                    subtitle = "PIN and biometric lock for private media",
                ) {
                    SettingsSwitchRow(
                        title = "Biometric Unlock",
                        subtitle = "Use fingerprint or face to unlock Private Vault",
                        checked = vaultBiometricEnabled,
                        onCheckedChange = onToggleVaultBiometric,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onSetupVaultPin,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                        ) {
                            Text(if (hasVaultPin) "Change PIN" else "Set Vault PIN")
                        }
                        if (hasVaultPin) {
                            OutlinedButton(
                                onClick = onClearVaultPin,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Remove PIN")
                            }
                        }
                    }
                }
            }
        }

        // 9. STORAGE & CACHE
        if (matches(SettingsGroup.SYSTEM, "storage cache thumbnail clear disk memory")) {
            item(key = "sec_storage") {
                SettingsSectionCard(
                    icon = Icons.Rounded.Storage,
                    title = stringResource(R.string.settings_storage_cache),
                    subtitle = "Thumbnail cache, temp files & logs",
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("App Cache", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = formatFileSize(thumbnailCacheBytes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        OutlinedButton(
                            onClick = onClearThumbnailCache,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_clear_cache"),
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Clear Cache")
                        }
                    }
                    SettingsDivider()
                    Text("Quick Library Tools", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(onClick = onOpenNetworkStream, modifier = Modifier.heightIn(min = 48.dp).testTag("btn_open_stream_url")) { Text("Stream URL") }
                        OutlinedButton(onClick = onImportM3u, modifier = Modifier.heightIn(min = 48.dp).testTag("btn_import_m3u")) { Text("Import M3U") }
                        OutlinedButton(onClick = onExportM3u, modifier = Modifier.heightIn(min = 48.dp).testTag("btn_export_m3u")) { Text("Export M3U") }
                        OutlinedButton(onClick = onOpenHistory, modifier = Modifier.heightIn(min = 48.dp).testTag("btn_open_history")) { Text("History") }
                        OutlinedButton(onClick = onOpenRecycleBin, modifier = Modifier.heightIn(min = 48.dp).testTag("btn_open_recycle_bin")) { Text("Recycle Bin") }
                        OutlinedButton(onClick = onOpenDuplicateFinder, modifier = Modifier.heightIn(min = 48.dp).testTag("btn_open_duplicates")) { Text("Duplicates") }
                        OutlinedButton(onClick = onOpenCarMode, modifier = Modifier.heightIn(min = 48.dp).testTag("btn_open_car_mode")) { Text("Car Mode") }
                    }
                }
            }
        }

        // 10. SAFE MODE
        if (matches(SettingsGroup.SYSTEM, "safe mode crash loop guard recovery")) {
            item(key = "sec_safe_mode") {
                SettingsSectionCard(
                    icon = Icons.Rounded.HealthAndSafety,
                    title = stringResource(R.string.settings_safe_mode),
                    subtitle = "Automatically pauses heavy effects after an unexpected crash",
                ) {
                    SettingsSwitchRow(
                        title = "Enable Safe Mode",
                        subtitle = if (safeModeEnabled) {
                            "ON — Live Pill, Visualizer, Crossfade, Boost >100%, Voice Clarity & Night Mode are paused."
                        } else {
                            "OFF — All audio and visual effects enabled."
                        },
                        checked = safeModeEnabled,
                        onCheckedChange = onToggleSafeMode,
                        testTag = "switch_safe_mode",
                    )
                }
            }
        }

        // 11. ABOUT & UPDATES (Diagnostics hidden here behind 7 quick taps on app version!)
        if (matches(SettingsGroup.SYSTEM, "about updates version feed privacy policy")) {
            item(key = "sec_about") {
                SettingsSectionCard(
                    icon = Icons.Rounded.SystemUpdate,
                    title = stringResource(R.string.settings_about),
                    subtitle = "VeloPlay v${BuildConfig.VERSION_NAME} • Updates & Privacy Policy",
                    testTag = "settings_updates_card",
                ) {
                    SettingsSwitchRow(
                        title = "Auto-check for updates",
                        subtitle = if (playbackPrefs.updateManifestUrl.isBlank()) {
                            "Set an HTTPS JSON feed URL to enable automatic checks"
                        } else {
                            "Checks automatically on launch"
                        },
                        checked = playbackPrefs.autoCheckUpdates,
                        onCheckedChange = onToggleAutoCheckUpdates,
                        testTag = "switch_auto_check_updates",
                    )
                    Spacer(Modifier.height(6.dp))
                    val statusText = when (updateState) {
                        is UpdateCheckResult.Idle -> "Version ${BuildConfig.VERSION_NAME}"
                        is UpdateCheckResult.NoUrlConfigured -> "No update feed URL configured yet."
                        is UpdateCheckResult.Checking -> "Checking for updates…"
                        is UpdateCheckResult.UpToDate -> "Up to date (${updateState.currentVersionName})."
                        is UpdateCheckResult.UpdateAvailable -> "New version available: ${updateState.latestVersionName}!"
                        is UpdateCheckResult.Error -> "Could not check for updates right now."
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = when (updateState) {
                            is UpdateCheckResult.UpdateAvailable -> MaterialTheme.colorScheme.primary
                            is UpdateCheckResult.Error -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                val now = SystemClock.elapsedRealtime()
                                if (now - lastVersionTapMs > 1800L) {
                                    versionTapCount = 1
                                } else {
                                    versionTapCount++
                                }
                                lastVersionTapMs = now
                                if (versionTapCount >= 7) {
                                    versionTapCount = 0
                                    if (!playbackPrefs.developerOptionsUnlocked) {
                                        onSetDeveloperOptionsUnlocked(true)
                                        Toast.makeText(context, "Developer options unlocked", Toast.LENGTH_SHORT).show()
                                    }
                                    showDiagnosticsDialog = true
                                }
                            }
                            .padding(vertical = 8.dp)
                            .testTag("about_version_tap_target"),
                    )
                    if (playbackPrefs.developerOptionsUnlocked) {
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = { showDiagnosticsDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_open_hidden_diagnostics"),
                        ) {
                            Icon(Icons.Rounded.BugReport, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Developer Diagnostics")
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onCheckForUpdates(null) },
                            enabled = updateState !is UpdateCheckResult.Checking,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_check_for_updates"),
                        ) {
                            Text("Check Now")
                        }
                        OutlinedButton(
                            onClick = { showUpdateUrlDialog = true },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Feed URL")
                        }
                    }
                    SettingsDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showPrivacyDialog = true }
                            .padding(vertical = 8.dp)
                            .testTag("settings_privacy_policy_card"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Policy, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Privacy Policy", style = MaterialTheme.typography.titleSmall)
                            Text("Offline-first • Zero tracking • Local media only", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("Read", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // 13. RESET TO DEFAULTS
        if (matches(SettingsGroup.SYSTEM, "reset defaults restore")) {
            item(key = "sec_reset") {
                OutlinedButton(
                    onClick = { showResetDialog = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_reset_defaults"),
                ) {
                    Icon(Icons.Rounded.RestartAlt, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.settings_reset_defaults))
                }
            }
        }
    }

    if (showPrivacyDialog) {
        PrivacyPolicyDialog(onDismiss = { showPrivacyDialog = false })
    }

    if (showUpdateUrlDialog) {
        UpdateUrlConfigDialog(
            currentUrl = playbackPrefs.updateManifestUrl,
            onSave = onSaveUpdateUrl,
            onSaveAndCheck = { url ->
                showUpdateUrlDialog = false
                onSaveUpdateUrl(url)
                onCheckForUpdates(url)
            },
            onDismiss = { showUpdateUrlDialog = false },
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(stringResource(R.string.settings_reset_defaults)) },
            text = { Text("Reset appearance, language, playback, audio, and equalizer settings to defaults? Your Private Vault PIN, playlists, and favorites will be kept.") },
            confirmButton = {
                Button(
                    onClick = {
                        showResetDialog = false
                        onResetSettingsToDefaults()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_reset_defaults_btn"),
                ) {
                    Text("Reset")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showDiagnosticsDialog) {
        val diag = diagnosticsSnapshot
        val anrText = remember(showDiagnosticsDialog) { DiagnosticsHelper.readLastAnrText(context) }
        val crashText = remember(showDiagnosticsDialog) { DiagnosticsHelper.readLastCrashText(context) }
        AlertDialog(
            onDismissRequest = { showDiagnosticsDialog = false },
            icon = { Icon(Icons.Rounded.BugReport, contentDescription = null) },
            title = { Text("Developer Diagnostics") },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (diag != null) {
                        item {
                            DiagnosticRow("App Version", "${diag.appVersionName} (Code ${diag.appVersionCode})")
                            DiagnosticRow("Android / API", "Android ${diag.androidVersion} (API ${diag.apiLevel})")
                            DiagnosticRow("Device Model", diag.deviceModel)
                            DiagnosticRow("Safe Mode", if (diag.safeModeEnabled) "ON" else "OFF")
                            DiagnosticRow("Media Access", diag.grantedMediaPermissions)
                            DiagnosticRow("All Files Access", if (diag.allFilesAccessGranted) "Granted" else "Not granted")
                            DiagnosticRow("Notifications", diag.notificationPermissionState)
                            DiagnosticRow("Promoted Alerts", diag.promotedNotificationsAllowed)
                            DiagnosticRow("Media3 Version", diag.media3Version)
                            DiagnosticRow("Library Items", "${diag.totalLibraryItems} (${diag.videoCount} video, ${diag.audioCount} audio)")
                            Spacer(Modifier.height(6.dp))
                            Text("Signing Cert SHA-256", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(diag.signingCertSha256, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    item {
                        SettingsDivider()
                        SettingsSwitchRow(
                            title = "Log slow main-thread work",
                            subtitle = "Logs any frame or handler callback longer than 100ms",
                            checked = playbackPrefs.slowMainThreadLogEnabled,
                            onCheckedChange = onToggleSlowMainThreadLog,
                            testTag = "switch_slow_main_thread_log",
                        )
                    }
                    if (!diag?.lastPlaybackError.isNullOrBlank()) {
                        item {
                            Spacer(Modifier.height(6.dp))
                            Text("Last Playback Error", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                            Text(diag!!.lastPlaybackError!!, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = MaterialTheme.colorScheme.error, maxLines = 5, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    item {
                        Spacer(Modifier.height(6.dp))
                        Text("Last ANR Log", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(anrText?.takeLast(600) ?: "None recorded", fontFamily = FontFamily.Monospace, fontSize = 9.sp, maxLines = 8, overflow = TextOverflow.Ellipsis)
                    }
                    item {
                        Spacer(Modifier.height(6.dp))
                        Text("Last Crash Log", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(crashText?.take(600) ?: "None recorded", fontFamily = FontFamily.Monospace, fontSize = 9.sp, maxLines = 8, overflow = TextOverflow.Ellipsis)
                    }
                    val selfTestText = when (selfTestState) {
                        is SelfTestState.Idle -> null
                        is SelfTestState.Running -> "Testing \"${selfTestState.trackTitle}\" for 3 seconds…"
                        is SelfTestState.Success -> selfTestState.message
                        is SelfTestState.Error -> selfTestState.message
                    }
                    if (selfTestText != null) {
                        item {
                            Spacer(Modifier.height(6.dp))
                            Text(selfTestText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    item {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onRunPlaybackSelfTest,
                                enabled = selfTestState !is SelfTestState.Running,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_test_playback"),
                            ) {
                                Text("Test playback", maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = {
                                    val report = diag?.buildReportText(crashText, anrText)
                                        ?: "Diagnostics unavailable\n\nANR:\n${anrText ?: "None"}\n\nCrash:\n${crashText ?: "None"}"
                                    clipboardManager.setText(AnnotatedString(report))
                                    onCopyDiagnosticsReport(report)
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_copy_diagnostics"),
                            ) {
                                Text("Copy report", maxLines = 1, softWrap = false)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                onSetDeveloperOptionsUnlocked(false)
                                showDiagnosticsDialog = false
                                Toast.makeText(context, "Developer options hidden", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_hide_developer_options"),
                        ) {
                            Text("Hide developer options")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDiagnosticsDialog = false }) { Text("Close") }
            },
        )
    }
}

@Composable
private fun SettingsSectionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
        )
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 12.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
    )
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.58f),
        )
    }
}
