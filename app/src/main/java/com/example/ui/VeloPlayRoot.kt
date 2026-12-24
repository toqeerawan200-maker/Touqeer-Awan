package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.VeloPlayApp
import com.example.data.model.AudioTapMode
import com.example.data.model.MediaKind
import com.example.data.model.VisualizerStyle
import com.example.ui.components.AddToPlaylistSheet
import com.example.ui.components.BrandSplashScreen
import com.example.ui.components.CustomVolumeHud
import com.example.ui.components.FloatingVideoPopup
import com.example.ui.components.LiveNotchMediaPill
import com.example.ui.components.LyricsTagEditorSheet
import com.example.ui.components.MediaPermissionHelper
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.ProAudioBottomSheet
import com.example.ui.components.QueueBottomSheet
import com.example.ui.components.SleepTimerSheet
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.height
import android.net.Uri
import com.example.player.UpdateCheckResult
import com.example.ui.components.UpdateAvailableDialog
import com.example.ui.components.VaultPinDialog
import com.example.ui.components.VeloAtmosphereBackground
import com.example.ui.screens.AudioPlayerSheet
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.MusicScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.screens.VideosScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun VeloPlayRoot(
    viewModel: MainViewModel,
    inPipMode: Boolean,
    onEnterPip: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val subtitleDefaults by viewModel.subtitleDefaults.collectAsStateWithLifecycle()
    val resumeEnabled by viewModel.resumeEnabled.collectAsStateWithLifecycle()
    val defaultSpeed by viewModel.defaultSpeed.collectAsStateWithLifecycle()
    val doubleTapSeekSec by viewModel.doubleTapSeekSec.collectAsStateWithLifecycle()
    val longPressSpeed by viewModel.longPressSpeed.collectAsStateWithLifecycle()
    val useTextureView by viewModel.useTextureView.collectAsStateWithLifecycle()
    val audioTapMode by viewModel.audioTapMode.collectAsStateWithLifecycle()
    val visualizerEnabled by viewModel.visualizerEnabled.collectAsStateWithLifecycle()
    val visualizerStyle by viewModel.visualizerStyle.collectAsStateWithLifecycle()
    val visualizerSensitivity by viewModel.visualizerSensitivity.collectAsStateWithLifecycle()
    val visualizerFrame by viewModel.visualizerFrames.collectAsStateWithLifecycle()
    val playbackPrefs by viewModel.playbackPreferences.collectAsStateWithLifecycle()
    val hasVaultPin by viewModel.hasVaultPin.collectAsStateWithLifecycle()
    val vaultBiometricEnabled by viewModel.vaultBiometricEnabled.collectAsStateWithLifecycle()
    val isVaultUnlocked by viewModel.isVaultUnlocked.collectAsStateWithLifecycle()
    val eqState by viewModel.equalizerState.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val favoriteUris by viewModel.favoriteUris.collectAsStateWithLifecycle()
    val lockedMedia by viewModel.lockedMedia.collectAsStateWithLifecycle()
    val mediaTagsMap by viewModel.mediaTagsMap.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val progressMap by viewModel.progressMap.collectAsStateWithLifecycle()
    val pendingPlaylistItem by viewModel.pendingPlaylistItem.collectAsStateWithLifecycle()
    val volumeHudState by viewModel.volumeHudState.collectAsStateWithLifecycle()
    val playerInstance by viewModel.playerController.playerInstance.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val showUpdateDialog by viewModel.showUpdateDialog.collectAsStateWithLifecycle()
    val conversionState by viewModel.conversionState.collectAsStateWithLifecycle()
    val safeModeEnabled by viewModel.safeModeEnabled.collectAsStateWithLifecycle()
    val selfTestState by viewModel.selfTestState.collectAsStateWithLifecycle()
    val diagnosticsSnapshot = remember(
        libraryState.videos.size,
        libraryState.audioTracks.size,
        safeModeEnabled,
        selectedTab,
    ) {
        viewModel.collectDiagnostics(context)
    }

    var showSplash by rememberSaveable { mutableStateOf(!viewModel.hasShownSplash) }
    var showQueueSheet by rememberSaveable { mutableStateOf(false) }
    var showSleepSheet by rememberSaveable { mutableStateOf(false) }
    var showProAudioSheet by rememberSaveable { mutableStateOf(false) }
    var showLyricsEditor by rememberSaveable { mutableStateOf(false) }
    var showVaultPinDialog by rememberSaveable { mutableStateOf(false) }
    var vaultDialogSetupMode by rememberSaveable { mutableStateOf(false) }
    var crashReportText by remember { mutableStateOf<String?>(null) }
    val clipboardManager = LocalClipboardManager.current

    LaunchedEffect(Unit) {
        crashReportText = VeloPlayApp.readLastCrash(context)
        if (!viewModel.hasShownSplash) {
            delay(1000L)
            viewModel.hasShownSplash = true
        }
        showSplash = false
    }

    LaunchedEffect(playbackState.errorMessage) {
        val msg = playbackState.errorMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.playerController.dismissError()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        viewModel.isRequestingPermission = false
        val granted = MediaPermissionHelper.hasMediaAccess(context)
        viewModel.onPermissionStatusChanged(granted)
    }

    val openMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            viewModel.openExternalUri(uri)
        }
    }

    val openSubtitleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.openSubtitleUri(uri)
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Subtitle track loaded (.srt/.ass/.vtt)")
            }
        }
    }

    val pickVideoToConvertLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val item = com.example.data.model.MediaItemData(
                id = uri.toString().hashCode().toLong(),
                uri = uri.toString(),
                title = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "Converted Video",
                artistOrFolder = "Selected File",
                folderName = "Files",
                folderPath = "external",
                mimeType = "video/*",
                kind = MediaKind.VIDEO,
                durationMs = 0L,
                sizeBytes = 0L,
                dateAddedSec = System.currentTimeMillis() / 1000L,
                isExternal = true,
            )
            viewModel.startVideoToAudioConversion(context, item)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onPermissionStatusChanged(MediaPermissionHelper.hasMediaAccess(context))
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.onPermissionStatusChanged(MediaPermissionHelper.hasMediaAccess(context))
    }

    val showVideoFullscreen = playbackState.isVideoSurfaceOpen && playbackState.hasActiveMedia
    val showFloatingPopup = playbackState.isFloatingPopupOpen && playbackState.hasActiveMedia && !showVideoFullscreen && !inPipMode
    val showAudioSheet = playbackState.isAudioSheetOpen && playbackState.hasActiveMedia && !showVideoFullscreen
    val showMiniPlayer = playbackState.hasActiveMedia && !showVideoFullscreen && !showAudioSheet && !showFloatingPopup && !inPipMode
    val showLiveNotchPill = playbackPrefs.livePillEnabled && playbackState.hasActiveMedia && !showVideoFullscreen && !showAudioSheet && !inPipMode

    // Pressing system Back from Music / Playlists / Tools / Settings returns to Videos instead of closing the app.
    BackHandler(enabled = selectedTab != AppTab.VIDEOS && !showVideoFullscreen && !showAudioSheet && !showQueueSheet && !showSleepSheet && !showProAudioSheet && !showLyricsEditor && !showVaultPinDialog) {
        viewModel.selectTab(AppTab.VIDEOS)
    }

    val bottomPaddingForLists = if (showMiniPlayer) 104.dp else 24.dp

    VeloAtmosphereBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 840.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail && !showVideoFullscreen && !inPipMode) {
                        Column(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                        AnimatedVisibility(visible = showMiniPlayer) {
                            MiniPlayerBar(
                                playbackState = playbackState,
                                visualizerEnabled = visualizerEnabled,
                                visualizerFrame = visualizerFrame,
                                onExpand = {
                                    if (playbackState.currentItem?.kind == MediaKind.VIDEO && !playbackState.isAudioOnlyMode) {
                                        viewModel.playerController.openVideoSurface()
                                    } else {
                                        viewModel.playerController.openAudioSheet()
                                    }
                                },
                                onTogglePlayPause = { viewModel.playerController.togglePlayPause() },
                                onNext = { viewModel.playerController.next() },
                                onDismiss = { viewModel.playerController.stopAndDismiss() },
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color.Transparent,
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.52f),
                                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.42f),
                                            Color.Transparent,
                                        ),
                                    ),
                                ),
                        )
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.94f),
                            tonalElevation = 8.dp,
                            windowInsets = WindowInsets(0, 0, 0, 0),
                        ) {
                            NavigationBarItem(
                                selected = selectedTab == AppTab.VIDEOS,
                                onClick = { viewModel.selectTab(AppTab.VIDEOS) },
                                icon = {
                                    Icon(
                                        if (selectedTab == AppTab.VIDEOS) Icons.Rounded.VideoLibrary else Icons.Outlined.VideoLibrary,
                                        contentDescription = stringResource(R.string.nav_videos),
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_videos)) },
                                modifier = Modifier.testTag("nav_tab_videos"),
                            )
                            NavigationBarItem(
                                selected = selectedTab == AppTab.MUSIC,
                                onClick = { viewModel.selectTab(AppTab.MUSIC) },
                                icon = {
                                    Icon(
                                        if (selectedTab == AppTab.MUSIC) Icons.Rounded.LibraryMusic else Icons.Outlined.LibraryMusic,
                                        contentDescription = stringResource(R.string.nav_music),
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_music)) },
                                modifier = Modifier.testTag("nav_tab_music"),
                            )
                            NavigationBarItem(
                                selected = selectedTab == AppTab.LIBRARY,
                                onClick = { viewModel.selectTab(AppTab.LIBRARY) },
                                icon = {
                                    Icon(
                                        if (selectedTab == AppTab.LIBRARY) Icons.Rounded.QueueMusic else Icons.Outlined.QueueMusic,
                                        contentDescription = stringResource(R.string.nav_playlists),
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_playlists)) },
                                modifier = Modifier.testTag("nav_tab_library"),
                            )
                            NavigationBarItem(
                                selected = selectedTab == AppTab.TOOLS,
                                onClick = { viewModel.selectTab(AppTab.TOOLS) },
                                icon = {
                                    Icon(
                                        if (selectedTab == AppTab.TOOLS) Icons.Rounded.Equalizer else Icons.Outlined.Equalizer,
                                        contentDescription = stringResource(R.string.nav_tools),
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_tools)) },
                                modifier = Modifier.testTag("nav_tab_tools"),
                            )
                            NavigationBarItem(
                                selected = selectedTab == AppTab.SETTINGS,
                                onClick = { viewModel.selectTab(AppTab.SETTINGS) },
                                icon = {
                                    Icon(
                                        if (selectedTab == AppTab.SETTINGS) Icons.Rounded.Settings else Icons.Outlined.Settings,
                                        contentDescription = stringResource(R.string.nav_settings),
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_settings)) },
                                modifier = Modifier.testTag("nav_tab_settings"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail && !showVideoFullscreen && !inPipMode) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        NavigationRailItem(
                            selected = selectedTab == AppTab.VIDEOS,
                            onClick = { viewModel.selectTab(AppTab.VIDEOS) },
                            icon = { Icon(Icons.Rounded.VideoLibrary, null) },
                            label = { Text(stringResource(R.string.nav_videos)) },
                        )
                        NavigationRailItem(
                            selected = selectedTab == AppTab.MUSIC,
                            onClick = { viewModel.selectTab(AppTab.MUSIC) },
                            icon = { Icon(Icons.Rounded.LibraryMusic, null) },
                            label = { Text(stringResource(R.string.nav_music)) },
                        )
                        NavigationRailItem(
                            selected = selectedTab == AppTab.LIBRARY,
                            onClick = { viewModel.selectTab(AppTab.LIBRARY) },
                            icon = { Icon(Icons.Rounded.QueueMusic, null) },
                            label = { Text(stringResource(R.string.nav_playlists)) },
                        )
                        NavigationRailItem(
                            selected = selectedTab == AppTab.TOOLS,
                            onClick = { viewModel.selectTab(AppTab.TOOLS) },
                            icon = { Icon(Icons.Rounded.Equalizer, null) },
                            label = { Text(stringResource(R.string.nav_tools)) },
                        )
                        NavigationRailItem(
                            selected = selectedTab == AppTab.SETTINGS,
                            onClick = { viewModel.selectTab(AppTab.SETTINGS) },
                            icon = { Icon(Icons.Rounded.Settings, null) },
                            label = { Text(stringResource(R.string.nav_settings)) },
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    val contentModifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 880.dp)
                        .align(Alignment.TopCenter)

                    when (selectedTab) {
                        AppTab.VIDEOS -> VideosScreen(
                            libraryState = libraryState,
                            favoriteUris = favoriteUris,
                            progressMap = progressMap,
                            bottomContentPadding = bottomPaddingForLists,
                            onRequestPermission = {
                                viewModel.isRequestingPermission = true
                                permissionLauncher.launch(MediaPermissionHelper.requiredLaunchPermissions())
                            },
                            onOpenFile = { openMediaLauncher.launch(arrayOf("video/*", "audio/*")) },
                            onOpenStreamUrl = { viewModel.openStreamUrl(it) },
                            onRescan = { viewModel.scanMedia() },
                            onSearchChange = { viewModel.updateSearchQuery(it) },
                            onSortSelect = { viewModel.updateSortOption(it) },
                            onToggleLayout = { viewModel.toggleVideoLayout() },
                            onPlayQueue = { items, idx, openVideo ->
                                viewModel.playerController.playQueue(
                                    items = items,
                                    startIndex = idx,
                                    openVideoFullscreen = openVideo,
                                    openAudioSheet = false,
                                )
                                if (!openVideo) {
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar("Playing as background audio")
                                    }
                                }
                            },
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onAddToPlaylist = { viewModel.requestAddToPlaylist(it) },
                            onAddToQueue = {
                                viewModel.playerController.addToQueue(it)
                                coroutineScope.launch { snackbarHostState.showSnackbar("Added to queue") }
                            },
                            onLockToVault = { item ->
                                viewModel.lockMedia(item)
                                coroutineScope.launch { snackbarHostState.showSnackbar("Moved to Private Vault") }
                            },
                            onOpenSettings = { viewModel.selectTab(AppTab.SETTINGS) },
                            safeModeEnabled = safeModeEnabled,
                            onTurnSafeModeFeaturesBackOn = {
                                viewModel.turnFeaturesBackOn()
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Safe Mode off — features restored")
                                }
                            },
                            modifier = contentModifier,
                        )

                        AppTab.MUSIC -> MusicScreen(
                            libraryState = libraryState,
                            playbackState = playbackState,
                            favoriteUris = favoriteUris,
                            visualizerEnabled = visualizerEnabled,
                            visualizerStyle = visualizerStyle,
                            visualizerSensitivity = visualizerSensitivity,
                            visualizerFrame = visualizerFrame,
                            bottomContentPadding = bottomPaddingForLists,
                            onRequestPermission = {
                                viewModel.isRequestingPermission = true
                                permissionLauncher.launch(MediaPermissionHelper.requiredLaunchPermissions())
                            },
                            onOpenFile = { openMediaLauncher.launch(arrayOf("audio/*", "video/*")) },
                            onSearchChange = { viewModel.updateSearchQuery(it) },
                            onPlayQueue = { items, idx ->
                                viewModel.playerController.playQueue(
                                    items = items,
                                    startIndex = idx,
                                    openVideoFullscreen = false,
                                    openAudioSheet = true,
                                )
                            },
                            onShuffleAll = { items ->
                                val shuffled = items.shuffled()
                                viewModel.playerController.playQueue(
                                    items = shuffled,
                                    startIndex = 0,
                                    openVideoFullscreen = false,
                                    openAudioSheet = true,
                                )
                            },
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onAddToPlaylist = { viewModel.requestAddToPlaylist(it) },
                            onAddToQueue = {
                                viewModel.playerController.addToQueue(it)
                                coroutineScope.launch { snackbarHostState.showSnackbar("Added to queue") }
                            },
                            onLockToVault = { item ->
                                viewModel.lockMedia(item)
                                coroutineScope.launch { snackbarHostState.showSnackbar("Moved to Private Vault") }
                            },
                            onOpenEqualizer = { viewModel.selectTab(AppTab.TOOLS) },
                            onOpenSleepTimer = { showSleepSheet = true },
                            onOpenSettings = { viewModel.selectTab(AppTab.SETTINGS) },
                            modifier = contentModifier,
                        )

                        AppTab.LIBRARY -> LibraryScreen(
                            favorites = favorites,
                            playlists = playlists,
                            lockedMedia = lockedMedia,
                            hasVaultPin = hasVaultPin,
                            isVaultUnlocked = isVaultUnlocked,
                            bottomContentPadding = bottomPaddingForLists,
                            observePlaylistItems = { id -> viewModel.observePlaylistItems(id) },
                            onCreatePlaylist = { viewModel.createPlaylist(it) },
                            onDeletePlaylist = { viewModel.deletePlaylist(it) },
                            onRemoveFromPlaylist = { plId, uri -> viewModel.removeItemFromPlaylist(plId, uri) },
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onRequestVaultAuth = {
                                vaultDialogSetupMode = !hasVaultPin
                                showVaultPinDialog = true
                            },
                            onLockVault = { viewModel.setVaultUnlocked(false) },
                            onUnlockMedia = { uri ->
                                viewModel.unlockMedia(uri)
                                coroutineScope.launch { snackbarHostState.showSnackbar("Restored from Vault") }
                            },
                            onPlayQueue = { items, idx ->
                                val target = items.getOrNull(idx)
                                viewModel.playerController.playQueue(
                                    items = items,
                                    startIndex = idx,
                                    openVideoFullscreen = target?.kind == MediaKind.VIDEO,
                                    openAudioSheet = target?.kind == MediaKind.AUDIO,
                                )
                            },
                            modifier = contentModifier,
                        )

                        AppTab.TOOLS -> ToolsScreen(
                            eqState = eqState,
                            playbackState = playbackState,
                            videos = libraryState.videos,
                            conversionState = conversionState,
                            visualizerEnabled = visualizerEnabled,
                            visualizerStyle = visualizerStyle,
                            visualizerSensitivity = visualizerSensitivity,
                            visualizerFrame = visualizerFrame,
                            bottomContentPadding = bottomPaddingForLists,
                            onBoostChange = { viewModel.setVolumeBoostPercent(it) },
                            onToggleMute = { viewModel.playerController.toggleMute() },
                            onToggleEq = { viewModel.setEqualizerEnabled(it) },
                            onSelectPreset = { viewModel.selectEqualizerPreset(it) },
                            onUpdateBand = { idx, db -> viewModel.updateEqualizerBand(idx, db) },
                            onUpdateBass = { viewModel.updateBassBoost(it) },
                            onUpdateVirtualizer = { viewModel.updateVirtualizer(it) },
                            onUpdatePreamp = { viewModel.updatePreampDb(it) },
                            onSelectReverb = { viewModel.updateReverbPreset(it) },
                            onToggleVoiceClarity = { viewModel.toggleVoiceClarity(it) },
                            onToggleNightMode = { viewModel.toggleNightMode(it) },
                            onToggleSkipSilence = { viewModel.playerController.setSkipSilence(it) },
                            onPitchChange = { viewModel.playerController.setPitch(it) },
                            onResetEq = { viewModel.resetEqualizer() },
                            onStartConvertVideo = { item -> viewModel.startVideoToAudioConversion(context, item) },
                            onPickVideoToConvert = { pickVideoToConvertLauncher.launch(arrayOf("video/*")) },
                            onCancelConversion = { viewModel.cancelConversion() },
                            onResetConversion = { viewModel.resetConversionState() },
                            onPlayConvertedAudio = { result ->
                                runCatching { Uri.parse(result.outputUri) }.getOrNull()?.let { parsed ->
                                    viewModel.openExternalUri(parsed, forceKind = MediaKind.AUDIO)
                                }
                            },
                            onOpenSleepTimer = { showSleepSheet = true },
                            onOpenSettings = { viewModel.selectTab(AppTab.SETTINGS) },
                            modifier = contentModifier,
                        )

                        AppTab.SETTINGS -> SettingsScreen(
                            themeMode = themeMode,
                            subtitleSettings = subtitleDefaults,
                            resumeEnabled = resumeEnabled,
                            defaultSpeed = defaultSpeed,
                            doubleTapSeekSec = doubleTapSeekSec,
                            longPressSpeed = longPressSpeed,
                            useTextureView = useTextureView,
                            audioTapMode = audioTapMode,
                            visualizerEnabled = visualizerEnabled,
                            visualizerStyle = visualizerStyle,
                            visualizerSensitivity = visualizerSensitivity,
                            visualizerFrame = visualizerFrame,
                            isPlaying = playbackState.isPlaying,
                            playbackPrefs = playbackPrefs,
                            crossfadeStatus = playbackState.crossfadeStatus,
                            canPostPromotedLiveUpdates = viewModel.canPostPromotedLiveUpdates(),
                            hasVaultPin = hasVaultPin,
                            vaultBiometricEnabled = vaultBiometricEnabled,
                            updateState = updateState,
                            bottomContentPadding = bottomPaddingForLists,
                            onSelectTheme = { viewModel.setThemeMode(it) },
                            onSelectAppLogo = { opt ->
                                viewModel.setAppLogoOption(opt)
                                coroutineScope.launch { snackbarHostState.showSnackbar("App logo switched to ${opt.label}") }
                            },
                            onSelectDecoderMode = { mode ->
                                viewModel.setDecoderMode(mode)
                                coroutineScope.launch { snackbarHostState.showSnackbar("Decoder set to ${mode.label}") }
                            },
                            onSelectHudStyle = { viewModel.setHudStyle(it) },
                            onToggleShowHiddenFiles = { enabled ->
                                viewModel.setShowHiddenFiles(enabled)
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(
                                        if (enabled) "Rescanning with hidden files included"
                                        else "Hidden files excluded from library",
                                    )
                                }
                            },
                            onToggleAutoCheckUpdates = { viewModel.setAutoCheckUpdates(it) },
                            onSaveUpdateUrl = { viewModel.setUpdateManifestUrl(it) },
                            onCheckForUpdates = { url -> viewModel.checkForUpdates(url) },
                            onToggleVisualizer = { viewModel.setVisualizerEnabled(it) },
                            onSelectVisualizerStyle = { viewModel.setVisualizerStyle(it) },
                            onVisualizerSensitivityChange = { viewModel.setVisualizerSensitivity(it) },
                            onTogglePlayWithOtherApps = { enabled ->
                                viewModel.setPlayWithOtherApps(enabled)
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(
                                        if (enabled) "Audio mixing enabled (plays with other apps)"
                                        else "Exclusive audio focus restored",
                                    )
                                }
                            },
                            onToggleGapless = { viewModel.setGaplessPlayback(it) },
                            onToggleCrossfade = { viewModel.setCrossfadeEnabled(it) },
                            onCrossfadeDurationChange = { viewModel.setCrossfadeDurationSec(it) },
                            onToggleLivePill = { viewModel.setLivePillEnabled(it) },
                            onToggleLiveUpdateNotif = { viewModel.setLiveUpdateNotifEnabled(it) },
                            onToggleCustomVolumeHud = { viewModel.setCustomVolumeHudEnabled(it) },
                            onToggleShowClock = { viewModel.setShowClockInFullscreen(it) },
                            onOpenLiveUpdateSettings = {
                                val opened = viewModel.openLiveUpdateSettings(context)
                                if (!opened) {
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar("Notification settings unavailable on this device")
                                    }
                                }
                            },
                            onSubtitleSizeChange = { viewModel.playerController.updateSubtitleFontSize(it) },
                            onSubtitleOpacityChange = { viewModel.playerController.updateSubtitleBgOpacity(it) },
                            onToggleResume = { viewModel.setResumeEnabled(it) },
                            onDefaultSpeedChange = { viewModel.setDefaultSpeed(it) },
                            onDoubleTapSeekChange = { viewModel.setDoubleTapSeekSec(it) },
                            onLongPressSpeedChange = { viewModel.setLongPressSpeed(it) },
                            onToggleTextureView = { viewModel.setUseTextureView(it) },
                            onSelectAudioTapMode = { viewModel.setAudioTapMode(it) },
                            onSetupVaultPin = {
                                vaultDialogSetupMode = true
                                showVaultPinDialog = true
                            },
                            onToggleVaultBiometric = { viewModel.setVaultBiometricEnabled(it) },
                            onClearVaultPin = {
                                viewModel.clearVaultPin()
                                coroutineScope.launch { snackbarHostState.showSnackbar("Vault PIN removed") }
                            },
                            onOpenFile = { openMediaLauncher.launch(arrayOf("video/*", "audio/*")) },
                            safeModeEnabled = safeModeEnabled,
                            onToggleSafeMode = { enabled ->
                                viewModel.setSafeMode(enabled)
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(
                                        if (enabled) "Safe Mode enabled (heavy effects disabled)"
                                        else "Safe Mode off — features restored",
                                    )
                                }
                            },
                            diagnosticsSnapshot = diagnosticsSnapshot,
                            selfTestState = selfTestState,
                            onRunPlaybackSelfTest = { viewModel.runPlaybackSelfTest(context) },
                            onCopyDiagnosticsReport = {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Diagnostics report copied")
                                }
                            },
                            modifier = contentModifier,
                        )
                    }

                    if (useRail && showMiniPlayer) {
                        MiniPlayerBar(
                            playbackState = playbackState,
                            visualizerEnabled = visualizerEnabled,
                            visualizerFrame = visualizerFrame,
                            onExpand = {
                                if (playbackState.currentItem?.kind == MediaKind.VIDEO && !playbackState.isAudioOnlyMode) {
                                    viewModel.playerController.openVideoSurface()
                                } else {
                                    viewModel.playerController.openAudioSheet()
                                }
                            },
                            onTogglePlayPause = { viewModel.playerController.togglePlayPause() },
                            onNext = { viewModel.playerController.next() },
                            onDismiss = { viewModel.playerController.stopAndDismiss() },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .widthIn(max = 680.dp),
                        )
                    }
                }
            }
        }

        // In-App Live Notch Media Pill (Dynamic-Island style near status bar / punch-hole)
        AnimatedVisibility(
            visible = showLiveNotchPill,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .displayCutoutPadding()
                .statusBarsPadding()
                .padding(top = 6.dp),
        ) {
            LiveNotchMediaPill(
                playbackState = playbackState,
                visualizerFrame = visualizerFrame,
                onOpenNowPlaying = { viewModel.playerController.openActiveNowPlaying() },
                onTogglePlayPause = { viewModel.playerController.togglePlayPause() },
                onNext = { viewModel.playerController.next() },
                onPrevious = { viewModel.playerController.previous() },
                onDismiss = { viewModel.playerController.stopAndDismiss() },
            )
        }

        // Draggable Floating Mini Video Popup Window (Playit / MX style)
        if (showFloatingPopup) {
            FloatingVideoPopup(
                player = playerInstance,
                playbackState = playbackState,
                volumeBoostPercent = eqState.volumeBoostPercent,
                onTogglePlayPause = { viewModel.playerController.togglePlayPause() },
                onExpand = { viewModel.playerController.openVideoSurface() },
                onClose = { viewModel.playerController.closeFloatingPopup(pausePlayback = true) },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 92.dp),
            )
        }

        // Full-Screen Audio Player Sheet
        AnimatedVisibility(
            visible = showAudioSheet,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            val currentItem = playbackState.currentItem
            val isFav = currentItem?.let { favoriteUris.contains(it.uri) } ?: false
            val tagOverride = currentItem?.let { mediaTagsMap[it.uri] }
            AudioPlayerSheet(
                playbackState = playbackState,
                volumeBoostPercent = eqState.volumeBoostPercent,
                audioTapMode = audioTapMode,
                doubleTapSeekSec = doubleTapSeekSec,
                visualizerEnabled = visualizerEnabled,
                visualizerStyle = visualizerStyle,
                visualizerSensitivity = visualizerSensitivity,
                visualizerFrame = visualizerFrame,
                tagOverride = tagOverride,
                isFavorite = isFav,
                onClose = { viewModel.playerController.closeAudioSheet() },
                onTogglePlayPause = { viewModel.playerController.togglePlayPause() },
                onNext = { viewModel.playerController.next() },
                onPrevious = { viewModel.playerController.previous() },
                onSeekTo = { viewModel.playerController.seekTo(it) },
                onSeekBy = { viewModel.playerController.seekBy(it) },
                onToggleShuffle = { viewModel.playerController.toggleShuffle() },
                onCycleRepeat = { viewModel.playerController.cycleRepeatMode() },
                onToggleFavorite = { viewModel.toggleFavorite(it) },
                onAddToPlaylist = { viewModel.requestAddToPlaylist(it) },
                onToggleMute = { viewModel.playerController.toggleMute() },
                onSetAbLoop = { viewModel.playerController.setAbLoopPoint() },
                onToggleTapMode = {
                    val next = if (audioTapMode == AudioTapMode.CLASSIC) AudioTapMode.NEXT_PREV else AudioTapMode.CLASSIC
                    viewModel.setAudioTapMode(next)
                },
                onCycleVisualizerStyle = {
                    if (!visualizerEnabled) {
                        viewModel.setVisualizerEnabled(true)
                        viewModel.setVisualizerStyle(VisualizerStyle.RADIAL)
                    } else {
                        val styles = VisualizerStyle.entries
                        val nextIdx = (styles.indexOf(visualizerStyle) + 1) % styles.size
                        viewModel.setVisualizerStyle(styles[nextIdx])
                    }
                },
                onOpenLyricsEditor = { showLyricsEditor = true },
                onOpenQueue = { showQueueSheet = true },
                onOpenEqualizer = { showProAudioSheet = true },
                onOpenSleepTimer = { showSleepSheet = true },
                onSwitchToVideo = { viewModel.playerController.openVideoSurface() },
                onSetSpeed = { viewModel.playerController.setPlaybackSpeed(it) },
            )
        }

        // Full-Screen Video Player Overlay
        AnimatedVisibility(
            visible = showVideoFullscreen,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            VideoPlayerScreen(
                player = playerInstance,
                playbackState = playbackState,
                volumeBoostPercent = eqState.volumeBoostPercent,
                doubleTapSeekSec = doubleTapSeekSec,
                longPressSpeed = longPressSpeed,
                useTextureView = useTextureView,
                visualizerEnabled = visualizerEnabled,
                visualizerStyle = visualizerStyle,
                visualizerSensitivity = visualizerSensitivity,
                visualizerFrame = visualizerFrame,
                showClockInFullscreen = playbackPrefs.showClockInFullscreen,
                hudStyle = playbackPrefs.hudStyle,
                decoderMode = playbackPrefs.decoderMode,
                inPipMode = inPipMode,
                onCycleDecoderMode = {
                    viewModel.cycleDecoderMode()
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Switching decoder mode…")
                    }
                },
                onBack = { viewModel.playerController.closeVideoSurface() },
                onPlayAsAudio = {
                    viewModel.playerController.playVideoAsAudio()
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Playing in background audio mode")
                    }
                },
                onOpenFloatingPopup = {
                    viewModel.playerController.openFloatingPopup()
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Floating popup active — drag anywhere")
                    }
                },
                onEnterPip = onEnterPip,
                onTogglePlayPause = { viewModel.playerController.togglePlayPause() },
                onSeekTo = { viewModel.playerController.seekTo(it) },
                onSeekBy = { viewModel.playerController.seekBy(it) },
                onNext = { viewModel.playerController.next() },
                onPrevious = { viewModel.playerController.previous() },
                onSetSpeed = { viewModel.playerController.setPlaybackSpeed(it) },
                onSetPitch = { viewModel.playerController.setPitch(it) },
                onSetLongPressSpeed = { viewModel.setLongPressSpeed(it) },
                onVolumeBoostChange = { viewModel.setVolumeBoostPercent(it) },
                onToggleMute = { viewModel.playerController.toggleMute() },
                onSetAbLoop = { viewModel.playerController.setAbLoopPoint() },
                onSelectAudioTrack = { viewModel.playerController.selectAudioTrack(it) },
                onUpdateVideoFilters = { transform -> viewModel.playerController.updateVideoFilters(transform) },
                onResetVideoFilters = { viewModel.playerController.resetVideoFilters() },
                onCycleAspect = { viewModel.playerController.cycleAspectMode() },
                onPickSubtitleFile = {
                    openSubtitleLauncher.launch(
                        arrayOf(
                            "application/x-subrip",
                            "text/vtt",
                            "text/x-ssa",
                            "text/x-ass",
                            "text/plain",
                            "application/octet-stream",
                        ),
                    )
                },
                onSelectSubtitleTrack = { viewModel.playerController.selectSubtitleTrack(it) },
                onSubtitleSizeChange = { viewModel.playerController.updateSubtitleFontSize(it) },
                onSubtitleOpacityChange = { viewModel.playerController.updateSubtitleBgOpacity(it) },
                onSubtitleColorChange = { viewModel.playerController.updateSubtitleTextColorArgb(it) },
                onSubtitleDelayChange = { viewModel.playerController.updateSubtitleDelayMs(it) },
                onOpenProAudio = { showProAudioSheet = true },
                onOpenQueue = { showQueueSheet = true },
                onOpenSleepTimer = { showSleepSheet = true },
                onScreenshotResult = { msg ->
                    coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                },
            )
        }

        // Custom Hardware Volume HUD Overlay (above Video and Audio players)
        CustomVolumeHud(
            visible = volumeHudState.visible && (showVideoFullscreen || showAudioSheet) && playbackPrefs.customVolumeHudEnabled && !inPipMode,
            systemVolume = volumeHudState.systemVolume,
            maxSystemVolume = volumeHudState.maxSystemVolume,
            isMuted = volumeHudState.isMuted,
            volumeBoostPercent = eqState.volumeBoostPercent,
            onVolumeChange = { level -> viewModel.setCustomSystemVolume(context, level) },
            onBoostChange = { pct -> viewModel.setVolumeBoostPercent(pct) },
            onToggleMute = { viewModel.toggleCustomVolumeMute(context) },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .displayCutoutPadding()
                .statusBarsPadding()
                .padding(top = 68.dp),
        )

        // Branded Islamic Emerald & Gold Splash Screen
        AnimatedVisibility(
            visible = showSplash,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            BrandSplashScreen(appLogoOption = playbackPrefs.appLogoOption)
        }
    }
    }

    val availableUpdate = updateState as? UpdateCheckResult.UpdateAvailable
    if (showUpdateDialog && availableUpdate != null) {
        UpdateAvailableDialog(
            update = availableUpdate,
            onOpenDownload = { url ->
                viewModel.dismissUpdateDialog()
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            },
            onDismiss = { viewModel.dismissUpdateDialog() },
        )
    }

    pendingPlaylistItem?.let { item ->
        AddToPlaylistSheet(
            item = item,
            playlists = playlists,
            onSelectPlaylist = { plId ->
                viewModel.addItemToPlaylist(plId, item)
                coroutineScope.launch { snackbarHostState.showSnackbar("Added to playlist") }
            },
            onCreateNewPlaylist = { name ->
                viewModel.createPlaylist(name, item)
                coroutineScope.launch { snackbarHostState.showSnackbar("Playlist created") }
            },
            onDismiss = { viewModel.dismissAddToPlaylist() },
        )
    }

    if (showQueueSheet) {
        QueueBottomSheet(
            queue = playbackState.queue,
            currentIndex = playbackState.currentIndex,
            onSelect = {
                viewModel.playerController.jumpToQueueIndex(it)
                showQueueSheet = false
            },
            onRemove = { viewModel.playerController.removeFromQueue(it) },
            onDismiss = { showQueueSheet = false },
        )
    }

    if (showSleepSheet) {
        SleepTimerSheet(
            remainingSec = playbackState.sleepTimerRemainingSec,
            sleepAtEndOfTrack = playbackState.sleepAtEndOfTrack,
            onSelectMinutes = { mins ->
                viewModel.playerController.startSleepTimer(mins)
                coroutineScope.launch { snackbarHostState.showSnackbar("Sleep timer set for $mins min") }
            },
            onToggleEndOfTrack = { enabled ->
                viewModel.playerController.setSleepAtEndOfTrack(enabled)
            },
            onCancel = { viewModel.playerController.cancelSleepTimer() },
            onDismiss = { showSleepSheet = false },
        )
    }

    if (showProAudioSheet) {
        ProAudioBottomSheet(
            eqState = eqState,
            isMuted = playbackState.isMuted,
            skipSilence = playbackState.skipSilence,
            pitch = playbackState.pitch,
            onBoostChange = { viewModel.setVolumeBoostPercent(it) },
            onToggleMute = { viewModel.playerController.toggleMute() },
            onToggleEq = { viewModel.setEqualizerEnabled(it) },
            onSelectPreset = { viewModel.selectEqualizerPreset(it) },
            onUpdateBand = { idx, db -> viewModel.updateEqualizerBand(idx, db) },
            onUpdateBass = { viewModel.updateBassBoost(it) },
            onUpdateVirtualizer = { viewModel.updateVirtualizer(it) },
            onUpdatePreamp = { viewModel.updatePreampDb(it) },
            onSelectReverb = { viewModel.updateReverbPreset(it) },
            onToggleVoiceClarity = { viewModel.toggleVoiceClarity(it) },
            onToggleNightMode = { viewModel.toggleNightMode(it) },
            onToggleSkipSilence = { viewModel.playerController.setSkipSilence(it) },
            onPitchChange = { viewModel.playerController.setPitch(it) },
            onResetEq = { viewModel.resetEqualizer() },
            onDismiss = { showProAudioSheet = false },
        )
    }

    if (showLyricsEditor) {
        playbackState.currentItem?.let { current ->
            LyricsTagEditorSheet(
                item = current,
                existingTag = mediaTagsMap[current.uri],
                onSave = { tag ->
                    viewModel.saveMediaTag(tag)
                    coroutineScope.launch { snackbarHostState.showSnackbar("Lyrics & tags saved") }
                },
                onDismiss = { showLyricsEditor = false },
            )
        }
    }

    if (showVaultPinDialog) {
        VaultPinDialog(
            isSettingUp = vaultDialogSetupMode,
            biometricEnabled = vaultBiometricEnabled,
            onSetPin = { pin -> viewModel.setVaultPin(pin) },
            onVerifyPin = { pin -> viewModel.verifyVaultPin(pin) },
            onBiometricUnlocked = {
                viewModel.setVaultUnlocked(true)
                showVaultPinDialog = false
            },
            onDismiss = { showVaultPinDialog = false },
        )
    }

    crashReportText?.let { report ->
        AlertDialog(
            onDismissRequest = { crashReportText = null },
            title = { Text("Previous Crash Report") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = report,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(report))
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("Crash report copied")
                        }
                    },
                    modifier = Modifier.testTag("crash_report_copy_btn"),
                ) {
                    Text("Copy")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        VeloPlayApp.clearLastCrash(context)
                        crashReportText = null
                    },
                    modifier = Modifier.testTag("crash_report_clear_btn"),
                ) {
                    Text("Clear")
                }
            },
        )
    }
}
