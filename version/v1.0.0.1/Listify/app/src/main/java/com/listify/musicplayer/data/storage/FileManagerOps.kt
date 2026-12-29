package com.listify.musicplayer.data.storage

import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.listify.musicplayer.data.entities.SongEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

sealed class FileOpOutcome {
    data object Success : FileOpOutcome()
    data class NeedsUserPermission(val intentSender: IntentSender) : FileOpOutcome()
    data class Failed(val reason: String) : FileOpOutcome()
}

/**
 * Safe original-file operations (delete & rename) respecting Android scoped storage.
 */
class FileManagerOps(private val context: Context) {

    suspend fun deleteOriginalFile(song: SongEntity): FileOpOutcome = withContext(Dispatchers.IO) {
        val uri = runCatching { Uri.parse(song.originalUri) }.getOrNull()
            ?: return@withContext FileOpOutcome.Failed("Invalid file URI.")
        try {
            when {
                DocumentsContract.isDocumentUri(context, uri) -> {
                    val deleted = DocumentsContract.deleteDocument(context.contentResolver, uri)
                    if (deleted) FileOpOutcome.Success
                    else FileOpOutcome.Failed("Storage provider refused to delete the file.")
                }
                uri.scheme == "content" -> {
                    val rows = context.contentResolver.delete(uri, null, null)
                    if (rows > 0) FileOpOutcome.Success
                    else FileOpOutcome.Failed("File could not be deleted or was already removed.")
                }
                uri.scheme == "file" -> {
                    val file = File(uri.path ?: "")
                    if (!file.exists() || file.delete()) FileOpOutcome.Success
                    else FileOpOutcome.Failed("Unable to delete file from disk.")
                }
                else -> FileOpOutcome.Failed("Unsupported file location.")
            }
        } catch (e: SecurityException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && uri.scheme == "content") {
                val pending = runCatching {
                    MediaStore.createDeleteRequest(context.contentResolver, listOf(uri))
                }.getOrNull()
                if (pending != null) return@withContext FileOpOutcome.NeedsUserPermission(pending.intentSender)
            } else if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && e is RecoverableSecurityException) {
                return@withContext FileOpOutcome.NeedsUserPermission(e.userAction.actionIntent.intentSender)
            }
            FileOpOutcome.Failed("Permission denied by Android storage security.")
        } catch (e: Exception) {
            FileOpOutcome.Failed(e.message ?: "Delete failed.")
        }
    }

    suspend fun renameOriginalFile(song: SongEntity, newBaseName: String): Pair<FileOpOutcome, Uri?> =
        withContext(Dispatchers.IO) {
            val cleanBase = newBaseName.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
            if (cleanBase.isBlank()) {
                return@withContext FileOpOutcome.Failed("File name cannot be empty.") to null
            }
            val ext = song.displayName.substringAfterLast('.', "")
            val newDisplayName = if (ext.isNotBlank() && !cleanBase.endsWith(".$ext", ignoreCase = true)) {
                "$cleanBase.$ext"
            } else cleanBase

            val uri = runCatching { Uri.parse(song.originalUri) }.getOrNull()
                ?: return@withContext FileOpOutcome.Failed("Invalid file URI.") to null

            try {
                when {
                    DocumentsContract.isDocumentUri(context, uri) -> {
                        val renamedUri = DocumentsContract.renameDocument(
                            context.contentResolver,
                            uri,
                            newDisplayName
                        )
                        if (renamedUri != null) FileOpOutcome.Success to renamedUri
                        else FileOpOutcome.Failed("Could not rename document.") to null
                    }
                    uri.scheme == "content" -> {
                        val values = ContentValues().apply {
                            put(MediaStore.Audio.Media.DISPLAY_NAME, newDisplayName)
                        }
                        val updated = context.contentResolver.update(uri, values, null, null)
                        if (updated > 0) FileOpOutcome.Success to uri
                        else FileOpOutcome.Failed("Storage denied rename operation.") to null
                    }
                    else -> FileOpOutcome.Failed("Rename is not supported for this URI type.") to null
                }
            } catch (e: SecurityException) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && uri.scheme == "content") {
                    val pending = runCatching {
                        MediaStore.createWriteRequest(context.contentResolver, listOf(uri))
                    }.getOrNull()
                    if (pending != null) {
                        return@withContext FileOpOutcome.NeedsUserPermission(pending.intentSender) to null
                    }
                } else if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && e is RecoverableSecurityException) {
                    return@withContext FileOpOutcome.NeedsUserPermission(e.userAction.actionIntent.intentSender) to null
                }
                FileOpOutcome.Failed("Permission required to rename this file.") to null
            } catch (e: Exception) {
                FileOpOutcome.Failed(e.message ?: "Rename failed.") to null
            }
        }
}
