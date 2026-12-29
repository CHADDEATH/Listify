package com.listify.musicplayer.ui.player

import android.content.Context
import android.media.AudioManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.listify.musicplayer.data.entities.SongEntity
import com.listify.musicplayer.data.storage.LyricsParser
import com.listify.musicplayer.domain.models.LyricLine
import com.listify.musicplayer.domain.models.RepeatModeOption
import com.listify.musicplayer.player.PlaybackUiState
import com.listify.musicplayer.ui.components.ArtworkImage
import com.listify.musicplayer.ui.components.CreateOrRenamePlaylistDialog
import com.listify.musicplayer.util.FormatUtils

@Composable
fun FullPlayerScreen(
    playbackState: PlaybackUiState,
    isFavourite: Boolean,
    dynamicArtworkColor: Color?,
    useArtworkColors: Boolean,
    lyrics: Pair<List<LyricLine>, Boolean>?,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    onToggleFavourite: (Long) -> Unit,
    onStartSleepTimer: (Int) -> Unit,
    onCancelSleepTimer: () -> Unit,
    onSkipToQueueIndex: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onSaveQueueAsPlaylist: (String) -> Unit,
    onPickLyricsFile: () -> Unit,
    onClearLyrics: () -> Unit,
    onShareSong: (SongEntity) -> Unit
) {
    val song = playbackState.currentSong
    val context = LocalContext.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVol = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var currentVol by remember {
        mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol)
    }

    var isSeeking by remember { mutableStateOf(false) }
    var sliderPos by remember { mutableFloatStateOf(0f) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showLyricsSheet by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var showSaveQueueDialog by remember { mutableStateOf(false) }
    var showVolumeSlider by remember { mutableStateOf(false) }
    var driveMode by remember { mutableStateOf(false) }

    val tintTarget = if (useArtworkColors && dynamicArtworkColor != null) {
        dynamicArtworkColor.copy(alpha = 0.34f)
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
    }
    val animatedTint by animateColorAsState(tintTarget, tween(500), label = "playerTint")
    val artScale by animateFloatAsState(if (playbackState.isPlaying) 1f else 0.90f, tween(350), label = "artScale")

    if (song == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Nothing playing right now", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
                Button(onClick = onDismiss) { Text("Back to Library") }
            }
        }
        return
    }

    // Drive Mode Overlay (Phase 2)
    if (driveMode) {
        DriveModeOverlay(
            song = song,
            isPlaying = playbackState.isPlaying,
            progress = playbackState.progressFraction,
            onExit = { driveMode = false },
            onTogglePlayPause = onTogglePlayPause,
            onNext = onNext,
            onPrevious = onPrevious
        )
        return
    }

    if (showSaveQueueDialog) {
        CreateOrRenamePlaylistDialog(
            title = "Save Queue as Playlist",
            initialName = "My Queue",
            confirmLabel = "Save",
            onDismiss = { showSaveQueueDialog = false },
            onConfirm = { name ->
                onSaveQueueAsPlaylist(name)
                showSaveQueueDialog = false
            }
        )
    }

    if (showSleepTimerSheet) {
        SleepTimerSheet(
            remainingMs = playbackState.sleepTimerRemainingMs,
            onDismiss = { showSleepTimerSheet = false },
            onStart = { mins ->
                onStartSleepTimer(mins)
                showSleepTimerSheet = false
            },
            onCancel = {
                onCancelSleepTimer()
                showSleepTimerSheet = false
            }
        )
    }

    if (showQueueSheet) {
        QueueBottomSheet(
            playbackState = playbackState,
            onDismiss = { showQueueSheet = false },
            onSkipTo = onSkipToQueueIndex,
            onMove = onMoveQueueItem,
            onRemove = onRemoveQueueItem,
            onClear = onClearQueue,
            onSaveAsPlaylist = {
                showQueueSheet = false
                showSaveQueueDialog = true
            }
        )
    }

    if (showLyricsSheet) {
        LyricsBottomSheet(
            songTitle = song.title,
            lyrics = lyrics,
            positionMs = playbackState.positionMs,
            onDismiss = { showLyricsSheet = false },
            onSeekTo = onSeekTo,
            onPickLyricsFile = onPickLyricsFile,
            onClearLyrics = onClearLyrics
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(animatedTint, MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.background)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Close player", modifier = Modifier.size(30.dp))
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "PLAYING FROM",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        playbackState.context.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { driveMode = true }) {
                    Icon(Icons.Rounded.DirectionsCar, contentDescription = "Drive mode", modifier = Modifier.size(22.dp))
                }
            }

            if (playbackState.isSleepTimerActive) {
                Spacer(Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                    modifier = Modifier.clickable { showSleepTimerSheet = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Bedtime, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Sleep in ${FormatUtils.formatTimerRemaining(playbackState.sleepTimerRemainingMs)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(Modifier.weight(0.6f))

            // Large rounded artwork
            ArtworkImage(
                artworkUri = song.artworkUri,
                contentDescription = song.title,
                cornerRadius = 26.dp,
                iconSize = 84.dp,
                seedText = song.album + song.title,
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .aspectRatio(1f)
                    .scale(artScale)
                    .shadow(20.dp, RoundedCornerShape(26.dp))
            )

            Spacer(Modifier.weight(0.6f))

            // Title / Artist / Favourite
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        song.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${song.artist} • ${song.album}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { onToggleFavourite(song.id) }) {
                    Icon(
                        imageVector = if (isFavourite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Favourite",
                        tint = if (isFavourite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            if (playbackState.errorMessage != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    playbackState.errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.height(10.dp))

            // Seek slider
            val displayedFraction = if (isSeeking) sliderPos else playbackState.progressFraction
            Slider(
                value = displayedFraction,
                onValueChange = {
                    isSeeking = true
                    sliderPos = it
                },
                onValueChangeFinished = {
                    onSeekTo((sliderPos * playbackState.durationMs).toLong())
                    isSeeking = false
                },
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val curMs = if (isSeeking) (sliderPos * playbackState.durationMs).toLong() else playbackState.positionMs
                Text(FormatUtils.formatDuration(curMs), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(FormatUtils.formatDuration(playbackState.durationMs), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(Modifier.height(8.dp))

            // Main Transport Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (playbackState.shuffleEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(26.dp)
                    )
                }
                IconButton(onClick = onPrevious, modifier = Modifier.size(52.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", modifier = Modifier.size(38.dp))
                }
                FilledIconButton(
                    onClick = onTogglePlayPause,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.size(72.dp)
                ) {
                    Icon(
                        if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                        modifier = Modifier.size(40.dp)
                    )
                }
                IconButton(onClick = onNext, modifier = Modifier.size(52.dp)) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", modifier = Modifier.size(38.dp))
                }
                IconButton(onClick = onCycleRepeat) {
                    val (icon, tint) = when (playbackState.repeatMode) {
                        RepeatModeOption.OFF -> Icons.Rounded.Repeat to MaterialTheme.colorScheme.onSurfaceVariant
                        RepeatModeOption.ALL -> Icons.Rounded.Repeat to MaterialTheme.colorScheme.primary
                        RepeatModeOption.ONE -> Icons.Rounded.RepeatOne to MaterialTheme.colorScheme.primary
                    }
                    Icon(icon, contentDescription = "Repeat: ${playbackState.repeatMode.label}", tint = tint, modifier = Modifier.size(26.dp))
                }
            }

            Spacer(Modifier.height(6.dp))

            // Fine Seek + Speed + Sleep Timer + Volume
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { onSeekBy(-10_000L) }) {
                    Icon(Icons.Rounded.Replay10, contentDescription = "Back 10s", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Box {
                    TextButton(onClick = { showSpeedMenu = true }) {
                        Text(
                            "${playbackState.playbackSpeed}×",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    DropdownMenu(expanded = showSpeedMenu, onDismissRequest = { showSpeedMenu = false }) {
                        listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f).forEach { sp ->
                            DropdownMenuItem(
                                text = { Text("${sp}×") },
                                onClick = {
                                    onSetSpeed(sp)
                                    showSpeedMenu = false
                                }
                            )
                        }
                    }
                }
                IconButton(onClick = { showSleepTimerSheet = true }) {
                    Icon(
                        Icons.Rounded.Bedtime,
                        contentDescription = "Sleep timer",
                        tint = if (playbackState.isSleepTimerActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { showVolumeSlider = !showVolumeSlider }) {
                    Icon(
                        Icons.Rounded.VolumeUp,
                        contentDescription = "Volume",
                        tint = if (showVolumeSlider) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { onSeekBy(10_000L) }) {
                    Icon(Icons.Rounded.Forward10, contentDescription = "Forward 10s", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            if (showVolumeSlider) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.VolumeUp, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(8.dp))
                    Slider(
                        value = currentVol,
                        onValueChange = { v ->
                            currentVol = v
                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, (v * maxVol).toInt(), 0)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            // Bottom utility bar: Lyrics, Share, Queue
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { showLyricsSheet = true }) {
                    Icon(Icons.Rounded.Lyrics, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Lyrics")
                }
                IconButton(onClick = { onShareSong(song) }) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share song", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = { showQueueSheet = true }) {
                    Icon(Icons.Rounded.QueueMusic, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Queue (${playbackState.queue.size})")
                }
            }
        }
    }
}

@Composable
private fun QueueBottomSheet(
    playbackState: PlaybackUiState,
    onDismiss: () -> Unit,
    onSkipTo: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onRemove: (Int) -> Unit,
    onClear: () -> Unit,
    onSaveAsPlaylist: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.padding(bottom = 24.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Up Next", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${playbackState.queue.size} songs • ${playbackState.context.name}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onSaveAsPlaylist) {
                    Icon(Icons.Rounded.PlaylistAdd, contentDescription = "Save queue as playlist")
                }
                IconButton(onClick = onClear) {
                    Icon(Icons.Rounded.ClearAll, contentDescription = "Clear queue")
                }
            }
            HorizontalDivider()
            LazyColumn(modifier = Modifier.height(380.dp)) {
                itemsIndexed(playbackState.queue, key = { idx, s -> "q_${idx}_${s.id}" }) { idx, song ->
                    val isCurrent = idx == playbackState.currentIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent)
                            .clickable { onSkipTo(idx) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ArtworkImage(song.artworkUri, song.title, Modifier.size(42.dp), cornerRadius = 8.dp, seedText = song.title)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                song.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(song.artist, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                        IconButton(onClick = { onMove(idx, idx - 1) }, enabled = idx > 0) {
                            Icon(Icons.Rounded.ArrowUpward, "Up", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onMove(idx, idx + 1) }, enabled = idx < playbackState.queue.lastIndex) {
                            Icon(Icons.Rounded.ArrowDownward, "Down", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onRemove(idx) }) {
                            Icon(Icons.Rounded.Close, "Remove", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricsBottomSheet(
    songTitle: String,
    lyrics: Pair<List<LyricLine>, Boolean>?,
    positionMs: Long,
    onDismiss: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onPickLyricsFile: () -> Unit,
    onClearLyrics: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp).padding(bottom = 24.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Lyrics", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = onPickLyricsFile) { Text("Load .lrc / .txt") }
                if (lyrics != null) {
                    TextButton(onClick = onClearLyrics) { Text("Clear") }
                }
            }
            Text(songTitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            if (lyrics == null || lyrics.first.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "Lyrics are not available for this song.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(onClick = onPickLyricsFile) {
                            Text("Select local .lrc or .txt file")
                        }
                    }
                }
            } else {
                val (lines, isSynced) = lyrics
                val activeIdx = if (isSynced) LyricsParser.findActiveLineIndex(lines, positionMs) else -1
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(lines) { idx, line ->
                        val isActive = idx == activeIdx
                        Text(
                            text = line.text,
                            style = if (isActive) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                            color = when {
                                isActive -> MaterialTheme.colorScheme.primary
                                isSynced -> MaterialTheme.colorScheme.onSurfaceVariant
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = line.timestampMs != null) {
                                    line.timestampMs?.let(onSeekTo)
                                }
                                .padding(vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SleepTimerSheet(
    remainingMs: Long,
    onDismiss: () -> Unit,
    onStart: (Int) -> Unit,
    onCancel: () -> Unit
) {
    var customMinutes by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp).padding(bottom = 26.dp)) {
            Text("Sleep Timer", style = MaterialTheme.typography.titleLarge)
            if (remainingMs > 0L) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Pausing in ${FormatUtils.formatTimerRemaining(remainingMs)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    TextButton(onClick = onCancel) { Text("Cancel timer") }
                }
            }
            Spacer(Modifier.height(12.dp))
            listOf(5, 10, 15, 30, 45, 60).chunked(3).forEach { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row.forEach { mins ->
                        OutlinedButton(
                            onClick = { onStart(mins) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text("$mins min") }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = customMinutes,
                    onValueChange = { customMinutes = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Custom minutes") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { customMinutes.toIntOrNull()?.let { onStart(it) } },
                    enabled = (customMinutes.toIntOrNull() ?: 0) > 0
                ) { Text("Set") }
            }
        }
    }
}

@Composable
private fun DriveModeOverlay(
    song: SongEntity,
    isPlaying: Boolean,
    progress: Float,
    onExit: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF050508))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("DRIVE MODE", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Button(onClick = onExit, shape = RoundedCornerShape(14.dp)) { Text("Exit") }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ArtworkImage(song.artworkUri, song.title, Modifier.size(160.dp), cornerRadius = 24.dp, seedText = song.title)
            Spacer(Modifier.height(24.dp))
            Text(song.title, style = MaterialTheme.typography.displaySmall, color = Color.White, textAlign = TextAlign.Center, maxLines = 2)
            Spacer(Modifier.height(6.dp))
            Text(song.artist, style = MaterialTheme.typography.headlineSmall, color = Color(0xFFB0B0C4), textAlign = TextAlign.Center)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledIconButton(
                onClick = onPrevious,
                modifier = Modifier.size(84.dp),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFF1E1E2A))
            ) { Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White, modifier = Modifier.size(44.dp)) }

            FilledIconButton(
                onClick = onTogglePlayPause,
                modifier = Modifier.size(104.dp),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Icon(
                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    "Play/Pause",
                    tint = Color(0xFF071510),
                    modifier = Modifier.size(56.dp)
                )
            }

            FilledIconButton(
                onClick = onNext,
                modifier = Modifier.size(84.dp),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFF1E1E2A))
            ) { Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(44.dp)) }
        }
    }
}
