package com.listify.musicplayer.data.scanner

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.listify.musicplayer.data.database.ListifyDatabase
import com.listify.musicplayer.data.entities.AlbumEntity
import com.listify.musicplayer.data.entities.ArtistEntity
import com.listify.musicplayer.data.entities.ExcludedFolderEntity
import com.listify.musicplayer.data.entities.ScanFolderEntity
import com.listify.musicplayer.data.entities.SkippedFileEntity
import com.listify.musicplayer.data.entities.SongEntity
import com.listify.musicplayer.data.storage.ArtworkCacheManager
import com.listify.musicplayer.domain.models.ScanProgress
import com.listify.musicplayer.domain.models.ScanSourceType
import com.listify.musicplayer.util.Constants
import com.listify.musicplayer.util.PermissionUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Whitelist-only offline music scanner.
 *
 * Security / Privacy guarantees:
 * - Never performs an unrestricted full-device MediaStore query or File.walk().
 * - Strictly queries ONLY enabled whitelist folders (Music/, optional Download/, user-picked SAF trees).
 * - Enforces ExclusionRules inside every directory traversal AND on every candidate file.
 * - Automatically relinks moved/renamed files by (size, duration, contentHash) without breaking playlists.
 * - Records skipped files (< min duration or blocked format) so users can inspect & manually import them.
 */
class MusicScanner(
    private val context: Context,
    private val database: ListifyDatabase,
    private val artworkCacheManager: ArtworkCacheManager
) {
    private val metadataReader = AudioMetadataReader(context, artworkCacheManager)

    private val _progress = MutableStateFlow(ScanProgress())
    val progress: StateFlow<ScanProgress> = _progress.asStateFlow()

    private data class CandidateFile(
        val uri: Uri,
        val displayName: String,
        val folderPath: String,
        val filePath: String,
        val sizeBytes: Long,
        val durationHintMs: Long,
        val dateModifiedMs: Long,
        val sourceFolderId: Long
    )

    suspend fun ensureDefaultFoldersSeeded() = withContext(Dispatchers.IO) {
        val folderDao = database.folderDao()
        // Seed default system exclusions
        if (folderDao.getAllExcludedFolders().isEmpty()) {
            ExclusionRules.DEFAULT_SYSTEM_EXCLUSIONS.forEach { ex ->
                folderDao.insertExcludedFolder(
                    ExcludedFolderEntity(
                        pathOrUri = ex.key,
                        displayName = ex.displayName,
                        isSystemDefault = true
                    )
                )
            }
        }
        // Seed default whitelist folders (Music ON, Download OFF by default)
        if (folderDao.getScanFolderByUri("mediastore://Music") == null) {
            folderDao.insertScanFolder(
                ScanFolderEntity(
                    uriString = "mediastore://Music",
                    displayName = "Music",
                    relativePath = "Music/",
                    sourceType = ScanSourceType.MEDIA_STORE_MUSIC.name,
                    isEnabled = true
                )
            )
        }
        if (folderDao.getScanFolderByUri("mediastore://Download") == null) {
            val settings = database.settingsDao().getSettings()
            folderDao.insertScanFolder(
                ScanFolderEntity(
                    uriString = "mediastore://Download",
                    displayName = "Download",
                    relativePath = "Download/",
                    sourceType = ScanSourceType.MEDIA_STORE_DOWNLOAD.name,
                    isEnabled = settings?.scanDownloadsEnabled ?: false
                )
            )
        }
    }

    suspend fun scanLibrary(): ScanProgress = withContext(Dispatchers.IO) {
        if (_progress.value.isScanning) return@withContext _progress.value

        ensureDefaultFoldersSeeded()

        val settings = database.settingsDao().getSettings()
        val minDurationMs = (settings?.minDurationSeconds ?: 30) * 1000L
        val duplicateCheck = settings?.duplicateDetectionEnabled ?: true

        val folderDao = database.folderDao()
        val songDao = database.songDao()
        val utilityDao = database.utilityDao()

        val userExcludedPaths = folderDao.getAllExcludedFolders()
            .filter { !it.isSystemDefault }
            .map { it.pathOrUri }
            .toSet()

        val scanFolders = folderDao.getAllScanFolders()
        val downloadFolderEnabled = scanFolders.any {
            it.sourceType == ScanSourceType.MEDIA_STORE_DOWNLOAD.name && it.isEnabled
        }
        val musicFolderEnabled = scanFolders.any {
            it.sourceType == ScanSourceType.MEDIA_STORE_MUSIC.name && it.isEnabled
        }

        val warnings = mutableListOf<String>()
        var excludedCount = 0
        val candidates = mutableListOf<CandidateFile>()
        val folderCounts = mutableMapOf<Long, Int>()

        _progress.value = ScanProgress(isScanning = true, stage = "Checking permitted folders…")

        // 1. MediaStore whitelist scan (strictly constrained to Music/ and optional Download/)
        if (musicFolderEnabled || downloadFolderEnabled) {
            if (!PermissionUtils.hasAudioPermission(context)) {
                warnings.add("Audio storage permission not granted. Grant permission to scan Music/ or add folders via SAF.")
            } else {
                val musicId = scanFolders.firstOrNull { it.sourceType == ScanSourceType.MEDIA_STORE_MUSIC.name }?.id ?: -1L
                val dlId = scanFolders.firstOrNull { it.sourceType == ScanSourceType.MEDIA_STORE_DOWNLOAD.name }?.id ?: -1L
                val (msCandidates, msExcluded) = scanMediaStoreWhitelisted(
                    includeMusic = musicFolderEnabled,
                    includeDownloads = downloadFolderEnabled,
                    musicFolderId = musicId,
                    downloadFolderId = dlId,
                    userExcludedPaths = userExcludedPaths
                )
                candidates.addAll(msCandidates)
                excludedCount += msExcluded
            }
        }

        // 2. User-selected SAF tree folders (persisted URI permissions only!)
        val safFolders = scanFolders.filter { it.sourceType == ScanSourceType.SAF_TREE.name && it.isEnabled }
        for (folder in safFolders) {
            val treeUri = runCatching { Uri.parse(folder.uriString) }.getOrNull() ?: continue
            if (!hasPersistedReadPermission(treeUri)) {
                folderDao.setPermissionRevoked(folder.id, true)
                warnings.add("Permission revoked for '${folder.displayName}'. Re-add it in Manage Folders.")
                continue
            }
            if (ExclusionRules.isExcludedPath(folder.uriString, userExcludedPaths) ||
                ExclusionRules.isExcludedPath(folder.relativePath, userExcludedPaths)
            ) {
                excludedCount++
                continue
            }
            folderDao.setPermissionRevoked(folder.id, false)
            _progress.value = _progress.value.copy(stage = "Scanning ${folder.displayName}…")
            val (safCandidates, safExcluded) = traverseSafTree(treeUri, folder.displayName, folder.id, userExcludedPaths)
            candidates.addAll(safCandidates)
            excludedCount += safExcluded
        }

        // Deduplicate candidates by URI within this single scan pass
        val uniqueCandidates = candidates.distinctBy { it.uri.toString() }

        // Index existing songs for fast lookup & moved-file relinking
        val existingSongs = songDao.getAllSongs()
        val existingByUri = existingSongs.associateBy { it.originalUri }.toMutableMap()
        val missingCandidates = existingSongs.filter { !it.isAvailable }.toMutableList()
        val seenUris = mutableSetOf<String>()
        val skippedToSave = mutableListOf<SkippedFileEntity>()

        var addedCount = 0
        var updatedCount = 0
        var skippedCount = 0
        var duplicateCount = 0
        var relinkedCount = 0

        _progress.value = _progress.value.copy(
            stage = "Processing ${uniqueCandidates.size} audio files…",
            excludedCount = excludedCount
        )

        val now = System.currentTimeMillis()

        for ((idx, candidate) in uniqueCandidates.withIndex()) {
            val uriStr = candidate.uri.toString()
            seenUris.add(uriStr)

            // Re-verify exclusion right before ingestion (belt-and-suspenders!)
            if (ExclusionRules.isExcludedFile(candidate.filePath.ifBlank { uriStr }, candidate.displayName, userExcludedPaths) ||
                ExclusionRules.isExcludedFile(candidate.folderPath, candidate.displayName, userExcludedPaths)
            ) {
                excludedCount++
                continue
            }

            // Format check (no video files!)
            if (!ExclusionRules.isSupportedAudioFormat(candidate.displayName, allowManualMp4 = false)) {
                val ext = ExclusionRules.getFileExtension(candidate.displayName)
                skippedToSave.add(
                    SkippedFileEntity(
                        uriString = uriStr,
                        displayName = candidate.displayName,
                        folderPath = candidate.folderPath,
                        durationMs = candidate.durationHintMs,
                        sizeBytes = candidate.sizeBytes,
                        reason = if (ext.lowercase() in Constants.BLOCKED_VIDEO_EXTENSIONS) {
                            "Video file (use Manual Import for MP4 audio)"
                        } else {
                            "Unsupported format ($ext)"
                        }
                    )
                )
                skippedCount++
                continue
            }

            // Update progress periodically without thrashing UI
            if (idx % 5 == 0 || idx == uniqueCandidates.lastIndex) {
                _progress.value = _progress.value.copy(
                    currentFile = candidate.displayName,
                    scannedCount = idx + 1,
                    addedCount = addedCount,
                    updatedCount = updatedCount,
                    skippedCount = skippedCount,
                    excludedCount = excludedCount,
                    duplicateCount = duplicateCount,
                    relinkedCount = relinkedCount
                )
            }

            val existing = existingByUri[uriStr]
            if (existing != null) {
                // Keep manual imports & existing unchanged songs fast
                if (!existing.isAvailable) {
                    songDao.setAvailability(existing.id, true)
                    relinkedCount++
                }
                if (candidate.dateModifiedMs > existing.dateModified || existing.artworkUri == null) {
                    val meta = metadataReader.readMetadata(
                        uri = candidate.uri,
                        displayName = candidate.displayName,
                        fallbackDurationMs = candidate.durationHintMs.takeIf { it > 0 } ?: existing.durationMs,
                        extractArtwork = true
                    )
                    songDao.updateSong(
                        existing.copy(
                            title = meta.title,
                            artist = meta.artist,
                            album = meta.album,
                            durationMs = meta.durationMs,
                            sizeBytes = candidate.sizeBytes.takeIf { it > 0 } ?: existing.sizeBytes,
                            dateModified = candidate.dateModifiedMs,
                            artworkUri = existing.artworkUri ?: meta.artworkUri,
                            isAvailable = true
                        )
                    )
                    updatedCount++
                }
                folderCounts[candidate.sourceFolderId] = (folderCounts[candidate.sourceFolderId] ?: 0) + 1
                continue
            }

            // Brand-new URI: read metadata
            val meta = metadataReader.readMetadata(
                uri = candidate.uri,
                displayName = candidate.displayName,
                fallbackDurationMs = candidate.durationHintMs,
                extractArtwork = true
            )

            // Skip short clips (default < 30s) and log to Skipped Files list for optional manual add
            if (meta.durationMs < minDurationMs) {
                skippedToSave.add(
                    SkippedFileEntity(
                        uriString = uriStr,
                        displayName = candidate.displayName,
                        folderPath = candidate.folderPath,
                        durationMs = meta.durationMs,
                        sizeBytes = candidate.sizeBytes,
                        reason = "Shorter than ${settings?.minDurationSeconds ?: 30}s"
                    )
                )
                skippedCount++
                continue
            }

            val hash = FileHasher.computeHash(context, candidate.uri, candidate.sizeBytes)

            // Attempt automatic moved/renamed file relinking against currently missing songs
            val relinkMatch = missingCandidates.firstOrNull { missing ->
                (hash.isNotEmpty() && missing.contentHash == hash) ||
                    (missing.sizeBytes > 0 && missing.sizeBytes == candidate.sizeBytes &&
                        missing.durationMs > 0 && kotlin.math.abs(missing.durationMs - meta.durationMs) < 1500L)
            }
            if (relinkMatch != null) {
                songDao.relinkSong(
                    id = relinkMatch.id,
                    newUri = uriStr,
                    newPath = candidate.filePath,
                    displayName = candidate.displayName,
                    folderPath = candidate.folderPath,
                    modified = candidate.dateModifiedMs
                )
                missingCandidates.remove(relinkMatch)
                existingByUri[uriStr] = relinkMatch.copy(originalUri = uriStr, isAvailable = true)
                relinkedCount++
                folderCounts[candidate.sourceFolderId] = (folderCounts[candidate.sourceFolderId] ?: 0) + 1
                continue
            }

            // Duplicate content detection (does NOT discard automatically — counts for review & prevents same-URI dupes)
            if (duplicateCheck && hash.isNotEmpty()) {
                val dupes = songDao.getSongsByHash(hash)
                if (dupes.isNotEmpty()) duplicateCount++
            }

            val songEntity = SongEntity(
                originalUri = uriStr,
                filePath = candidate.filePath,
                displayName = candidate.displayName,
                title = meta.title,
                artist = meta.artist,
                album = meta.album,
                durationMs = meta.durationMs,
                sizeBytes = candidate.sizeBytes,
                mimeType = meta.mimeType,
                format = ExclusionRules.getFileExtension(candidate.displayName),
                artworkUri = meta.artworkUri,
                folderPath = candidate.folderPath,
                dateAdded = now,
                dateModified = candidate.dateModifiedMs,
                contentHash = hash,
                isAvailable = true,
                trackNumber = meta.trackNumber,
                year = meta.year
            )
            val newId = songDao.insertSong(songEntity)
            if (newId > 0L) {
                addedCount++
                folderCounts[candidate.sourceFolderId] = (folderCounts[candidate.sourceFolderId] ?: 0) + 1
            }
        }

        // Check previously indexed songs that disappeared — mark unavailable, NEVER delete playlist pointers!
        var missingCount = 0
        for (song in existingSongs) {
            if (song.isManualImport) continue
            if (song.originalUri !in seenUris) {
                val stillAccessible = canOpenUri(Uri.parse(song.originalUri))
                if (!stillAccessible) {
                    if (song.isAvailable) {
                        songDao.setAvailability(song.id, false)
                    }
                    missingCount++
                }
            }
        }

        // Persist skipped files list
        utilityDao.clearSkippedFiles()
        if (skippedToSave.isNotEmpty()) {
            utilityDao.insertSkippedFiles(skippedToSave)
        }

        // Rebuild Artists and Albums summary tables cleanly from current songs
        rebuildArtistsAndAlbums()

        // Update folder scan stats
        for (folder in scanFolders) {
            if (folder.isEnabled && !folder.isPermissionRevoked) {
                folderDao.updateScanStats(folder.id, now, folderCounts[folder.id] ?: 0)
            }
        }
        database.settingsDao().updateLastScanAt(now)

        val finalProgress = ScanProgress(
            isScanning = false,
            stage = "Scan complete",
            currentFile = "",
            scannedCount = uniqueCandidates.size,
            addedCount = addedCount,
            updatedCount = updatedCount,
            skippedCount = skippedCount,
            excludedCount = excludedCount,
            duplicateCount = duplicateCount,
            relinkedCount = relinkedCount,
            missingCount = missingCount,
            permissionWarnings = warnings
        )
        _progress.value = finalProgress
        finalProgress
    }

    /**
     * Explicit manual import (supports single files including skipped short clips and MP4 audio tracks).
     */
    suspend fun manualImportFile(uri: Uri, displayNameOverride: String? = null): SongEntity? = withContext(Dispatchers.IO) {
        try {
            // Persist read permission if available
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val displayName = displayNameOverride ?: queryDisplayName(uri) ?: "Imported Audio"
            if (!ExclusionRules.isSupportedAudioFormat(displayName, allowManualMp4 = true)) {
                return@withContext null
            }
            val existing = database.songDao().getSongByUri(uri.toString())
            if (existing != null) {
                if (!existing.isAvailable) database.songDao().setAvailability(existing.id, true)
                database.utilityDao().deleteSkippedFile(uri.toString())
                return@withContext existing
            }
            val sizeBytes = queryFileSize(uri)
            val meta = metadataReader.readMetadata(uri, displayName, extractArtwork = true)
            val hash = FileHasher.computeHash(context, uri, sizeBytes)
            val entity = SongEntity(
                originalUri = uri.toString(),
                filePath = uri.toString(),
                displayName = displayName,
                title = meta.title,
                artist = meta.artist,
                album = meta.album,
                durationMs = meta.durationMs,
                sizeBytes = sizeBytes,
                mimeType = meta.mimeType,
                format = ExclusionRules.getFileExtension(displayName),
                artworkUri = meta.artworkUri,
                folderPath = "Manual Import",
                dateAdded = System.currentTimeMillis(),
                dateModified = System.currentTimeMillis(),
                contentHash = hash,
                isAvailable = true,
                isManualImport = true,
                trackNumber = meta.trackNumber,
                year = meta.year
            )
            val id = database.songDao().insertSong(entity)
            database.utilityDao().deleteSkippedFile(uri.toString())
            rebuildArtistsAndAlbums()
            if (id > 0L) entity.copy(id = id) else null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Strictly whitelist-scoped MediaStore query.
     * Filters by SQL WHERE clause on RELATIVE_PATH (API 29+) or DATA (API 26–28)
     * AND validates every row with ExclusionRules BEFORE returning it.
     */
    private fun scanMediaStoreWhitelisted(
        includeMusic: Boolean,
        includeDownloads: Boolean,
        musicFolderId: Long,
        downloadFolderId: Long,
        userExcludedPaths: Set<String>
    ): Pair<List<CandidateFile>, Int> {
        val results = mutableListOf<CandidateFile>()
        var excluded = 0

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATE_MODIFIED,
            MediaStore.Audio.Media.DATA
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection.add(MediaStore.Audio.Media.RELATIVE_PATH)
        }

        // Build strict SQL whitelist selection — NEVER unrestricted!
        val selClauses = mutableListOf<String>()
        val selArgs = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (includeMusic) {
                selClauses.add("${MediaStore.Audio.Media.RELATIVE_PATH} LIKE ?")
                selArgs.add("Music/%")
            }
            if (includeDownloads) {
                selClauses.add("${MediaStore.Audio.Media.RELATIVE_PATH} LIKE ?")
                selArgs.add("Download/%")
                selClauses.add("${MediaStore.Audio.Media.RELATIVE_PATH} LIKE ?")
                selArgs.add("Downloads/%")
            }
        } else {
            if (includeMusic) {
                selClauses.add("${MediaStore.Audio.Media.DATA} LIKE ?")
                selArgs.add("%/Music/%")
            }
            if (includeDownloads) {
                selClauses.add("${MediaStore.Audio.Media.DATA} LIKE ?")
                selArgs.add("%/Download/%")
            }
        }

        if (selClauses.isEmpty()) return Pair(emptyList(), 0)

        val selection = selClauses.joinToString(" OR ")

        try {
            context.contentResolver.query(
                collection,
                projection.toTypedArray(),
                selection,
                selArgs.toTypedArray(),
                "${MediaStore.Audio.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val modCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val displayName = cursor.getString(nameCol) ?: continue
                    val durationMs = cursor.getLong(durCol)
                    val sizeBytes = cursor.getLong(sizeCol)
                    val dateMod = cursor.getLong(modCol) * 1000L
                    val dataPath = if (dataCol >= 0) cursor.getString(dataCol) ?: "" else ""
                    val relPath = if (relCol >= 0) cursor.getString(relCol) ?: "" else {
                        File(dataPath).parent ?: ""
                    }

                    // Double-check whitelist & exclusions inside scanner
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                        !ExclusionRules.isInAllowedMediaStoreFolder(relPath, includeDownloads)
                    ) {
                        excluded++
                        continue
                    }
                    if (ExclusionRules.isExcludedFile(dataPath.ifBlank { relPath }, displayName, userExcludedPaths) ||
                        ExclusionRules.isExcludedFile(relPath, displayName, userExcludedPaths)
                    ) {
                        excluded++
                        continue
                    }

                    val contentUri = ContentUris.withAppendedId(collection, id)
                    val isDownload = ExclusionRules.normalizePath(relPath).startsWith("download")
                    results.add(
                        CandidateFile(
                            uri = contentUri,
                            displayName = displayName,
                            folderPath = relPath.trimEnd('/').ifBlank { "Music" },
                            filePath = dataPath,
                            sizeBytes = sizeBytes,
                            durationHintMs = durationMs,
                            dateModifiedMs = dateMod,
                            sourceFolderId = if (isDownload) downloadFolderId else musicFolderId
                        )
                    )
                }
            }
        } catch (_: Exception) {
            // Safely degrade if OEM MediaStore denies query
        }

        return Pair(results, excluded)
    }

    /**
     * Recursive SAF folder traversal that refuses to descend into ANY excluded directory.
     */
    private fun traverseSafTree(
        treeUri: Uri,
        rootDisplayName: String,
        folderId: Long,
        userExcludedPaths: Set<String>
    ): Pair<List<CandidateFile>, Int> {
        val results = mutableListOf<CandidateFile>()
        var excluded = 0

        fun walk(doc: DocumentFile, currentPath: String) {
            if (!doc.canRead()) return
            val children = try { doc.listFiles() } catch (_: Exception) { return }
            for (child in children) {
                val name = child.name ?: continue
                val childPath = "$currentPath/$name"
                if (child.isDirectory) {
                    if (ExclusionRules.isExcludedPath(childPath, userExcludedPaths) ||
                        ExclusionRules.isExcludedPath(child.uri.toString(), userExcludedPaths)
                    ) {
                        excluded++
                        continue // DO NOT TRAVERSE!
                    }
                    walk(child, childPath)
                } else if (child.isFile) {
                    if (ExclusionRules.isExcludedFile(childPath, name, userExcludedPaths) ||
                        ExclusionRules.isExcludedFile(child.uri.toString(), name, userExcludedPaths)
                    ) {
                        excluded++
                        continue
                    }
                    results.add(
                        CandidateFile(
                            uri = child.uri,
                            displayName = name,
                            folderPath = currentPath,
                            filePath = childPath,
                            sizeBytes = child.length(),
                            durationHintMs = 0L,
                            dateModifiedMs = child.lastModified(),
                            sourceFolderId = folderId
                        )
                    )
                }
            }
        }

        val rootDoc = DocumentFile.fromTreeUri(context, treeUri)
        if (rootDoc != null && rootDoc.exists() && rootDoc.isDirectory) {
            walk(rootDoc, rootDisplayName)
        }
        return Pair(results, excluded)
    }

    suspend fun rebuildArtistsAndAlbums() = withContext(Dispatchers.IO) {
        val songs = database.songDao().getAllSongs().filter { it.isAvailable }
        val artists = songs.groupBy { it.artist }.map { (artistName, artistSongs) ->
            ArtistEntity(
                name = artistName,
                songCount = artistSongs.size,
                albumCount = artistSongs.map { it.album }.distinct().size
            )
        }.sortedBy { it.name.lowercase() }

        val albums = songs.groupBy { it.album to it.artist }.map { (key, albumSongs) ->
            AlbumEntity(
                name = key.first,
                artistName = key.second,
                artworkUri = albumSongs.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri,
                songCount = albumSongs.size,
                year = albumSongs.maxOfOrNull { it.year } ?: 0
            )
        }.sortedBy { it.name.lowercase() }

        database.artistDao().replaceAll(artists)
        database.albumDao().replaceAll(albums)
    }

    fun hasPersistedReadPermission(uri: Uri): Boolean {
        return context.contentResolver.persistedUriPermissions.any {
            it.uri == uri && it.isReadPermission
        }
    }

    private fun canOpenUri(uri: Uri): Boolean {
        return try {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
        } catch (_: Exception) {
            false
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            context.contentResolver.query(
                uri,
                arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                null, null, null
            )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        } catch (_: Exception) { null }
    }

    private fun queryFileSize(uri: Uri): Long {
        return try {
            context.contentResolver.query(
                uri,
                arrayOf(android.provider.OpenableColumns.SIZE),
                null, null, null
            )?.use { c -> if (c.moveToFirst()) c.getLong(0) else 0L } ?: 0L
        } catch (_: Exception) { 0L }
    }
}
