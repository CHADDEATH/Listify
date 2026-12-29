package com.listify.musicplayer.data.storage

import android.content.Context
import android.net.Uri
import java.io.File
import java.security.MessageDigest

class ArtworkCacheManager(private val context: Context) {

    private val cacheDir: File
        get() = File(context.cacheDir, "artwork_cache").apply {
            if (!exists()) mkdirs()
        }

    fun saveArtworkBytes(key: String, bytes: ByteArray): String? {
        return try {
            val hashed = sha1(key)
            val file = File(cacheDir, "$hashed.jpg")
            if (!file.exists() || file.length() == 0L) {
                file.writeBytes(bytes)
            }
            Uri.fromFile(file).toString()
        } catch (_: Exception) {
            null
        }
    }

    fun saveCustomArtwork(songId: Long, sourceUri: Uri): String? {
        return try {
            val file = File(cacheDir, "custom_song_$songId.jpg")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                file.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            Uri.fromFile(file).toString()
        } catch (_: Exception) {
            null
        }
    }

    fun getCacheSizeBytes(): Long {
        return cacheDir.listFiles()?.sumOf { it.length() } ?: 0L
    }

    fun clearCache(): Long {
        val size = getCacheSizeBytes()
        cacheDir.listFiles()?.forEach { runCatching { it.delete() } }
        return size
    }

    private fun sha1(input: String): String {
        val digest = MessageDigest.getInstance("SHA-1")
        return digest.digest(input.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }
}
