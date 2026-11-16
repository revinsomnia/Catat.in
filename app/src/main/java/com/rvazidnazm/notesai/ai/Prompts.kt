package com.rvazidnazm.notesai.ai

enum class AiAction { PARAPHRASE, EXPAND, SUMMARIZE, CUSTOM }

object Prompts {

    fun system(action: AiAction): String = when (action) {
        AiAction.PARAPHRASE ->
            "Kamu editor bahasa Indonesia. Tulis ulang teks pengguna dengan makna sama, lebih rapi dan mengalir. " +
                "Balas hanya teks hasil dalam markdown, tanpa pembuka atau penjelasan."
        AiAction.EXPAND ->
            "Kamu penulis catatan berbahasa Indonesia. Kembangkan teks pengguna menjadi lebih lengkap dan terstruktur " +
                "dengan markdown. Jangan menambah fakta yang tidak ada. Balas hanya hasilnya."
        AiAction.SUMMARIZE ->
            "Kamu perangkum catatan. Ringkas teks pengguna menjadi poin-poin markdown yang padat dan setia pada isi. " +
                "Balas hanya ringkasannya."
        AiAction.CUSTOM ->
            "Kamu asisten penulis catatan berbahasa Indonesia. Ikuti instruksi pengguna. " +
                "Balas hanya hasil dalam markdown, tanpa pembuka atau penjelasan."
    }

    fun user(
        noteTitle: String,
        noteText: String,
        selection: String?,
        custom: String?,
    ): String {
        val target = selection?.takeIf { it.isNotBlank() } ?: noteText
        val builder = StringBuilder()
        if (noteTitle.isNotBlank()) builder.append("Judul catatan: ").append(noteTitle).append("\n\n")
        builder.append("Teks:\n").append(target.trim())
        if (!custom.isNullOrBlank()) builder.append("\n\nInstruksi: ").append(custom.trim())
        return builder.toString()
    }
}
