package com.listify.musicplayer.data.storage

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.listify.musicplayer.data.entities.SongEntity
import com.listify.musicplayer.domain.models.ExportResult
import com.listify.musicplayer.util.Constants
import com.listify.musicplayer.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Optional, user-triggered playlist exporter.
 * Copies original files to Music/Listify/Exports/<playlistName>/.
 * The scanner ALWAYS ignores Music/Listify/Exports/ so exported files are never re-imported as duplicates.
 */
class PlaylistExporter(private val context: Context) {

    suspend fun exportPlaylist(
        playlistName: String,
        songs: List<SongEntity>,
        onProgress: (done: Int, total: Int, currentName: String) -> Unit = { _, _, _ -> }
    ): ExportResult = withContext(Dispatchers.IO) {
        val safeName = FormatUtils.sanitizeFolderName(playlistName)
        val relativeFolder = "${Constants.EXPORTS_RELATIVE_PATH}$safeName/"
        var exported = 0
        var failed = 0
        var skippedMissing = 0

        for ((idx, song) in songs.withIndex()) {
            onProgress(idx, songs.size, song.title)
            if (!song.isAvailable) {
                skippedMissing++
                continue
            }
            val ok = try {
                copySongToExports(song, relativeFolder, safeName)
            } catch (_: Exception) {
                false
            }
            if (ok) exported++ else failed++
        }
        onProgress(songs.size, songs.size, "")

        ExportResult(
            playlistName = playlistName,
            destinationPath = relativeFolder,
            exportedCount = exported,
            failedCount = failed,
            skippedMissingCount = skippedMissing,
            errorMessage = if (failed > 0 && exported == 0) {
                "Could not export files. Check available storage space and permissions."
            } else null
        )
    }

    private fun copySongToExports(
        song: SongEntity,
        relativeFolder: String,
        safePlaylistName: String
    ): Boolean {
        val sourceUri = Uri.parse(song.originalUri)
        val inputStream = context.contentResolver.openInputStream(sourceUri) ?: return false

        return inputStream.use { input ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Audio.Media.DISPLAY_NAME, song.displayName)
                    put(MediaStore.Audio.Media.MIME_TYPE, song.mimeType.ifBlank { "audio/mpeg" })
                    put(MediaStore.Audio.Media.RELATIVE_PATH, relativeFolder)
                    put(MediaStore.Audio.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val destUri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@use false
                try {
                    resolver.openOutputStream(destUri)?.use { output ->
                        input.copyTo(output)
                        output.flush()
                    } ?: run {
                        resolver.delete(destUri, null, null)
                        return@use false
                    }
                    values.clear()
                    values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                    resolver.update(destUri, values, null, null)
                    true
                } catch (_: Exception) {
                    // Interrupted export cleanup — never leave corrupted half-written file
                    runCatching { resolver.delete(destUri, null, null) }
                    false
                }
            } else {
                @Suppress("DEPRECATION")
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
                    "Listify/Exports/$safePlaylistName"
                ).apply { mkdirs() }
                val dest = File(dir, song.displayName)
                try {
                    dest.outputStream().use { output ->
                        input.copyTo(output)
                        output.flush()
                    }
                    true
                } catch (_: Exception) {
                    runCatching { dest.delete() }
                    false
                }
            }
        }
    }
}
