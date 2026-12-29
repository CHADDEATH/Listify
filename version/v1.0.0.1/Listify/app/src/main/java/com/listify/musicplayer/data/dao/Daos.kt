package com.listify.musicplayer.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.listify.musicplayer.data.entities.AlbumEntity
import com.listify.musicplayer.data.entities.ArtistEntity
import com.listify.musicplayer.data.entities.ExcludedFolderEntity
import com.listify.musicplayer.data.entities.FavouriteEntity
import com.listify.musicplayer.data.entities.ListeningHistoryEntity
import com.listify.musicplayer.data.entities.LyricsEntity
import com.listify.musicplayer.data.entities.PlaybackQueueEntity
import com.listify.musicplayer.data.entities.PlaylistEntity
import com.listify.musicplayer.data.entities.PlaylistSongEntity
import com.listify.musicplayer.data.entities.PlaylistSongItem
import com.listify.musicplayer.data.entities.PlaylistWithCount
import com.listify.musicplayer.data.entities.ScanFolderEntity
import com.listify.musicplayer.data.entities.SearchHistoryEntity
import com.listify.musicplayer.data.entities.SkippedFileEntity
import com.listify.musicplayer.data.entities.SongEntity
import com.listify.musicplayer.data.entities.UserSettingsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SongDao {
    @Query("SELECT * FROM songs ORDER BY title COLLATE NOCASE ASC")
    fun observeAllSongs(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs ORDER BY title COLLATE NOCASE ASC")
    suspend fun getAllSongs(): List<SongEntity>

    @Query("SELECT * FROM songs WHERE is_available = 1 ORDER BY date_added DESC LIMIT :limit")
    fun observeRecentlyAdded(limit: Int = 20): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE last_played_at > 0 AND is_available = 1 ORDER BY last_played_at DESC LIMIT :limit")
    fun observeRecentlyPlayed(limit: Int = 20): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE play_count > 0 AND is_available = 1 ORDER BY play_count DESC, last_played_at DESC LIMIT :limit")
    fun observeMostPlayed(limit: Int = 30): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE play_count = 0 AND is_available = 1 ORDER BY date_added DESC")
    fun observeNeverPlayed(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE date_added >= :sinceMs AND is_available = 1 ORDER BY date_added DESC")
    fun observeAddedSince(sinceMs: Long): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE is_available = 1 ORDER BY (play_count * 3 + CASE WHEN last_played_at > :recentCutoff THEN 10 ELSE 0 END) DESC, last_played_at DESC, date_added DESC LIMIT :limit")
    fun observeCurrentRotation(recentCutoff: Long, limit: Int = 4): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE id = :id LIMIT 1")
    suspend fun getSongById(id: Long): SongEntity?

    @Query("SELECT * FROM songs WHERE id = :id LIMIT 1")
    fun observeSongById(id: Long): Flow<SongEntity?>

    @Query("SELECT * FROM songs WHERE original_uri = :uri LIMIT 1")
    suspend fun getSongByUri(uri: String): SongEntity?

    @Query("SELECT * FROM songs WHERE content_hash = :hash AND content_hash != '' AND is_available = 1")
    suspend fun getSongsByHash(hash: String): List<SongEntity>

    @Query("SELECT * FROM songs WHERE is_available = 0")
    suspend fun getMissingSongs(): List<SongEntity>

    @Query("SELECT * FROM songs WHERE is_available = 0")
    fun observeMissingSongs(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE artist = :artist ORDER BY album COLLATE NOCASE ASC, track_number ASC, title COLLATE NOCASE ASC")
    fun observeSongsByArtist(artist: String): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE album = :album ORDER BY track_number ASC, title COLLATE NOCASE ASC")
    fun observeSongsByAlbum(album: String): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE folder_path = :folderPath ORDER BY title COLLATE NOCASE ASC")
    fun observeSongsByFolder(folderPath: String): Flow<List<SongEntity>>

    @Query("""
        SELECT * FROM songs 
        WHERE title LIKE '%' || :query || '%' COLLATE NOCASE
           OR artist LIKE '%' || :query || '%' COLLATE NOCASE
           OR album LIKE '%' || :query || '%' COLLATE NOCASE
           OR display_name LIKE '%' || :query || '%' COLLATE NOCASE
           OR folder_path LIKE '%' || :query || '%' COLLATE NOCASE
        ORDER BY title COLLATE NOCASE ASC
    """)
    suspend fun searchSongs(query: String): List<SongEntity>

    @Query("SELECT COALESCE(SUM(size_bytes), 0) FROM songs WHERE is_available = 1")
    fun observeTotalLibrarySize(): Flow<Long>

    @Query("SELECT COUNT(*) FROM songs")
    fun observeSongCount(): Flow<Int>

    @Query("SELECT COALESCE(SUM(total_listen_ms), 0) FROM songs")
    fun observeTotalListenMs(): Flow<Long>

    @Query("SELECT COALESCE(SUM(play_count), 0) FROM songs")
    fun observeTotalPlayCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSong(song: SongEntity): Long

    @Update
    suspend fun updateSong(song: SongEntity)

    @Query("UPDATE songs SET is_available = :available WHERE id = :id")
    suspend fun setAvailability(id: Long, available: Boolean)

    @Query("UPDATE songs SET original_uri = :newUri, file_path = :newPath, display_name = :displayName, folder_path = :folderPath, date_modified = :modified, is_available = 1 WHERE id = :id")
    suspend fun relinkSong(
        id: Long,
        newUri: String,
        newPath: String,
        displayName: String,
        folderPath: String,
        modified: Long
    )

    @Query("UPDATE songs SET title = :title, artist = :artist, album = :album, artwork_uri = :artworkUri WHERE id = :id")
    suspend fun updateTags(id: Long, title: String, artist: String, album: String, artworkUri: String?)

    @Query("UPDATE songs SET play_count = play_count + 1, last_played_at = :playedAt WHERE id = :id")
    suspend fun incrementPlayCount(id: Long, playedAt: Long)

    @Query("UPDATE songs SET total_listen_ms = total_listen_ms + :deltaMs, last_played_at = :playedAt WHERE id = :id")
    suspend fun addListenTime(id: Long, deltaMs: Long, playedAt: Long)

    @Query("DELETE FROM songs WHERE id = :id")
    suspend fun deleteSongById(id: Long)

    @Query("DELETE FROM songs WHERE id IN (:ids)")
    suspend fun deleteSongsByIds(ids: List<Long>)

    @Query("SELECT * FROM songs WHERE content_hash != '' AND is_available = 1 ORDER BY content_hash")
    suspend fun getAllHashedSongs(): List<SongEntity>
}

@Dao
interface ArtistDao {
    @Query("SELECT * FROM artists ORDER BY name COLLATE NOCASE ASC")
    fun observeAllArtists(): Flow<List<ArtistEntity>>

    @Query("SELECT * FROM artists WHERE name LIKE '%' || :query || '%' COLLATE NOCASE ORDER BY name COLLATE NOCASE ASC")
    suspend fun searchArtists(query: String): List<ArtistEntity>

    @Query("DELETE FROM artists")
    suspend fun clearAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(artists: List<ArtistEntity>)

    @Transaction
    suspend fun replaceAll(artists: List<ArtistEntity>) {
        clearAll()
        if (artists.isNotEmpty()) insertAll(artists)
    }
}

@Dao
interface AlbumDao {
    @Query("SELECT * FROM albums ORDER BY name COLLATE NOCASE ASC")
    fun observeAllAlbums(): Flow<List<AlbumEntity>>

    @Query("SELECT * FROM albums WHERE name LIKE '%' || :query || '%' COLLATE NOCASE OR artist_name LIKE '%' || :query || '%' COLLATE NOCASE ORDER BY name COLLATE NOCASE ASC")
    suspend fun searchAlbums(query: String): List<AlbumEntity>

    @Query("DELETE FROM albums")
    suspend fun clearAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(albums: List<AlbumEntity>)

    @Transaction
    suspend fun replaceAll(albums: List<AlbumEntity>) {
        clearAll()
        if (albums.isNotEmpty()) insertAll(albums)
    }
}

@Dao
interface PlaylistDao {
    @Query("""
        SELECT p.*,
               COUNT(ps.song_id) AS song_count,
               COALESCE(SUM(s.duration_ms), 0) AS total_duration_ms,
               COALESCE(p.artwork_uri, (
                   SELECT s2.artwork_uri FROM playlist_songs ps2
                   INNER JOIN songs s2 ON s2.id = ps2.song_id
                   WHERE ps2.playlist_id = p.id AND s2.artwork_uri IS NOT NULL AND s2.artwork_uri != ''
                   ORDER BY ps2.position ASC LIMIT 1
               )) AS cover_artwork_uri
        FROM playlists p
        LEFT JOIN playlist_songs ps ON ps.playlist_id = p.id
        LEFT JOIN songs s ON s.id = ps.song_id
        GROUP BY p.id
        ORDER BY p.updated_at DESC, p.name COLLATE NOCASE ASC
    """)
    fun observePlaylistsWithCount(): Flow<List<PlaylistWithCount>>

    @Query("""
        SELECT p.*,
               COUNT(ps.song_id) AS song_count,
               COALESCE(SUM(s.duration_ms), 0) AS total_duration_ms,
               COALESCE(p.artwork_uri, (
                   SELECT s2.artwork_uri FROM playlist_songs ps2
                   INNER JOIN songs s2 ON s2.id = ps2.song_id
                   WHERE ps2.playlist_id = p.id AND s2.artwork_uri IS NOT NULL AND s2.artwork_uri != ''
                   ORDER BY ps2.position ASC LIMIT 1
               )) AS cover_artwork_uri
        FROM playlists p
        LEFT JOIN playlist_songs ps ON ps.playlist_id = p.id
        LEFT JOIN songs s ON s.id = ps.song_id
        WHERE p.name LIKE '%' || :query || '%' COLLATE NOCASE
        GROUP BY p.id
        ORDER BY p.name COLLATE NOCASE ASC
    """)
    suspend fun searchPlaylists(query: String): List<PlaylistWithCount>

    @Query("SELECT * FROM playlists ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAllPlaylists(): List<PlaylistEntity>

    @Query("SELECT * FROM playlists WHERE id = :id LIMIT 1")
    fun observePlaylistById(id: Long): Flow<PlaylistEntity?>

    @Query("SELECT * FROM playlists WHERE id = :id LIMIT 1")
    suspend fun getPlaylistById(id: Long): PlaylistEntity?

    @Query("SELECT * FROM playlists WHERE LOWER(TRIM(name)) = LOWER(TRIM(:name)) LIMIT 1")
    suspend fun findByNameIgnoreCase(name: String): PlaylistEntity?

    @Query("""
        SELECT s.*, ps.position AS playlist_position, ps.date_added AS added_to_playlist_at
        FROM playlist_songs ps
        INNER JOIN songs s ON s.id = ps.song_id
        WHERE ps.playlist_id = :playlistId
        ORDER BY ps.position ASC
    """)
    fun observeSongsInPlaylist(playlistId: Long): Flow<List<PlaylistSongItem>>

    @Query("""
        SELECT s.*
        FROM playlist_songs ps
        INNER JOIN songs s ON s.id = ps.song_id
        WHERE ps.playlist_id = :playlistId
        ORDER BY ps.position ASC
    """)
    suspend fun getSongsInPlaylist(playlistId: Long): List<SongEntity>

    @Query("""
        SELECT p.* FROM playlists p
        INNER JOIN playlist_songs ps ON ps.playlist_id = p.id
        WHERE ps.song_id = :songId
        ORDER BY p.name COLLATE NOCASE ASC
    """)
    suspend fun getPlaylistsContainingSong(songId: Long): List<PlaylistEntity>

    @Query("SELECT COALESCE(MAX(position), -1) FROM playlist_songs WHERE playlist_id = :playlistId")
    suspend fun getMaxPosition(playlistId: Long): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Update
    suspend fun updatePlaylist(playlist: PlaylistEntity)

    @Query("UPDATE playlists SET name = :newName, updated_at = :updatedAt WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, newName: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE playlists SET updated_at = :updatedAt WHERE id = :playlistId")
    suspend fun touchPlaylist(playlistId: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlaylistSong(entry: PlaylistSongEntity): Long

    @Query("DELETE FROM playlist_songs WHERE playlist_id = :playlistId AND song_id = :songId")
    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long)

    @Query("DELETE FROM playlist_songs WHERE playlist_id = :playlistId")
    suspend fun clearPlaylistSongs(playlistId: Long)

    @Query("SELECT * FROM playlist_songs WHERE playlist_id = :playlistId ORDER BY position ASC")
    suspend fun getPlaylistSongEntries(playlistId: Long): List<PlaylistSongEntity>

    @Transaction
    suspend fun addSongsToPlaylist(playlistId: Long, songIds: List<Long>): Int {
        var nextPos = getMaxPosition(playlistId) + 1
        var added = 0
        for (songId in songIds) {
            val row = insertPlaylistSong(
                PlaylistSongEntity(
                    playlistId = playlistId,
                    songId = songId,
                    position = nextPos,
                    dateAdded = System.currentTimeMillis()
                )
            )
            if (row != -1L) {
                nextPos++
                added++
            }
        }
        if (added > 0) touchPlaylist(playlistId)
        return added
    }

    @Transaction
    suspend fun reorderPlaylistSongs(playlistId: Long, orderedSongIds: List<Long>) {
        clearPlaylistSongs(playlistId)
        orderedSongIds.forEachIndexed { index, songId ->
            insertPlaylistSong(
                PlaylistSongEntity(
                    playlistId = playlistId,
                    songId = songId,
                    position = index,
                    dateAdded = System.currentTimeMillis()
                )
            )
        }
        touchPlaylist(playlistId)
    }
}

@Dao
interface FavouriteDao {
    @Query("""
        SELECT s.* FROM favourites f
        INNER JOIN songs s ON s.id = f.song_id
        ORDER BY f.date_added DESC
    """)
    fun observeFavouriteSongs(): Flow<List<SongEntity>>

    @Query("SELECT song_id FROM favourites")
    fun observeFavouriteIds(): Flow<List<Long>>

    @Query("""
        SELECT s.* FROM favourites f
        INNER JOIN songs s ON s.id = f.song_id
        ORDER BY f.date_added DESC
    """)
    suspend fun getFavouriteSongs(): List<SongEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM favourites WHERE song_id = :songId)")
    suspend fun isFavourite(songId: Long): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addFavourite(entry: FavouriteEntity)

    @Query("DELETE FROM favourites WHERE song_id = :songId")
    suspend fun removeFavourite(songId: Long)
}

@Dao
interface HistoryDao {
    @Insert
    suspend fun insertHistory(entry: ListeningHistoryEntity)

    @Query("SELECT * FROM listening_history ORDER BY played_at DESC LIMIT :limit")
    fun observeRecentHistory(limit: Int = 100): Flow<List<ListeningHistoryEntity>>

    @Query("DELETE FROM listening_history")
    suspend fun clearHistory()
}

@Dao
interface FolderDao {
    @Query("SELECT * FROM scan_folders ORDER BY source_type ASC, display_name COLLATE NOCASE ASC")
    fun observeScanFolders(): Flow<List<ScanFolderEntity>>

    @Query("SELECT * FROM scan_folders")
    suspend fun getAllScanFolders(): List<ScanFolderEntity>

    @Query("SELECT * FROM scan_folders WHERE uri_string = :uri LIMIT 1")
    suspend fun getScanFolderByUri(uri: String): ScanFolderEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertScanFolder(folder: ScanFolderEntity): Long

    @Update
    suspend fun updateScanFolder(folder: ScanFolderEntity)

    @Query("UPDATE scan_folders SET is_enabled = :enabled WHERE id = :id")
    suspend fun setScanFolderEnabled(id: Long, enabled: Boolean)

    @Query("UPDATE scan_folders SET is_permission_revoked = :revoked WHERE id = :id")
    suspend fun setPermissionRevoked(id: Long, revoked: Boolean)

    @Query("UPDATE scan_folders SET last_scan_at = :timestamp, song_count = :count WHERE id = :id")
    suspend fun updateScanStats(id: Long, timestamp: Long, count: Int)

    @Query("DELETE FROM scan_folders WHERE id = :id")
    suspend fun deleteScanFolder(id: Long)

    // Excluded folders
    @Query("SELECT * FROM excluded_folders ORDER BY is_system_default DESC, display_name COLLATE NOCASE ASC")
    fun observeExcludedFolders(): Flow<List<ExcludedFolderEntity>>

    @Query("SELECT * FROM excluded_folders")
    suspend fun getAllExcludedFolders(): List<ExcludedFolderEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertExcludedFolder(folder: ExcludedFolderEntity): Long

    @Query("DELETE FROM excluded_folders WHERE id = :id AND is_system_default = 0")
    suspend fun deleteUserExcludedFolder(id: Long)
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM user_settings WHERE id = 1 LIMIT 1")
    fun observeSettings(): Flow<UserSettingsEntity?>

    @Query("SELECT * FROM user_settings WHERE id = 1 LIMIT 1")
    suspend fun getSettings(): UserSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSettings(settings: UserSettingsEntity)

    @Query("UPDATE user_settings SET last_song_id = :songId, last_position_ms = :positionMs, last_context_type = :ctxType, last_context_id = :ctxId, last_context_name = :ctxName WHERE id = 1")
    suspend fun updatePlaybackSession(
        songId: Long?,
        positionMs: Long,
        ctxType: String,
        ctxId: String,
        ctxName: String
    )

    @Query("UPDATE user_settings SET last_scan_at = :timestamp WHERE id = 1")
    suspend fun updateLastScanAt(timestamp: Long)

    @Query("UPDATE user_settings SET last_backup_at = :timestamp WHERE id = 1")
    suspend fun updateLastBackupAt(timestamp: Long)
}

@Dao
interface QueueDao {
    @Query("""
        SELECT s.* FROM playback_queue q
        INNER JOIN songs s ON s.id = q.song_id
        ORDER BY q.position ASC
    """)
    suspend fun getQueuedSongs(): List<SongEntity>

    @Query("SELECT * FROM playback_queue ORDER BY position ASC")
    suspend fun getQueueEntries(): List<PlaybackQueueEntity>

    @Query("DELETE FROM playback_queue")
    suspend fun clearQueue()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQueueEntries(entries: List<PlaybackQueueEntity>)

    @Transaction
    suspend fun replaceQueue(entries: List<PlaybackQueueEntity>) {
        clearQueue()
        if (entries.isNotEmpty()) insertQueueEntries(entries)
    }
}

@Dao
interface LyricsDao {
    @Query("SELECT * FROM lyrics WHERE song_id = :songId LIMIT 1")
    fun observeLyrics(songId: Long): Flow<LyricsEntity?>

    @Query("SELECT * FROM lyrics WHERE song_id = :songId LIMIT 1")
    suspend fun getLyrics(songId: Long): LyricsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveLyrics(lyrics: LyricsEntity)

    @Query("DELETE FROM lyrics WHERE song_id = :songId")
    suspend fun deleteLyrics(songId: Long)
}

@Dao
interface UtilityDao {
    @Query("SELECT * FROM skipped_files ORDER BY detected_at DESC")
    fun observeSkippedFiles(): Flow<List<SkippedFileEntity>>

    @Query("SELECT COUNT(*) FROM skipped_files")
    fun observeSkippedFilesCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSkippedFiles(files: List<SkippedFileEntity>)

    @Query("DELETE FROM skipped_files")
    suspend fun clearSkippedFiles()

    @Query("DELETE FROM skipped_files WHERE uri_string = :uri")
    suspend fun deleteSkippedFile(uri: String)

    @Query("SELECT * FROM search_history ORDER BY searched_at DESC LIMIT 15")
    fun observeSearchHistory(): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSearchQuery(entry: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE query = :query")
    suspend fun deleteSearchQuery(query: String)

    @Query("DELETE FROM search_history")
    suspend fun clearSearchHistory()
}
