package com.rvazidnazm.catatin.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupTest {

    private class FakeStore(private val notes: MutableList<Note> = mutableListOf()) : BackupStore {
        override fun all(): List<Note> = notes.toList()

        override fun insertIfAbsent(note: Note): Boolean {
            if (notes.any { it.uuid == note.uuid }) return false
            notes += note
            return true
        }

        fun snapshot(): List<Note> = notes.toList()
    }

    private fun note(uuid: String) = Note(
        uuid = uuid,
        title = "Judul $uuid",
        content = "Teks $uuid",
        plainText = "Teks $uuid",
        tags = listOf("kerja/proyek"),
        createdAt = 1,
        updatedAt = 2,
    )

    @Test
    fun `round trip keeps notes and tags`() {
        val source = FakeStore(mutableListOf(note("u1"), note("u2")))
        val zip = ByteArrayOutputStream()
        BackupManager.export(store = source, out = zip)

        val target = FakeStore()
        val result = BackupManager.import(store = target, input = ByteArrayInputStream(zip.toByteArray()))

        assertEquals(2, result.imported)
        assertEquals(0, result.skipped)
        assertEquals(listOf("u1", "u2"), target.snapshot().map { it.uuid })
        assertEquals(listOf("kerja/proyek"), target.snapshot()[0].tags)
    }

    @Test
    fun `importing the same backup twice skips duplicates`() {
        val source = FakeStore(mutableListOf(note("u1"), note("u2")))
        val zip = ByteArrayOutputStream()
        BackupManager.export(source, zip)
        val bytes = zip.toByteArray()

        val target = FakeStore()
        BackupManager.import(target, ByteArrayInputStream(bytes))
        val second = BackupManager.import(target, ByteArrayInputStream(bytes))

        assertEquals(0, second.imported)
        assertEquals(2, second.skipped)
        assertEquals(2, target.snapshot().size)
    }

    @Test
    fun `old backup with images entry still imports notes`() {
        val source = FakeStore(mutableListOf(note("u1")))
        val zip = ByteArrayOutputStream()
        ZipOutputStream(zip).use { output ->
            output.putNextEntry(ZipEntry("notes.json"))
            output.write(
                """{"app":"catatin","notes":[{"uuid":"u1","title":"Judul","content":"teks","plainText":"teks","tags":[],"isPinned":0,"isArchived":0,"isTrashed":0,"createdAt":1,"updatedAt":2}]}"""
                    .toByteArray(),
            )
            output.closeEntry()
            output.putNextEntry(ZipEntry("images/a.png"))
            output.write(byteArrayOf(1, 2, 3))
            output.closeEntry()
        }

        val target = FakeStore()
        val result = BackupManager.import(target, ByteArrayInputStream(zip.toByteArray()))

        assertEquals(1, result.imported)
        assertEquals(listOf("u1"), target.snapshot().map { it.uuid })
    }

    @Test
    fun `json from another app is rejected`() {
        val zip = ByteArrayOutputStream()
        ZipOutputStream(zip).use { output ->
            output.putNextEntry(ZipEntry("notes.json"))
            output.write("""{"app":"lain","notes":[]}""".toByteArray())
            output.closeEntry()
        }

        assertThrows(IllegalArgumentException::class.java) {
            BackupManager.import(FakeStore(), ByteArrayInputStream(zip.toByteArray()))
        }
    }
}
