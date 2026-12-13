package com.rvazidnazm.catatin.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteContentTest {

    @Test
    fun `empty note is not savable`() {
        assertFalse(hasSavableContent(title = "", content = "", tags = emptyList()))
    }

    @Test
    fun `whitespace and newlines alone are not savable`() {
        assertFalse(hasSavableContent(title = "   ", content = "\n\n\t  \n", tags = emptyList()))
    }

    @Test
    fun `single letter is savable`() {
        assertTrue(hasSavableContent(title = "", content = "a", tags = emptyList()))
    }

    @Test
    fun `single digit is savable`() {
        assertTrue(hasSavableContent(title = "", content = "7", tags = emptyList()))
    }

    @Test
    fun `single symbol is savable`() {
        assertTrue(hasSavableContent(title = "", content = "-", tags = emptyList()))
    }

    @Test
    fun `title alone is savable`() {
        assertTrue(hasSavableContent(title = "Rencana", content = "", tags = emptyList()))
    }

    @Test
    fun `tag alone is savable`() {
        assertTrue(hasSavableContent(title = "", content = "", tags = listOf("kerja")))
    }

    @Test
    fun `blank tag does not count as content`() {
        assertFalse(hasSavableContent(title = "", content = "", tags = listOf("  ")))
    }
}
