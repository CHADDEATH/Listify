package com.listify.musicplayer.data.storage

import com.listify.musicplayer.domain.models.LyricLine

/**
 * Offline parser for synchronized .lrc lyrics and plain text lyrics.
 * Pure Kotlin so it is directly unit-testable.
 */
object LyricsParser {
    private val TIMESTAMP_REGEX = Regex("\\[(\\d{1,2}):(\\d{2})(?:[.:](\\d{1,3}))?]")

    fun parse(rawContent: String): Pair<List<LyricLine>, Boolean> {
        val lines = rawContent.lines()
        val timed = mutableListOf<LyricLine>()

        for (line in lines) {
            val matches = TIMESTAMP_REGEX.findAll(line).toList()
            if (matches.isEmpty()) continue
            val text = line.replace(TIMESTAMP_REGEX, "").trim()
            for (match in matches) {
                val min = match.groupValues[1].toLongOrNull() ?: 0L
                val sec = match.groupValues[2].toLongOrNull() ?: 0L
                val fracRaw = match.groupValues[3]
                val ms = when (fracRaw.length) {
                    0 -> 0L
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    else -> fracRaw.take(3).toLongOrNull() ?: 0L
                }
                val totalMs = min * 60_000L + sec * 1000L + ms
                timed.add(LyricLine(timestampMs = totalMs, text = text.ifBlank { "♪" }))
            }
        }

        return if (timed.isNotEmpty()) {
            timed.sortedBy { it.timestampMs ?: 0L } to true
        } else {
            val plain = lines.map { LyricLine(timestampMs = null, text = it.trimEnd()) }
            plain to false
        }
    }

    fun findActiveLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var active = -1
        for ((index, line) in lines.withIndex()) {
            val ts = line.timestampMs ?: return -1
            if (ts <= positionMs) active = index else break
        }
        return active
    }
}
