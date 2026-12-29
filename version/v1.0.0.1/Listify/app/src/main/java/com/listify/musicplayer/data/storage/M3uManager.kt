package com.listify.musicplayer.data.storage

import com.listify.musicplayer.data.entities.SongEntity

/**
 * M3U / M3U8 playlist serializer and parser (Phase 2 offline playlist portability).
 * Pure Kotlin for easy unit testing.
 */
object M3uManager {

    fun exportToM3u(playlistName: String, songs: List<SongEntity>): String {
        val sb = StringBuilder()
        sb.appendLine("#EXTM3U")
        sb.appendLine("#PLAYLIST:$playlistName")
        for (song in songs) {
            val seconds = (song.durationMs / 1000L).coerceAtLeast(0L)
            sb.appendLine("#EXTINF:$seconds,${song.artist} - ${song.title}")
            sb.appendLine(song.filePath.ifBlank { song.displayName })
        }
        return sb.toString()
    }

    fun parseEntries(m3uContent: String): List<String> {
        return m3uContent.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
    }
}
