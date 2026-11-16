package com.rvazidnazm.notesai.util

import org.junit.Assert.assertEquals
import org.junit.Test

class InlineMarksTest {

    @Test
    fun `underline and highlight markers become ranges`() {
        val result = InlineMarks.strip("<u>satu</u> dan <mark>dua</mark>")

        assertEquals("satu dan dua", result.text)
        assertEquals(listOf(Mark(MarkType.UNDERLINE, 0, 4), Mark(MarkType.HIGHLIGHT, 9, 12)), result.marks)
    }

    @Test
    fun `nested inline marks keep both ranges`() {
        val result = InlineMarks.strip("<u><mark>penting</mark></u>")

        assertEquals("penting", result.text)
        assertEquals(
            listOf(Mark(MarkType.UNDERLINE, 0, 7), Mark(MarkType.HIGHLIGHT, 0, 7)),
            result.marks,
        )
    }

    @Test
    fun `paragraph alignment becomes a block range`() {
        val result = InlineMarks.strip("awal\n<p align=\"center\">tengah</p>\nakhir")

        assertEquals("awal\ntengah\nakhir", result.text)
        assertEquals(listOf(Mark(MarkType.ALIGN_CENTER, 5, 11)), result.marks)
    }

    @Test
    fun `plain markdown without marks is untouched`() {
        val result = InlineMarks.strip("**tebal** dan `kode`")

        assertEquals("**tebal** dan `kode`", result.text)
        assertEquals(emptyList<Mark>(), result.marks)
    }
}
