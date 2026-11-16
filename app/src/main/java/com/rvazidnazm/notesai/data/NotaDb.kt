package com.rvazidnazm.notesai.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class NotaDb(context: Context) : SQLiteOpenHelper(context, NAME, null, VERSION) {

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
        val values = ContentValues().apply {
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
        return if (note.id == 0L) {
            writableDatabase.insert("notes", null, values)
        } else {
            writableDatabase.update("notes", values, "id = ?", arrayOf(note.id.toString()))
            note.id
        }
    }

    companion object {
        const val NAME = "nota.db"
        const val VERSION = 1
    }
}
