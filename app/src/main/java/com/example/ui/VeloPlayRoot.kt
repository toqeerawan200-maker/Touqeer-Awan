package com.example.ui

import android.content.Intent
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.QueueMusic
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
import com.example.R
import com.example.data.model.MediaKind
import com.example.ui.components.AddToPlaylistSheet
import com.example.ui.components.MediaPermissionHelper
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.QueueBottomSheet
import com.example.ui.components.SleepTimerSheet
import com.example.ui.screens.AudioPlayerSheet
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.MusicScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.screens.VideosScreen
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
    val eqState by viewModel.equalizerState.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val favoriteUris by viewModel.favoriteUris.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val progressMap by viewModel.progressMap.collectAsStateWithLifecycle()
    val pendingPlaylistItem by viewModel.pendingPlaylistItem.collectAsStateWithLifecycle()
    val playerInstance by viewModel.playerController.playerInstance.collectAsStateWithLifecycle()

    var showQueueSheet by rememberSaveable { mutableStateOf(false) }
    var showSleepSheet by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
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
                snackbarHostState.showSnackbar("Subtitle track loaded")
            }
        }
    }

    // Refresh permission status whenever user returns from Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onPermissionStatusChanged(MediaPermissionHelper.hasMediaAccess(context))
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Initial permission check
    LaunchedEffect(Unit) {
        viewModel.onPermissionStatusChanged(MediaPermissionHelper.hasMediaAccess(context))
    }

    val showVideoFullscreen = playbackState.isVideoSurfaceOpen && playbackState.hasActiveMedia
    val showAudioSheet = playbackState.isAudioSheetOpen && playbackState.hasActiveMedia && !showVideoFullscreen
    val showMiniPlayer = playbackState.hasActiveMedia && !showVideoFullscreen && !showAudioSheet && !inPipMode

    val bottomPaddingForLists = if (showMiniPlayer) 104.dp else 24.dp

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail && !showVideoFullscreen && !inPipMode) {
                    Column(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                        AnimatedVisibility(visible = showMiniPlayer) {
                            MiniPlayerBar(
                                playbackState = playbackState,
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
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 4.dp,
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
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Added to queue")
                                }
                            },
                            modifier = contentModifier,
                        )

                        AppTab.MUSIC -> MusicScreen(
                            libraryState = libraryState,
                            playbackState = playbackState,
                            favoriteUris = favoriteUris,
                            bottomContentPadding = bottomPaddingForLists,
                            onRequestPermission = {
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
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Added to queue")
                                }
                            },
                            onOpenEqualizer = { viewModel.selectTab(AppTab.TOOLS) },
                            onOpenSleepTimer = { showSleepSheet = true },
                            modifier = contentModifier,
                        )

                        AppTab.LIBRARY -> LibraryScreen(
                            favorites = favorites,
                            playlists = playlists,
                            bottomContentPadding = bottomPaddingForLists,
                            observePlaylistItems = { id -> viewModel.observePlaylistItems(id) },
                            onCreatePlaylist = { viewModel.createPlaylist(it) },
                            onDeletePlaylist = { viewModel.deletePlaylist(it) },
                            onRemoveFromPlaylist = { plId, uri -> viewModel.removeItemFromPlaylist(plId, uri) },
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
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
                            themeMode = themeMode,
                            subtitleSettings = subtitleDefaults,
                            resumeEnabled = resumeEnabled,
                            defaultSpeed = defaultSpeed,
                            bottomContentPadding = bottomPaddingForLists,
                            onToggleEq = { viewModel.setEqualizerEnabled(it) },
                            onSelectPreset = { viewModel.selectEqualizerPreset(it) },
                            onUpdateBand = { idx, db -> viewModel.updateEqualizerBand(idx, db) },
                            onUpdateBass = { viewModel.updateBassBoost(it) },
                            onUpdateVirtualizer = { viewModel.updateVirtualizer(it) },
                            onResetEq = { viewModel.resetEqualizer() },
                            onOpenSleepTimer = { showSleepSheet = true },
                            onSelectTheme = { viewModel.setThemeMode(it) },
                            onSubtitleSizeChange = { viewModel.playerController.updateSubtitleFontSize(it) },
                            onSubtitleOpacityChange = { viewModel.playerController.updateSubtitleBgOpacity(it) },
                            onToggleResume = { viewModel.setResumeEnabled(it) },
                            onDefaultSpeedChange = { viewModel.setDefaultSpeed(it) },
                            onOpenFile = { openMediaLauncher.launch(arrayOf("video/*", "audio/*")) },
                            modifier = contentModifier,
                        )
                    }

                    if (useRail && showMiniPlayer) {
                        MiniPlayerBar(
                            playbackState = playbackState,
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

        // Full-Screen Audio Player Sheet
        AnimatedVisibility(
            visible = showAudioSheet,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            val isFav = playbackState.currentItem?.let { favoriteUris.contains(it.uri) } ?: false
            AudioPlayerSheet(
                playbackState = playbackState,
                isFavorite = isFav,
                onClose = { viewModel.playerController.closeAudioSheet() },
                onTogglePlayPause = { viewModel.playerController.togglePlayPause() },
                onNext = { viewModel.playerController.next() },
                onPrevious = { viewModel.playerController.previous() },
                onSeekTo = { viewModel.playerController.seekTo(it) },
                onToggleShuffle = { viewModel.playerController.toggleShuffle() },
                onCycleRepeat = { viewModel.playerController.cycleRepeatMode() },
                onToggleFavorite = { viewModel.toggleFavorite(it) },
                onAddToPlaylist = { viewModel.requestAddToPlaylist(it) },
                onOpenQueue = { showQueueSheet = true },
                onOpenEqualizer = {
                    viewModel.playerController.closeAudioSheet()
                    viewModel.selectTab(AppTab.TOOLS)
                },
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
                inPipMode = inPipMode,
                onBack = { viewModel.playerController.closeVideoSurface() },
                onPlayAsAudio = {
                    viewModel.playerController.playVideoAsAudio()
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Playing in background audio mode")
                    }
                },
                onEnterPip = onEnterPip,
                onTogglePlayPause = { viewModel.playerController.togglePlayPause() },
                onSeekTo = { viewModel.playerController.seekTo(it) },
                onSeekBy = { viewModel.playerController.seekBy(it) },
                onNext = { viewModel.playerController.next() },
                onPrevious = { viewModel.playerController.previous() },
                onSetSpeed = { viewModel.playerController.setPlaybackSpeed(it) },
                onCycleAspect = { viewModel.playerController.cycleAspectMode() },
                onPickSubtitleFile = {
                    openSubtitleLauncher.launch(
                        arrayOf("application/x-subrip", "text/vtt", "text/plain", "application/octet-stream"),
                    )
                },
                onSelectSubtitleTrack = { viewModel.playerController.selectSubtitleTrack(it) },
                onSubtitleSizeChange = { viewModel.playerController.updateSubtitleFontSize(it) },
                onSubtitleOpacityChange = { viewModel.playerController.updateSubtitleBgOpacity(it) },
                onOpenQueue = { showQueueSheet = true },
                onOpenSleepTimer = { showSleepSheet = true },
            )
        }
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
}
