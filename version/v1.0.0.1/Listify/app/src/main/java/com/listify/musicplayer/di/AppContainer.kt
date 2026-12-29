package com.listify.musicplayer.di

import android.content.Context
import com.listify.musicplayer.data.database.ListifyDatabase
import com.listify.musicplayer.data.entities.UserSettingsEntity
import com.listify.musicplayer.data.repository.LyricsRepository
import com.listify.musicplayer.data.repository.PlaylistRepository
import com.listify.musicplayer.data.repository.SearchRepository
import com.listify.musicplayer.data.scanner.MusicScanner
import com.listify.musicplayer.data.storage.ArtworkCacheManager
import com.listify.musicplayer.data.storage.BackupManager
import com.listify.musicplayer.data.storage.FileManagerOps
import com.listify.musicplayer.data.storage.PlaylistExporter
import com.listify.musicplayer.player.PlayerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Clean, lightweight dependency injection container (zero reflection overhead).
 */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: ListifyDatabase = ListifyDatabase.getInstance(appContext)
    val artworkCacheManager = ArtworkCacheManager(appContext)
    val scanner = MusicScanner(appContext, database, artworkCacheManager)
    val backupManager = BackupManager(appContext, database)
    val playlistExporter = PlaylistExporter(appContext)
    val fileManagerOps = FileManagerOps(appContext)

    val playlistRepository = PlaylistRepository(database, backupManager)
    val searchRepository = SearchRepository(database)
    val lyricsRepository = LyricsRepository(appContext, database)

    val playerManager = PlayerManager(appContext, database)

    init {
        // Guarantee default settings row and whitelist/exclusion seeds exist immediately
        appScope.launch {
            if (database.settingsDao().getSettings() == null) {
                database.settingsDao().saveSettings(UserSettingsEntity())
            }
            scanner.ensureDefaultFoldersSeeded()
        }
    }
}
