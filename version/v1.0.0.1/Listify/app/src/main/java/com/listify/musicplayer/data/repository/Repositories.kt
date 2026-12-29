package com.listify.musicplayer.data.repository

import android.content.Context
import android.net.Uri
import com.listify.musicplayer.data.database.ListifyDatabase
import com.listify.musicplayer.data.entities.FavouriteEntity
import com.listify.musicplayer.data.entities.LyricsEntity
import com.listify.musicplayer.data.entities.PlaylistEntity
import com.listify.musicplayer.data.entities.SongEntity
import com.listify.musicplayer.data.storage.BackupManager
import com.listify.musicplayer.data.storage.LyricsParser
import com.listify.musicplayer.domain.models.FolderSummary
import com.listify.musicplayer.domain.models.LyricLine
import com.listify.musicplayer.domain.models.LyricsSourceType
import com.listify.musicplayer.domain.models.SearchResults
import com.listify.musicplayer.domain.models.SortOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed class PlaylistActionResult {
    data class Success(val id: Long = 0L, val message: String = "") : PlaylistActionResult()
    data class Error(val message: String) : PlaylistActionResult()
}

/**
 * Pointer-based playlist repository.
 * NEVER duplicates audio files on disk — all playlist operations are pure Room database transactions.
 */
class PlaylistRepository(
    private val database: ListifyDatabase,
    private val backupManager: BackupManager
) {
    private val playlistDao = database.playlistDao()

    fun observePlaylists() = playlistDao.observePlaylistsWithCount()
    fun observePlaylist(id: Long) = playlistDao.observePlaylistById(id)
    fun observeSongsInPlaylist(id: Long) = playlistDao.observeSongsInPlaylist(id)

    suspend fun getPlaylistsContainingSong(songId: Long) =
        withContext(Dispatchers.IO) { playlistDao.getPlaylistsContainingSong(songId) }

    suspend fun getSongsInPlaylist(playlistId: Long) =
        withContext(Dispatchers.IO) { playlistDao.getSongsInPlaylist(playlistId) }

    suspend fun createPlaylist(rawName: String, description: String = ""): PlaylistActionResult =
        withContext(Dispatchers.IO) {
            val name = rawName.trim()
            if (name.isBlank()) return@withContext PlaylistActionResult.Error("Please enter a playlist name.")
            if (name.length > 60) return@withContext PlaylistActionResult.Error("Playlist name must be 60 characters or fewer.")
            if (playlistDao.findByNameIgnoreCase(name) != null) {
                return@withContext PlaylistActionResult.Error("A playlist named \"$name\" already exists.")
            }
            val id = playlistDao.insertPlaylist(
                PlaylistEntity(name = name, description = description.trim())
            )
            triggerAutoBackup()
            PlaylistActionResult.Success(id, "Created playlist \"$name\".")
        }

    suspend fun renamePlaylist(playlistId: Long, rawNewName: String): PlaylistActionResult =
        withContext(Dispatchers.IO) {
            val newName = rawNewName.trim()
            if (newName.isBlank()) return@withContext PlaylistActionResult.Error("Playlist name cannot be empty.")
            val conflict = playlistDao.findByNameIgnoreCase(newName)
            if (conflict != null && conflict.id != playlistId) {
                return@withContext PlaylistActionResult.Error("A playlist named \"$newName\" already exists.")
            }
            playlistDao.renamePlaylist(playlistId, newName)
            triggerAutoBackup()
            PlaylistActionResult.Success(playlistId, "Renamed to \"$newName\".")
        }

    suspend fun deletePlaylist(playlistId: Long): PlaylistActionResult =
        withContext(Dispatchers.IO) {
            // Database-only delete: NEVER touches any audio file on disk!
            playlistDao.deletePlaylist(playlistId)
            triggerAutoBackup()
            PlaylistActionResult.Success(playlistId, "Playlist deleted. Original music files are untouched.")
        }

    suspend fun addSongToPlaylist(playlistId: Long, songId: Long): PlaylistActionResult =
        addSongsToPlaylist(playlistId, listOf(songId))

    suspend fun addSongsToPlaylist(playlistId: Long, songIds: List<Long>): PlaylistActionResult =
        withContext(Dispatchers.IO) {
            if (songIds.isEmpty()) return@withContext PlaylistActionResult.Error("No songs selected.")
            val added = playlistDao.addSongsToPlaylist(playlistId, songIds)
            triggerAutoBackup()
            val msg = when (added) {
                0 -> "Selected song(s) are already in this playlist."
                1 -> "Added 1 song to playlist."
                else -> "Added $added songs to playlist."
            }
            PlaylistActionResult.Success(playlistId, msg)
        }

    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long) =
        withContext(Dispatchers.IO) {
            // Removes pointer only — file and other playlists remain intact!
            playlistDao.removeSongFromPlaylist(playlistId, songId)
            playlistDao.touchPlaylist(playlistId)
            triggerAutoBackup()
        }

    suspend fun reorderSongs(playlistId: Long, orderedSongIds: List<Long>) =
        withContext(Dispatchers.IO) {
            playlistDao.reorderPlaylistSongs(playlistId, orderedSongIds)
            triggerAutoBackup()
        }

    suspend fun toggleFavourite(songId: Long): Boolean = withContext(Dispatchers.IO) {
        val favDao = database.favouriteDao()
        val isFav = favDao.isFavourite(songId)
        if (isFav) {
            favDao.removeFavourite(songId)
        } else {
            favDao.addFavourite(FavouriteEntity(songId = songId))
        }
        triggerAutoBackup()
        !isFav
    }

    private suspend fun triggerAutoBackup() {
        val settings = database.settingsDao().getSettings()
        if (settings?.autoBackupEnabled != false) {
            runCatching { backupManager.createBackup() }
        }
    }
}

class SearchRepository(private val database: ListifyDatabase) {

    suspend fun search(rawQuery: String): SearchResults = withContext(Dispatchers.IO) {
        val q = rawQuery.trim()
        if (q.isBlank()) return@withContext SearchResults()
        val songs = database.songDao().searchSongs(q)
        val artists = database.artistDao().searchArtists(q)
        val albums = database.albumDao().searchAlbums(q)
        val playlists = database.playlistDao().searchPlaylists(q)
        val allSongs = database.songDao().getAllSongs()
        val folders = allSongs
            .groupBy { it.folderPath }
            .filter { (path, _) -> path.contains(q, ignoreCase = true) }
            .map { (path, list) ->
                FolderSummary(
                    path = path,
                    name = path.substringAfterLast('/').ifBlank { path },
                    songCount = list.size,
                    totalSizeBytes = list.sumOf { it.sizeBytes }
                )
            }
            .sortedBy { it.name.lowercase() }

        SearchResults(
            query = q,
            songs = songs,
            artists = artists,
            albums = albums,
            playlists = playlists,
            folders = folders
        )
    }

    companion object {
        fun sortSongs(songs: List<SongEntity>, sort: SortOption): List<SongEntity> {
            return when (sort) {
                SortOption.TITLE_ASC -> songs.sortedBy { it.title.lowercase() }
                SortOption.TITLE_DESC -> songs.sortedByDescending { it.title.lowercase() }
                SortOption.ARTIST -> songs.sortedWith(compareBy({ it.artist.lowercase() }, { it.title.lowercase() }))
                SortOption.ALBUM -> songs.sortedWith(compareBy({ it.album.lowercase() }, { it.trackNumber }, { it.title.lowercase() }))
                SortOption.RECENTLY_ADDED -> songs.sortedByDescending { it.dateAdded }
                SortOption.RECENTLY_PLAYED -> songs.sortedByDescending { it.lastPlayedAt }
                SortOption.DURATION_DESC -> songs.sortedByDescending { it.durationMs }
                SortOption.DURATION_ASC -> songs.sortedBy { it.durationMs }
                SortOption.MOST_PLAYED -> songs.sortedWith(compareByDescending<SongEntity> { it.playCount }.thenByDescending { it.lastPlayedAt })
            }
        }
    }
}

class LyricsRepository(
    private val context: Context,
    private val database: ListifyDatabase
) {
    suspend fun getLyrics(songId: Long): Pair<List<LyricLine>, Boolean>? = withContext(Dispatchers.IO) {
        val stored = database.lyricsDao().getLyrics(songId) ?: return@withContext null
        LyricsParser.parse(stored.content)
    }

    suspend fun importLyricsFromUri(songId: Long, uri: Uri): Pair<List<LyricLine>, Boolean>? =
        withContext(Dispatchers.IO) {
            try {
                val raw = context.contentResolver.openInputStream(uri)?.use {
                    it.bufferedReader(Charsets.UTF_8).readText()
                } ?: return@withContext null
                if (raw.isBlank()) return@withContext null
                val parsed = LyricsParser.parse(raw)
                val sourceType = if (parsed.second) LyricsSourceType.LRC_FILE else LyricsSourceType.TXT_FILE
                database.lyricsDao().saveLyrics(
                    LyricsEntity(
                        songId = songId,
                        sourceType = sourceType.name,
                        content = raw,
                        isSynced = parsed.second,
                        sourceUri = uri.toString()
                    )
                )
                parsed
            } catch (_: Exception) {
                null
            }
        }

    suspend fun clearLyrics(songId: Long) = withContext(Dispatchers.IO) {
        database.lyricsDao().deleteLyrics(songId)
    }
}
