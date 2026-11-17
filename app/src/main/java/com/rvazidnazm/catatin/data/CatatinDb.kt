package com.rvazidnazm.catatin.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class CatatinDb(context: Context) : SQLiteOpenHelper(context, NAME, null, VERSION), BackupStore {

    init {
        // Pindahkan database lama "nota.db" ke nama baru supaya catatan lama tidak hilang.
        val oldFile = context.getDatabasePath("nota.db")
        val newFile = context.getDatabasePath(NAME)
        if (oldFile.exists() && !newFile.exists()) {
            newFile.parentFile?.mkdirs()
            oldFile.renameTo(newFile)
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE notes (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                uuid TEXT NOT NULL UNIQUE,
                title TEXT NOT NULL DEFAULT '',
                content TEXT NOT NULL DEFAULT '',
                plainText TEXT NOT NULL DEFAULT '',
                tags TEXT NOT NULL DEFAULT '',
                isPinned INTEGER NOT NULL DEFAULT 0,
                isArchived INTEGER NOT NULL DEFAULT 0,
                isTrashed INTEGER NOT NULL DEFAULT 0,
                createdAt INTEGER NOT NULL,
                updatedAt INTEGER NOT NULL,
                trashedAt INTEGER
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX idx_notes_updated ON notes(updatedAt)")
        db.execSQL("CREATE INDEX idx_notes_flags ON notes(isTrashed, isArchived)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun upsert(note: Note): Long {
        val values = values(note)
        return if (note.id == 0L) {
            writableDatabase.insertWithOnConflict("notes", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        } else {
            writableDatabase.update("notes", values, "id = ?", arrayOf(note.id.toString()))
            note.id
        }
    }

    override fun all(): List<Note> {
        val notes = mutableListOf<Note>()
        readableDatabase.query("notes", null, null, null, null, null, "updatedAt DESC").use { cursor ->
            while (cursor.moveToNext()) notes += cursor.toNote()
        }
        return notes
    }

    override fun insertIfAbsent(note: Note): Boolean =
        writableDatabase.insertWithOnConflict("notes", null, values(note), SQLiteDatabase.CONFLICT_IGNORE) != -1L

    private fun values(note: Note) = ContentValues().apply {
        put("uuid", note.uuid)
        put("title", note.title)
        put("content", note.content)
        put("plainText", note.plainText)
        put("tags", note.tags.joinToString(","))
        put("isPinned", if (note.isPinned) 1 else 0)
        put("isArchived", if (note.isArchived) 1 else 0)
        put("isTrashed", if (note.isTrashed) 1 else 0)
        put("createdAt", note.createdAt)
        put("updatedAt", note.updatedAt)
        note.trashedAt?.let { put("trashedAt", it) } ?: putNull("trashedAt")
    }

    companion object {
        const val NAME = "catatin.db"
        const val VERSION = 1
    }
}

/** Pemetaan baris `notes` ke model, dipakai repository dan backup. */
internal fun Cursor.toNote(): Note = Note(
    id = getLong(getColumnIndexOrThrow("id")),
    uuid = getString(getColumnIndexOrThrow("uuid")),
    title = getString(getColumnIndexOrThrow("title")),
    content = getString(getColumnIndexOrThrow("content")),
    plainText = getString(getColumnIndexOrThrow("plainText")),
    tags = getString(getColumnIndexOrThrow("tags"))
        .split(",")
        .map { it.trim() }
        .filter { it.isNotEmpty() },
    isPinned = getInt(getColumnIndexOrThrow("isPinned")) == 1,
    isArchived = getInt(getColumnIndexOrThrow("isArchived")) == 1,
    isTrashed = getInt(getColumnIndexOrThrow("isTrashed")) == 1,
    createdAt = getLong(getColumnIndexOrThrow("createdAt")),
    updatedAt = getLong(getColumnIndexOrThrow("updatedAt")),
    trashedAt = getColumnIndexOrThrow("trashedAt").let { if (isNull(it)) null else getLong(it) },
)
