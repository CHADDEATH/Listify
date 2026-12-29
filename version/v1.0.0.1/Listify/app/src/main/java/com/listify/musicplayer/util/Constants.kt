package com.listify.musicplayer.util

object Constants {
    const val APP_NAME = "Listify"
    const val TAGLINE = "Your Music. Your Library. Your Rules."
    const val DATABASE_NAME = "listify_database.db"
    const val LISTIFY_FOLDER_NAME = "Listify"
    const val EXPORTS_RELATIVE_PATH = "Music/Listify/Exports/"
    const val BACKUPS_RELATIVE_PATH = "Music/Listify/Backups/"
    const val DEFAULT_MIN_DURATION_MS = 30_000L
    const val PLAY_COUNT_MIN_MS = 30_000L
    const val NOTIFICATION_CHANNEL_PLAYBACK = "listify_playback_channel"
    const val NOTIFICATION_CHANNEL_SCAN = "listify_scan_channel"
    const val BACKUP_FILE_NAME = "listify_backup_latest.json"
    const val BACKUP_SCHEMA_VERSION = 1

    val SUPPORTED_AUDIO_EXTENSIONS = setOf(
        "mp3", "m4a", "aac", "flac", "wav", "ogg", "opus", "alac", "aiff", "aif"
    )

    val BLOCKED_VIDEO_EXTENSIONS = setOf(
        "mp4", "mkv", "avi", "mov", "wmv", "flv", "webm", "3gp", "3gpp", "m4v", "ts", "mts"
    )

    val MANUAL_IMPORT_ALLOWED_EXTENSIONS = SUPPORTED_AUDIO_EXTENSIONS + setOf("mp4", "m4b", "oga")
}
