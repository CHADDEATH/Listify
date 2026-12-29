package com.listify.musicplayer.data.scanner

import android.content.Context
import android.net.Uri
import java.io.InputStream
import java.security.MessageDigest

/**
 * Fast, deterministic content fingerprinting for duplicate detection and moved-file relinking.
 * Uses SHA-256 over (fileSize + first 64 KB + last 64 KB or full content for small files).
 */
object FileHasher {
    private const val CHUNK_SIZE = 64 * 1024 // 64 KB

    fun computeHash(context: Context, uri: Uri, knownSize: Long = -1L): String {
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            if (knownSize >= 0L) {
                digest.update(knownSize.toString().toByteArray(Charsets.UTF_8))
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                hashStream(stream, knownSize, digest)
            } ?: return ""
            digest.digest().joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            ""
        }
    }

    fun computeHashFromBytes(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(bytes.size.toLong().toString().toByteArray(Charsets.UTF_8))
        if (bytes.size <= CHUNK_SIZE * 2) {
            digest.update(bytes)
        } else {
            digest.update(bytes, 0, CHUNK_SIZE)
            digest.update(bytes, bytes.size - CHUNK_SIZE, CHUNK_SIZE)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun hashStream(stream: InputStream, knownSize: Long, digest: MessageDigest) {
        val buffer = ByteArray(CHUNK_SIZE)
        val firstRead = readFully(stream, buffer)
        if (firstRead > 0) {
            digest.update(buffer, 0, firstRead)
        }
        if (knownSize in 0L..(CHUNK_SIZE * 2L)) {
            // Small file: hash remaining bytes directly
            var read: Int
            while (stream.read(buffer).also { read = it } != -1) {
                digest.update(buffer, 0, read)
            }
            return
        }
        // Large file: keep rolling window of the last chunk read
        var totalTail = 0
        val tail = ByteArray(CHUNK_SIZE)
        val readBuf = ByteArray(CHUNK_SIZE)
        var read: Int
        while (stream.read(readBuf).also { read = it } != -1) {
            if (read >= CHUNK_SIZE) {
                System.arraycopy(readBuf, read - CHUNK_SIZE, tail, 0, CHUNK_SIZE)
                totalTail = CHUNK_SIZE
            } else {
                val keep = (CHUNK_SIZE - read).coerceAtMost(totalTail)
                if (keep > 0) {
                    System.arraycopy(tail, totalTail - keep, tail, 0, keep)
                }
                System.arraycopy(readBuf, 0, tail, keep, read)
                totalTail = keep + read
            }
        }
        if (totalTail > 0) {
            digest.update(tail, 0, totalTail)
        }
    }

    private fun readFully(stream: InputStream, buffer: ByteArray): Int {
        var total = 0
        while (total < buffer.size) {
            val r = stream.read(buffer, total, buffer.size - total)
            if (r == -1) break
            total += r
        }
        return total
    }
}
