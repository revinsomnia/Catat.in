package com.rvazidnazm.catatin.data

import android.content.Context
import android.database.Cursor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

class NoteRepository(private val context: Context) {

    val db = CatatinDb(context)

    suspend fun list(query: String, filter: Filter, sort: SortMode, tag: String? = null): List<Note> =
        withContext(Dispatchers.IO) {
            val where = StringBuilder(filter.sqlWhere())
            val args = mutableListOf<String>()
            if (tag != null) {
                // Cocokkan tag utuh: #work tidak boleh ikut menarik #homework.
                val escaped = tag.lowercase().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
                where.append(" AND (',' || LOWER(tags) || ',') LIKE ? ESCAPE '\\'")
                args += "%,$escaped,%"
            }
            val q = query.trim()
            if (q.isNotEmpty()) {
                where.append(" AND (LOWER(title) LIKE ? OR LOWER(plainText) LIKE ? OR LOWER(tags) LIKE ?)")
                val like = "%${q.lowercase()}%"
                args += like
                args += like
                args += like
            }
            val notes = mutableListOf<Note>()
            db.readableDatabase.query(
                "notes",
                null,
                where.toString(),
                args.toTypedArray(),
                null,
                null,
                null,
            ).use { cursor ->
                while (cursor.moveToNext()) notes += cursor.toNote()
            }
            notes.sortedWith(Sort.comparator(sort))
        }

    suspend fun get(uuid: String): Note? = withContext(Dispatchers.IO) {
        db.readableDatabase.query("notes", null, "uuid = ?", arrayOf(uuid), null, null, null).use {
            if (it.moveToFirst()) it.toNote() else null
        }
    }

    suspend fun upsert(note: Note): Note = withContext(Dispatchers.IO) {
        val id = db.upsert(note)
        note.copy(id = id)
    }

    /** Catatan baru yang belum ditulis ke database (dipakai sampai ada isi). */
    fun blank(): Note {
        val now = System.currentTimeMillis()
        return Note(
            uuid = UUID.randomUUID().toString(),
            createdAt = now,
            updatedAt = now,
        )
    }

    suspend fun duplicate(uuid: String): Note? = withContext(Dispatchers.IO) {
        val source = get(uuid) ?: return@withContext null
        val now = System.currentTimeMillis()
        val copy = source.copy(
            id = 0,
            uuid = UUID.randomUUID().toString(),
            title = if (source.title.isBlank()) "" else "${source.title} (salinan)",
            isPinned = false,
            isArchived = false,
            isTrashed = false,
            createdAt = now,
            updatedAt = now,
            trashedAt = null,
        )
        copy.copy(id = db.upsert(copy))
    }

    suspend fun delete(uuid: String) = withContext(Dispatchers.IO) {
        db.writableDatabase.delete("notes", "uuid = ?", arrayOf(uuid))
        Unit
    }

    suspend fun trash(uuid: String) = withContext(Dispatchers.IO) {
        val values = android.content.ContentValues().apply {
            put("isTrashed", 1)
            put("trashedAt", System.currentTimeMillis())
        }
        db.writableDatabase.update("notes", values, "uuid = ?", arrayOf(uuid))
        Unit
    }

    suspend fun emptyTrash(): Int = withContext(Dispatchers.IO) {
        db.writableDatabase.delete("notes", "isTrashed = 1", null)
    }

    suspend fun counts(): Counts = withContext(Dispatchers.IO) {
        val sql = """
            SELECT
                SUM(CASE WHEN isTrashed = 0 AND isArchived = 0 THEN 1 ELSE 0 END),
                SUM(CASE WHEN isTrashed = 0 AND isArchived = 0 AND isPinned = 1 THEN 1 ELSE 0 END),
                SUM(CASE WHEN isTrashed = 0 AND isArchived = 1 THEN 1 ELSE 0 END),
                SUM(CASE WHEN isTrashed = 1 THEN 1 ELSE 0 END)
            FROM notes
        """.trimIndent()
        db.readableDatabase.rawQuery(sql, null).use { cursor ->
            if (cursor.moveToFirst()) {
                Counts(cursor.getInt(0), cursor.getInt(1), cursor.getInt(2), cursor.getInt(3))
            } else {
                Counts()
            }
        }
    }

    suspend fun allTags(): List<String> = withContext(Dispatchers.IO) {
        val tags = sortedSetOf<String>()
        db.readableDatabase.query("notes", arrayOf("tags"), "isTrashed = 0", null, null, null, null).use {
            while (it.moveToNext()) {
                it.getString(0).split(",").map { tag -> tag.trim() }.filter { tag -> tag.isNotEmpty() }
                    .forEach { tag -> tags += tag }
            }
        }
        tags.toList()
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        db.writableDatabase.delete("notes", null, null)
        Unit
    }
}
