package com.listify.musicplayer.data.storage

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.google.gson.GsonBuilder
import com.listify.musicplayer.data.database.ListifyDatabase
import com.listify.musicplayer.data.entities.ExcludedFolderEntity
import com.listify.musicplayer.data.entities.FavouriteEntity
import com.listify.musicplayer.data.entities.PlaylistEntity
import com.listify.musicplayer.domain.models.BackupResult
import com.listify.musicplayer.util.Constants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class BackupPayload(
    val schemaVersion: Int = Constants.BACKUP_SCHEMA_VERSION,
    val createdAt: Long = System.currentTimeMillis(),
    val appVersion: String = "1.0.0",
    val playlists: List<BackupPlaylist> = emptyList(),
    val favourites: List<BackupSongRef> = emptyList(),
    val userExcludedFolders: List<BackupFolder> = emptyList(),
    val settings: BackupSettings? = null
)

data class BackupPlaylist(
    val name: String,
    val description: String = "",
    val createdAt: Long = 0L,
    val songs: List<BackupSongRef> = emptyList()
)

data class BackupSongRef(
    val contentHash: String,
    val title: String,
    val artist: String,
    val displayName: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val originalUri: String
)

data class BackupFolder(
    val pathOrUri: String,
    val displayName: String
)

data class BackupSettings(
    val themeMode: String,
    val accentColorKey: String,
    val useArtworkColors: Boolean,
    val minDurationSeconds: Int,
    val scanDownloadsEnabled: Boolean,
    val autoScanEnabled: Boolean,
    val duplicateDetectionEnabled: Boolean,
    val playbackSpeed: Float
)

/**
 * Saves and restores playlists, favourites, user exclusions and preferences as portable JSON.
 *
 * Scoped-storage strategy (Android 10–15):
 * 1. Always writes an internal copy in app filesDir/backups/ (fast, zero permission).
 * 2. If user granted a persistent SAF backup folder, writes directly there (survives reinstall!).
 * 3. Otherwise on API 29+, writes to Music/Listify/Backups/ via MediaStore (no storage permission needed
 *    for app-created files) or legacy File on API <=28. Note: after reinstall on API 29+, Android may require
 *    picking the backup file/folder via SAF to read the previous install's MediaStore entry.
 */
class BackupManager(
    private val context: Context,
    private val database: ListifyDatabase
) {
    private val gson = GsonBuilder().setPrettyPrinting().create()

    suspend fun createBackup(): BackupResult = withContext(Dispatchers.IO) {
        try {
            val payload = buildPayload()
            val json = gson.toJson(payload)
            val bytes = json.toByteArray(Charsets.UTF_8)

            // 1. Always save internal copy
            val internalDir = File(context.filesDir, "backups").apply { mkdirs() }
            File(internalDir, Constants.BACKUP_FILE_NAME).writeBytes(bytes)

            var locationDesc = "App internal storage"
            val settings = database.settingsDao().getSettings()
            val safUriStr = settings?.backupFolderUri

            // 2. Write to user-granted SAF folder if configured (recommended for reinstall recovery)
            if (!safUriStr.isNullOrBlank()) {
                val treeUri = runCatching { Uri.parse(safUriStr) }.getOrNull()
                if (treeUri != null && writeToSafFolder(treeUri, bytes)) {
                    locationDesc = "Selected backup folder (${Constants.BACKUP_FILE_NAME})"
                } else {
                    // Fall back to Music/Listify/Backups/
                    if (writeToPublicBackups(bytes)) {
                        locationDesc = "${Constants.BACKUPS_RELATIVE_PATH}${Constants.BACKUP_FILE_NAME}"
                    }
                }
            } else if (writeToPublicBackups(bytes)) {
                locationDesc = "${Constants.BACKUPS_RELATIVE_PATH}${Constants.BACKUP_FILE_NAME}"
            }

            database.settingsDao().updateLastBackupAt(System.currentTimeMillis())

            BackupResult(
                success = true,
                locationDescription = locationDesc,
                playlistCount = payload.playlists.size,
                favouriteCount = payload.favourites.size,
                message = "Saved ${payload.playlists.size} playlists and ${payload.favourites.size} favourites."
            )
        } catch (e: Exception) {
            BackupResult(
                success = false,
                locationDescription = "",
                message = "Backup failed: ${e.message ?: "Unknown error"}"
            )
        }
    }

    suspend fun restoreFromUri(uri: Uri): BackupResult = withContext(Dispatchers.IO) {
        try {
            val json = context.contentResolver.openInputStream(uri)?.use {
                it.bufferedReader(Charsets.UTF_8).readText()
            } ?: return@withContext BackupResult(false, "", message = "Could not open backup file.")
            restoreFromJson(json, "Selected backup file")
        } catch (e: Exception) {
            BackupResult(false, "", message = "Restore failed: ${e.message ?: "Invalid backup file"}")
        }
    }

    suspend fun restoreFromLatestInternal(): BackupResult = withContext(Dispatchers.IO) {
        try {
            // Prefer SAF folder if granted
            val safUriStr = database.settingsDao().getSettings()?.backupFolderUri
            if (!safUriStr.isNullOrBlank()) {
                val treeUri = Uri.parse(safUriStr)
                val doc = DocumentFile.fromTreeUri(context, treeUri)
                    ?.findFile(Constants.BACKUP_FILE_NAME)
                if (doc != null && doc.exists()) {
                    val json = context.contentResolver.openInputStream(doc.uri)?.use {
                        it.bufferedReader(Charsets.UTF_8).readText()
                    }
                    if (!json.isNullOrBlank()) {
                        return@withContext restoreFromJson(json, "Selected backup folder")
                    }
                }
            }
            val internalFile = File(File(context.filesDir, "backups"), Constants.BACKUP_FILE_NAME)
            if (!internalFile.exists()) {
                return@withContext BackupResult(false, "", message = "No backup file found yet. Select one manually via Restore from File.")
            }
            restoreFromJson(internalFile.readText(Charsets.UTF_8), "Local backup")
        } catch (e: Exception) {
            BackupResult(false, "", message = "Restore failed: ${e.message ?: "Unknown error"}")
        }
    }

    private suspend fun restoreFromJson(json: String, sourceDesc: String): BackupResult {
        val payload = gson.fromJson(json, BackupPayload::class.java)
            ?: return BackupResult(false, sourceDesc, message = "Backup file is empty or corrupted.")

        val allSongs = database.songDao().getAllSongs()
        val byHash = allSongs.filter { it.contentHash.isNotBlank() }.groupBy { it.contentHash }
        val byUri = allSongs.associateBy { it.originalUri }
        val byMeta = allSongs.associateBy {
            "${it.displayName.lowercase()}|${it.sizeBytes}"
        }

        fun matchSongId(ref: BackupSongRef): Long? {
            if (ref.contentHash.isNotBlank()) {
                byHash[ref.contentHash]?.firstOrNull()?.let { return it.id }
            }
            byUri[ref.originalUri]?.let { return it.id }
            byMeta["${ref.displayName.lowercase()}|${ref.sizeBytes}"]?.let { return it.id }
            return allSongs.firstOrNull {
                it.title.equals(ref.title, ignoreCase = true) &&
                    it.artist.equals(ref.artist, ignoreCase = true) &&
                    kotlin.math.abs(it.durationMs - ref.durationMs) < 1500L
            }?.id
        }

        var matchedCount = 0
        val playlistDao = database.playlistDao()
        for (bp in payload.playlists) {
            val existing = playlistDao.findByNameIgnoreCase(bp.name)
            val playlistId = existing?.id ?: playlistDao.insertPlaylist(
                PlaylistEntity(
                    name = bp.name.trim(),
                    description = bp.description,
                    createdAt = bp.createdAt.takeIf { it > 0 } ?: System.currentTimeMillis()
                )
            )
            val songIds = bp.songs.mapNotNull { ref ->
                matchSongId(ref)?.also { matchedCount++ }
            }.distinct()
            if (songIds.isNotEmpty()) {
                playlistDao.addSongsToPlaylist(playlistId, songIds)
            }
        }

        val favDao = database.favouriteDao()
        var favRestored = 0
        for (ref in payload.favourites) {
            val songId = matchSongId(ref)
            if (songId != null) {
                favDao.addFavourite(FavouriteEntity(songId = songId))
                favRestored++
            }
        }

        val folderDao = database.folderDao()
        for (ex in payload.userExcludedFolders) {
            folderDao.insertExcludedFolder(
                ExcludedFolderEntity(
                    pathOrUri = ex.pathOrUri,
                    displayName = ex.displayName,
                    isSystemDefault = false
                )
            )
        }

        payload.settings?.let { bs ->
            val current = database.settingsDao().getSettings()
            if (current != null) {
                database.settingsDao().saveSettings(
                    current.copy(
                        themeMode = bs.themeMode,
                        accentColorKey = bs.accentColorKey,
                        useArtworkColors = bs.useArtworkColors,
                        minDurationSeconds = bs.minDurationSeconds,
                        scanDownloadsEnabled = bs.scanDownloadsEnabled,
                        autoScanEnabled = bs.autoScanEnabled,
                        duplicateDetectionEnabled = bs.duplicateDetectionEnabled,
                        playbackSpeed = bs.playbackSpeed
                    )
                )
            }
        }

        return BackupResult(
            success = true,
            locationDescription = sourceDesc,
            playlistCount = payload.playlists.size,
            favouriteCount = favRestored,
            restoredSongsMatched = matchedCount,
            message = "Restored ${payload.playlists.size} playlists ($matchedCount song links) and $favRestored favourites. Scan your music first to match any remaining songs."
        )
    }

    private suspend fun buildPayload(): BackupPayload {
        val playlistDao = database.playlistDao()
        val playlists = playlistDao.getAllPlaylists().map { pl ->
            val songs = playlistDao.getSongsInPlaylist(pl.id).map { s ->
                BackupSongRef(
                    contentHash = s.contentHash,
                    title = s.title,
                    artist = s.artist,
                    displayName = s.displayName,
                    sizeBytes = s.sizeBytes,
                    durationMs = s.durationMs,
                    originalUri = s.originalUri
                )
            }
            BackupPlaylist(
                name = pl.name,
                description = pl.description,
                createdAt = pl.createdAt,
                songs = songs
            )
        }

        val favs = database.favouriteDao().getFavouriteSongs().map { s ->
            BackupSongRef(
                contentHash = s.contentHash,
                title = s.title,
                artist = s.artist,
                displayName = s.displayName,
                sizeBytes = s.sizeBytes,
                durationMs = s.durationMs,
                originalUri = s.originalUri
            )
        }

        val userExcluded = database.folderDao().getAllExcludedFolders()
            .filter { !it.isSystemDefault }
            .map { BackupFolder(it.pathOrUri, it.displayName) }

        val settings = database.settingsDao().getSettings()?.let {
            BackupSettings(
                themeMode = it.themeMode,
                accentColorKey = it.accentColorKey,
                useArtworkColors = it.useArtworkColors,
                minDurationSeconds = it.minDurationSeconds,
                scanDownloadsEnabled = it.scanDownloadsEnabled,
                autoScanEnabled = it.autoScanEnabled,
                duplicateDetectionEnabled = it.duplicateDetectionEnabled,
                playbackSpeed = it.playbackSpeed
            )
        }

        return BackupPayload(
            playlists = playlists,
            favourites = favs,
            userExcludedFolders = userExcluded,
            settings = settings
        )
    }

    private fun writeToSafFolder(treeUri: Uri, bytes: ByteArray): Boolean {
        return try {
            val root = DocumentFile.fromTreeUri(context, treeUri) ?: return false
            val existing = root.findFile(Constants.BACKUP_FILE_NAME)
            val target = existing ?: root.createFile("application/json", Constants.BACKUP_FILE_NAME)
                ?: return false
            context.contentResolver.openOutputStream(target.uri, "wt")?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: return false
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun writeToPublicBackups(bytes: ByteArray): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
                // Store inside Download/Listify_Backups OR Music/Listify/Backups using Files
                val filesUri = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                // Remove previous app-owned backup with same name to avoid duplicates
                runCatching {
                    resolver.delete(
                        filesUri,
                        "${MediaStore.MediaColumns.RELATIVE_PATH} = ? AND ${MediaStore.MediaColumns.DISPLAY_NAME} = ?",
                        arrayOf(Constants.BACKUPS_RELATIVE_PATH, Constants.BACKUP_FILE_NAME)
                    )
                }
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, Constants.BACKUP_FILE_NAME)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Constants.BACKUPS_RELATIVE_PATH)
                }
                val inserted = resolver.insert(collection, values.apply {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "Download/Listify/Backups/")
                }) ?: return false
                resolver.openOutputStream(inserted, "wt")?.use { out ->
                    out.write(bytes)
                    out.flush()
                } ?: return false
                true
            } else {
                @Suppress("DEPRECATION")
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
                    "Listify/Backups"
                ).apply { mkdirs() }
                File(dir, Constants.BACKUP_FILE_NAME).writeBytes(bytes)
                true
            }
        } catch (_: Exception) {
            false
        }
    }
}
