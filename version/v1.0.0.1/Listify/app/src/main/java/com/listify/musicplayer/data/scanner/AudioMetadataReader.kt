package com.listify.musicplayer.data.scanner

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.listify.musicplayer.data.storage.ArtworkCacheManager
import java.util.Locale

data class AudioMetadata(
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val trackNumber: Int,
    val year: Int,
    val mimeType: String,
    val artworkUri: String?,
    val embeddedLyrics: String?
)

class AudioMetadataReader(
    private val context: Context,
    private val artworkCacheManager: ArtworkCacheManager
) {
    fun readMetadata(
        uri: Uri,
        displayName: String,
        fallbackDurationMs: Long = 0L,
        extractArtwork: Boolean = true,
        cacheKey: String = uri.toString()
    ): AudioMetadata {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val fallbackTitle = displayName.substringBeforeLast('.').ifBlank { displayName }
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.trim()?.takeIf { it.isNotBlank() } ?: fallbackTitle
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.trim()?.takeIf { it.isNotBlank() }
                ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
                    ?.trim()?.takeIf { it.isNotBlank() }
                ?: "Unknown Artist"
            val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.trim()?.takeIf { it.isNotBlank() } ?: "Unknown Album"
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: fallbackDurationMs
            val trackRaw = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
            val trackNumber = trackRaw?.substringBefore('/')?.trim()?.toIntOrNull() ?: 0
            val year = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)
                ?.take(4)?.toIntOrNull() ?: 0
            val mimeType = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
                ?: context.contentResolver.getType(uri)
                ?: "audio/${displayName.substringAfterLast('.', "*").lowercase(Locale.ROOT)}"

            val artworkUri = if (extractArtwork) {
                val picture = try { retriever.embeddedPicture } catch (_: Exception) { null }
                if (picture != null && picture.isNotEmpty()) {
                    artworkCacheManager.saveArtworkBytes(cacheKey, picture)
                } else null
            } else null

            AudioMetadata(
                title = title,
                artist = artist,
                album = album,
                durationMs = durationMs.coerceAtLeast(0L),
                trackNumber = trackNumber,
                year = year,
                mimeType = mimeType,
                artworkUri = artworkUri,
                embeddedLyrics = null
            )
        } catch (_: Exception) {
            val fallbackTitle = displayName.substringBeforeLast('.').ifBlank { displayName }
            AudioMetadata(
                title = fallbackTitle,
                artist = "Unknown Artist",
                album = "Unknown Album",
                durationMs = fallbackDurationMs.coerceAtLeast(0L),
                trackNumber = 0,
                year = 0,
                mimeType = "audio/*",
                artworkUri = null,
                embeddedLyrics = null
            )
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }
    }
}
