package com.listify.musicplayer.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.listify.musicplayer.data.entities.SearchHistoryEntity
import com.listify.musicplayer.data.entities.SongEntity
import com.listify.musicplayer.domain.models.PlaybackContextType
import com.listify.musicplayer.domain.models.SearchResults
import com.listify.musicplayer.player.PlaybackUiState
import com.listify.musicplayer.ui.components.EmptySectionMessage
import com.listify.musicplayer.ui.components.SectionHeader
import com.listify.musicplayer.ui.components.SongRow
import com.listify.musicplayer.util.FormatUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    query: String,
    results: SearchResults,
    history: List<SearchHistoryEntity>,
    favouriteIds: Set<Long>,
    playbackState: PlaybackUiState,
    onQueryChange: (String) -> Unit,
    onCommitHistory: (String) -> Unit,
    onRemoveHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onPlaySong: (List<SongEntity>, Int, PlaybackContextType, String, String) -> Unit,
    onSongMoreClick: (SongEntity) -> Unit,
    onArtistClick: (String) -> Unit,
    onAlbumClick: (String) -> Unit,
    onPlaylistClick: (Long) -> Unit,
    onFolderClick: (String) -> Unit,
    contentBottomPadding: Dp = 160.dp
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Text(
            text = "Search",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
        )

        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Songs, artists, albums, playlists, folders…") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onCommitHistory(query) }),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
        )

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = contentBottomPadding)
        ) {
            if (query.isBlank()) {
                if (history.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Recent searches", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = onClearHistory) { Text("Clear all") }
                        }
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            history.forEach { entry ->
                                AssistChip(
                                    onClick = { onQueryChange(entry.query) },
                                    label = { Text(entry.query) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.History,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    trailingIcon = {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Remove",
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clickable { onRemoveHistory(entry.query) }
                                        )
                                    }
                                )
                            }
                        }
                    }
                } else {
                    item {
                        EmptySectionMessage(
                            icon = Icons.Rounded.Search,
                            title = "Instant offline search",
                            subtitle = "Matches titles, artists, albums, playlists and folder names locally — no internet required."
                        )
                    }
                }
            } else if (results.isEmpty) {
                item {
                    EmptySectionMessage(
                        icon = Icons.Rounded.SearchOff,
                        title = "No matches for \"$query\"",
                        subtitle = "Try another spelling or scan additional folders in Settings."
                    )
                }
            } else {
                if (results.songs.isNotEmpty()) {
                    item { SectionHeader(title = "Songs (${results.songs.size})") }
                    itemsIndexed(results.songs, key = { _, s -> "ss_${s.id}" }) { idx, song ->
                        SongRow(
                            song = song,
                            isCurrent = playbackState.currentSong?.id == song.id,
                            isPlaying = playbackState.isPlaying,
                            isFavourite = song.id in favouriteIds,
                            onClick = {
                                onCommitHistory(query)
                                onPlaySong(results.songs, idx, PlaybackContextType.SEARCH, query, "Search: $query")
                            },
                            onMoreClick = { onSongMoreClick(song) }
                        )
                    }
                }
                if (results.artists.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(10.dp))
                        SectionHeader(title = "Artists (${results.artists.size})")
                    }
                    items(results.artists, key = { "sa_${it.id}_${it.name}" }) { artist ->
                        SearchCompactRow(
                            icon = Icons.Rounded.Person,
                            title = artist.name,
                            subtitle = "${artist.songCount} songs • ${artist.albumCount} albums",
                            onClick = { onCommitHistory(query); onArtistClick(artist.name) }
                        )
                    }
                }
                if (results.albums.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(10.dp))
                        SectionHeader(title = "Albums (${results.albums.size})")
                    }
                    items(results.albums, key = { "sal_${it.id}_${it.name}" }) { album ->
                        SearchCompactRow(
                            icon = Icons.Rounded.Album,
                            title = album.name,
                            subtitle = "${album.artistName} • ${album.songCount} songs",
                            onClick = { onCommitHistory(query); onAlbumClick(album.name) }
                        )
                    }
                }
                if (results.playlists.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(10.dp))
                        SectionHeader(title = "Playlists (${results.playlists.size})")
                    }
                    items(results.playlists, key = { "spl_${it.playlist.id}" }) { pl ->
                        SearchCompactRow(
                            icon = Icons.Rounded.PlaylistPlay,
                            title = pl.playlist.name,
                            subtitle = "${pl.songCount} songs",
                            onClick = { onCommitHistory(query); onPlaylistClick(pl.playlist.id) }
                        )
                    }
                }
                if (results.folders.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(10.dp))
                        SectionHeader(title = "Folders (${results.folders.size})")
                    }
                    items(results.folders, key = { "sf_${it.path}" }) { folder ->
                        SearchCompactRow(
                            icon = Icons.Rounded.Folder,
                            title = folder.name,
                            subtitle = "${folder.songCount} songs • ${FormatUtils.formatFileSize(folder.totalSizeBytes)}",
                            onClick = { onCommitHistory(query); onFolderClick(folder.path) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchCompactRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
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
