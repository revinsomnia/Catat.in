package com.rvazidnazm.catatin.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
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
        content = "Teks $uuid\n\n![](images/a.png)",
        plainText = "Teks $uuid",
        tags = listOf("kerja/proyek"),
        createdAt = 1,
        updatedAt = 2,
    )

    private fun tempDir(prefix: String): File =
        Files.createTempDirectory(prefix).toFile().apply { mkdirs() }

    @Test
    fun `round trip keeps notes, tags and images`() {
        val sourceImages = File(tempDir("catatin-src"), "images").apply { mkdirs() }
        File(sourceImages, "a.png").writeBytes(byteArrayOf(1, 2, 3))

        val source = FakeStore(mutableListOf(note("u1"), note("u2")))
        val zip = ByteArrayOutputStream()
        BackupManager.export(store = source, imagesDir = sourceImages, out = zip)

        val targetImages = File(tempDir("catatin-dst"), "images").apply { mkdirs() }
        val target = FakeStore()
        val result = BackupManager.import(
            store = target,
            imagesDir = targetImages,
            input = ByteArrayInputStream(zip.toByteArray()),
        )

        assertEquals(2, result.imported)
        assertEquals(0, result.skipped)
        assertEquals(listOf("u1", "u2"), target.snapshot().map { it.uuid })
        assertEquals(listOf("kerja/proyek"), target.snapshot()[0].tags)
        assertTrue(File(targetImages, "a.png").exists())
        assertTrue(target.snapshot()[0].content.contains("images/a.png"))
    }

    @Test
    fun `importing the same backup twice skips duplicates`() {
        val sourceImages = File(tempDir("catatin-src2"), "images").apply { mkdirs() }
        val source = FakeStore(mutableListOf(note("u1"), note("u2")))
        val zip = ByteArrayOutputStream()
        BackupManager.export(source, sourceImages, zip)
        val bytes = zip.toByteArray()

        val targetImages = File(tempDir("catatin-dst2"), "images").apply { mkdirs() }
        val target = FakeStore()
        BackupManager.import(target, targetImages, ByteArrayInputStream(bytes))
        val second = BackupManager.import(target, targetImages, ByteArrayInputStream(bytes))

        assertEquals(0, second.imported)
        assertEquals(2, second.skipped)
        assertEquals(2, target.snapshot().size)
    }

    @Test
    fun `json from another app is rejected`() {
        val zip = ByteArrayOutputStream()
        ZipOutputStream(zip).use { output ->
            output.putNextEntry(ZipEntry("notes.json"))
            output.write("""{"app":"lain","notes":[]}""".toByteArray())
            output.closeEntry()
        }
        val images = File(tempDir("catatin-dst3"), "images").apply { mkdirs() }

        assertThrows(IllegalArgumentException::class.java) {
            BackupManager.import(FakeStore(), images, ByteArrayInputStream(zip.toByteArray()))
        }
    }
}
