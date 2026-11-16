package com.rvazidnazm.catatin.util

import org.junit.Assert.assertEquals
import org.junit.Test

class MarkdownTest {

    @Test
    fun `strips emphasis and inline code`() {
        assertEquals(
            "tebal miring coret kode",
            Markdown.toPlainText("**tebal** *miring* ~~coret~~ `kode`"),
        )
    }

    @Test
    fun `strips headings, lists, quotes and task markers`() {
        assertEquals(
            "judul\nsatu\nkedua\nkutipan\nkerja",
            Markdown.toPlainText("# judul\n- satu\n1. kedua\n> kutipan\n- [ ] kerja"),
        )
    }

    @Test
    fun `keeps link labels and image alt text`() {
        assertEquals(
            "lihat docs gambar",
            Markdown.toPlainText("lihat [docs](https://x.dev) ![gambar](images/a.png)"),
        )
    }

    @Test
    fun `drops code fences but keeps content`() {
        assertEquals("val a = 1", Markdown.toPlainText("```kotlin\nval a = 1\n```"))
    }

    @Test
    fun `strips html underline and highlight markers`() {
        assertEquals("penting", Markdown.toPlainText("<u><mark>penting</mark></u>"))
    }

    @Test
    fun `wrap selection with markers`() {
        assertEquals("**kata**" to 2, MarkdownInserts.wrap("kata", "**"))
        assertEquals("****" to 2, MarkdownInserts.wrap("", "**"))
    }

    @Test
    fun `prefix only affects the current line`() {
        assertEquals("# judul" to 2, MarkdownInserts.prefixLine("judul", "# "))
    }
}
