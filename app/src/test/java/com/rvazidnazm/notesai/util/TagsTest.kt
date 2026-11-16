package com.rvazidnazm.catatin.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TagsTest {

    @Test
    fun `normalize lowercases, trims and strips leading hash`() {
        assertEquals("kerja/proyek", Tags.normalize("#Kerja/ Proyek "))
    }

    @Test
    fun `normalize collapses empty segments and stray hashes`() {
        assertEquals("a/b", Tags.normalize("a//b//"))
        assertNull(Tags.normalize("#"))
        assertNull(Tags.normalize("   "))
    }

    @Test
    fun `parse splits comma separated input and dedupes`() {
        assertEquals(listOf("a/b", "c"), Tags.parse("a/b, c, A/B"))
    }

    @Test
    fun `toCsv round trips through parse`() {
        val tags = listOf("kerja/proyek", "ide")
        assertEquals(tags, Tags.parse(Tags.toCsv(tags)))
    }

    @Test
    fun `ancestors lists parent tags`() {
        assertEquals(listOf("kerja"), Tags.ancestors("kerja/proyek"))
        assertEquals(listOf("a", "a/b"), Tags.ancestors("a/b/c"))
        assertEquals(emptyList<String>(), Tags.ancestors("tunggal"))
    }

    @Test
    fun `leaf is the last segment`() {
        assertEquals("proyek", Tags.leaf("kerja/proyek"))
        assertEquals("tunggal", Tags.leaf("tunggal"))
    }
}
