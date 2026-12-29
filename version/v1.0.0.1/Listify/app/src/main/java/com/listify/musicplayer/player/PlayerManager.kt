package com.listify.musicplayer.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.listify.musicplayer.data.database.ListifyDatabase
import com.listify.musicplayer.data.entities.ListeningHistoryEntity
import com.listify.musicplayer.data.entities.PlaybackQueueEntity
import com.listify.musicplayer.data.entities.SongEntity
import com.listify.musicplayer.domain.models.PlaybackContext
import com.listify.musicplayer.domain.models.PlaybackContextType
import com.listify.musicplayer.domain.models.RepeatModeOption
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Central playback coordinator bridging Jetpack Compose UI, QueueManager,
 * Room session persistence, SleepTimerManager, ListeningTracker and Media3 MediaController.
 */
class PlayerManager(
    private val context: Context,
    private val database: ListifyDatabase
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val queueManager = QueueManager()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var positionTickerJob: Job? = null
    private var sessionSaveCounter = 0

    // Play-count & listening-time tracking
    private var trackedSongId: Long? = null
    private var trackedListenMs: Long = 0L
    private var countedPlayForCurrentTrack: Boolean = false

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    val sleepTimer = SleepTimerManager(scope) {
        pause()
    }

    init {
        connectToService()
        observeSleepTimer()
        restoreLastSession()
    }

    private fun observeSleepTimer() {
        scope.launch {
            sleepTimer.remainingMs.collect { left ->
                _state.update { it.copy(sleepTimerRemainingMs = left) }
            }
        }
        scope.launch {
            sleepTimer.totalMs.collect { total ->
                _state.update { it.copy(sleepTimerTotalMs = total) }
            }
        }
    }

    private fun connectToService() {
        val token = SessionToken(context, ComponentName(context, MediaPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching {
                val ctrl = future.get()
                controller = ctrl
                ctrl.addListener(playerListener)
                applySpeedAndRepeatFromState()
                // If user tapped Play before service connected, load queue cleanly now
                if (_state.value.queue.isNotEmpty() && ctrl.mediaItemCount == 0) {
                    loadQueueIntoController(
                        queue = _state.value.queue,
                        startIndex = _state.value.currentIndex.coerceAtLeast(0),
                        startPositionMs = _state.value.positionMs,
                        autoPlay = _state.value.isPlaying
                    )
                }
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying, errorMessage = null) }
            if (isPlaying) startTicker() else {
                stopTicker()
                persistSessionAsync()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            _state.update {
                it.copy(isBuffering = playbackState == Player.STATE_BUFFERING)
            }
            if (playbackState == Player.STATE_READY) {
                val dur = controller?.duration?.takeIf { it > 0 } ?: _state.value.currentSong?.durationMs ?: 0L
                _state.update { it.copy(durationMs = dur) }
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val ctrl = controller ?: return
            val idx = ctrl.currentMediaItemIndex
            queueManager.setCurrentIndex(idx)
            val newSong = queueManager.getCurrentSong()
            // Flush previous track's listen time before switching tracker
            flushTrackedListenTime()
            trackedSongId = newSong?.id
            trackedListenMs = 0L
            countedPlayForCurrentTrack = false

            _state.update {
                it.copy(
                    currentIndex = idx,
                    currentSong = newSong,
                    positionMs = 0L,
                    durationMs = newSong?.durationMs ?: 0L,
                    errorMessage = null
                )
            }
            persistSessionAsync()
        }

        override fun onPlayerError(error: PlaybackException) {
            val songTitle = _state.value.currentSong?.title ?: "track"
            _state.update {
                it.copy(
                    isPlaying = false,
                    errorMessage = "Could not play \"$songTitle\". The file may have been moved or removed."
                )
            }
        }
    }

    fun playFromContext(
        songs: List<SongEntity>,
        startIndex: Int,
        contextInfo: PlaybackContext,
        shuffle: Boolean = _state.value.shuffleEnabled
    ) {
        if (songs.isEmpty()) return
        val playableSongs = songs.filter { it.isAvailable }.ifEmpty { return }
        val targetSong = songs.getOrNull(startIndex)
        val adjustedStart = if (targetSong != null) {
            playableSongs.indexOfFirst { it.id == targetSong.id }.coerceAtLeast(0)
        } else 0

        val (activeQueue, activeIdx) = queueManager.setQueue(playableSongs, adjustedStart, shuffle)
        val activeSong = activeQueue.getOrNull(activeIdx)

        flushTrackedListenTime()
        trackedSongId = activeSong?.id
        trackedListenMs = 0L
        countedPlayForCurrentTrack = false

        _state.update {
            it.copy(
                queue = activeQueue,
                currentIndex = activeIdx,
                currentSong = activeSong,
                context = contextInfo,
                shuffleEnabled = shuffle,
                positionMs = 0L,
                durationMs = activeSong?.durationMs ?: 0L,
                isPlaying = true,
                errorMessage = null
            )
        }

        if (controller != null) {
            loadQueueIntoController(activeQueue, activeIdx, 0L, autoPlay = true)
        }
        persistSessionAsync(saveFullQueue = true)
    }

    fun playNext(song: SongEntity) {
        if (!song.isAvailable) return
        val wasEmpty = queueManager.getQueue().isEmpty()
        val insertIdx = queueManager.addPlayNext(song)
        val updated = queueManager.getQueue()
        _state.update {
            it.copy(
                queue = updated,
                currentIndex = queueManager.getCurrentIndex(),
                currentSong = queueManager.getCurrentSong()
            )
        }
        if (wasEmpty) {
            playFromContext(listOf(song), 0, PlaybackContext(PlaybackContextType.CUSTOM_QUEUE, "queue", "Up Next"), false)
        } else {
            controller?.addMediaItem(insertIdx, song.toMediaItem())
            persistSessionAsync(saveFullQueue = true)
        }
    }

    fun addToQueue(song: SongEntity) {
        if (!song.isAvailable) return
        if (queueManager.getQueue().isEmpty()) {
            playFromContext(listOf(song), 0, PlaybackContext(PlaybackContextType.CUSTOM_QUEUE, "queue", "Up Next"), false)
            return
        }
        queueManager.appendToQueue(song)
        val updated = queueManager.getQueue()
        _state.update { it.copy(queue = updated) }
        controller?.addMediaItem(song.toMediaItem())
        persistSessionAsync(saveFullQueue = true)
    }

    fun removeFromQueue(index: Int) {
        val wasCurrent = index == queueManager.getCurrentIndex()
        if (!queueManager.removeAt(index)) return
        controller?.removeMediaItem(index)
        val updated = queueManager.getQueue()
        val newIdx = queueManager.getCurrentIndex()
        val newSong = queueManager.getCurrentSong()
        _state.update {
            it.copy(
                queue = updated,
                currentIndex = newIdx,
                currentSong = newSong,
                positionMs = if (wasCurrent) 0L else it.positionMs,
                durationMs = newSong?.durationMs ?: 0L
            )
        }
        persistSessionAsync(saveFullQueue = true)
    }

    fun reorderQueue(fromIndex: Int, toIndex: Int) {
        if (!queueManager.moveItem(fromIndex, toIndex)) return
        controller?.moveMediaItem(fromIndex, toIndex)
        _state.update {
            it.copy(
                queue = queueManager.getQueue(),
                currentIndex = queueManager.getCurrentIndex()
            )
        }
        persistSessionAsync(saveFullQueue = true)
    }

    fun clearQueue() {
        flushTrackedListenTime()
        queueManager.clear()
        controller?.clearMediaItems()
        controller?.pause()
        _state.update {
            it.copy(
                queue = emptyList(),
                currentIndex = -1,
                currentSong = null,
                isPlaying = false,
                positionMs = 0L,
                durationMs = 0L
            )
        }
        scope.launch(Dispatchers.IO) {
            database.queueDao().clearQueue()
        }
    }

    fun skipToQueueIndex(index: Int) {
        val q = queueManager.getQueue()
        if (index !in q.indices) return
        queueManager.setCurrentIndex(index)
        val song = queueManager.getCurrentSong()
        _state.update {
            it.copy(
                currentIndex = index,
                currentSong = song,
                positionMs = 0L,
                durationMs = song?.durationMs ?: 0L
            )
        }
        controller?.seekTo(index, 0L)
        controller?.play()
    }

    fun togglePlayPause() {
        val ctrl = controller
        if (ctrl == null) return
        if (ctrl.isPlaying) {
            ctrl.pause()
        } else {
            if (ctrl.mediaItemCount == 0 && _state.value.queue.isNotEmpty()) {
                loadQueueIntoController(
                    _state.value.queue,
                    _state.value.currentIndex.coerceAtLeast(0),
                    _state.value.positionMs,
                    autoPlay = true
                )
            } else {
                if (ctrl.playbackState == Player.STATE_ENDED) {
                    ctrl.seekTo(0, 0L)
                }
                ctrl.play()
            }
        }
    }

    fun pause() {
        controller?.pause()
    }

    fun next() {
        val ctrl = controller ?: return
        if (ctrl.hasNextMediaItem()) {
            ctrl.seekToNextMediaItem()
        } else if (_state.value.repeatMode == RepeatModeOption.ALL && ctrl.mediaItemCount > 0) {
            ctrl.seekTo(0, 0L)
            ctrl.play()
        }
    }

    fun previous() {
        val ctrl = controller ?: return
        if (ctrl.currentPosition > 3500L) {
            ctrl.seekTo(0L)
        } else if (ctrl.hasPreviousMediaItem()) {
            ctrl.seekToPreviousMediaItem()
        } else {
            ctrl.seekTo(0L)
        }
    }

    fun seekTo(positionMs: Long) {
        val safe = positionMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(0L))
        controller?.seekTo(safe)
        _state.update { it.copy(positionMs = safe) }
    }

    fun seekBy(deltaMs: Long) {
        seekTo(_state.value.positionMs + deltaMs)
    }

    fun toggleShuffle() {
        val ctrl = controller
        val currentPos = ctrl?.currentPosition ?: _state.value.positionMs
        val wasPlaying = ctrl?.isPlaying ?: false
        val (newQueue, newIdx) = queueManager.toggleShuffle()
        _state.update {
            it.copy(
                queue = newQueue,
                currentIndex = newIdx,
                shuffleEnabled = queueManager.isShuffled
            )
        }
        if (ctrl != null && newQueue.isNotEmpty()) {
            loadQueueIntoController(newQueue, newIdx.coerceAtLeast(0), currentPos, autoPlay = wasPlaying)
        }
        persistSessionAsync(saveFullQueue = true)
    }

    fun cycleRepeatMode() {
        val next = _state.value.repeatMode.next()
        setRepeatMode(next)
    }

    fun setRepeatMode(mode: RepeatModeOption) {
        _state.update { it.copy(repeatMode = mode) }
        controller?.repeatMode = when (mode) {
            RepeatModeOption.OFF -> Player.REPEAT_MODE_OFF
            RepeatModeOption.ALL -> Player.REPEAT_MODE_ALL
            RepeatModeOption.ONE -> Player.REPEAT_MODE_ONE
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        _state.update { it.copy(playbackSpeed = clamped) }
        controller?.setPlaybackSpeed(clamped)
        scope.launch(Dispatchers.IO) {
            database.settingsDao().getSettings()?.let { s ->
                database.settingsDao().saveSettings(s.copy(playbackSpeed = clamped))
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun refreshSongMetadata(updatedSong: SongEntity) {
        _state.update { st ->
            st.copy(
                currentSong = if (st.currentSong?.id == updatedSong.id) updatedSong else st.currentSong,
                queue = st.queue.map { if (it.id == updatedSong.id) updatedSong else it }
            )
        }
    }

    private fun loadQueueIntoController(
        queue: List<SongEntity>,
        startIndex: Int,
        startPositionMs: Long,
        autoPlay: Boolean
    ) {
        val ctrl = controller ?: return
        val items = queue.map { it.toMediaItem() }
        ctrl.setMediaItems(items, startIndex.coerceIn(0, items.lastIndex), startPositionMs.coerceAtLeast(0L))
        ctrl.prepare()
        applySpeedAndRepeatFromState()
        ctrl.playWhenReady = autoPlay
    }

    private fun applySpeedAndRepeatFromState() {
        val ctrl = controller ?: return
        ctrl.setPlaybackSpeed(_state.value.playbackSpeed)
        ctrl.repeatMode = when (_state.value.repeatMode) {
            RepeatModeOption.OFF -> Player.REPEAT_MODE_OFF
            RepeatModeOption.ALL -> Player.REPEAT_MODE_ALL
            RepeatModeOption.ONE -> Player.REPEAT_MODE_ONE
        }
    }

    private fun startTicker() {
        stopTicker()
        positionTickerJob = scope.launch {
            while (true) {
                val ctrl = controller ?: break
                val pos = ctrl.currentPosition.coerceAtLeast(0L)
                val dur = ctrl.duration.takeIf { it > 0L } ?: _state.value.currentSong?.durationMs ?: 0L
                _state.update { it.copy(positionMs = pos, durationMs = dur) }

                // Track play count (30s or 50% rule)
                val song = _state.value.currentSong
                if (song != null && ctrl.isPlaying) {
                    if (trackedSongId != song.id) {
                        trackedSongId = song.id
                        trackedListenMs = 0L
                        countedPlayForCurrentTrack = false
                    }
                    trackedListenMs += 500L
                    val threshold = QueueManager.playCountThresholdMs(dur)
                    if (!countedPlayForCurrentTrack && trackedListenMs >= threshold) {
                        countedPlayForCurrentTrack = true
                        recordCountedPlay(song.id, trackedListenMs)
                    }
                }

                // Periodically persist position (~every 5s)
                sessionSaveCounter++
                if (sessionSaveCounter % 10 == 0) {
                    persistSessionAsync()
                }
                delay(500L)
            }
        }
    }

    private fun stopTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = null
    }

    private fun recordCountedPlay(songId: Long, listenMs: Long) {
        scope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            database.songDao().incrementPlayCount(songId, now)
            database.historyDao().insertHistory(
                ListeningHistoryEntity(
                    songId = songId,
                    playedAt = now,
                    listenDurationMs = listenMs,
                    countedAsPlay = true
                )
            )
        }
    }

    private fun flushTrackedListenTime() {
        val songId = trackedSongId ?: return
        val delta = trackedListenMs
        trackedListenMs = 0L
        if (delta < 2000L) return
        scope.launch(Dispatchers.IO) {
            database.songDao().addListenTime(songId, delta, System.currentTimeMillis())
        }
    }

    private fun persistSessionAsync(saveFullQueue: Boolean = false) {
        val snapshot = _state.value
        scope.launch(Dispatchers.IO) {
            database.settingsDao().updatePlaybackSession(
                songId = snapshot.currentSong?.id,
                positionMs = snapshot.positionMs,
                ctxType = snapshot.context.type.name,
                ctxId = snapshot.context.id,
                ctxName = snapshot.context.name
            )
            if (saveFullQueue) {
                val entries = snapshot.queue.mapIndexed { idx, song ->
                    PlaybackQueueEntity(
                        position = idx,
                        songId = song.id,
                        originalIndex = idx,
                        contextType = snapshot.context.type.name,
                        contextId = snapshot.context.id,
                        contextName = snapshot.context.name
                    )
                }
                database.queueDao().replaceQueue(entries)
            }
        }
    }

    private fun restoreLastSession() {
        scope.launch {
            val (settings, queueSongs) = withContext(Dispatchers.IO) {
                val s = database.settingsDao().getSettings()
                val q = database.queueDao().getQueuedSongs()
                s to q
            }
            if (settings == null) return@launch
            val repeat = runCatching { RepeatModeOption.valueOf(settings.defaultRepeatMode) }
                .getOrDefault(RepeatModeOption.OFF)
            _state.update {
                it.copy(
                    playbackSpeed = settings.playbackSpeed,
                    repeatMode = repeat,
                    shuffleEnabled = settings.defaultShuffle
                )
            }
            if (settings.resumeLastSession && queueSongs.isNotEmpty()) {
                val startIdx = queueSongs.indexOfFirst { it.id == settings.lastSongId }.coerceAtLeast(0)
                val (activeQ, activeIdx) = queueManager.setQueue(queueSongs, startIdx, false)
                val song = activeQ.getOrNull(activeIdx)
                val ctxType = runCatching { PlaybackContextType.valueOf(settings.lastContextType) }
                    .getOrDefault(PlaybackContextType.ALL_MUSIC)
                _state.update {
                    it.copy(
                        queue = activeQ,
                        currentIndex = activeIdx,
                        currentSong = song,
                        positionMs = settings.lastPositionMs,
                        durationMs = song?.durationMs ?: 0L,
                        context = PlaybackContext(ctxType, settings.lastContextId, settings.lastContextName),
                        isPlaying = false
                    )
                }
            }
        }
    }

    fun release() {
        flushTrackedListenTime()
        stopTicker()
        sleepTimer.cancel()
        controller?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controller = null
    }

    private fun SongEntity.toMediaItem(): MediaItem {
        val extras = Bundle().apply {
            putLong("song_id", id)
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(artworkUri?.takeIf { it.isNotBlank() }?.let { Uri.parse(it) })
            .setExtras(extras)
            .build()
        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(Uri.parse(originalUri))
            .setMediaMetadata(metadata)
            .build()
    }
}
