package com.shohan.filevault.utils

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore

object StorageHelper {

    private const val SUBFOLDER = "FileVault"

    /**
     * Creates a new file entry under Download/FileVault/ and returns its Uri
     * so the caller can open an OutputStream to it. Uses MediaStore, so no
     * WRITE_EXTERNAL_STORAGE permission is required on API 29+.
     */
    fun createDownloadFile(context: Context, fileName: String): Uri? {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$SUBFOLDER")
        }
        return context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
    }
}
