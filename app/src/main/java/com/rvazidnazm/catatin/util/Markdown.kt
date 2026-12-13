package com.rvazidnazm.catatin.util

/** Konversi markdown ke teks polos: untuk cuplikan daftar, pencarian, dan hitung karakter. */
object Markdown {

    private val fencedCode = Regex("```[a-zA-Z0-9_+-]*\\n?([\\s\\S]*?)```")
    private val image = Regex("!\\[([^\\]]*)]\\([^)]*\\)")
    private val link = Regex("\\[([^\\]]*)]\\([^)]*\\)")
    private val htmlTag = Regex("<[^>]+>")
    private val taskMarker = Regex("^\\s*[-*+]\\s+\\[[ xX]]\\s?")
    private val bulletMarker = Regex("^\\s*[-*+]\\s+")
    private val orderedMarker = Regex("^\\s*\\d+\\.\\s+")
    private val headingMarker = Regex("^\\s{0,3}#{1,6}\\s+")
    private val quoteMarker = Regex("^\\s*>\\s?")
    // Hanya penanda berpasangan yang dibuang; simbol tunggal (snake_case, 2*3) dibiarkan.
    private val boldOrUnderline = Regex("\\*\\*(.+?)\\*\\*|__(.+?)__")
    private val strike = Regex("~~(.+?)~~")
    private val inlineCode = Regex("`([^`]+)`")
    private val cellSep = Regex("^:{1,3}:$")

    /** Baris `| a | b |` jadi `a — b`; baris pemisah `|---|---|` dibuang. */
    private fun tableRowToText(line: String): String {
        val trimmed = line.trim()
        if (!trimmed.startsWith("|")) return trimmed
        // buang pipa awal dan akhir
        val middle = trimmed.trimStart().trimEnd().substring(1, trimmed.length - 1)
        val cells = middle.split('|').map { it.trim() }
        // kalau semua sel kosong atau hanya pemisah, kembalikan kosong
        if (cells.all { it.isEmpty() || it.matches(cellSep) }) return ""
        // filter sel non-empty dan gabung dengan —
        val terms = cells.filter { it.isNotEmpty() }
        if (terms.isEmpty()) return ""
        return terms.joinToString(" — ")
    }

    /** Buang penanda format berpasangan, sisakan simbol biasa seperti `_` dan `*`. */
    fun stripEmphasis(text: String): String = text
        .replace(boldOrUnderline) { it.groupValues[1].ifEmpty { it.groupValues[2] } }
        .replace(strike, "$1")
        .replace(inlineCode, "$1")

    fun toPlainText(markdown: String): String {
        var text = markdown.replace("\r\n", "\n")
        text = text.replace(fencedCode) { it.groupValues[1] }
        text = text.replace(image) { it.groupValues[1] }
        text = text.replace(link) { it.groupValues[1] }
        text = text.replace(htmlTag, "")
        // proses baris per baris: tabel dibuang, sisa marker dibuang
        text = text.lineSequence().joinToString("\n") { line ->
            // kalau baris dimulai dengan |, konversi ke teks biasa
            if (line.trimStart().startsWith("|")) {
                tableRowToText(line)
            } else {
                line
                    .replace(taskMarker, "")
                    .replace(bulletMarker, "")
                    .replace(orderedMarker, "")
                    .replace(headingMarker, "")
                    .replace(quoteMarker, "")
                    .trimEnd()
            }
        }
        return stripEmphasis(text).trim()
    }

    /** Hasil AI: teks biasa. Buang penanda judul/kutip/tebal, biarkan simbol yang ditulis sengaja. */
    fun stripAiMarkdown(text: String): String = stripEmphasis(
        text.replace("\r\n", "\n").lineSequence().joinToString("\n") { line ->
            line.replace(headingMarker, "").replace(quoteMarker, "").trimEnd()
        },
    ).trim()
}
