package com.listify.musicplayer.data.entities

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "songs",
    indices = [
        Index(value = ["original_uri"], unique = true),
        Index(value = ["artist"]),
        Index(value = ["album"]),
        Index(value = ["content_hash"]),
        Index(value = ["folder_path"]),
        Index(value = ["date_added"]),
        Index(value = ["last_played_at"])
    ]
)
data class SongEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,

    @ColumnInfo(name = "original_uri")
    val originalUri: String,

    @ColumnInfo(name = "file_path")
    val filePath: String = "",

    @ColumnInfo(name = "display_name")
    val displayName: String,

    @ColumnInfo(name = "title")
    val title: String,

    @ColumnInfo(name = "artist")
    val artist: String = "Unknown Artist",

    @ColumnInfo(name = "artist_id")
    val artistId: Long = 0L,

    @ColumnInfo(name = "album")
    val album: String = "Unknown Album",

    @ColumnInfo(name = "album_id")
    val albumId: Long = 0L,

    @ColumnInfo(name = "duration_ms")
    val durationMs: Long = 0L,

    @ColumnInfo(name = "size_bytes")
    val sizeBytes: Long = 0L,

    @ColumnInfo(name = "mime_type")
    val mimeType: String = "audio/*",

    @ColumnInfo(name = "format")
    val format: String = "",

    @ColumnInfo(name = "artwork_uri")
    val artworkUri: String? = null,

    @ColumnInfo(name = "folder_path")
    val folderPath: String = "",

    @ColumnInfo(name = "date_added")
    val dateAdded: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "date_modified")
    val dateModified: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "content_hash")
    val contentHash: String = "",

    @ColumnInfo(name = "is_available")
    val isAvailable: Boolean = true,

    @ColumnInfo(name = "play_count")
    val playCount: Int = 0,

    @ColumnInfo(name = "last_played_at")
    val lastPlayedAt: Long = 0L,

    @ColumnInfo(name = "total_listen_ms")
    val totalListenMs: Long = 0L,

    @ColumnInfo(name = "is_manual_import")
    val isManualImport: Boolean = false,

    @ColumnInfo(name = "track_number")
    val trackNumber: Int = 0,

    @ColumnInfo(name = "year")
    val year: Int = 0
)

@Entity(
    tableName = "artists",
    indices = [Index(value = ["name"], unique = true)]
)
data class ArtistEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,

    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "song_count")
    val songCount: Int = 0,

    @ColumnInfo(name = "album_count")
    val albumCount: Int = 0
)

@Entity(
    tableName = "albums",
    indices = [Index(value = ["name", "artist_name"], unique = true)]
)
data class AlbumEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,

    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "artist_name")
    val artistName: String,

    @ColumnInfo(name = "artwork_uri")
    val artworkUri: String? = null,

    @ColumnInfo(name = "song_count")
    val songCount: Int = 0,

    @ColumnInfo(name = "year")
    val year: Int = 0
)

@Entity(
    tableName = "playlists",
    indices = [Index(value = ["name"], unique = true)]
)
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,

    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "artwork_uri")
    val artworkUri: String? = null,

    @ColumnInfo(name = "description")
    val description: String = ""
)

/**
 * Pure pointer table linking playlists to songs.
 * NEVER stores a file path — only songId referencing songs.id with CASCADE delete.
 */
@Entity(
    tableName = "playlist_songs",
    primaryKeys = ["playlist_id", "song_id"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlist_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = SongEntity::class,
            parentColumns = ["id"],
            childColumns = ["song_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["playlist_id"]),
        Index(value = ["song_id"])
    ]
)
data class PlaylistSongEntity(
    @ColumnInfo(name = "playlist_id")
    val playlistId: Long,

    @ColumnInfo(name = "song_id")
    val songId: Long,

    @ColumnInfo(name = "position")
    val position: Int,

    @ColumnInfo(name = "date_added")
    val dateAdded: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "favourites",
    foreignKeys = [
        ForeignKey(
            entity = SongEntity::class,
            parentColumns = ["id"],
            childColumns = ["song_id"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class FavouriteEntity(
    @PrimaryKey
    @ColumnInfo(name = "song_id")
    val songId: Long,

    @ColumnInfo(name = "date_added")
    val dateAdded: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "listening_history",
    foreignKeys = [
        ForeignKey(
            entity = SongEntity::class,
            parentColumns = ["id"],
            childColumns = ["song_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["song_id"]),
        Index(value = ["played_at"])
    ]
)
data class ListeningHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,

    @ColumnInfo(name = "song_id")
    val songId: Long,

    @ColumnInfo(name = "played_at")
    val playedAt: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "listen_duration_ms")
    val listenDurationMs: Long = 0L,

    @ColumnInfo(name = "counted_as_play")
    val countedAsPlay: Boolean = false
)

@Entity(
    tableName = "scan_folders",
    indices = [Index(value = ["uri_string"], unique = true)]
)
data class ScanFolderEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,

    @ColumnInfo(name = "uri_string")
    val uriString: String,

    @ColumnInfo(name = "display_name")
    val displayName: String,

    @ColumnInfo(name = "relative_path")
    val relativePath: String = "",

    @ColumnInfo(name = "source_type")
    val sourceType: String,

    @ColumnInfo(name = "is_enabled")
    val isEnabled: Boolean = true,

    @ColumnInfo(name = "is_permission_revoked")
    val isPermissionRevoked: Boolean = false,

    @ColumnInfo(name = "last_scan_at")
    val lastScanAt: Long = 0L,

    @ColumnInfo(name = "song_count")
    val songCount: Int = 0
)

@Entity(
    tableName = "excluded_folders",
    indices = [Index(value = ["path_or_uri"], unique = true)]
)
data class ExcludedFolderEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,

    @ColumnInfo(name = "path_or_uri")
    val pathOrUri: String,

    @ColumnInfo(name = "display_name")
    val displayName: String,

    @ColumnInfo(name = "is_system_default")
    val isSystemDefault: Boolean = false,

    @ColumnInfo(name = "added_at")
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "user_settings")
data class UserSettingsEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: Int = 1,

    @ColumnInfo(name = "theme_mode")
    val themeMode: String = "DARK",

    @ColumnInfo(name = "accent_color_key")
    val accentColorKey: String = "jade",

    @ColumnInfo(name = "use_artwork_colors")
    val useArtworkColors: Boolean = true,

    @ColumnInfo(name = "min_duration_seconds")
    val minDurationSeconds: Int = 30,

    @ColumnInfo(name = "scan_downloads_enabled")
    val scanDownloadsEnabled: Boolean = false,

    @ColumnInfo(name = "auto_scan_enabled")
    val autoScanEnabled: Boolean = true,

    @ColumnInfo(name = "duplicate_detection_enabled")
    val duplicateDetectionEnabled: Boolean = true,

    @ColumnInfo(name = "default_shuffle")
    val defaultShuffle: Boolean = false,

    @ColumnInfo(name = "default_repeat_mode")
    val defaultRepeatMode: String = "OFF",

    @ColumnInfo(name = "playback_speed")
    val playbackSpeed: Float = 1.0f,

    @ColumnInfo(name = "resume_last_session")
    val resumeLastSession: Boolean = true,

    @ColumnInfo(name = "pause_on_headset_disconnect")
    val pauseOnHeadsetDisconnect: Boolean = true,

    @ColumnInfo(name = "pause_on_focus_loss")
    val pauseOnFocusLoss: Boolean = true,

    @ColumnInfo(name = "last_song_id")
    val lastSongId: Long? = null,

    @ColumnInfo(name = "last_position_ms")
    val lastPositionMs: Long = 0L,

    @ColumnInfo(name = "last_context_type")
    val lastContextType: String = "ALL_MUSIC",

    @ColumnInfo(name = "last_context_id")
    val lastContextId: String = "all",

    @ColumnInfo(name = "last_context_name")
    val lastContextName: String = "All Music",

    @ColumnInfo(name = "backup_folder_uri")
    val backupFolderUri: String? = null,

    @ColumnInfo(name = "auto_backup_enabled")
    val autoBackupEnabled: Boolean = true,

    @ColumnInfo(name = "last_backup_at")
    val lastBackupAt: Long = 0L,

    @ColumnInfo(name = "last_scan_at")
    val lastScanAt: Long = 0L
)

@Entity(
    tableName = "playback_queue",
    foreignKeys = [
        ForeignKey(
            entity = SongEntity::class,
            parentColumns = ["id"],
            childColumns = ["song_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["song_id"])]
)
data class PlaybackQueueEntity(
    @PrimaryKey
    @ColumnInfo(name = "position")
    val position: Int,

    @ColumnInfo(name = "song_id")
    val songId: Long,

    @ColumnInfo(name = "original_index")
    val originalIndex: Int,

    @ColumnInfo(name = "context_type")
    val contextType: String = "ALL_MUSIC",

    @ColumnInfo(name = "context_id")
    val contextId: String = "all",

    @ColumnInfo(name = "context_name")
    val contextName: String = "All Music"
)

@Entity(
    tableName = "lyrics",
    foreignKeys = [
        ForeignKey(
            entity = SongEntity::class,
            parentColumns = ["id"],
            childColumns = ["song_id"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class LyricsEntity(
    @PrimaryKey
    @ColumnInfo(name = "song_id")
    val songId: Long,

    @ColumnInfo(name = "source_type")
    val sourceType: String,

    @ColumnInfo(name = "content")
    val content: String,

    @ColumnInfo(name = "is_synced")
    val isSynced: Boolean = false,

    @ColumnInfo(name = "source_uri")
    val sourceUri: String? = null,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "skipped_files")
data class SkippedFileEntity(
    @PrimaryKey
    @ColumnInfo(name = "uri_string")
    val uriString: String,

    @ColumnInfo(name = "display_name")
    val displayName: String,

    @ColumnInfo(name = "folder_path")
    val folderPath: String,

    @ColumnInfo(name = "duration_ms")
    val durationMs: Long,

    @ColumnInfo(name = "size_bytes")
    val sizeBytes: Long,

    @ColumnInfo(name = "reason")
    val reason: String,

    @ColumnInfo(name = "detected_at")
    val detectedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey
    @ColumnInfo(name = "query")
    val query: String,

    @ColumnInfo(name = "searched_at")
    val searchedAt: Long = System.currentTimeMillis()
)

data class PlaylistWithCount(
    @Embedded val playlist: PlaylistEntity,
    @ColumnInfo(name = "song_count") val songCount: Int,
    @ColumnInfo(name = "total_duration_ms") val totalDurationMs: Long = 0L,
    @ColumnInfo(name = "cover_artwork_uri") val coverArtworkUri: String? = null
)

data class PlaylistSongItem(
    @Embedded val song: SongEntity,
    @ColumnInfo(name = "playlist_position") val playlistPosition: Int,
    @ColumnInfo(name = "added_to_playlist_at") val addedToPlaylistAt: Long
)
