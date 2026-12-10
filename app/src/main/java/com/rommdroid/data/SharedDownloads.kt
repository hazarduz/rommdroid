package com.rommdroid.data

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

/** Saves copies into Download/RomMDroid/<folder>/ where other apps can open them. */
object SharedDownloads {
    fun save(context: Context, src: File, folder: String): String {
        val relative = "${Environment.DIRECTORY_DOWNLOADS}/RomMDroid/$folder/"
        if (Build.VERSION.SDK_INT >= 29) {
            val resolver = context.contentResolver
            val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
            resolver.query(collection, arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.SIZE),
                "${MediaStore.MediaColumns.RELATIVE_PATH}=? AND ${MediaStore.MediaColumns.DISPLAY_NAME}=?", arrayOf(relative, src.name), null)?.use { c ->
                if (c.moveToFirst()) {
                    if (c.getLong(1) == src.length()) return relative + src.name
                    resolver.delete(android.content.ContentUris.withAppendedId(collection, c.getLong(0)), null, null)
                }
            }
            val uri = resolver.insert(collection, ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, src.name)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relative)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }) ?: throw IllegalStateException("Couldn't save ${src.name}")
            resolver.openOutputStream(uri)?.use { out -> src.inputStream().use { it.copyTo(out) } }
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } else {
            val dir = File(Environment.getExternalStorageDirectory(), relative).apply { mkdirs() }
            src.copyTo(File(dir, src.name), overwrite = true)
        }
        return relative + src.name
    }
}
