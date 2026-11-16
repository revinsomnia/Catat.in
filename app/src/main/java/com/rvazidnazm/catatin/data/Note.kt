package com.rvazidnazm.catatin.data

data class Note(
    val id: Long = 0,
    val uuid: String = "",
    val title: String = "",
    val content: String = "",
    val plainText: String = "",
    val tags: List<String> = emptyList(),
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isTrashed: Boolean = false,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val trashedAt: Long? = null,
)

enum class SortMode { UPDATED_DESC, UPDATED_ASC, CREATED_DESC, TITLE_ASC }

enum class Filter { ALL, ARCHIVED, TRASH }

data class Counts(val all: Int = 0, val archived: Int = 0, val trash: Int = 0)

/** Judul yang tampil di daftar: kolom title, atau baris pertama isi bila title kosong. */
fun Note.displayTitle(): String {
    val explicit = title.trim()
    if (explicit.isNotEmpty()) return explicit
    val firstLine = plainText.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }
    return firstLine ?: "Tanpa judul"
}

object Sort {
    fun comparator(mode: SortMode): Comparator<Note> {
        val byMode = when (mode) {
            SortMode.UPDATED_DESC -> compareByDescending<Note> { it.updatedAt }
            SortMode.UPDATED_ASC -> compareBy<Note> { it.updatedAt }
            SortMode.CREATED_DESC -> compareByDescending<Note> { it.createdAt }
            SortMode.TITLE_ASC -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.displayTitle() }
        }
        val pinnedFirst = compareByDescending<Note> { it.isPinned }
        return pinnedFirst.then(byMode)
    }
}
