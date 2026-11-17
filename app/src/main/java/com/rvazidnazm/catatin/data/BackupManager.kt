package com.rvazidnazm.catatin.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Backup ZIP: `notes.json` + `images/`. Markdown menyimpan gambar sebagai path relatif
 * (`images/…`) sehingga hasil restore tetap tampil di perangkat lain.
 */
object BackupManager {

    private const val ENTRY_NOTES = "notes.json"
    private const val APP_ID = "catatin"
    private const val LEGACY_APP_ID = "nota"

    fun export(store: BackupStore, imagesDir: File, out: OutputStream) {
        ZipOutputStream(BufferedOutputStream(out)).use { zip ->
            val root = JSONObject()
                .put("app", APP_ID)
                .put("version", 1)
                .put("notes", JSONArray().apply { store.all().forEach { put(it.toJson()) } })

            zip.putNextEntry(ZipEntry(ENTRY_NOTES))
            zip.write(root.toString().toByteArray())
            zip.closeEntry()

            imagesDir.listFiles()?.sortedBy { it.name }?.forEach { file ->
                if (!file.isFile) return@forEach
                zip.putNextEntry(ZipEntry("images/${file.name}"))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    fun import(store: BackupStore, imagesDir: File, input: InputStream): ImportResult {
        var notesJson: String? = null

        ZipInputStream(BufferedInputStream(input)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val name = entry.name
                when {
                    name == ENTRY_NOTES -> notesJson = zip.readBytes().toString(Charsets.UTF_8)

                    name.startsWith("images/") && !entry.isDirectory -> {
                        val imageName = name.removePrefix("images/")
                        if (imageName.isNotBlank() && !imageName.contains('/')) {
                            imagesDir.mkdirs()
                            File(imagesDir, imageName).outputStream().use { zip.copyTo(it) }
                        }
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val text = notesJson ?: throw IllegalArgumentException("Backup tidak berisi notes.json")
        val root = JSONObject(text)
        val appId = root.optString("app")
        if (appId != APP_ID && appId != LEGACY_APP_ID) {
            throw IllegalArgumentException("Berkas bukan backup Catat.in")
        }

        val array = root.optJSONArray("notes") ?: JSONArray()
        var imported = 0
        var skipped = 0
        for (index in 0 until array.length()) {
            val note = noteFromJson(array.getJSONObject(index))
            if (note.uuid.isBlank()) {
                skipped += 1
            } else if (store.insertIfAbsent(note)) {
                imported += 1
            } else {
                skipped += 1
            }
        }
        return ImportResult(imported = imported, skipped = skipped)
    }
}
