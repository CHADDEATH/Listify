package com.listify.musicplayer

import com.listify.musicplayer.data.entities.SongEntity
import com.listify.musicplayer.player.QueueManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class QueueManagerTest {

    private fun fakeSong(id: Long, title: String = "Track $id", durationMs: Long = 180_000L) =
        SongEntity(
            id = id,
            originalUri = "content://test/$id",
            displayName = "$title.mp3",
            title = title,
            durationMs = durationMs
        )

    @Test
    fun scopedShuffleKeepsOnlyContextSongsAndAnchorFirst() {
        val qm = QueueManager()
        val songs = (1L..10L).map { fakeSong(it) }
        val (shuffled, idx) = qm.setQueue(songs, startIndex = 3, shuffle = true, random = Random(42))

        assertEquals(0, idx)
        assertEquals(4L, shuffled.first().id)
        assertEquals(songs.map { it.id }.toSet(), shuffled.map { it.id }.toSet())
        assertEquals(songs.size, shuffled.size)
    }

    @Test
    fun unshuffleRestoresOriginalOrderKeepingCurrentSong() {
        val qm = QueueManager()
        val songs = (1L..6L).map { fakeSong(it) }
        qm.setQueue(songs, startIndex = 2, shuffle = true, random = Random(7))
        assertEquals(3L, qm.getCurrentSong()?.id)

        val (restored, idx) = qm.toggleShuffle()
        assertEquals(songs.map { it.id }, restored.map { it.id })
        assertEquals(2, idx)
        assertEquals(3L, restored[idx].id)
    }

    @Test
    fun playNextAndAppendAndReorderAndRemoveWork() {
        val qm = QueueManager()
        val songs = (1L..3L).map { fakeSong(it) }
        qm.setQueue(songs, startIndex = 0, shuffle = false)

        qm.addPlayNext(fakeSong(99L))
        assertEquals(listOf(1L, 99L, 2L, 3L), qm.getQueue().map { it.id })

        qm.appendToQueue(fakeSong(100L))
        assertEquals(listOf(1L, 99L, 2L, 3L, 100L), qm.getQueue().map { it.id })

        assertTrue(qm.moveItem(4, 1))
        assertEquals(listOf(1L, 100L, 99L, 2L, 3L), qm.getQueue().map { it.id })

        assertTrue(qm.removeAt(2))
        assertEquals(listOf(1L, 100L, 2L, 3L), qm.getQueue().map { it.id })
    }

    @Test
    fun playCountThresholdUses30SecondsOr50Percent() {
        assertEquals(30_000L, QueueManager.playCountThresholdMs(200_000L))
        assertEquals(30_000L, QueueManager.playCountThresholdMs(60_000L))
        assertEquals(20_000L, QueueManager.playCountThresholdMs(40_000L))
        assertEquals(15_000L, QueueManager.playCountThresholdMs(30_000L))
    }
}
