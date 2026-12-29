package com.listify.musicplayer.navigation

import android.net.Uri
import java.net.URLDecoder
import java.net.URLEncoder

object ListifyRoutes {
    const val HOME = "home"
    const val SEARCH = "search"
    const val LIBRARY = "library"
    const val SETTINGS = "settings"
    const val PLAYER = "player"

    const val MANAGE_FOLDERS = "manage_folders"
    const val SKIPPED_FILES = "skipped_files"
    const val FILE_MANAGER = "file_manager"
    const val DUPLICATES = "duplicates"
    const val STATS = "stats"

    const val PLAYLIST_DETAIL = "playlist/{playlistId}"
    const val ARTIST_DETAIL = "artist/{artistName}"
    const val ALBUM_DETAIL = "album/{albumName}"
    const val FOLDER_DETAIL = "folder/{folderPath}"
    const val SMART_PLAYLIST = "smart/{smartType}"

    fun playlistDetail(id: Long) = "playlist/$id"
    fun artistDetail(name: String) = "artist/${encode(name)}"
    fun albumDetail(name: String) = "album/${encode(name)}"
    fun folderDetail(path: String) = "folder/${encode(path)}"
    fun smartPlaylist(type: String) = "smart/$type"

    fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
    fun decode(value: String): String = try {
        URLDecoder.decode(value, "UTF-8")
    } catch (_: Exception) {
        value
    }
}
