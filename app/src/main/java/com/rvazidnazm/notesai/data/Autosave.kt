package com.rvazidnazm.notesai.data

/**
 * Penunda simpan isi catatan. Hanya isi terakhir yang disimpan, dan simpan yang
 * tertunda dibatalkan saat [bumpGeneration] dipanggil (mis. pindah catatan).
 */
class Autosave(
    private val save: (String) -> Unit,
    private val delayMs: Long = 400,
    private val main: (Long, () -> Unit) -> Any,
    private val cancel: (Any) -> Unit,
) {
    private var pending: String? = null
    private var token: Any? = null
    private var scheduledGeneration = 0

    var generation: Int = 0
        private set

    fun schedule(content: String) {
        pending = content
        scheduledGeneration = generation
        token?.let(cancel)
        token = main(delayMs) {
            token = null
            if (generation == scheduledGeneration) savePending()
        }
    }

    fun flush() {
        token?.let(cancel)
        token = null
        if (generation == scheduledGeneration) savePending()
    }

    /** Dipakai saat catatan aktif berganti: simpanan tertunda milik catatan lama dibuang. */
    fun bumpGeneration() {
        generation += 1
        scheduledGeneration = generation
        token?.let(cancel)
        token = null
        pending = null
    }

    private fun savePending() {
        val content = pending ?: return
        pending = null
        save(content)
    }
}
