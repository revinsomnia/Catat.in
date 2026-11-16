package com.rvazidnazm.notesai.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class FmtTest {

    @Test
    fun `snippet collapses whitespace and truncates with ellipsis`() {
        val long = "kata ".repeat(40)

        val result = Fmt.snippet(long, 20)

        assertEquals(true, result.endsWith("…"))
        assertEquals(true, result.length <= 21)
        assertEquals(true, result.startsWith("kata"))
    }

    @Test
    fun `snippet keeps short text intact`() {
        assertEquals("halo dunia", Fmt.snippet("  halo   dunia  ", 20))
    }

    @Test
    fun `relative labels`() {
        val now = 1_000_000_000_000L
        assertEquals("baru saja", Fmt.relative(now, now - 5_000))
        assertEquals("3 menit lalu", Fmt.relative(now, now - 3 * 60_000))
        assertEquals("2 jam lalu", Fmt.relative(now, now - 2 * 3_600_000))
        assertEquals("kemarin", Fmt.relative(now, now - 30 * 3_600_000))
    }

    @Test
    fun `relative older than yesterday shows a date`() {
        val now = 1_700_000_000_000L
        val result = Fmt.relative(now, now - 5L * 24 * 3_600_000)

        assertEquals(false, result.contains("lalu"))
        assertEquals(true, result.any { it.isDigit() })
    }
}
