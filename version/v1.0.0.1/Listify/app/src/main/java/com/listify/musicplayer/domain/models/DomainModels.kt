package com.listify.musicplayer.domain.models

enum class SortOption(val label: String) {
    TITLE_ASC("Title (A–Z)"),
    TITLE_DESC("Title (Z–A)"),
    ARTIST("Artist"),
    ALBUM("Album"),
    RECENTLY_ADDED("Recently Added"),
    RECENTLY_PLAYED("Recently Played"),
    DURATION_DESC("Duration (Longest)"),
    DURATION_ASC("Duration (Shortest)"),
    MOST_PLAYED("Most Played")
}

enum class RepeatModeOption(val label: String) {
    OFF("Off"),
    ALL("All"),
    ONE("One");

    fun next(): RepeatModeOption = when (this) {
        OFF -> ALL
        ALL -> ONE
        ONE -> OFF
    }
}

enum class AppThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}

enum class AccentColorOption(val key: String, val label: String, val hex: Long) {
    JADE("jade", "Jade Mint", 0xFF1ED798),
    ELECTRIC_BLUE("blue", "Azure", 0xFF3DA5FF),
    VIOLET("violet", "Iris", 0xFF9C7AFF),
    CORAL("coral", "Coral", 0xFFFF6B6B),
    AMBER("amber", "Warm Amber", 0xFFFFB443);

    companion object {
        fun fromKey(key: String): AccentColorOption =
            entries.firstOrNull { it.key == key } ?: JADE
    }
}

enum class PlaybackContextType {
    ALL_MUSIC,
    PLAYLIST,
    ALBUM,
    ARTIST,
    FAVOURITES,
    RECENTLY_PLAYED,
    RECENTLY_ADDED,
    MOST_PLAYED,
    FOLDER,
    ROTATION,
    SEARCH,
    SMART_PLAYLIST,
    CUSTOM_QUEUE
}

enum class ScanSourceType {
    MEDIA_STORE_MUSIC,
    MEDIA_STORE_DOWNLOAD,
    SAF_TREE,
    APP_FOLDER
}

enum class LyricsSourceType {
    EMBEDDED,
    LRC_FILE,
    TXT_FILE,
    MANUAL
}

enum class SmartPlaylistType(val title: String, val subtitle: String) {
    MOST_PLAYED("Most Played", "Your heaviest rotation tracks"),
    NEVER_PLAYED("Never Played", "Gems waiting to be heard"),
    ADDED_THIS_MONTH("Added This Month", "Fresh additions to your library")
}

data class PlaybackContext(
    val type: PlaybackContextType = PlaybackContextType.ALL_MUSIC,
    val id: String = "all",
    val name: String = "All Music"
)

data class ScanProgress(
    val isScanning: Boolean = false,
    val stage: String = "",
    val currentFile: String = "",
    val scannedCount: Int = 0,
    val addedCount: Int = 0,
    val updatedCount: Int = 0,
    val skippedCount: Int = 0,
    val excludedCount: Int = 0,
    val duplicateCount: Int = 0,
    val relinkedCount: Int = 0,
    val missingCount: Int = 0,
    val permissionWarnings: List<String> = emptyList(),
    val lastError: String? = null
)

data class LyricLine(
    val timestampMs: Long?,
    val text: String
)

data class FolderSummary(
    val path: String,
    val name: String,
    val songCount: Int,
    val totalSizeBytes: Long
)

data class SearchResults(
    val query: String = "",
    val songs: List<com.listify.musicplayer.data.entities.SongEntity> = emptyList(),
    val artists: List<com.listify.musicplayer.data.entities.ArtistEntity> = emptyList(),
    val albums: List<com.listify.musicplayer.data.entities.AlbumEntity> = emptyList(),
    val playlists: List<com.listify.musicplayer.data.entities.PlaylistWithCount> = emptyList(),
    val folders: List<FolderSummary> = emptyList()
) {
    val isEmpty: Boolean
        get() = songs.isEmpty() && artists.isEmpty() && albums.isEmpty() && playlists.isEmpty() && folders.isEmpty()
}

data class DuplicateGroup(
    val contentHash: String,
    val songs: List<com.listify.musicplayer.data.entities.SongEntity>,
    val wastedBytes: Long
)

data class ListeningStats(
    val totalListeningMs: Long = 0L,
    val totalPlays: Int = 0,
    val totalSongs: Int = 0,
    val playedSongsCount: Int = 0,
    val topSongs: List<com.listify.musicplayer.data.entities.SongEntity> = emptyList(),
    val topArtists: List<ArtistStat> = emptyList()
)

data class ArtistStat(
    val name: String,
    val playCount: Int,
    val listenMs: Long
)

data class ExportResult(
    val playlistName: String,
    val destinationPath: String,
    val exportedCount: Int,
    val failedCount: Int,
    val skippedMissingCount: Int,
    val errorMessage: String? = null
)

data class BackupResult(
    val success: Boolean,
    val locationDescription: String,
    val playlistCount: Int = 0,
    val favouriteCount: Int = 0,
    val restoredSongsMatched: Int = 0,
    val message: String
)
