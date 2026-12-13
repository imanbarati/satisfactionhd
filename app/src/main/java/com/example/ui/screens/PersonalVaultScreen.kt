package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.PlayableTrack
import com.example.data.model.UserPlaylist
import com.example.ui.VaultTab
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MetadataPill
import com.example.ui.components.StudioSearchBar
import com.example.ui.components.TrackListRow

@Composable
fun PersonalVaultScreen(
    selectedTab: VaultTab,
    localTracks: List<PlayableTrack>,
    playlists: List<UserPlaylist>,
    selectedPlaylist: UserPlaylist?,
    selectedPlaylistTracks: List<PlayableTrack>,
    offlineTracks: List<PlayableTrack>,
    bookmarkedTracks: List<PlayableTrack>,
    recentTracks: List<PlayableTrack>,
    bookmarkedIds: Set<String>,
    offlineIds: Set<String>,
    downloadingProgress: Map<String, Float>,
    isScanningFolder: Boolean,
    currentTrackId: String?,
    isPlaying: Boolean,
    onSelectTab: (VaultTab) -> Unit,
    onImportLocalAudio: (List<Uri>) -> Unit,
    onImportLocalFolder: (Uri?) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (UserPlaylist) -> Unit,
    onOpenPlaylist: (UserPlaylist) -> Unit,
    onClosePlaylist: () -> Unit,
    onRemoveTrackFromPlaylist: (String) -> Unit,
    onPlayTracks: (List<PlayableTrack>, Int) -> Unit,
    onPlayNext: (PlayableTrack) -> Unit,
    onAddToQueue: (PlayableTrack) -> Unit,
    onAddToPlaylist: (PlayableTrack) -> Unit,
    onDownloadOffline: (PlayableTrack) -> Unit,
    onDeleteOfflineTrack: (PlayableTrack) -> Unit,
    onToggleBookmark: (PlayableTrack) -> Unit,
    onRemoveLocalTrack: (String) -> Unit,
    onClearHistory: () -> Unit,
    bottomContentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
        onResult = { uris ->
            if (uris.isNotEmpty()) onImportLocalAudio(uris)
        }
    )

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
        onResult = { treeUri ->
            if (treeUri != null) onImportLocalFolder(treeUri)
        }
    )

    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var vaultSearchQuery by remember { mutableStateOf("") }

    if (showCreatePlaylistDialog) {
        CreatePlaylistDialog(
            onDismiss = { showCreatePlaylistDialog = false },
            onCreate = { name ->
                onCreatePlaylist(name)
                showCreatePlaylistDialog = false
            }
        )
    }

    // Playlist Detail View
    if (selectedPlaylist != null) {
        BackHandler(onBack = onClosePlaylist)
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = 12.dp,
                bottom = bottomContentPadding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "pl_detail_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onClosePlaylist,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("playlist_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to playlists"
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedPlaylist.name,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${selectedPlaylistTracks.size} tracks",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (selectedPlaylistTracks.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { onPlayTracks(selectedPlaylistTracks, 0) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("play_playlist_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Play Playlist (${selectedPlaylistTracks.size})")
                        }
                    }
                }
            }

            if (selectedPlaylistTracks.isEmpty()) {
                item(key = "pl_empty") {
                    EmptyStatePanel(
                        icon = Icons.AutoMirrored.Filled.QueueMusic,
                        title = "Playlist is empty",
                        subtitle = "Tap the menu icon on any archive track, local file, or radio stream to add it here."
                    )
                }
            } else {
                itemsIndexed(selectedPlaylistTracks, key = { idx, t -> "${idx}_${t.id}" }) { idx, track ->
                    TrackListRow(
                        track = track,
                        indexNumber = idx + 1,
                        isCurrent = track.id == currentTrackId,
                        isPlaying = isPlaying && track.id == currentTrackId,
                        isBookmarked = bookmarkedIds.contains(track.id),
                        isOfflineCached = offlineIds.contains(track.id),
                        downloadProgress = downloadingProgress[track.id],
                        onPlay = { onPlayTracks(selectedPlaylistTracks, idx) },
                        onToggleBookmark = { onToggleBookmark(track) },
                        onPlayNext = { onPlayNext(track) },
                        onAddToQueue = { onAddToQueue(track) },
                        onDownloadOffline = { onDownloadOffline(track) },
                        onDelete = { onRemoveTrackFromPlaylist(track.id) },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = 16.dp,
            bottom = bottomContentPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "vault_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                MetadataPill(
                    text = "ON-DEVICE PERSONAL STUDIO VAULT",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.vault_header_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { audioPickerLauncher.launch(arrayOf("audio/*", "video/*")) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("import_local_audio_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.vault_import_local),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    FilledTonalButton(
                        onClick = { folderPickerLauncher.launch(null) },
                        enabled = !isScanningFolder,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("scan_local_folder_button")
                    ) {
                        if (isScanningFolder) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.CreateNewFolder,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.vault_import_folder),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }

        // Scrollable Vault Tabs
        item(key = "vault_tabs") {
            val tabs = listOf(
                VaultTab.LOCAL to "${stringResource(R.string.vault_tab_local)} (${localTracks.size})",
                VaultTab.PLAYLISTS to "${stringResource(R.string.vault_tab_playlists)} (${playlists.size})",
                VaultTab.OFFLINE to "${stringResource(R.string.vault_tab_offline)} (${offlineTracks.size})",
                VaultTab.SAVED to "${stringResource(R.string.vault_tab_saved)} (${bookmarkedTracks.size})",
                VaultTab.RECENT to "${stringResource(R.string.vault_tab_recent)} (${recentTracks.size})"
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(tabs, key = { it.first.name }) { (tab, label) ->
                    val selected = selectedTab == tab
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectTab(tab) },
                        label = { Text(label, style = MaterialTheme.typography.labelLarge) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("vault_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }

        // Instant in-vault search bar across Local, Offline, Saved, Recent, and Playlists
        item(key = "vault_search_bar") {
            StudioSearchBar(
                value = vaultSearchQuery,
                onValueChange = { vaultSearchQuery = it },
                placeholder = "Filter your vault by title, artist, album, or format…",
                onSearch = {},
                onClear = { vaultSearchQuery = "" },
                testTag = "vault_search_input",
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        val q = vaultSearchQuery.trim()
        if (selectedTab == VaultTab.PLAYLISTS) {
            val filteredPlaylists = if (q.isEmpty()) playlists else playlists.filter { it.name.contains(q, ignoreCase = true) }
            item(key = "create_playlist_bar") {
                FilledTonalButton(
                    onClick = { showCreatePlaylistDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(48.dp)
                        .testTag("create_playlist_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.vault_create_playlist))
                }
            }

            if (filteredPlaylists.isEmpty()) {
                item(key = "playlists_empty") {
                    EmptyStatePanel(
                        icon = Icons.AutoMirrored.Filled.QueueMusic,
                        title = if (q.isNotEmpty()) "No playlists match \"$q\"" else stringResource(R.string.vault_playlists_empty_title),
                        subtitle = if (q.isNotEmpty()) "Clear the filter or create a new playlist." else stringResource(R.string.vault_playlists_empty_subtitle),
                        actionLabel = stringResource(R.string.vault_create_playlist),
                        onAction = { showCreatePlaylistDialog = true }
                    )
                }
            } else {
                items(filteredPlaylists, key = { it.id }) { playlist ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                                RoundedCornerShape(16.dp)
                            )
                            .clickable { onOpenPlaylist(playlist) }
                            .testTag("playlist_card_${playlist.id}"),
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = playlist.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${playlist.trackCount} ${if (playlist.trackCount == 1) "track" else "tracks"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onDeletePlaylist(playlist) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = "Delete playlist ${playlist.name}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        } else {
            val rawTracks = when (selectedTab) {
                VaultTab.LOCAL -> localTracks
                VaultTab.OFFLINE -> offlineTracks
                VaultTab.SAVED -> bookmarkedTracks
                VaultTab.RECENT -> recentTracks
                VaultTab.PLAYLISTS -> emptyList()
            }
            val activeTracks = if (q.isEmpty()) rawTracks else rawTracks.filter { t ->
                t.title.contains(q, true) || t.artist.contains(q, true) || t.album.contains(q, true) || t.format.contains(q, true)
            }

            if (activeTracks.isNotEmpty()) {
                item(key = "vault_actions") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = { onPlayTracks(activeTracks, 0) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("vault_play_all_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(text = "Play All (${activeTracks.size})")
                            }
                            if (activeTracks.size > 1) {
                                TextButton(
                                    onClick = { onPlayTracks(activeTracks.shuffled(), 0) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("vault_shuffle_button")
                                ) {
                                    Icon(Icons.Filled.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(text = "Shuffle")
                                }
                            }
                        }

                        if (selectedTab == VaultTab.RECENT) {
                            TextButton(
                                onClick = onClearHistory,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("clear_history_button")
                            ) {
                                Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(text = stringResource(R.string.vault_clear_history))
                            }
                        }
                    }
                }

                itemsIndexed(activeTracks, key = { _, track -> "${selectedTab.name}_${track.id}" }) { index, track ->
                    TrackListRow(
                        track = track,
                        indexNumber = null,
                        isCurrent = track.id == currentTrackId,
                        isPlaying = isPlaying && track.id == currentTrackId,
                        isBookmarked = bookmarkedIds.contains(track.id),
                        isOfflineCached = offlineIds.contains(track.id) || selectedTab == VaultTab.OFFLINE,
                        downloadProgress = downloadingProgress[track.id],
                        onPlay = { onPlayTracks(activeTracks, index) },
                        onToggleBookmark = { onToggleBookmark(track) },
                        onPlayNext = { onPlayNext(track) },
                        onAddToQueue = { onAddToQueue(track) },
                        onAddToPlaylist = { onAddToPlaylist(track) },
                        onDownloadOffline = { onDownloadOffline(track) },
                        onDelete = when (selectedTab) {
                            VaultTab.LOCAL -> ({ onRemoveLocalTrack(track.id) })
                            VaultTab.OFFLINE -> ({ onDeleteOfflineTrack(track) })
                            else -> null
                        },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            } else {
                item(key = "vault_empty") {
                    when (selectedTab) {
                        VaultTab.LOCAL -> EmptyStatePanel(
                            icon = Icons.Filled.FolderOpen,
                            title = stringResource(R.string.vault_local_empty_title),
                            subtitle = stringResource(R.string.vault_local_empty_subtitle),
                            actionLabel = stringResource(R.string.vault_import_folder),
                            onAction = { folderPickerLauncher.launch(null) }
                        )

                        VaultTab.OFFLINE -> EmptyStatePanel(
                            icon = Icons.Filled.DownloadDone,
                            title = stringResource(R.string.vault_offline_empty_title),
                            subtitle = stringResource(R.string.vault_offline_empty_subtitle)
                        )

                        VaultTab.SAVED -> EmptyStatePanel(
                            icon = Icons.Filled.Bookmark,
                            title = stringResource(R.string.vault_saved_empty_title),
                            subtitle = stringResource(R.string.vault_saved_empty_subtitle)
                        )

                        VaultTab.RECENT -> EmptyStatePanel(
                            icon = Icons.Filled.History,
                            title = stringResource(R.string.vault_recent_empty_title),
                            subtitle = stringResource(R.string.vault_recent_empty_subtitle)
                        )

                        VaultTab.PLAYLISTS -> Unit
                    }
                }
            }
        }
    }
}

@Composable
fun CreatePlaylistDialog(
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Playlist") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = { Text("Late Night Vinyl, Jazz Archive…") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("new_playlist_name_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onCreate(name.trim()) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("confirm_create_playlist_button")
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun PlaylistPickerDialog(
    track: PlayableTrack,
    playlists: List<UserPlaylist>,
    onDismiss: () -> Unit,
    onSelectPlaylist: (UserPlaylist) -> Unit,
    onCreatePlaylist: (String) -> Unit,
) {
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add \"${track.title}\" to Playlist") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (playlists.isNotEmpty()) {
                    playlists.forEach { playlist ->
                        Surface(
                            onClick = { onSelectPlaylist(playlist) },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(playlist.name, style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        placeholder = { Text("New playlist name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (newName.isNotBlank()) {
                                onCreatePlaylist(newName.trim())
                                newName = ""
                            }
                        },
                        enabled = newName.isNotBlank()
                    ) {
                        Text("New")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
