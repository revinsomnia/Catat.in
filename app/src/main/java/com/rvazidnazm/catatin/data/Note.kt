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

enum class Filter { ALL, FAVORITE, ARCHIVED, TRASH }

fun Filter.sqlWhere(): String = when (this) {
    Filter.ALL -> "1 = 1"
    Filter.FAVORITE -> "isTrashed = 0 AND isArchived = 0 AND isPinned = 1"
    Filter.ARCHIVED -> "isTrashed = 0 AND isArchived = 1"
    Filter.TRASH -> "isTrashed = 1"
}

data class Counts(val all: Int = 0, val favorite: Int = 0, val archived: Int = 0, val trash: Int = 0)

/** Judul yang tampil di daftar: kolom title, atau baris pertama isi bila title kosong. */
fun Note.displayTitle(): String {
    val explicit = title.trim()
    if (explicit.isNotEmpty()) return explicit
    val firstLine = plainText.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }
    return firstLine ?: "Tanpa judul"
}

/**
 * Catatan baru hanya disimpan kalau sudah ada isi nyata. Spasi/baris kosong saja
 * tidak dihitung; satu huruf, angka, simbol, judul, atau tag sudah cukup.
 */
fun hasSavableContent(title: String, content: String, tags: List<String>): Boolean =
    title.isNotBlank() || content.isNotBlank() || tags.any { it.isNotBlank() }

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
