package com.rvazidnazm.notesai.data

import org.junit.Assert.assertEquals
import org.junit.Test

class AutosaveTest {

    private class FakeScheduler {
        var task: (() -> Unit)? = null
        val token = Any()
        fun post(ms: Long, block: () -> Unit): Any {
            task = block
            return token
        }
        fun cancel(any: Any) { task = null }
        fun run() { task?.invoke() }
    }

    private fun autosave(scheduler: FakeScheduler, save: (String) -> Unit) =
        Autosave(save = save, delayMs = 400, main = scheduler::post, cancel = scheduler::cancel)

    @Test
    fun `only the last scheduled content is saved`() {
        val saved = mutableListOf<String>()
        val scheduler = FakeScheduler()
        val autosave = autosave(scheduler) { saved += it }

        autosave.schedule("pertama")
        autosave.schedule("kedua")
        scheduler.run()

        assertEquals(listOf("kedua"), saved)
    }

    @Test
    fun `flush saves pending content immediately`() {
        val saved = mutableListOf<String>()
        val scheduler = FakeScheduler()
        val autosave = autosave(scheduler) { saved += it }

        autosave.schedule("isi")
        autosave.flush()

        assertEquals(listOf("isi"), saved)
    }

    @Test
    fun `flush without pending content does nothing`() {
        val saved = mutableListOf<String>()
        val autosave = autosave(FakeScheduler()) { saved += it }

        autosave.flush()

        assertEquals(emptyList<String>(), saved)
    }

    @Test
    fun `bumping generation cancels the pending save`() {
        val saved = mutableListOf<String>()
        val scheduler = FakeScheduler()
        val autosave = autosave(scheduler) { saved += it }

        autosave.schedule("catatan lama")
        autosave.bumpGeneration()
        scheduler.run()

        assertEquals(emptyList<String>(), saved)
    }

    @Test
    fun `a save whose generation changed is dropped`() {
        val saved = mutableListOf<String>()
        val scheduler = FakeScheduler()
        val autosave = autosave(scheduler) { saved += it }

        autosave.schedule("isi")
        val token = autosave.generation
        autosave.bumpGeneration()
        autosave.flush()

        assertEquals(emptyList<String>(), saved)
        assertEquals(token + 1, autosave.generation)
    }
}
