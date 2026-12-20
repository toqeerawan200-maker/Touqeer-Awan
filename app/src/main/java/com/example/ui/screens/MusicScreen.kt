package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.MediaItemData
import com.example.data.model.VisualizerStyle
import com.example.player.PlaybackUiState
import com.example.player.VisualizerFrame
import com.example.ui.LibraryUiState
import com.example.ui.components.AudioTrackRow
import com.example.ui.components.AudioWaveformVisualizer
import com.example.ui.components.EmptyMediaState
import com.example.ui.components.FolderRow
import com.example.ui.components.IslamicPatternOverlay
import com.example.ui.components.PermissionGateCard

@Composable
fun MusicScreen(
    libraryState: LibraryUiState,
    playbackState: PlaybackUiState,
    favoriteUris: Set<String>,
    visualizerEnabled: Boolean,
    visualizerStyle: VisualizerStyle,
    visualizerSensitivity: Float,
    visualizerFrame: VisualizerFrame,
    bottomContentPadding: Dp,
    onRequestPermission: () -> Unit,
    onOpenFile: () -> Unit,
    onSearchChange: (String) -> Unit,
    onPlayQueue: (List<MediaItemData>, Int) -> Unit,
    onShuffleAll: (List<MediaItemData>) -> Unit,
    onToggleFavorite: (MediaItemData) -> Unit,
    onAddToPlaylist: (MediaItemData) -> Unit,
    onAddToQueue: (MediaItemData) -> Unit,
    onLockToVault: (MediaItemData) -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showFolders by rememberSaveable { mutableStateOf(false) }
    var activeFolderName by rememberSaveable { mutableStateOf<String?>(null) }
    var showSearch by rememberSaveable { mutableStateOf(false) }

    if (activeFolderName != null) {
        BackHandler { activeFolderName = null }
    }

    val activeFolder = libraryState.audioFolders.firstOrNull { it.name == activeFolderName }
    val displayedTracks = activeFolder?.items ?: libraryState.audioTracks

    Column(modifier = modifier.fillMaxSize()) {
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
                    Text(activeFolder.name, style = MaterialTheme.typography.headlineSmall, maxLines = 1)
                    Text(
                        "${activeFolder.count} track${if (activeFolder.count != 1) "s" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Music", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "${libraryState.audioTracks.size} tracks • ${libraryState.audioFolders.size} folders",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
            IconButton(
                onClick = { showSearch = !showSearch },
                modifier = Modifier.testTag("music_search_toggle"),
            ) {
                Icon(
                    imageVector = if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.cd_search),
                )
            }
            IconButton(
                onClick = onOpenFile,
                modifier = Modifier.testTag("music_open_file_btn"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = stringResource(R.string.cd_open_file),
                    tint = MaterialTheme.colorScheme.secondary,
                )
            }
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("music_open_settings_btn"),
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
                placeholder = { Text("Search songs, artists, folders…") },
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
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            )
        }

        if (libraryState.isScanning) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            )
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
                }
            }

            displayedTracks.isEmpty() -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomContentPadding),
                ) {
                    item {
                        EmptyMediaState(
                            title = stringResource(R.string.empty_audio_title),
                            subtitle = stringResource(R.string.empty_audio_subtitle),
                            primaryLabel = "Open Audio",
                            onPrimaryClick = onOpenFile,
                            secondaryLabel = "Equalizer",
                            onSecondaryClick = onOpenEqualizer,
                        )
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomContentPadding),
                ) {
                    if (activeFolder == null) {
                        // Hero audio deck card
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                                    .height(132.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .clickable { onShuffleAll(displayedTracks) },
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.img_album_placeholder_1797684158465),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(
                                                    Color.Black.copy(alpha = 0.85f),
                                                    Color.Black.copy(alpha = 0.35f),
                                                ),
                                            ),
                                        ),
                                )
                                IslamicPatternOverlay(
                                    color = MaterialTheme.colorScheme.primary,
                                    alpha = 0.14f,
                                    spacingDp = 56f,
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Studio Audio Deck",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = Color.White,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "${displayedTracks.size} ready • Background playback",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.78f),
                                        )
                                        Spacer(Modifier.height(12.dp))
                                        Button(
                                            onClick = { onShuffleAll(displayedTracks) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.primary,
                                            ),
                                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                            modifier = Modifier.height(40.dp),
                                        ) {
                                            Icon(Icons.Rounded.Shuffle, null, Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Shuffle All")
                                        }
                                    }
                                    if (visualizerEnabled) {
                                        Spacer(Modifier.width(12.dp))
                                        AudioWaveformVisualizer(
                                            frame = visualizerFrame,
                                            isPlaying = playbackState.isPlaying,
                                            style = if (visualizerStyle == VisualizerStyle.RADIAL) VisualizerStyle.BARS else visualizerStyle,
                                            primaryColor = MaterialTheme.colorScheme.primary,
                                            secondaryColor = MaterialTheme.colorScheme.secondary,
                                            sensitivity = visualizerSensitivity,
                                            barCount = 16,
                                            modifier = Modifier
                                                .width(116.dp)
                                                .height(64.dp)
                                                .align(Alignment.Bottom)
                                                .testTag("music_hero_visualizer"),
                                        )
                                    }
                                }
                            }
                        }

                        // Segmented Tracks/Folders + Equalizer/Sleep Timer chips
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SegmentedPillPair(
                                    leftLabel = "Tracks",
                                    rightLabel = "Folders",
                                    rightSelected = showFolders,
                                    onSelectLeft = { showFolders = false },
                                    onSelectRight = { showFolders = true },
                                )
                                Spacer(Modifier.weight(1f))
                                AssistChip(
                                    onClick = onOpenEqualizer,
                                    label = { Text("EQ") },
                                    leadingIcon = { Icon(Icons.Rounded.Equalizer, null, Modifier.size(18.dp)) },
                                    modifier = Modifier.testTag("music_eq_chip"),
                                )
                                IconButton(onClick = onOpenSleepTimer) {
                                    Icon(
                                        imageVector = Icons.Rounded.Bedtime,
                                        contentDescription = stringResource(R.string.action_sleep_timer),
                                        tint = if (playbackState.sleepTimerRemainingSec > 0 || playbackState.sleepAtEndOfTrack) {
                                            MaterialTheme.colorScheme.secondary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }
                        }
                    }

                    if (showFolders && activeFolder == null) {
                        items(libraryState.audioFolders, key = { it.name }, contentType = { "audio_folder" }) { folder ->
                            FolderRow(
                                folder = folder,
                                onClick = { activeFolderName = folder.name },
                            )
                        }
                    } else {
                        itemsIndexed(displayedTracks, key = { _, item -> item.uri }, contentType = { _, _ -> "audio_track_item" }) { idx, item ->
                            val isCurrent = playbackState.currentItem?.uri == item.uri
                            AudioTrackRow(
                                item = item,
                                isCurrent = isCurrent,
                                isPlaying = isCurrent && playbackState.isPlaying,
                                isFavorite = favoriteUris.contains(item.uri),
                                onPlay = { onPlayQueue(displayedTracks, idx) },
                                onToggleFavorite = { onToggleFavorite(item) },
                                onAddToPlaylist = { onAddToPlaylist(item) },
                                onAddToQueue = { onAddToQueue(item) },
                                onLockToVault = { onLockToVault(item) },
                            )
                        }
                    }
                }
            }
        }
    }
}
