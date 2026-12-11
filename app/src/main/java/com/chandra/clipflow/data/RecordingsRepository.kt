package com.chandra.clipflow.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class Recording(
    val id: Long,
    val uri: Uri,
    val name: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val width: Int,
    val height: Int,
)

/**
 * MediaStore is the source of truth for recordings: no second index to drift out of sync,
 * and files show up in the system gallery. Needs no storage permission for our own files (API 29+).
 */
class RecordingsRepository(private val context: Context) {
    private val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    private val folder = "ClipFlow"

    suspend fun list(): List<Recording> = withContext(Dispatchers.IO) {
        val proj = arrayOf(
            MediaStore.Video.Media._ID, MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION, MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_ADDED, MediaStore.Video.Media.WIDTH, MediaStore.Video.Media.HEIGHT,
        )
        val out = mutableListOf<Recording>()
        context.contentResolver.query(
            collection, proj,
            "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ? AND ${MediaStore.Video.Media.IS_PENDING}=0",
            arrayOf("%${Environment.DIRECTORY_MOVIES}/$folder%"),
            "${MediaStore.Video.Media.DATE_ADDED} DESC",
        )?.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                out += Recording(
                    id, ContentUris.withAppendedId(collection, id), c.getString(1) ?: "recording",
                    c.getLong(2), c.getLong(3), c.getLong(4), c.getInt(5), c.getInt(6),
                )
            }
        }
        out
    }

    /** Reserves a pending row; call [publish] once the file is finalized. */
    fun createPending(displayName: String): Uri? {
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/$folder")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        return context.contentResolver.insert(collection, values)
    }

    fun publish(uri: Uri) {
        context.contentResolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
    }

    fun discard(uri: Uri) { runCatching { context.contentResolver.delete(uri, null, null) } }

    suspend fun rename(r: Recording, newName: String) = withContext(Dispatchers.IO) {
        val n = if (newName.endsWith(".mp4")) newName else "$newName.mp4"
        runCatching {
            context.contentResolver.update(r.uri, ContentValues().apply { put(MediaStore.Video.Media.DISPLAY_NAME, n) }, null, null)
        }.isSuccess
    }

    /** Files we created are deletable without a user prompt. */
    suspend fun delete(r: Recording) = withContext(Dispatchers.IO) {
        runCatching { context.contentResolver.delete(r.uri, null, null) }.getOrDefault(0) > 0
    }
}
