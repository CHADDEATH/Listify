package com.listify.musicplayer.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.listify.musicplayer.data.entities.AlbumEntity
import com.listify.musicplayer.data.entities.ArtistEntity
import com.listify.musicplayer.data.entities.PlaylistWithCount
import com.listify.musicplayer.data.entities.SongEntity
import com.listify.musicplayer.domain.models.FolderSummary
import com.listify.musicplayer.domain.models.PlaybackContextType
import com.listify.musicplayer.domain.models.SmartPlaylistType
import com.listify.musicplayer.domain.models.SortOption
import com.listify.musicplayer.player.PlaybackUiState
import com.listify.musicplayer.ui.components.ArtworkImage
import com.listify.musicplayer.ui.components.EmptySectionMessage
import com.listify.musicplayer.ui.components.SongRow
import com.listify.musicplayer.ui.components.SortOptionsSheet
import com.listify.musicplayer.util.FormatUtils

enum class LibraryTab(val label: String) {
    ALL_MUSIC("All Music"),
    PLAYLISTS("Playlists"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    FAVOURITES("Favourites"),
    RECENTLY_PLAYED("Recent"),
    RECENTLY_ADDED("Added"),
    FOLDERS("Folders")
}

@Composable
fun LibraryScreen(
    allSongs: List<SongEntity>,
    recentlyPlayed: List<SongEntity>,
    recentlyAdded: List<SongEntity>,
    favourites: List<SongEntity>,
    favouriteIds: Set<Long>,
    playlists: List<PlaylistWithCount>,
    albums: List<AlbumEntity>,
    artists: List<ArtistEntity>,
    folders: List<FolderSummary>,
    sortOption: SortOption,
    playbackState: PlaybackUiState,
    initialTab: LibraryTab = LibraryTab.ALL_MUSIC,
    onSortChange: (SortOption) -> Unit,
    onCreatePlaylist: () -> Unit,
    onImportM3u: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenSmartPlaylist: (SmartPlaylistType) -> Unit,
    onPlaySong: (List<SongEntity>, Int, PlaybackContextType, String, String, Boolean) -> Unit,
    onSongMoreClick: (SongEntity) -> Unit,
    onBatchAddToPlaylist: (List<Long>) -> Unit,
    onPlaylistClick: (Long) -> Unit,
    onAlbumClick: (String) -> Unit,
    onArtistClick: (String) -> Unit,
    onFolderClick: (String) -> Unit,
    contentBottomPadding: Dp = 160.dp
) {
    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }
    var showSortSheet by remember { mutableStateOf(false) }
    var multiSelectMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<Long>()) }

    if (showSortSheet) {
        SortOptionsSheet(
            current = sortOption,
            onDismiss = { showSortSheet = false },
            onSelect = onSortChange
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        // Header with prominent Create Playlist button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Library",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onOpenStats) {
                Icon(Icons.Rounded.BarChart, contentDescription = "Listening stats", tint = MaterialTheme.colorScheme.onBackground)
            }
            IconButton(onClick = { showSortSheet = true }) {
                Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort", tint = MaterialTheme.colorScheme.onBackground)
            }
            Button(
                onClick = onCreatePlaylist,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Playlist", style = MaterialTheme.typography.labelLarge)
            }
        }

        // Category pills
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(LibraryTab.entries) { tab ->
                val selected = tab == selectedTab
                FilterChip(
                    selected = selected,
                    onClick = {
                        selectedTab = tab
                        multiSelectMode = false
                        selectedIds = emptySet()
                    },
                    label = { Text(tab.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }
        }

        // Multi-select action bar (Phase 2 built right in!)
        if (multiSelectMode && selectedIds.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${selectedIds.size} selected", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    TextButtonAction("Add to Playlist", Icons.Rounded.PlaylistAdd) {
                        onBatchAddToPlaylist(selectedIds.toList())
                        multiSelectMode = false
                        selectedIds = emptySet()
                    }
                    TextButtonAction("Done", Icons.Rounded.CheckBox) {
                        multiSelectMode = false
                        selectedIds = emptySet()
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = contentBottomPadding)
        ) {
            when (selectedTab) {
                LibraryTab.ALL_MUSIC -> {
                    if (allSongs.isNotEmpty()) {
                        item {
                            QuickPlayShuffleBar(
                                countLabel = "${allSongs.size} songs • Sorted by ${sortOption.label}",
                                onPlayAll = { onPlaySong(allSongs, 0, PlaybackContextType.ALL_MUSIC, "all", "All Music", false) },
                                onShuffleAll = { onPlaySong(allSongs, 0, PlaybackContextType.ALL_MUSIC, "all", "All Music", true) },
                                extraActionLabel = if (multiSelectMode) "Cancel" else "Select",
                                onExtraAction = {
                                    multiSelectMode = !multiSelectMode
                                    selectedIds = emptySet()
                                }
                            )
                        }
                    } else {
                        item {
                            EmptySectionMessage(
                                Icons.Rounded.MusicNote,
                                "No songs in library",
                                "Scan your Music folder from Home or Settings."
                            )
                        }
                    }
                    itemsIndexed(allSongs, key = { _, s -> "lib_all_${s.id}" }) { idx, song ->
                        val isSelected = song.id in selectedIds
                        SongRow(
                            song = song,
                            isCurrent = playbackState.currentSong?.id == song.id,
                            isPlaying = playbackState.isPlaying,
                            isFavourite = song.id in favouriteIds,
                            onClick = {
                                if (multiSelectMode) {
                                    selectedIds = if (isSelected) selectedIds - song.id else selectedIds + song.id
                                } else {
                                    onPlaySong(allSongs, idx, PlaybackContextType.ALL_MUSIC, "all", "All Music", false)
                                }
                            },
                            onMoreClick = { onSongMoreClick(song) },
                            trailingContent = if (multiSelectMode) {
                                {
                                    IconButton(onClick = {
                                        selectedIds = if (isSelected) selectedIds - song.id else selectedIds + song.id
                                    }) {
                                        Icon(
                                            if (isSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            } else null
                        )
                    }
                }

                LibraryTab.PLAYLISTS -> {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onImportM3u,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Import M3U")
                            }
                            OutlinedButton(
                                onClick = onCreatePlaylist,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("New Playlist")
                            }
                        }
                    }

                    // Virtual Smart Playlists (Phase 2)
                    item {
                        Text(
                            "Smart Playlists",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                        )
                    }
                    items(SmartPlaylistType.entries) { smart ->
                        LibraryListRow(
                            icon = Icons.Rounded.AutoAwesome,
                            title = smart.title,
                            subtitle = "${smart.subtitle} (virtual)",
                            onClick = { onOpenSmartPlaylist(smart) }
                        )
                    }

                    item {
                        Text(
                            "Your Playlists (${playlists.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                        )
                    }
                    if (playlists.isEmpty()) {
                        item {
                            EmptySectionMessage(
                                Icons.Rounded.PlaylistPlay,
                                "No custom playlists yet",
                                "Playlists only store song references — zero files are ever copied."
                            )
                        }
                    } else {
                        items(playlists, key = { "lib_pl_${it.playlist.id}" }) { pl ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onPlaylistClick(pl.playlist.id) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ArtworkImage(
                                        artworkUri = pl.coverArtworkUri,
                                        contentDescription = pl.playlist.name,
                                        cornerRadius = 10.dp,
                                        seedText = pl.playlist.name,
                                        modifier = Modifier.size(52.dp)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(pl.playlist.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${pl.songCount} songs • ${FormatUtils.formatDuration(pl.totalDurationMs)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                LibraryTab.ALBUMS -> {
                    if (albums.isEmpty()) {
                        item { EmptySectionMessage(Icons.Rounded.Album, "No albums yet", "Albums appear automatically after scanning.") }
                    } else {
                        items(albums.chunked(2)) { pair ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                pair.forEach { album ->
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(MaterialTheme.colorScheme.surface)
                                            .clickable { onAlbumClick(album.name) }
                                            .padding(10.dp)
                                    ) {
                                        ArtworkImage(
                                            artworkUri = album.artworkUri,
                                            contentDescription = album.name,
                                            cornerRadius = 12.dp,
                                            seedText = album.name,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(1f)
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Text(album.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${album.artistName} • ${album.songCount}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }

                LibraryTab.ARTISTS -> {
                    if (artists.isEmpty()) {
                        item { EmptySectionMessage(Icons.Rounded.Person, "No artists yet", "Artists appear automatically after scanning.") }
                    } else {
                        items(artists, key = { "lib_art_${it.id}_${it.name}" }) { artist ->
                            LibraryListRow(
                                icon = Icons.Rounded.Person,
                                title = artist.name,
                                subtitle = "${artist.songCount} songs • ${artist.albumCount} albums",
                                onClick = { onArtistClick(artist.name) }
                            )
                        }
                    }
                }

                LibraryTab.FAVOURITES -> {
                    if (favourites.isEmpty()) {
                        item { EmptySectionMessage(Icons.Rounded.Favorite, "No favourites yet", "Tap the heart icon on any song to save it here.") }
                    } else {
                        item {
                            QuickPlayShuffleBar(
                                countLabel = "${favourites.size} favourite songs",
                                onPlayAll = { onPlaySong(favourites, 0, PlaybackContextType.FAVOURITES, "fav", "Favourites", false) },
                                onShuffleAll = { onPlaySong(favourites, 0, PlaybackContextType.FAVOURITES, "fav", "Favourites", true) }
                            )
                        }
                        itemsIndexed(favourites, key = { _, s -> "lib_fav_${s.id}" }) { idx, song ->
                            SongRow(
                                song = song,
                                isCurrent = playbackState.currentSong?.id == song.id,
                                isPlaying = playbackState.isPlaying,
                                isFavourite = true,
                                onClick = { onPlaySong(favourites, idx, PlaybackContextType.FAVOURITES, "fav", "Favourites", false) },
                                onMoreClick = { onSongMoreClick(song) }
                            )
                        }
                    }
                }

                LibraryTab.RECENTLY_PLAYED -> {
                    if (recentlyPlayed.isEmpty()) {
                        item { EmptySectionMessage(Icons.Rounded.MusicNote, "Nothing played yet", "Songs you listen to will show up here.") }
                    } else {
                        itemsIndexed(recentlyPlayed, key = { _, s -> "lib_rp_${s.id}" }) { idx, song ->
                            SongRow(
                                song = song,
                                isCurrent = playbackState.currentSong?.id == song.id,
                                isPlaying = playbackState.isPlaying,
                                isFavourite = song.id in favouriteIds,
                                onClick = { onPlaySong(recentlyPlayed, idx, PlaybackContextType.RECENTLY_PLAYED, "rp", "Recently Played", false) },
                                onMoreClick = { onSongMoreClick(song) }
                            )
                        }
                    }
                }

                LibraryTab.RECENTLY_ADDED -> {
                    if (recentlyAdded.isEmpty()) {
                        item { EmptySectionMessage(Icons.Rounded.MusicNote, "No recent additions", "Scan your music to populate this list.") }
                    } else {
                        itemsIndexed(recentlyAdded, key = { _, s -> "lib_ra_${s.id}" }) { idx, song ->
                            SongRow(
                                song = song,
                                isCurrent = playbackState.currentSong?.id == song.id,
                                isPlaying = playbackState.isPlaying,
                                isFavourite = song.id in favouriteIds,
                                onClick = { onPlaySong(recentlyAdded, idx, PlaybackContextType.RECENTLY_ADDED, "ra", "Recently Added", false) },
                                onMoreClick = { onSongMoreClick(song) }
                            )
                        }
                    }
                }

                LibraryTab.FOLDERS -> {
                    if (folders.isEmpty()) {
                        item { EmptySectionMessage(Icons.Rounded.Folder, "No folders indexed", "Add or scan folders in Settings.") }
                    } else {
                        items(folders, key = { "lib_f_${it.path}" }) { folder ->
                            LibraryListRow(
                                icon = Icons.Rounded.Folder,
                                title = folder.name,
                                subtitle = "${folder.songCount} songs • ${FormatUtils.formatFileSize(folder.totalSizeBytes)} • ${folder.path}",
                                onClick = { onFolderClick(folder.path) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickPlayShuffleBar(
    countLabel: String,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    extraActionLabel: String? = null,
    onExtraAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            countLabel,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (extraActionLabel != null && onExtraAction != null) {
            Text(
                extraActionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onExtraAction)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
            Spacer(Modifier.width(4.dp))
        }
        IconButton(
            onClick = onShuffleAll,
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Icon(Icons.Rounded.Shuffle, contentDescription = "Shuffle", tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(8.dp))
        IconButton(
            onClick = onPlayAll,
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = "Play all", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun LibraryListRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun TextButtonAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
    }
}
