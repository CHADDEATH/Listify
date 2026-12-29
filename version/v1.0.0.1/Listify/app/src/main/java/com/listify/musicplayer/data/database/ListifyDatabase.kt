package com.listify.musicplayer.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.listify.musicplayer.data.dao.AlbumDao
import com.listify.musicplayer.data.dao.ArtistDao
import com.listify.musicplayer.data.dao.FavouriteDao
import com.listify.musicplayer.data.dao.FolderDao
import com.listify.musicplayer.data.dao.HistoryDao
import com.listify.musicplayer.data.dao.LyricsDao
import com.listify.musicplayer.data.dao.PlaylistDao
import com.listify.musicplayer.data.dao.QueueDao
import com.listify.musicplayer.data.dao.SettingsDao
import com.listify.musicplayer.data.dao.SongDao
import com.listify.musicplayer.data.dao.UtilityDao
import com.listify.musicplayer.data.entities.AlbumEntity
import com.listify.musicplayer.data.entities.ArtistEntity
import com.listify.musicplayer.data.entities.ExcludedFolderEntity
import com.listify.musicplayer.data.entities.FavouriteEntity
import com.listify.musicplayer.data.entities.ListeningHistoryEntity
import com.listify.musicplayer.data.entities.LyricsEntity
import com.listify.musicplayer.data.entities.PlaybackQueueEntity
import com.listify.musicplayer.data.entities.PlaylistEntity
import com.listify.musicplayer.data.entities.PlaylistSongEntity
import com.listify.musicplayer.data.entities.ScanFolderEntity
import com.listify.musicplayer.data.entities.SearchHistoryEntity
import com.listify.musicplayer.data.entities.SkippedFileEntity
import com.listify.musicplayer.data.entities.SongEntity
import com.listify.musicplayer.data.entities.UserSettingsEntity
import com.listify.musicplayer.util.Constants

@Database(
    entities = [
        SongEntity::class,
        ArtistEntity::class,
        AlbumEntity::class,
        PlaylistEntity::class,
        PlaylistSongEntity::class,
        FavouriteEntity::class,
        ListeningHistoryEntity::class,
        ScanFolderEntity::class,
        ExcludedFolderEntity::class,
        UserSettingsEntity::class,
        PlaybackQueueEntity::class,
        LyricsEntity::class,
        SkippedFileEntity::class,
        SearchHistoryEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class ListifyDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao
    abstract fun artistDao(): ArtistDao
    abstract fun albumDao(): AlbumDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun favouriteDao(): FavouriteDao
    abstract fun historyDao(): HistoryDao
    abstract fun folderDao(): FolderDao
    abstract fun settingsDao(): SettingsDao
    abstract fun queueDao(): QueueDao
    abstract fun lyricsDao(): LyricsDao
    abstract fun utilityDao(): UtilityDao

    companion object {
        @Volatile
        private var INSTANCE: ListifyDatabase? = null

        /**
         * Explicit migrations list — NEVER use fallbackToDestructiveMigration()
         * so user playlists, favourites, and history are preserved across updates.
         */
        val ALL_MIGRATIONS: Array<Migration> = emptyArray()

        fun getInstance(context: Context): ListifyDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ListifyDatabase::class.java,
                    Constants.DATABASE_NAME
                )
                    .addMigrations(*ALL_MIGRATIONS)
                    .addCallback(object : Callback() {
                        override fun onOpen(db: SupportSQLiteDatabase) {
                            super.onOpen(db)
                            db.execSQL("PRAGMA foreign_keys = ON;")
                        }
                    })
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
