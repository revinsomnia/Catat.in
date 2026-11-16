package com.rvazidnazm.catatin.util

import android.content.Context
import android.net.Uri
import java.io.File

/**
 * Gambar catatan disimpan sebagai file lokal dan dirujuk relatif (`images/<nama>`) di markdown,
 * supaya backup ZIP bisa dipulihkan di perangkat lain (path absolut akan rusak).
 */
object Images {

    fun dir(context: Context): File = File(context.filesDir, "images").apply { mkdirs() }

    fun copyFrom(context: Context, uri: Uri): String? = runCatching {
        val mime = context.contentResolver.getType(uri).orEmpty()
        val ext = mime.substringAfterLast('/').ifBlank { "png" }.let { if (it == "jpeg") "jpg" else it }
        val name = "${System.currentTimeMillis()}-${(1000..9999).random()}.$ext"
        context.contentResolver.openInputStream(uri)?.use { input ->
            File(dir(context), name).outputStream().use { output -> input.copyTo(output) }
            name
        }
    }.getOrNull()

    fun snippet(name: String): String = "![](images/$name)"
}
