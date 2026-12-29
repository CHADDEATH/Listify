package com.listify.musicplayer

import com.listify.musicplayer.data.entities.SongEntity
import com.listify.musicplayer.data.repository.SearchRepository
import com.listify.musicplayer.data.scanner.FileHasher
import com.listify.musicplayer.data.storage.LyricsParser
import com.listify.musicplayer.data.storage.M3uManager
import com.listify.musicplayer.domain.models.SortOption
import com.listify.musicplayer.util.FormatUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsAndStorageTest {

    @Test
    fun parsesSyncedLrcAndFindsActiveLine() {
        val raw = """
            [00:05.00]First line
            [00:12.50]Second line
            [01:02.00]Third line
        """.trimIndent()

        val (lines, isSynced) = LyricsParser.parse(raw)
        assertTrue(isSynced)
        assertEquals(3, lines.size)
        assertEquals(5_000L, lines[0].timestampMs)
        assertEquals(12_500L, lines[1].timestampMs)
        assertEquals(62_000L, lines[2].timestampMs)

        assertEquals(-1, LyricsParser.findActiveLineIndex(lines, 1_000L))
        assertEquals(0, LyricsParser.findActiveLineIndex(lines, 6_000L))
        assertEquals(1, LyricsParser.findActiveLineIndex(lines, 20_000L))
        assertEquals(2, LyricsParser.findActiveLineIndex(lines, 65_000L))
    }

    @Test
    fun fallsBackToPlainTextLyrics() {
        val raw = "Verse one\nChorus line\nOutro"
        val (lines, isSynced) = LyricsParser.parse(raw)
        assertFalse(isSynced)
        assertEquals(3, lines.size)
        assertEquals("Chorus line", lines[1].text)
    }

    @Test
    fun m3uRoundTripExportsAndParsesPaths() {
        val songs = listOf(
            SongEntity(id = 1, originalUri = "u1", filePath = "/Music/A.mp3", displayName = "A.mp3", title = "Alpha", artist = "X", durationMs = 120_000L),
            SongEntity(id = 2, originalUri = "u2", filePath = "/Music/B.flac", displayName = "B.flac", title = "Beta", artist = "Y", durationMs = 240_000L)
        )
        val m3u = M3uManager.exportToM3u("Roadtrip", songs)
        assertTrue(m3u.startsWith("#EXTM3U"))
        assertTrue(m3u.contains("#PLAYLIST:Roadtrip"))
        assertEquals(listOf("/Music/A.mp3", "/Music/B.flac"), M3uManager.parseEntries(m3u))
    }

    @Test
    fun fileHasherIsDeterministicAndDetectsChanges() {
        val dataA = ByteArray(200_000) { (it % 127).toByte() }
        val dataACopy = dataA.copyOf()
        val dataB = dataA.copyOf().also { it[0] = 99 }

        val h1 = FileHasher.computeHashFromBytes(dataA)
        val h2 = FileHasher.computeHashFromBytes(dataACopy)
        val h3 = FileHasher.computeHashFromBytes(dataB)

        assertEquals(h1, h2)
        assertNotEquals(h1, h3)
    }

    @Test
    fun sortSongsCoversKeyOptions() {
        val s1 = SongEntity(id = 1, originalUri = "1", displayName = "a", title = "Zebra", artist = "Bob", durationMs = 300_000L, playCount = 2)
        val s2 = SongEntity(id = 2, originalUri = "2", displayName = "b", title = "Apple", artist = "Amy", durationMs = 120_000L, playCount = 9)
        val list = listOf(s1, s2)

        assertEquals(listOf(2L, 1L), SearchRepository.sortSongs(list, SortOption.TITLE_ASC).map { it.id })
        assertEquals(listOf(1L, 2L), SearchRepository.sortSongs(list, SortOption.TITLE_DESC).map { it.id })
        assertEquals(listOf(2L, 1L), SearchRepository.sortSongs(list, SortOption.ARTIST).map { it.id })
        assertEquals(listOf(1L, 2L), SearchRepository.sortSongs(list, SortOption.DURATION_DESC).map { it.id })
        assertEquals(listOf(2L, 1L), SearchRepository.sortSongs(list, SortOption.MOST_PLAYED).map { it.id })
    }

    @Test
    fun formatUtilsFormatsDurationsAndSizes() {
        assertEquals("3:05", FormatUtils.formatDuration(185_000L))
        assertEquals("1:02:03", FormatUtils.formatDuration(3_723_000L))
        assertEquals("1.5 MB", FormatUtils.formatFileSize((1.5 * 1024 * 1024).toLong()))
        assertEquals("Good morning", FormatUtils.greetingForCurrentHour(8))
        assertEquals("Good afternoon", FormatUtils.greetingForCurrentHour(14))
        assertEquals("Good evening", FormatUtils.greetingForCurrentHour(19))
        assertEquals("Late night listening", FormatUtils.greetingForCurrentHour(23))
    }
}
