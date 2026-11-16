package com.rvazidnazm.catatin.data

import org.json.JSONArray
import org.json.JSONObject

/** Akses minimal yang dibutuhkan backup, supaya bisa diuji tanpa SQLite Android. */
interface BackupStore {
    fun all(): List<Note>
    /** true bila benar-benar disisipkan, false bila uuid sudah ada. */
    fun insertIfAbsent(note: Note): Boolean
}

data class ImportResult(val imported: Int, val skipped: Int)

fun Note.toJson(): JSONObject = JSONObject()
    .put("uuid", uuid)
    .put("title", title)
    .put("content", content)
    .put("plainText", plainText)
    .put("tags", JSONArray(tags))
    .put("isPinned", isPinned)
    .put("isArchived", isArchived)
    .put("isTrashed", isTrashed)
    .put("createdAt", createdAt)
    .put("updatedAt", updatedAt)
    .put("trashedAt", trashedAt ?: JSONObject.NULL)

fun noteFromJson(json: JSONObject): Note {
    val tags = mutableListOf<String>()
    val tagsJson = json.optJSONArray("tags")
    if (tagsJson != null) {
        for (index in 0 until tagsJson.length()) {
            tags += tagsJson.optString(index)
        }
    }
    val trashedAt = if (json.isNull("trashedAt")) null else json.optLong("trashedAt", 0L)
    return Note(
        id = 0,
        uuid = json.optString("uuid"),
        title = json.optString("title"),
        content = json.optString("content"),
        plainText = json.optString("plainText"),
        tags = tags.filter { it.isNotBlank() },
        isPinned = json.optBoolean("isPinned"),
        isArchived = json.optBoolean("isArchived"),
        isTrashed = json.optBoolean("isTrashed"),
        createdAt = json.optLong("createdAt"),
        updatedAt = json.optLong("updatedAt"),
        trashedAt = trashedAt,
    )
}
