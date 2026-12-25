package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.MediaItemData
import com.example.data.model.MediaKind
import com.example.data.model.PlaylistSummary
import com.example.ui.components.CreatePlaylistDialog
import com.example.ui.components.MediaThumbnail
import com.example.ui.components.formatDuration
import kotlinx.coroutines.flow.Flow

private enum class LibrarySection(val label: String) {
    PLAYLISTS("Playlists"),
    RECENT("Recent"),
    FAVORITES("Favorites"),
    VAULT("Vault"),
}

@Composable
fun LibraryScreen(
    favorites: List<MediaItemData>,
    recentlyPlayed: List<MediaItemData> = emptyList(),
    playlists: List<PlaylistSummary>,
    lockedMedia: List<MediaItemData>,
    hasVaultPin: Boolean,
    isVaultUnlocked: Boolean,
    bottomContentPadding: Dp,
    observePlaylistItems: (Long) -> Flow<List<MediaItemData>>,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onRemoveFromPlaylist: (Long, String) -> Unit,
    onToggleFavorite: (MediaItemData) -> Unit,
    onRequestVaultAuth: () -> Unit,
    onLockVault: () -> Unit,
    onUnlockMedia: (String) -> Unit,
    onPlayQueue: (List<MediaItemData>, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeSection by rememberSaveable { mutableStateOf(LibrarySection.PLAYLISTS) }
    var selectedPlaylistId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }

    val selectedPlaylist = playlists.firstOrNull { it.id == selectedPlaylistId }

    if (selectedPlaylist != null) {
        BackHandler { selectedPlaylistId = null }
        val items by observePlaylistItems(selectedPlaylist.id).collectAsState(initial = emptyList())

        Column(modifier = modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { selectedPlaylistId = null }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(selectedPlaylist.name, style = MaterialTheme.typography.headlineSmall, maxLines = 1)
                    Text(
                        "${items.size} item${if (items.size != 1) "s" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (items.isNotEmpty()) {
                    Button(
                        onClick = { onPlayQueue(items, 0) },
                        modifier = Modifier.padding(end = 8.dp),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Play All")
                    }
                }
            }

            if (items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "This playlist is empty. Add videos or tracks from the menu on any item.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomContentPadding),
                ) {
                    itemsIndexed(items, key = { _, it -> it.uri }) { idx, item ->
                        SavedItemRow(
                            item = item,
                            onPlay = { onPlayQueue(items, idx) },
                            onRemove = { onRemoveFromPlaylist(selectedPlaylist.id, item.uri) },
                        )
                    }
                }
            }
        }
        return
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Library", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "${playlists.size} playlists • ${favorites.size} favorites • ${lockedMedia.size} locked",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            if (activeSection == LibrarySection.VAULT && isVaultUnlocked) {
                OutlinedButton(
                    onClick = onLockVault,
                    modifier = Modifier.height(44.dp),
                ) {
                    Icon(Icons.Rounded.Lock, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Lock")
                }
            } else {
                Button(
                    onClick = { showCreateDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("create_playlist_btn"),
                ) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New")
                }
            }
        }

        // Section Chips: Playlists | Recent | Favorites | Vault
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LibrarySection.entries.forEach { sec ->
                FilterChip(
                    selected = activeSection == sec,
                    onClick = { activeSection = sec },
                    leadingIcon = if (sec == LibrarySection.VAULT) {
                        { Icon(Icons.Rounded.Lock, null, Modifier.size(16.dp)) }
                    } else null,
                    label = { Text(sec.label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("library_tab_${sec.name.lowercase()}"),
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 8.dp, bottom = bottomContentPadding),
        ) {
            when (activeSection) {
                LibrarySection.PLAYLISTS -> {
                    if (playlists.isEmpty()) {
                        item {
                            EmptyLibraryCard(
                                icon = { Icon(Icons.Rounded.QueueMusic, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp)) },
                                title = stringResource(R.string.empty_playlists_title),
                                subtitle = stringResource(R.string.empty_playlists_subtitle),
                            )
                        }
                    } else {
                        items(playlists, key = { it.id }) { pl ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 5.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { selectedPlaylistId = pl.id },
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(
                                                        MaterialTheme.colorScheme.primaryContainer,
                                                        MaterialTheme.colorScheme.secondaryContainer,
                                                    ),
                                                ),
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.QueueMusic, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
                                    }
                                    Spacer(Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(pl.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${pl.itemCount} item${if (pl.itemCount != 1) "s" else ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.cd_delete), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }

                LibrarySection.RECENT -> {
                    if (recentlyPlayed.isEmpty()) {
                        item {
                            EmptyLibraryCard(
                                icon = { Icon(Icons.Rounded.PlayArrow, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(40.dp)) },
                                title = stringResource(R.string.label_recently_played),
                                subtitle = "Videos and tracks you play will appear here for quick replay.",
                            )
                        }
                    } else {
                        itemsIndexed(recentlyPlayed, key = { _, it -> "recent_${it.uri}" }, contentType = { _, _ -> "recent_item" }) { idx, item ->
                            SavedItemRow(
                                item = item,
                                onPlay = { onPlayQueue(recentlyPlayed, idx) },
                                onRemove = { onToggleFavorite(item) },
                                removeIcon = Icons.Rounded.Favorite,
                                removeContentDescription = stringResource(R.string.cd_favorite),
                            )
                        }
                    }
                }

                LibrarySection.FAVORITES -> {
                    if (favorites.isEmpty()) {
                        item {
                            EmptyLibraryCard(
                                icon = { Icon(Icons.Rounded.Favorite, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp)) },
                                title = stringResource(R.string.empty_favorites_title),
                                subtitle = stringResource(R.string.empty_favorites_subtitle),
                            )
                        }
                    } else {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                Button(onClick = { onPlayQueue(favorites, 0) }) {
                                    Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Play All Favorites")
                                }
                            }
                        }
                        itemsIndexed(favorites, key = { _, it -> it.uri }) { idx, item ->
                            SavedItemRow(
                                item = item,
                                onPlay = { onPlayQueue(favorites, idx) },
                                onRemove = { onToggleFavorite(item) },
                            )
                        }
                    }
                }

                LibrarySection.VAULT -> {
                    if (!isVaultUnlocked) {
                        item {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(22.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                            ) {
                                Column(
                                    modifier = Modifier.padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Icon(
                                        Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(48.dp),
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    Text("Private Vault Locked", style = MaterialTheme.typography.headlineSmall)
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = if (hasVaultPin) {
                                            "${lockedMedia.size} protected file${if (lockedMedia.size != 1) "s" else ""}. Unlock with your PIN or Biometrics."
                                        } else {
                                            "Create a 4-digit PIN to hide private videos and audio from the main library."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                    Spacer(Modifier.height(18.dp))
                                    Button(
                                        onClick = onRequestVaultAuth,
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("vault_unlock_btn"),
                                    ) {
                                        Icon(Icons.Rounded.LockOpen, null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(if (hasVaultPin) "Unlock Vault" else "Set Vault PIN")
                                    }
                                }
                            }
                        }
                    } else if (lockedMedia.isEmpty()) {
                        item {
                            EmptyLibraryCard(
                                icon = { Icon(Icons.Rounded.LockOpen, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(40.dp)) },
                                title = "Vault is Empty",
                                subtitle = "Use the ⋮ menu on any video or track and choose \"Lock in Private Vault\" to move it here.",
                            )
                        }
                    } else {
                        itemsIndexed(lockedMedia, key = { _, it -> it.uri }) { idx, item ->
                            SavedItemRow(
                                item = item,
                                removeIcon = Icons.Rounded.LockOpen,
                                removeContentDescription = "Unlock from vault",
                                onPlay = { onPlayQueue(lockedMedia, idx) },
                                onRemove = { onUnlockMedia(item.uri) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreatePlaylistDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { name ->
                showCreateDialog = false
                onCreatePlaylist(name)
            },
        )
    }
}

@Composable
private fun EmptyLibraryCard(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            icon()
            Spacer(Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SavedItemRow(
    item: MediaItemData,
    onPlay: () -> Unit,
    onRemove: () -> Unit,
    removeIcon: androidx.compose.ui.graphics.vector.ImageVector = Icons.Rounded.DeleteOutline,
    removeContentDescription: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MediaThumbnail(
            item = item,
            cornerRadius = 10.dp,
            showDurationBadge = false,
            modifier = Modifier.size(52.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = buildString {
                    append(if (item.kind == MediaKind.VIDEO) "Video" else "Audio")
                    append(" • ")
                    append(item.artistOrFolder)
                    if (item.durationMs > 0L) {
                        append(" • ")
                        append(formatDuration(item.durationMs))
                    }
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        IconButton(onClick = onRemove) {
            Icon(
                removeIcon,
                contentDescription = removeContentDescription ?: stringResource(R.string.cd_delete),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
