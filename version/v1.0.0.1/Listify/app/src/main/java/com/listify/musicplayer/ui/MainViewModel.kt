package com.listify.musicplayer.ui

import android.app.Application
import android.content.Intent
import android.content.IntentSender
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.DocumentsContract
import androidx.compose.ui.graphics.Color
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.palette.graphics.Palette
import com.listify.musicplayer.ListifyApplication
import com.listify.musicplayer.data.entities.AlbumEntity
import com.listify.musicplayer.data.entities.ArtistEntity
import com.listify.musicplayer.data.entities.ExcludedFolderEntity
import com.listify.musicplayer.data.entities.PlaylistEntity
import com.listify.musicplayer.data.entities.PlaylistWithCount
import com.listify.musicplayer.data.entities.ScanFolderEntity
import com.listify.musicplayer.data.entities.SearchHistoryEntity
import com.listify.musicplayer.data.entities.SkippedFileEntity
import com.listify.musicplayer.data.entities.SongEntity
import com.listify.musicplayer.data.entities.UserSettingsEntity
import com.listify.musicplayer.data.repository.PlaylistActionResult
import com.listify.musicplayer.data.repository.SearchRepository
import com.listify.musicplayer.data.storage.FileOpOutcome
import com.listify.musicplayer.data.storage.M3uManager
import com.listify.musicplayer.domain.models.AccentColorOption
import com.listify.musicplayer.domain.models.AppThemeMode
import com.listify.musicplayer.domain.models.ArtistStat
import com.listify.musicplayer.domain.models.BackupResult
import com.listify.musicplayer.domain.models.DuplicateGroup
import com.listify.musicplayer.domain.models.ExportResult
import com.listify.musicplayer.domain.models.FolderSummary
import com.listify.musicplayer.domain.models.ListeningStats
import com.listify.musicplayer.domain.models.LyricLine
import com.listify.musicplayer.domain.models.PlaybackContext
import com.listify.musicplayer.domain.models.PlaybackContextType
import com.listify.musicplayer.domain.models.RepeatModeOption
import com.listify.musicplayer.domain.models.ScanProgress
import com.listify.musicplayer.domain.models.ScanSourceType
import com.listify.musicplayer.domain.models.SearchResults
import com.listify.musicplayer.domain.models.SmartPlaylistType
import com.listify.musicplayer.domain.models.SortOption
import com.listify.musicplayer.player.PlaybackUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
import java.util.concurrent.TimeUnit

data class PendingFileIntent(
    val intentSender: IntentSender,
    val song: SongEntity,
    val actionType: String, // "DELETE" or "RENAME"
    val renameTarget: String = ""
)

data class ExportProgressUi(
    val isExporting: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    val currentFile: String = ""
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as ListifyApplication).container
    private val db = container.database
    val playerManager = container.playerManager

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private val _pendingFileIntent = MutableStateFlow<PendingFileIntent?>(null)
    val pendingFileIntent: StateFlow<PendingFileIntent?> = _pendingFileIntent.asStateFlow()

    private val _dynamicArtworkColor = MutableStateFlow<Color?>(null)
    val dynamicArtworkColor: StateFlow<Color?> = _dynamicArtworkColor.asStateFlow()

    private val _exportProgress = MutableStateFlow(ExportProgressUi())
    val exportProgress: StateFlow<ExportProgressUi> = _exportProgress.asStateFlow()

    private val _lyrics = MutableStateFlow<Pair<List<LyricLine>, Boolean>?>(null)
    val lyrics: StateFlow<Pair<List<LyricLine>, Boolean>?> = _lyrics.asStateFlow()

    private val _artworkCacheSize = MutableStateFlow(container.artworkCacheManager.getCacheSizeBytes())
    val artworkCacheSize: StateFlow<Long> = _artworkCacheSize.asStateFlow()

    private val _duplicateGroups = MutableStateFlow<List<DuplicateGroup>>(emptyList())
    val duplicateGroups: StateFlow<List<DuplicateGroup>> = _duplicateGroups.asStateFlow()

    // Core reactive flows
    val settings: StateFlow<UserSettingsEntity> = db.settingsDao().observeSettings()
        .map { it ?: UserSettingsEntity() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettingsEntity())

    val playbackState: StateFlow<PlaybackUiState> = playerManager.state
    val scanProgress: StateFlow<ScanProgress> = container.scanner.progress

    val allSongs: StateFlow<List<SongEntity>> = db.songDao().observeAllSongs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyAdded: StateFlow<List<SongEntity>> = db.songDao().observeRecentlyAdded(20)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyPlayed: StateFlow<List<SongEntity>> = db.songDao().observeRecentlyPlayed(20)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currentRotation: StateFlow<List<SongEntity>> = db.songDao()
        .observeCurrentRotation(System.currentTimeMillis() - TimeUnit.DAYS.toMillis(14), 4)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favourites: StateFlow<List<SongEntity>> = db.favouriteDao().observeFavouriteSongs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favouriteIds: StateFlow<Set<Long>> = db.favouriteDao().observeFavouriteIds()
        .map { it.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val playlists: StateFlow<List<PlaylistWithCount>> = container.playlistRepository.observePlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val artists: StateFlow<List<ArtistEntity>> = db.artistDao().observeAllArtists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val albums: StateFlow<List<AlbumEntity>> = db.albumDao().observeAllAlbums()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val folders: StateFlow<List<FolderSummary>> = allSongs.map { list ->
        list.groupBy { it.folderPath.ifBlank { "Music" } }
            .map { (path, group) ->
                FolderSummary(
                    path = path,
                    name = path.substringAfterLast('/').ifBlank { path },
                    songCount = group.size,
                    totalSizeBytes = group.sumOf { it.sizeBytes }
                )
            }
            .sortedBy { it.name.lowercase() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val scanFolders: StateFlow<List<ScanFolderEntity>> = db.folderDao().observeScanFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val excludedFolders: StateFlow<List<ExcludedFolderEntity>> = db.folderDao().observeExcludedFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val skippedFiles: StateFlow<List<SkippedFileEntity>> = db.utilityDao().observeSkippedFiles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val searchHistory: StateFlow<List<SearchHistoryEntity>> = db.utilityDao().observeSearchHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalLibrarySize: StateFlow<Long> = db.songDao().observeTotalLibrarySize()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val missingSongs: StateFlow<List<SongEntity>> = db.songDao().observeMissingSongs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Search
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow(SearchResults())
    val searchResults: StateFlow<SearchResults> = _searchResults.asStateFlow()

    // Listening stats
    val listeningStats: StateFlow<ListeningStats> = allSongs.map { songs ->
        val topSongs = songs.filter { it.playCount > 0 }
            .sortedWith(compareByDescending<SongEntity> { it.playCount }.thenByDescending { it.totalListenMs })
            .take(10)
        val topArtists = songs.filter { it.playCount > 0 || it.totalListenMs > 0 }
            .groupBy { it.artist }
            .map { (artist, group) ->
                ArtistStat(
                    name = artist,
                    playCount = group.sumOf { it.playCount },
                    listenMs = group.sumOf { it.totalListenMs }
                )
            }
            .sortedByDescending { it.playCount }
            .take(8)
        ListeningStats(
            totalListeningMs = songs.sumOf { it.totalListenMs },
            totalPlays = songs.sumOf { it.playCount },
            totalSongs = songs.size,
            playedSongsCount = songs.count { it.playCount > 0 },
            topSongs = topSongs,
            topArtists = topArtists
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ListeningStats())

    // Sort state
    private val _sortOption = MutableStateFlow(SortOption.TITLE_ASC)
    val sortOption: StateFlow<SortOption> = _sortOption.asStateFlow()

    val sortedAllSongs: StateFlow<List<SongEntity>> = combine(allSongs, sortOption) { list, sort ->
        SearchRepository.sortSongs(list, sort)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Observe lyrics & dynamic artwork whenever active song changes
    init {
        viewModelScope.launch {
            playbackState
                .map { it.currentSong?.id to it.currentSong?.artworkUri }
                .collect { (songId, artUri) ->
                    if (songId != null) {
                        _lyrics.value = container.lyricsRepository.getLyrics(songId)
                    } else {
                        _lyrics.value = null
                    }
                    extractArtworkColor(artUri)
                }
        }
    }

    private fun extractArtworkColor(artUri: String?) {
        if (artUri.isNullOrBlank()) {
            _dynamicArtworkColor.value = null
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val color = runCatching {
                val uri = Uri.parse(artUri)
                val bmp = getApplication<Application>().contentResolver.openInputStream(uri)?.use {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                    BitmapFactory.decodeStream(it, null, opts)
                } ?: return@runCatching null
                val palette = Palette.from(bmp).generate()
                val rgb = palette.getVibrantColor(
                    palette.getLightVibrantColor(
                        palette.getMutedColor(0)
                    )
                )
                bmp.recycle()
                if (rgb != 0) Color(rgb) else null
            }.getOrNull()
            _dynamicArtworkColor.value = color
        }
    }

    fun emitMessage(msg: String) {
        _messages.tryEmit(msg)
    }

    fun setSortOption(option: SortOption) {
        _sortOption.value = option
    }

    // --- Scanning & Folders ---
    fun scanLibrary() {
        viewModelScope.launch {
            val result = container.scanner.scanLibrary()
            _artworkCacheSize.value = container.artworkCacheManager.getCacheSizeBytes()
            val summary = buildString {
                append("Scan complete: ${result.addedCount} added")
                if (result.relinkedCount > 0) append(", ${result.relinkedCount} relinked")
                if (result.skippedCount > 0) append(", ${result.skippedCount} skipped")
                if (result.excludedCount > 0) append(", ${result.excludedCount} excluded")
            }
            emitMessage(summary)
        }
    }

    fun addSafScanFolder(treeUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            runCatching {
                app.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val displayName = extractTreeFolderName(treeUri)
            val existing = db.folderDao().getScanFolderByUri(treeUri.toString())
            if (existing != null) {
                db.folderDao().setPermissionRevoked(existing.id, false)
                db.folderDao().setScanFolderEnabled(existing.id, true)
                emitMessage("Re-enabled folder \"$displayName\".")
            } else {
                db.folderDao().insertScanFolder(
                    ScanFolderEntity(
                        uriString = treeUri.toString(),
                        displayName = displayName,
                        relativePath = displayName,
                        sourceType = ScanSourceType.SAF_TREE.name,
                        isEnabled = true
                    )
                )
                emitMessage("Added folder \"$displayName\". Scanning…")
            }
            scanLibrary()
        }
    }

    fun toggleScanFolder(folder: ScanFolderEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val newEnabled = !folder.isEnabled
            db.folderDao().setScanFolderEnabled(folder.id, newEnabled)
            if (folder.sourceType == ScanSourceType.MEDIA_STORE_DOWNLOAD.name) {
                updateSettings { copy(scanDownloadsEnabled = newEnabled) }
            }
        }
    }

    fun removeScanFolder(folder: ScanFolderEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            if (folder.sourceType == ScanSourceType.SAF_TREE.name) {
                runCatching {
                    val uri = Uri.parse(folder.uriString)
                    getApplication<Application>().contentResolver.releasePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            db.folderDao().deleteScanFolder(folder.id)
            emitMessage("Removed \"${folder.displayName}\" from scan folders.")
        }
    }

    fun addUserExcludedFolder(treeUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val name = extractTreeFolderName(treeUri)
            db.folderDao().insertExcludedFolder(
                ExcludedFolderEntity(
                    pathOrUri = name.lowercase(),
                    displayName = name,
                    isSystemDefault = false
                )
            )
            emitMessage("Excluded \"$name\" from scanning.")
        }
    }

    fun addUserExcludedFolderByName(rawName: String) {
        val clean = rawName.trim()
        if (clean.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            db.folderDao().insertExcludedFolder(
                ExcludedFolderEntity(
                    pathOrUri = clean.lowercase(),
                    displayName = clean,
                    isSystemDefault = false
                )
            )
            emitMessage("Excluded \"$clean\".")
        }
    }

    fun removeUserExcludedFolder(folder: ExcludedFolderEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            db.folderDao().deleteUserExcludedFolder(folder.id)
            emitMessage("Removed exclusion for \"${folder.displayName}\".")
        }
    }

    fun manualImportAudioFile(uri: Uri) {
        viewModelScope.launch {
            val imported = container.scanner.manualImportFile(uri)
            if (imported != null) {
                emitMessage("Imported \"${imported.title}\".")
            } else {
                emitMessage("Could not import this file format.")
            }
        }
    }

    fun addSkippedFileManually(skipped: SkippedFileEntity) {
        viewModelScope.launch {
            val imported = container.scanner.manualImportFile(Uri.parse(skipped.uriString), skipped.displayName)
            if (imported != null) {
                emitMessage("Added \"${imported.title}\" to library.")
            } else {
                emitMessage("Could not add \"${skipped.displayName}\".")
            }
        }
    }

    fun relinkMissingSong(song: SongEntity, newUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                getApplication<Application>().contentResolver.takePersistableUriPermission(
                    newUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val displayName = newUri.lastPathSegment?.substringAfterLast('/') ?: song.displayName
            db.songDao().relinkSong(
                id = song.id,
                newUri = newUri.toString(),
                newPath = newUri.toString(),
                displayName = displayName,
                folderPath = "Relinked",
                modified = System.currentTimeMillis()
            )
            emitMessage("Relinked \"${song.title}\" — playlists preserved!")
        }
    }

    // --- Search ---
    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        viewModelScope.launch {
            _searchResults.value = container.searchRepository.search(query)
        }
    }

    fun commitSearchHistory(query: String) {
        val clean = query.trim()
        if (clean.length < 2) return
        viewModelScope.launch(Dispatchers.IO) {
            db.utilityDao().insertSearchQuery(SearchHistoryEntity(clean))
        }
    }

    fun removeSearchHistory(query: String) {
        viewModelScope.launch(Dispatchers.IO) {
            db.utilityDao().deleteSearchQuery(query)
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            db.utilityDao().clearSearchHistory()
        }
    }

    // --- Playback ---
    fun playSongs(
        songs: List<SongEntity>,
        startIndex: Int,
        contextType: PlaybackContextType,
        contextId: String,
        contextName: String,
        shuffle: Boolean = false
    ) {
        playerManager.playFromContext(
            songs = songs,
            startIndex = startIndex,
            contextInfo = PlaybackContext(contextType, contextId, contextName),
            shuffle = shuffle
        )
    }

    fun playNext(song: SongEntity) {
        playerManager.playNext(song)
        emitMessage("\"${song.title}\" will play next.")
    }

    fun addToQueue(song: SongEntity) {
        playerManager.addToQueue(song)
        emitMessage("Added \"${song.title}\" to queue.")
    }

    // --- Playlists & Favourites ---
    fun observePlaylist(id: Long) = container.playlistRepository.observePlaylist(id)
    fun observeSongsInPlaylist(id: Long) = container.playlistRepository.observeSongsInPlaylist(id)
    fun observeSongsByArtist(name: String) = db.songDao().observeSongsByArtist(name)
    fun observeSongsByAlbum(name: String) = db.songDao().observeSongsByAlbum(name)
    fun observeSongsByFolder(path: String) = db.songDao().observeSongsByFolder(path)

    fun observeSmartPlaylist(type: SmartPlaylistType) = when (type) {
        SmartPlaylistType.MOST_PLAYED -> db.songDao().observeMostPlayed(50)
        SmartPlaylistType.NEVER_PLAYED -> db.songDao().observeNeverPlayed()
        SmartPlaylistType.ADDED_THIS_MONTH -> {
            val cal = Calendar.getInstance().apply {
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
            }
            db.songDao().observeAddedSince(cal.timeInMillis)
        }
    }

    suspend fun getPlaylistsContainingSong(songId: Long): List<PlaylistEntity> =
        container.playlistRepository.getPlaylistsContainingSong(songId)

    fun createPlaylist(name: String, description: String = "", onCreated: ((Long) -> Unit)? = null) {
        viewModelScope.launch {
            when (val res = container.playlistRepository.createPlaylist(name, description)) {
                is PlaylistActionResult.Success -> {
                    emitMessage(res.message)
                    onCreated?.invoke(res.id)
                }
                is PlaylistActionResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        viewModelScope.launch {
            when (val res = container.playlistRepository.renamePlaylist(playlistId, newName)) {
                is PlaylistActionResult.Success -> emitMessage(res.message)
                is PlaylistActionResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            when (val res = container.playlistRepository.deletePlaylist(playlistId)) {
                is PlaylistActionResult.Success -> emitMessage(res.message)
                is PlaylistActionResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun addSongToPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch {
            when (val res = container.playlistRepository.addSongToPlaylist(playlistId, songId)) {
                is PlaylistActionResult.Success -> emitMessage(res.message)
                is PlaylistActionResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun addSongsToPlaylist(playlistId: Long, songIds: List<Long>) {
        viewModelScope.launch {
            when (val res = container.playlistRepository.addSongsToPlaylist(playlistId, songIds)) {
                is PlaylistActionResult.Success -> emitMessage(res.message)
                is PlaylistActionResult.Error -> emitMessage(res.message)
            }
        }
    }

    fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch {
            container.playlistRepository.removeSongFromPlaylist(playlistId, songId)
            emitMessage("Removed from playlist. Original file untouched.")
        }
    }

    fun movePlaylistSong(playlistId: Long, currentIds: List<Long>, fromIdx: Int, toIdx: Int) {
        if (fromIdx !in currentIds.indices || toIdx !in currentIds.indices) return
        val mutable = currentIds.toMutableList()
        val item = mutable.removeAt(fromIdx)
        mutable.add(toIdx, item)
        viewModelScope.launch {
            container.playlistRepository.reorderSongs(playlistId, mutable)
        }
    }

    fun saveQueueAsPlaylist(name: String) {
        val qSongs = playbackState.value.queue
        if (qSongs.isEmpty()) {
            emitMessage("Queue is empty.")
            return
        }
        createPlaylist(name) { newId ->
            addSongsToPlaylist(newId, qSongs.map { it.id })
        }
    }

    fun toggleFavourite(songId: Long) {
        viewModelScope.launch {
            val nowFav = container.playlistRepository.toggleFavourite(songId)
            emitMessage(if (nowFav) "Added to Favourites" else "Removed from Favourites")
        }
    }

    // --- Export & M3U ---
    fun exportPlaylistToFolder(playlistId: Long, playlistName: String) {
        viewModelScope.launch {
            val songs = container.playlistRepository.getSongsInPlaylist(playlistId)
            if (songs.isEmpty()) {
                emitMessage("Playlist is empty — nothing to export.")
                return@launch
            }
            _exportProgress.value = ExportProgressUi(true, 0, songs.size, "")
            val res: ExportResult = container.playlistExporter.exportPlaylist(playlistName, songs) { done, total, name ->
                _exportProgress.value = ExportProgressUi(true, done, total, name)
            }
            _exportProgress.value = ExportProgressUi(false)
            val msg = res.errorMessage
                ?: "Exported ${res.exportedCount} songs to ${res.destinationPath}" +
                (if (res.skippedMissingCount > 0) " (${res.skippedMissingCount} missing skipped)" else "")
            emitMessage(msg)
        }
    }

    fun exportPlaylistM3u(playlistId: Long, playlistName: String, destUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val songs = container.playlistRepository.getSongsInPlaylist(playlistId)
                val content = M3uManager.exportToM3u(playlistName, songs)
                getApplication<Application>().contentResolver.openOutputStream(destUri, "wt")?.use {
                    it.write(content.toByteArray(Charsets.UTF_8))
                }
                emitMessage("Exported M3U playlist (${songs.size} tracks).")
            } catch (e: Exception) {
                emitMessage("M3U export failed: ${e.message}")
            }
        }
    }

    fun importM3uPlaylist(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val raw = getApplication<Application>().contentResolver.openInputStream(uri)?.use {
                    it.bufferedReader(Charsets.UTF_8).readText()
                } ?: return@launch
                val entries = M3uManager.parseEntries(raw)
                val all = db.songDao().getAllSongs()
                val matchedIds = entries.mapNotNull { entry ->
                    val name = entry.substringAfterLast('/').substringAfterLast('\\')
                    all.firstOrNull {
                        it.filePath.equals(entry, true) ||
                            it.displayName.equals(name, true)
                    }?.id
                }.distinct()
                val baseName = "Imported M3U ${(System.currentTimeMillis() % 1000)}"
                when (val res = container.playlistRepository.createPlaylist(baseName)) {
                    is PlaylistActionResult.Success -> {
                        container.playlistRepository.addSongsToPlaylist(res.id, matchedIds)
                        emitMessage("Imported M3U: matched ${matchedIds.size} of ${entries.size} songs.")
                    }
                    is PlaylistActionResult.Error -> emitMessage(res.message)
                }
            } catch (_: Exception) {
                emitMessage("Could not parse M3U file.")
            }
        }
    }

    // --- File Manager Ops ---
    fun deleteOriginalFile(song: SongEntity) {
        viewModelScope.launch {
            when (val res = container.fileManagerOps.deleteOriginalFile(song)) {
                is FileOpOutcome.Success -> finalizeDeletedSong(song)
                is FileOpOutcome.NeedsUserPermission -> {
                    _pendingFileIntent.value = PendingFileIntent(res.intentSender, song, "DELETE")
                }
                is FileOpOutcome.Failed -> emitMessage(res.reason)
            }
        }
    }

    fun finalizeDeletedSong(song: SongEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            db.songDao().deleteSongById(song.id) // CASCADE removes all playlist/fav/queue pointers!
            container.scanner.rebuildArtistsAndAlbums()
            emitMessage("Deleted \"${song.displayName}\" and updated playlists.")
        }
    }

    fun renameOriginalFile(song: SongEntity, newName: String) {
        viewModelScope.launch {
            val (res, newUri) = container.fileManagerOps.renameOriginalFile(song, newName)
            when (res) {
                is FileOpOutcome.Success -> {
                    val ext = song.displayName.substringAfterLast('.', "")
                    val full = if (ext.isNotBlank() && !newName.endsWith(".$ext", true)) "$newName.$ext" else newName
                    val updated = song.copy(
                        displayName = full,
                        originalUri = newUri?.toString() ?: song.originalUri
                    )
                    withContext(Dispatchers.IO) { db.songDao().updateSong(updated) }
                    playerManager.refreshSongMetadata(updated)
                    emitMessage("Renamed file to \"$full\".")
                }
                is FileOpOutcome.NeedsUserPermission -> {
                    _pendingFileIntent.value = PendingFileIntent(res.intentSender, song, "RENAME", newName)
                }
                is FileOpOutcome.Failed -> emitMessage(res.reason)
            }
        }
    }

    fun clearPendingFileIntent() {
        _pendingFileIntent.value = null
    }

    fun updateSongTags(song: SongEntity, title: String, artist: String, album: String) {
        viewModelScope.launch(Dispatchers.IO) {
            db.songDao().updateTags(song.id, title, artist, album, song.artworkUri)
            container.scanner.rebuildArtistsAndAlbums()
            val updated = song.copy(title = title, artist = artist, album = album)
            playerManager.refreshSongMetadata(updated)
            emitMessage("Updated song info.")
        }
    }

    fun shareSong(song: SongEntity) {
        runCatching {
            val app = getApplication<Application>()
            val uri = Uri.parse(song.originalUri)
            val shareUri = if (uri.scheme == "file") {
                FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", File(uri.path!!))
            } else uri
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = song.mimeType.ifBlank { "audio/*" }
                putExtra(Intent.EXTRA_STREAM, shareUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            app.startActivity(Intent.createChooser(intent, "Share \"${song.title}\"").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            emitMessage("Unable to share this file.")
        }
    }

    // --- Lyrics ---
    fun importLyricsForCurrentSong(uri: Uri) {
        val song = playbackState.value.currentSong ?: return
        viewModelScope.launch {
            val parsed = container.lyricsRepository.importLyricsFromUri(song.id, uri)
            if (parsed != null) {
                _lyrics.value = parsed
                emitMessage(if (parsed.second) "Loaded synced lyrics!" else "Loaded plain lyrics.")
            } else {
                emitMessage("Could not read lyrics file.")
            }
        }
    }

    fun clearLyricsForCurrentSong() {
        val song = playbackState.value.currentSong ?: return
        viewModelScope.launch {
            container.lyricsRepository.clearLyrics(song.id)
            _lyrics.value = null
            emitMessage("Removed lyrics.")
        }
    }

    // --- Duplicates ---
    fun loadDuplicates() {
        viewModelScope.launch(Dispatchers.IO) {
            val hashed = db.songDao().getAllHashedSongs()
            val groups = hashed.groupBy { it.contentHash }
                .filter { (_, list) -> list.size > 1 }
                .map { (hash, list) ->
                    val wasted = list.drop(1).sumOf { it.sizeBytes }
                    DuplicateGroup(hash, list, wasted)
                }
                .sortedByDescending { it.wastedBytes }
            _duplicateGroups.value = groups
        }
    }

    // --- Backup & Cache ---
    fun createBackupNow() {
        viewModelScope.launch {
            val res: BackupResult = container.backupManager.createBackup()
            emitMessage(res.message)
        }
    }

    fun setBackupSafFolder(treeUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                getApplication<Application>().contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            updateSettings { copy(backupFolderUri = treeUri.toString()) }
            val res = container.backupManager.createBackup()
            emitMessage("Backup folder saved. ${res.message}")
        }
    }

    fun restoreLatestBackup() {
        viewModelScope.launch {
            val res = container.backupManager.restoreFromLatestInternal()
            emitMessage(res.message)
        }
    }

    fun restoreBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            val res = container.backupManager.restoreFromUri(uri)
            emitMessage(res.message)
        }
    }

    fun clearArtworkCache() {
        viewModelScope.launch(Dispatchers.IO) {
            val cleared = container.artworkCacheManager.clearCache()
            _artworkCacheSize.value = 0L
            emitMessage("Cleared ${com.listify.musicplayer.util.FormatUtils.formatFileSize(cleared)} of artwork cache.")
        }
    }

    // --- Settings ---
    fun updateSettings(transform: UserSettingsEntity.() -> UserSettingsEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val current = db.settingsDao().getSettings() ?: UserSettingsEntity()
            db.settingsDao().saveSettings(current.transform())
        }
    }

    fun setThemeMode(mode: AppThemeMode) = updateSettings { copy(themeMode = mode.name) }
    fun setAccentColor(option: AccentColorOption) = updateSettings { copy(accentColorKey = option.key) }
    fun setDefaultRepeat(mode: RepeatModeOption) = updateSettings { copy(defaultRepeatMode = mode.name) }

    private fun extractTreeFolderName(treeUri: Uri): String {
        return runCatching {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            docId.substringAfter(':', docId).substringAfterLast('/').ifBlank { docId }
        }.getOrDefault(treeUri.lastPathSegment ?: "Selected Folder")
    }

    override fun onCleared() {
        playerManager.release()
        super.onCleared()
    }
}
