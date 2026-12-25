package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.PlaybackProgressEntity
import com.example.data.model.MediaItemData
import com.example.data.model.SortOption
import com.example.ui.LibraryUiState
import com.example.ui.components.EmptyMediaState
import com.example.ui.components.FolderRow
import com.example.ui.components.MediaThumbnail
import com.example.ui.components.NetworkStreamDialog
import com.example.ui.components.PermissionGateCard
import com.example.ui.components.SortOptionsSheet
import com.example.ui.components.VideoGridCard
import com.example.ui.components.VideoListRow

@Composable
fun VideosScreen(
    libraryState: LibraryUiState,
    favoriteUris: Set<String>,
    progressMap: Map<String, PlaybackProgressEntity>,
    bottomContentPadding: androidx.compose.ui.unit.Dp,
    onRequestPermission: () -> Unit,
    onOpenFile: () -> Unit,
    onOpenStreamUrl: (String) -> Unit,
    onRescan: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSortSelect: (SortOption) -> Unit,
    onToggleLayout: () -> Unit,
    onPlayQueue: (List<MediaItemData>, Int, Boolean) -> Unit,
    onToggleFavorite: (MediaItemData) -> Unit,
    onAddToPlaylist: (MediaItemData) -> Unit,
    onAddToQueue: (MediaItemData) -> Unit,
    onLockToVault: (MediaItemData) -> Unit,
    onShare: (MediaItemData) -> Unit = {},
    onShowInfo: (MediaItemData) -> Unit = {},
    onRename: (MediaItemData) -> Unit = {},
    onDelete: (MediaItemData) -> Unit = {},
    onOpenSettings: () -> Unit,
    safeModeEnabled: Boolean = false,
    onTurnSafeModeFeaturesBackOn: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var showFolders by rememberSaveable { mutableStateOf(false) }
    var activeFolderName by rememberSaveable { mutableStateOf<String?>(null) }
    var showSearch by rememberSaveable { mutableStateOf(false) }
    var showSortSheet by rememberSaveable { mutableStateOf(false) }
    var showStreamDialog by rememberSaveable { mutableStateOf(false) }

    if (activeFolderName != null) {
        BackHandler { activeFolderName = null }
    }

    val activeFolder = libraryState.videoFolders.firstOrNull { it.name == activeFolderName }
    val displayedVideos = activeFolder?.items ?: libraryState.videos

    Column(modifier = modifier.fillMaxSize()) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (activeFolder != null) {
                IconButton(onClick = { activeFolderName = null }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeFolder.name,
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                    )
                    Text(
                        text = "${activeFolder.count} video${if (activeFolder.count != 1) "s" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Image(
                    painter = painterResource(R.drawable.img_veloplay_logo),
                    contentDescription = "VeloPlay Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), RoundedCornerShape(10.dp)),
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "VeloPlay",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "${libraryState.videos.size} video${if (libraryState.videos.size != 1) "s" else ""} • ${libraryState.videoFolders.size} folder${if (libraryState.videoFolders.size != 1) "s" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
            IconButton(
                onClick = { showSearch = !showSearch },
                modifier = Modifier.testTag("video_search_toggle"),
            ) {
                Icon(
                    imageVector = if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.cd_search),
                )
            }
            IconButton(
                onClick = onToggleLayout,
                modifier = Modifier.testTag("video_layout_toggle"),
            ) {
                Icon(
                    imageVector = if (libraryState.isVideoGrid) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                    contentDescription = "Switch layout",
                )
            }
            IconButton(
                onClick = { showSortSheet = true },
                modifier = Modifier.testTag("video_sort_btn"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Sort,
                    contentDescription = stringResource(R.string.cd_sort),
                )
            }
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("video_open_settings_btn"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Open Settings",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }

        AnimatedVisibility(visible = showSearch) {
            OutlinedTextField(
                value = libraryState.searchQuery,
                onValueChange = onSearchChange,
                singleLine = true,
                placeholder = { Text("Search videos or folders…") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = {
                    if (libraryState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, stringResource(R.string.cd_clear_search))
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("video_search_input"),
            )
        }

        if (activeFolder == null) {
            // Segmented Videos / Folders pill bar + quick utility chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SegmentedPillPair(
                    leftLabel = stringResource(R.string.nav_videos),
                    rightLabel = stringResource(R.string.label_folders),
                    rightSelected = showFolders,
                    onSelectLeft = { showFolders = false },
                    onSelectRight = { showFolders = true },
                )
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = onOpenFile,
                    modifier = Modifier.testTag("video_open_file_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = stringResource(R.string.cd_open_file),
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                }
                IconButton(
                    onClick = { showStreamDialog = true },
                    modifier = Modifier.testTag("video_stream_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Link,
                        contentDescription = stringResource(R.string.cd_stream_url),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                IconButton(
                    onClick = onRescan,
                    modifier = Modifier.testTag("video_rescan_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.action_rescan),
                    )
                }
            }
        }

        if (libraryState.isScanning) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LinearProgressIndicator(
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = if (libraryState.scanCount > 0) "Scanning… ${libraryState.scanCount}" else "Scanning…",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }

        if (safeModeEnabled) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("home_safe_mode_banner"),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Safe Mode is active",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Disabled after a crash: Live Pill, Visualizer, Crossfade, Boost >100%, Voice Clarity, and Night Mode. Playback still works.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    Spacer(Modifier.height(8.dp))
                    androidx.compose.material3.TextButton(
                        onClick = onTurnSafeModeFeaturesBackOn,
                        modifier = Modifier.testTag("safe_mode_restore_btn"),
                    ) {
                        Text(
                            text = "Turn features back on",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }
        }

        when {
            !libraryState.hasMediaPermission -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomContentPadding),
                ) {
                    item {
                        PermissionGateCard(
                            onRequestPermission = onRequestPermission,
                            onOpenFile = onOpenFile,
                            showSettingsShortcut = true,
                        )
                    }
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            AssistChip(
                                onClick = { showStreamDialog = true },
                                label = { Text("Play Stream URL") },
                                leadingIcon = { Icon(Icons.Rounded.Link, null, Modifier.size(18.dp)) },
                            )
                        }
                    }
                }
            }

            displayedVideos.isEmpty() -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomContentPadding),
                ) {
                    item {
                        EmptyMediaState(
                            title = stringResource(R.string.empty_videos_title),
                            subtitle = stringResource(R.string.empty_videos_subtitle),
                            primaryLabel = "Open Video",
                            onPrimaryClick = onOpenFile,
                            secondaryLabel = "Stream URL",
                            onSecondaryClick = { showStreamDialog = true },
                        )
                    }
                }
            }

            showFolders && activeFolder == null -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 6.dp, bottom = bottomContentPadding),
                ) {
                    items(libraryState.videoFolders, key = { it.name }, contentType = { "video_folder" }) { folder ->
                        FolderRow(
                            folder = folder,
                            onClick = { activeFolderName = folder.name },
                        )
                    }
                }
            }

            libraryState.isVideoGrid -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 160.dp),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = bottomContentPadding,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    itemsIndexed(displayedVideos, key = { _, item -> item.uri }, contentType = { _, _ -> "video_grid_item" }) { idx, item ->
                        val prog = progressMap[item.uri]
                        val frac = if (prog != null && prog.durationMs > 0L) {
                            (prog.positionMs.toFloat() / prog.durationMs.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        VideoGridCard(
                            item = item,
                            progressFraction = frac,
                            onPlay = { onPlayQueue(displayedVideos, idx, true) },
                        )
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = bottomContentPadding),
                ) {
                    if (activeFolder == null && libraryState.continueWatching.isNotEmpty() && libraryState.searchQuery.isBlank()) {
                        item(key = "continue_watching_section", contentType = "continue_watching_header") {
                            ContinueWatchingStrip(
                                items = libraryState.continueWatching,
                                progressMap = progressMap,
                                onPlay = { item ->
                                    onPlayQueue(libraryState.continueWatching, libraryState.continueWatching.indexOf(item).coerceAtLeast(0), true)
                                },
                            )
                        }
                    }
                    itemsIndexed(displayedVideos, key = { _, item -> item.uri }, contentType = { _, _ -> "video_list_item" }) { idx, item ->
                        val prog = progressMap[item.uri]
                        val frac = if (prog != null && prog.durationMs > 0L) {
                            (prog.positionMs.toFloat() / prog.durationMs.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        VideoListRow(
                            item = item,
                            isFavorite = favoriteUris.contains(item.uri),
                            progressFraction = frac,
                            onPlay = { onPlayQueue(displayedVideos, idx, true) },
                            onPlayAsAudio = { onPlayQueue(displayedVideos, idx, false) },
                            onToggleFavorite = { onToggleFavorite(item) },
                            onAddToPlaylist = { onAddToPlaylist(item) },
                            onAddToQueue = { onAddToQueue(item) },
                            onLockToVault = { onLockToVault(item) },
                            onShare = { onShare(item) },
                            onShowInfo = { onShowInfo(item) },
                            onRename = { onRename(item) },
                            onDelete = { onDelete(item) },
                        )
                    }
                }
            }
        }
    }

    if (showSortSheet) {
        SortOptionsSheet(
            current = libraryState.sortOption,
            onSelect = onSortSelect,
            onDismiss = { showSortSheet = false },
        )
    }

    if (showStreamDialog) {
        NetworkStreamDialog(
            onDismiss = { showStreamDialog = false },
            onOpenUrl = { url ->
                showStreamDialog = false
                onOpenStreamUrl(url)
            },
        )
    }
}

@Composable
fun SegmentedPillPair(
    leftLabel: String,
    rightLabel: String,
    rightSelected: Boolean,
    onSelectLeft: () -> Unit,
    onSelectRight: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
    ) {
        Row(modifier = Modifier.padding(4.dp)) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (!rightSelected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent)
                    .clickable(onClick = onSelectLeft)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = leftLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (!rightSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (rightSelected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent)
                    .clickable(onClick = onSelectRight)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = rightLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (rightSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ContinueWatchingStrip(
    items: List<MediaItemData>,
    progressMap: Map<String, PlaybackProgressEntity>,
    onPlay: (MediaItemData) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 10.dp),
    ) {
        Text(
            text = stringResource(R.string.label_continue_watching),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(items, key = { "cw_${it.uri}" }, contentType = { "continue_watching" }) { item ->
                val prog = progressMap[item.uri]
                val frac = if (prog != null && prog.durationMs > 0L) {
                    (prog.positionMs.toFloat() / prog.durationMs.toFloat()).coerceIn(0f, 1f)
                } else 0f
                Surface(
                    onClick = { onPlay(item) },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.width(156.dp),
                ) {
                    Column {
                        MediaThumbnail(
                            item = item,
                            progressFraction = frac,
                            cornerRadius = 14.dp,
                            showDurationBadge = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(92.dp),
                        )
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}
