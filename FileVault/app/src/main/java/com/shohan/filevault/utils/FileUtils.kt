package com.shohan.filevault.utils

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns

object FileUtils {

    /** Returns the original display name (with extension) of a content [uri], if available. */
    fun getFileName(context: Context, uri: Uri): String? {
        var name: String? = null
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIndex != -1 && cursor.moveToFirst()) {
                name = cursor.getString(nameIndex)
            }
        }
        return name
    }
}
