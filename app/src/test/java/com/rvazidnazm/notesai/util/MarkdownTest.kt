package com.rvazidnazm.catatin.util

import org.junit.Assert.assertEquals
import org.junit.Test

class MarkdownTest {

    @Test
    fun `plain text keeps symbols that are not markdown pairs`() {
        assertEquals("pakai snake_case dan 2*3", Markdown.toPlainText("pakai snake_case dan 2*3"))
        assertEquals("harga 50% lebih murah", Markdown.toPlainText("harga 50% lebih murah"))
    }

    @Test
    fun `plain text strips paired markers`() {
        assertEquals("tebal miring coret kode", Markdown.toPlainText("**tebal** __miring__ ~~coret~~ `kode`"))
    }

    @Test
    fun `plain text strips block markers`() {
        assertEquals("Judul\nisi baris", Markdown.toPlainText("# Judul\n- isi baris"))
        assertEquals("kutipan", Markdown.toPlainText("> kutipan"))
        assertEquals("teks link", Markdown.toPlainText("[teks link](https://example.com)"))
    }

    @Test
    fun `ai output is plain text but keeps deliberate symbols`() {
        assertEquals("Judul\ntebal snake_case 2*3", Markdown.stripAiMarkdown("# Judul\n**tebal** snake_case 2*3"))
        assertEquals("- satu\n- dua", Markdown.stripAiMarkdown("- satu\n- dua"))
    }
}
