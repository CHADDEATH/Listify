package com.listify.musicplayer.ui.playlists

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.listify.musicplayer.data.entities.PlaylistEntity
import com.listify.musicplayer.data.entities.PlaylistSongItem
import com.listify.musicplayer.data.entities.SongEntity
import com.listify.musicplayer.domain.models.ListeningStats
import com.listify.musicplayer.domain.models.PlaybackContextType
import com.listify.musicplayer.player.PlaybackUiState
import com.listify.musicplayer.ui.ExportProgressUi
import com.listify.musicplayer.ui.components.ArtworkImage
import com.listify.musicplayer.ui.components.CreateOrRenamePlaylistDialog
import com.listify.musicplayer.ui.components.EmptySectionMessage
import com.listify.musicplayer.ui.components.SongRow
import com.listify.musicplayer.util.FormatUtils

@Composable
fun PlaylistDetailScreen(
    playlist: PlaylistEntity?,
    items: List<PlaylistSongItem>,
    favouriteIds: Set<Long>,
    playbackState: PlaybackUiState,
    exportProgress: ExportProgressUi,
    onBack: () -> Unit,
    onPlaySong: (List<SongEntity>, Int, PlaybackContextType, String, String, Boolean) -> Unit,
    onRename: (String) -> Unit,
    onDeletePlaylist: () -> Unit,
    onExportFolder: () -> Unit,
    onExportM3u: () -> Unit,
    onMoveSong: (List<Long>, Int, Int) -> Unit,
    onRemoveSongPointer: (Long) -> Unit,
    onSongMoreClick: (SongEntity) -> Unit,
    contentBottomPadding: Dp = 160.dp
) {
    val songs = remember(items) { items.map { it.song } }
    val coverArt = remember(songs) { songs.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri }
    val totalDuration = remember(songs) { songs.sumOf { it.durationMs } }
    var showMenu by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var reorderMode by remember { mutableStateOf(false) }

    if (showRenameDialog && playlist != null) {
        CreateOrRenamePlaylistDialog(
            title = "Rename Playlist",
            initialName = playlist.name,
            confirmLabel = "Save",
            onDismiss = { showRenameDialog = false },
            onConfirm = { newName ->
                onRename(newName)
                showRenameDialog = false
            }
        )
    }

    if (showDeleteConfirm && playlist != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete \"${playlist.name}\"?") },
            text = {
                Text("This removes only the playlist entry from Listify. Your original music files stay completely safe and untouched.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeletePlaylist()
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete Playlist") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = playlist?.name ?: "Playlist",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            IconButton(onClick = { reorderMode = !reorderMode }) {
                Icon(
                    Icons.Rounded.SwapVert,
                    contentDescription = "Reorder",
                    tint = if (reorderMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
                )
            }
            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Playlist options")
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("Rename playlist") },
                        leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                        onClick = { showMenu = false; showRenameDialog = true }
                    )
                    DropdownMenuItem(
                        text = { Text("Export songs to folder") },
                        leadingIcon = { Icon(Icons.Rounded.FolderCopy, null) },
                        onClick = { showMenu = false; onExportFolder() }
                    )
                    DropdownMenuItem(
                        text = { Text("Export as M3U") },
                        leadingIcon = { Icon(Icons.Rounded.FileDownload, null) },
                        onClick = { showMenu = false; onExportM3u() }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete playlist", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
                        onClick = { showMenu = false; showDeleteConfirm = true }
                    )
                }
            }
        }

        if (exportProgress.isExporting) {
            Surface(
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        "Exporting (${exportProgress.done}/${exportProgress.total})… ${exportProgress.currentFile}",
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(6.dp))
                    val p = if (exportProgress.total > 0) exportProgress.done.toFloat() / exportProgress.total else 0f
                    LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        LazyColumn(contentPadding = PaddingValues(bottom = contentBottomPadding)) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ArtworkImage(
                        artworkUri = coverArt,
                        contentDescription = playlist?.name,
                        cornerRadius = 22.dp,
                        iconSize = 56.dp,
                        seedText = playlist?.name ?: "playlist",
                        modifier = Modifier.size(180.dp)
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        playlist?.name ?: "Playlist",
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${songs.size} songs • ${FormatUtils.formatDuration(totalDuration)} • Linked (0 MB copied)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (songs.isNotEmpty() && playlist != null) {
                                    onPlaySong(songs, 0, PlaybackContextType.PLAYLIST, playlist.id.toString(), playlist.name, false)
                                }
                            },
                            enabled = songs.isNotEmpty(),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Play")
                        }
                        OutlinedButton(
                            onClick = {
                                if (songs.isNotEmpty() && playlist != null) {
                                    onPlaySong(songs, 0, PlaybackContextType.PLAYLIST, playlist.id.toString(), playlist.name, true)
                                }
                            },
                            enabled = songs.isNotEmpty(),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Shuffle, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Shuffle")
                        }
                    }
                }
            }

            if (songs.isEmpty()) {
                item {
                    EmptySectionMessage(
                        Icons.Rounded.PlaylistPlay,
                        "This playlist is empty",
                        "Use the ⋮ menu on any song to add it here without copying any files."
                    )
                }
            } else {
                val ids = songs.map { it.id }
                itemsIndexed(songs, key = { _, s -> "pd_${s.id}" }) { idx, song ->
                    SongRow(
                        song = song,
                        isCurrent = playbackState.currentSong?.id == song.id,
                        isPlaying = playbackState.isPlaying,
                        isFavourite = song.id in favouriteIds,
                        onClick = {
                            if (playlist != null) {
                                onPlaySong(songs, idx, PlaybackContextType.PLAYLIST, playlist.id.toString(), playlist.name, false)
                            }
                        },
                        onMoreClick = { onSongMoreClick(song) },
                        trailingContent = if (reorderMode) {
                            {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onMoveSong(ids, idx, idx - 1) },
                                        enabled = idx > 0
                                    ) { Icon(Icons.Rounded.ArrowUpward, "Move up") }
                                    IconButton(
                                        onClick = { onMoveSong(ids, idx, idx + 1) },
                                        enabled = idx < songs.lastIndex
                                    ) { Icon(Icons.Rounded.ArrowDownward, "Move down") }
                                    IconButton(onClick = { onRemoveSongPointer(song.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, "Remove", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        } else null
                    )
                }
            }
        }
    }
}

@Composable
fun CollectionSongsScreen(
    title: String,
    subtitle: String,
    songs: List<SongEntity>,
    contextType: PlaybackContextType,
    contextId: String,
    favouriteIds: Set<Long>,
    playbackState: PlaybackUiState,
    onBack: () -> Unit,
    onPlaySong: (List<SongEntity>, Int, PlaybackContextType, String, String, Boolean) -> Unit,
    onSongMoreClick: (SongEntity) -> Unit,
    contentBottomPadding: Dp = 160.dp
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        LazyColumn(contentPadding = PaddingValues(bottom = contentBottomPadding)) {
            if (songs.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onPlaySong(songs, 0, contextType, contextId, title, false) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Play All")
                        }
                        OutlinedButton(
                            onClick = { onPlaySong(songs, 0, contextType, contextId, title, true) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Shuffle, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Shuffle")
                        }
                    }
                }
            }
            itemsIndexed(songs, key = { _, s -> "col_${s.id}" }) { idx, song ->
                SongRow(
                    song = song,
                    isCurrent = playbackState.currentSong?.id == song.id,
                    isPlaying = playbackState.isPlaying,
                    isFavourite = song.id in favouriteIds,
                    onClick = { onPlaySong(songs, idx, contextType, contextId, title, false) },
                    onMoreClick = { onSongMoreClick(song) }
                )
            }
        }
    }
}

@Composable
fun ListeningStatsScreen(
    stats: ListeningStats,
    onBack: () -> Unit,
    onPlaySong: (List<SongEntity>, Int) -> Unit,
    contentBottomPadding: Dp = 160.dp
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text("Listening Stats", style = MaterialTheme.typography.titleLarge)
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = contentBottomPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatCard("Time Listened", FormatUtils.formatListeningTime(stats.totalListeningMs), Modifier.weight(1f))
                    StatCard("Total Plays", stats.totalPlays.toString(), Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatCard("Library Size", "${stats.totalSongs} tracks", Modifier.weight(1f))
                    StatCard("Played Tracks", "${stats.playedSongsCount}", Modifier.weight(1f))
                }
            }
            if (stats.topArtists.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(6.dp))
                    Text("Top Artists", style = MaterialTheme.typography.headlineSmall)
                }
                items(stats.topArtists) { artist ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(artist.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Text(
                                "${artist.playCount} plays • ${FormatUtils.formatListeningTime(artist.listenMs)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
            if (stats.topSongs.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(6.dp))
                    Text("Most Played Songs", style = MaterialTheme.typography.headlineSmall)
                }
                itemsIndexed(stats.topSongs) { idx, song ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onPlaySong(stats.topSongs, idx) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "#${idx + 1}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.width(34.dp)
                            )
                            ArtworkImage(song.artworkUri, song.title, Modifier.size(44.dp), cornerRadius = 8.dp, seedText = song.title)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(song.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(song.artist, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                            Text("${song.playCount}×", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
    }
}
