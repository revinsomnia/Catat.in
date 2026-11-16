package com.rvazidnazm.notesai.pdf

import org.junit.Assert.assertEquals
import org.junit.Test

class PdfExporterTest {

    @Test
    fun `paginate splits lines into full pages without loss`() {
        val pages = PdfExporter.paginate(lineCount = 100, lineHeight = 16, pageHeight = 160)

        assertEquals(10, pages.size)
        assertEquals(0, pages.first().first)
        assertEquals(99, pages.last().last)
        assertEquals(100, pages.sumOf { it.count() })
        pages.zipWithNext().forEach { (current, next) ->
            assertEquals(current.last + 1, next.first)
        }
    }

    @Test
    fun `last page may hold fewer lines`() {
        val pages = PdfExporter.paginate(lineCount = 25, lineHeight = 16, pageHeight = 160)

        assertEquals(3, pages.size)
        assertEquals(5, pages.last().count())
    }

    @Test
    fun `line taller than page still gets its own page`() {
        val pages = PdfExporter.paginate(lineCount = 3, lineHeight = 20, pageHeight = 10)

        assertEquals(3, pages.size)
        assertEquals(listOf(0, 1, 2), pages.map { it.first })
    }

    @Test
    fun `empty content has no pages`() {
        assertEquals(0, PdfExporter.paginate(lineCount = 0, lineHeight = 16, pageHeight = 160).size)
    }
}
