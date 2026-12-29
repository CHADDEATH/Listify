package com.listify.musicplayer.ui.home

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
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.listify.musicplayer.data.entities.PlaylistWithCount
import com.listify.musicplayer.data.entities.SongEntity
import com.listify.musicplayer.domain.models.PlaybackContextType
import com.listify.musicplayer.domain.models.ScanProgress
import com.listify.musicplayer.player.PlaybackUiState
import com.listify.musicplayer.ui.components.ArtworkImage
import com.listify.musicplayer.ui.components.EmptyLibraryState
import com.listify.musicplayer.ui.components.ListifyLogoMark
import com.listify.musicplayer.ui.components.PlaylistCard
import com.listify.musicplayer.ui.components.SectionHeader
import com.listify.musicplayer.ui.components.SongRow
import com.listify.musicplayer.util.FormatUtils

/**
 * Home Screen strictly following the requested section order:
 * 1. Header (logo, time-based greeting, scan shortcut, settings shortcut — no profile)
 * 2. Your Current Rotation (3–4 cards)
 * 3. Recently Added
 * 4. All Music (preview + See All)
 * 5. Recently Played
 * 6. Favourite Songs
 * 7. Your Playlists
 */
@Composable
fun HomeScreen(
    allSongs: List<SongEntity>,
    currentRotation: List<SongEntity>,
    recentlyAdded: List<SongEntity>,
    recentlyPlayed: List<SongEntity>,
    favourites: List<SongEntity>,
    favouriteIds: Set<Long>,
    playlists: List<PlaylistWithCount>,
    playbackState: PlaybackUiState,
    scanProgress: ScanProgress,
    onScanClick: () -> Unit,
    onAddFolderClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onSeeAllMusic: () -> Unit,
    onSeeAllFavourites: () -> Unit,
    onSeeAllPlaylists: () -> Unit,
    onPlaySong: (List<SongEntity>, Int, PlaybackContextType, String, String, Boolean) -> Unit,
    onSongMoreClick: (SongEntity) -> Unit,
    onPlaylistClick: (Long) -> Unit,
    contentBottomPadding: androidx.compose.ui.unit.Dp = 160.dp
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = contentBottomPadding)
    ) {
        // 1. Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ListifyLogoMark(size = 38.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = FormatUtils.greetingForCurrentHour(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Listify",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onScanClick) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Scan music folders",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                IconButton(onClick = onSettingsClick) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }

        // Live scanning banner
        if (scanProgress.isScanning) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 6.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = scanProgress.stage.ifBlank { "Scanning music…" },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (scanProgress.currentFile.isNotBlank()) {
                            Text(
                                text = scanProgress.currentFile,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Empty state — NEVER show fake songs
        if (allSongs.isEmpty()) {
            item {
                EmptyLibraryState(
                    onScanClick = onScanClick,
                    onAddFolderClick = onAddFolderClick
                )
            }
            return@LazyColumn
        }

        // 2. Your Current Rotation (3–4 attractive cards)
        if (currentRotation.isNotEmpty()) {
            item {
                Spacer(Modifier.height(6.dp))
                SectionHeader(title = "Your Current Rotation")
                Spacer(Modifier.height(4.dp))
                RotationGrid(
                    songs = currentRotation.take(4),
                    currentSongId = playbackState.currentSong?.id,
                    onSongClick = { idx ->
                        onPlaySong(
                            currentRotation.take(4),
                            idx,
                            PlaybackContextType.ROTATION,
                            "rotation",
                            "Your Current Rotation",
                            false
                        )
                    }
                )
                Spacer(Modifier.height(18.dp))
            }
        }

        // 3. Recently Added
        if (recentlyAdded.isNotEmpty()) {
            item {
                SectionHeader(title = "Recently Added")
                Spacer(Modifier.height(4.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(recentlyAdded.take(12), key = { _, s -> "ra_${s.id}" }) { idx, song ->
                        HorizontalSongCard(
                            song = song,
                            isCurrent = playbackState.currentSong?.id == song.id,
                            onClick = {
                                onPlaySong(
                                    recentlyAdded,
                                    idx,
                                    PlaybackContextType.RECENTLY_ADDED,
                                    "recently_added",
                                    "Recently Added",
                                    false
                                )
                            }
                        )
                    }
                }
                Spacer(Modifier.height(22.dp))
            }
        }

        // 4. All Music (preview + See All)
        item {
            SectionHeader(
                title = "All Music",
                actionLabel = "See All",
                onAction = onSeeAllMusic
            )
        }
        itemsIndexed(allSongs.take(6), key = { _, s -> "all_${s.id}" }) { idx, song ->
            SongRow(
                song = song,
                isCurrent = playbackState.currentSong?.id == song.id,
                isPlaying = playbackState.isPlaying,
                isFavourite = song.id in favouriteIds,
                onClick = {
                    onPlaySong(
                        allSongs,
                        idx,
                        PlaybackContextType.ALL_MUSIC,
                        "all",
                        "All Music",
                        false
                    )
                },
                onMoreClick = { onSongMoreClick(song) }
            )
        }

        // 5. Recently Played
        if (recentlyPlayed.isNotEmpty()) {
            item {
                Spacer(Modifier.height(22.dp))
                SectionHeader(title = "Recently Played")
                Spacer(Modifier.height(4.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(recentlyPlayed.take(12), key = { _, s -> "rp_${s.id}" }) { idx, song ->
                        HorizontalSongCard(
                            song = song,
                            isCurrent = playbackState.currentSong?.id == song.id,
                            onClick = {
                                onPlaySong(
                                    recentlyPlayed,
                                    idx,
                                    PlaybackContextType.RECENTLY_PLAYED,
                                    "recently_played",
                                    "Recently Played",
                                    false
                                )
                            }
                        )
                    }
                }
            }
        }

        // 6. Favourite Songs
        if (favourites.isNotEmpty()) {
            item {
                Spacer(Modifier.height(22.dp))
                SectionHeader(
                    title = "Favourite Songs",
                    actionLabel = "See All",
                    onAction = onSeeAllFavourites
                )
            }
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 4.dp)
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                            RoundedCornerShape(18.dp)
                        )
                        .clickable {
                            onPlaySong(favourites, 0, PlaybackContextType.FAVOURITES, "favourites", "Favourites", true)
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Shuffle,
                                contentDescription = "Shuffle favourites",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Shuffle Favourites",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                "${favourites.size} loved ${if (favourites.size == 1) "track" else "tracks"}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            itemsIndexed(favourites.take(4), key = { _, s -> "fav_${s.id}" }) { idx, song ->
                SongRow(
                    song = song,
                    isCurrent = playbackState.currentSong?.id == song.id,
                    isPlaying = playbackState.isPlaying,
                    isFavourite = true,
                    onClick = {
                        onPlaySong(favourites, idx, PlaybackContextType.FAVOURITES, "favourites", "Favourites", false)
                    },
                    onMoreClick = { onSongMoreClick(song) }
                )
            }
        }

        // 7. Your Playlists
        item {
            Spacer(Modifier.height(22.dp))
            SectionHeader(
                title = "Your Playlists",
                actionLabel = "Manage",
                onAction = onSeeAllPlaylists
            )
            Spacer(Modifier.height(4.dp))
            if (playlists.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .clickable(onClick = onSeeAllPlaylists)
                ) {
                    Text(
                        text = "Create playlists in Library — Listify links your original files without duplicating storage.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(playlists, key = { "pl_${it.playlist.id}" }) { item ->
                        PlaylistCard(
                            item = item,
                            onClick = { onPlaylistClick(item.playlist.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RotationGrid(
    songs: List<SongEntity>,
    currentSongId: Long?,
    onSongClick: (Int) -> Unit
) {
    val rows = songs.chunked(2)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        rows.forEachIndexed { rowIdx, pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEachIndexed { colIdx, song ->
                    val globalIdx = rowIdx * 2 + colIdx
                    val isCurrent = song.id == currentSongId
                    RotationCard(
                        song = song,
                        isCurrent = isCurrent,
                        onClick = { onSongClick(globalIdx) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun RotationCard(
    song: SongEntity,
    isCurrent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        else MaterialTheme.colorScheme.surface,
        modifier = modifier
            .border(
                width = 1.dp,
                color = if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.15f)
            ) {
                ArtworkImage(
                    artworkUri = song.artworkUri,
                    contentDescription = song.title,
                    cornerRadius = 12.dp,
                    iconSize = 30.dp,
                    seedText = song.title + song.artist,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Play",
                        tint = Color(0xFF071510),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = song.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HorizontalSongCard(
    song: SongEntity,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(136.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        ArtworkImage(
            artworkUri = song.artworkUri,
            contentDescription = song.title,
            cornerRadius = 16.dp,
            iconSize = 28.dp,
            seedText = song.album + song.title,
            modifier = Modifier
                .size(136.dp)
                .border(
                    width = if (isCurrent) 2.dp else 0.dp,
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else Color.Transparent,
                    shape = RoundedCornerShape(16.dp)
                )
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = song.title,
            style = MaterialTheme.typography.titleMedium,
            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = song.artist,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
