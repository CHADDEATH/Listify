package com.listify.musicplayer.player

import com.listify.musicplayer.data.entities.SongEntity
import com.listify.musicplayer.domain.models.PlaybackContext
import com.listify.musicplayer.domain.models.RepeatModeOption

data class PlaybackUiState(
    val currentSong: SongEntity? = null,
    val queue: List<SongEntity> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeOption = RepeatModeOption.OFF,
    val playbackSpeed: Float = 1.0f,
    val context: PlaybackContext = PlaybackContext(),
    val sleepTimerRemainingMs: Long = 0L,
    val sleepTimerTotalMs: Long = 0L,
    val errorMessage: String? = null
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    val isSleepTimerActive: Boolean
        get() = sleepTimerRemainingMs > 0L
}
