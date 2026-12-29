package com.listify.musicplayer.player

import com.listify.musicplayer.data.entities.SongEntity
import kotlin.random.Random

/**
 * Pure Kotlin queue manager enforcing context-scoped shuffle and deterministic ordering.
 * Shuffle NEVER pulls songs outside the current context queue and avoids immediate repeats.
 */
class QueueManager {

    private var originalQueue: List<SongEntity> = emptyList()
    private var activeQueue: List<SongEntity> = emptyList()
    private var currentIndex: Int = -1
    var isShuffled: Boolean = false
        private set

    fun getQueue(): List<SongEntity> = activeQueue
    fun getOriginalQueue(): List<SongEntity> = originalQueue
    fun getCurrentIndex(): Int = currentIndex
    fun getCurrentSong(): SongEntity? = activeQueue.getOrNull(currentIndex)

    fun setQueue(
        songs: List<SongEntity>,
        startIndex: Int,
        shuffle: Boolean,
        random: Random = Random.Default
    ): Pair<List<SongEntity>, Int> {
        originalQueue = songs.toList()
        isShuffled = shuffle
        if (songs.isEmpty()) {
            activeQueue = emptyList()
            currentIndex = -1
            return activeQueue to -1
        }
        val safeStart = startIndex.coerceIn(0, songs.lastIndex)
        if (shuffle && songs.size > 1) {
            val anchor = songs[safeStart]
            val rest = songs.toMutableList().apply { removeAt(safeStart) }
            rest.shuffle(random)
            activeQueue = listOf(anchor) + rest
            currentIndex = 0
        } else {
            activeQueue = originalQueue
            currentIndex = safeStart
        }
        return activeQueue to currentIndex
    }

    fun toggleShuffle(random: Random = Random.Default): Pair<List<SongEntity>, Int> {
        val current = getCurrentSong()
        isShuffled = !isShuffled
        if (activeQueue.isEmpty() || current == null) {
            return activeQueue to currentIndex
        }
        if (isShuffled) {
            val rest = originalQueue.filter { it.id != current.id }.toMutableList()
            rest.shuffle(random)
            activeQueue = listOf(current) + rest
            currentIndex = 0
        } else {
            activeQueue = originalQueue
            currentIndex = originalQueue.indexOfFirst { it.id == current.id }.coerceAtLeast(0)
        }
        return activeQueue to currentIndex
    }

    fun setCurrentIndex(index: Int) {
        if (index in activeQueue.indices) {
            currentIndex = index
        }
    }

    fun addPlayNext(song: SongEntity): Int {
        if (activeQueue.isEmpty()) {
            originalQueue = listOf(song)
            activeQueue = listOf(song)
            currentIndex = 0
            return 0
        }
        val insertAt = (currentIndex + 1).coerceIn(0, activeQueue.size)
        val mutable = activeQueue.toMutableList()
        mutable.add(insertAt, song)
        activeQueue = mutable
        if (originalQueue.none { it.id == song.id }) {
            originalQueue = originalQueue + song
        }
        return insertAt
    }

    fun appendToQueue(song: SongEntity): Int {
        if (activeQueue.isEmpty()) {
            return addPlayNext(song)
        }
        activeQueue = activeQueue + song
        if (originalQueue.none { it.id == song.id }) {
            originalQueue = originalQueue + song
        }
        return activeQueue.lastIndex
    }

    fun removeAt(index: Int): Boolean {
        if (index !in activeQueue.indices) return false
        val removed = activeQueue[index]
        activeQueue = activeQueue.toMutableList().apply { removeAt(index) }
        originalQueue = originalQueue.filterNot { it.id == removed.id && activeQueue.none { a -> a.id == removed.id } }
        when {
            activeQueue.isEmpty() -> currentIndex = -1
            index < currentIndex -> currentIndex--
            index == currentIndex -> currentIndex = currentIndex.coerceAtMost(activeQueue.lastIndex)
        }
        return true
    }

    fun moveItem(fromIndex: Int, toIndex: Int): Boolean {
        if (fromIndex !in activeQueue.indices || toIndex !in activeQueue.indices || fromIndex == toIndex) {
            return false
        }
        val mutable = activeQueue.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        activeQueue = mutable
        currentIndex = when {
            currentIndex == fromIndex -> toIndex
            fromIndex < currentIndex && toIndex >= currentIndex -> currentIndex - 1
            fromIndex > currentIndex && toIndex <= currentIndex -> currentIndex + 1
            else -> currentIndex
        }
        return true
    }

    fun clear() {
        originalQueue = emptyList()
        activeQueue = emptyList()
        currentIndex = -1
    }

    /**
     * Play count rule: count a play only after 30 seconds or 50% of the track (whichever is shorter).
     */
    companion object {
        fun playCountThresholdMs(durationMs: Long): Long {
            if (durationMs <= 0L) return 30_000L
            return minOf(30_000L, durationMs / 2L).coerceAtLeast(1_000L)
        }
    }
}
