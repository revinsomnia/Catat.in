package com.rvazidnazm.notesai.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SortTest {

    private fun note(
        uuid: String,
        title: String = "",
        plainText: String = "",
        updatedAt: Long = 0,
        createdAt: Long = 0,
        pinned: Boolean = false,
    ) = Note(
        id = 0,
        uuid = uuid,
        title = title,
        content = "",
        plainText = plainText,
        tags = emptyList(),
        isPinned = pinned,
        isArchived = false,
        isTrashed = false,
        createdAt = createdAt,
        updatedAt = updatedAt,
        trashedAt = null,
    )

    @Test
    fun `pinned notes come first regardless of mode`() {
        val pinnedOld = note("a", updatedAt = 1, pinned = true)
        val freshUnpinned = note("b", updatedAt = 9)

        val sorted = listOf(freshUnpinned, pinnedOld).sortedWith(Sort.comparator(SortMode.UPDATED_DESC))

        assertEquals(listOf("a", "b"), sorted.map { it.uuid })
    }

    @Test
    fun `updated desc orders by updatedAt descending`() {
        val older = note("a", updatedAt = 1)
        val newer = note("b", updatedAt = 5)

        val sorted = listOf(older, newer).sortedWith(Sort.comparator(SortMode.UPDATED_DESC))

        assertEquals(listOf("b", "a"), sorted.map { it.uuid })
    }

    @Test
    fun `created desc orders by createdAt descending`() {
        val older = note("a", createdAt = 1)
        val newer = note("b", createdAt = 5)

        val sorted = listOf(older, newer).sortedWith(Sort.comparator(SortMode.CREATED_DESC))

        assertEquals(listOf("b", "a"), sorted.map { it.uuid })
    }

    @Test
    fun `title asc falls back to first line of plainText and ignores case`() {
        val titled = note("a", title = "Zebra")
        val untitled = note("b", plainText = "\n  apel\nbaris kedua")
        val cased = note("c", title = "melon")

        val sorted = listOf(titled, untitled, cased).sortedWith(Sort.comparator(SortMode.TITLE_ASC))

        assertEquals(listOf("b", "c", "a"), sorted.map { it.uuid })
    }
}
