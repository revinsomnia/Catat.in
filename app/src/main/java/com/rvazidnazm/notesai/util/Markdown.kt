package com.rvazidnazm.notesai.util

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
    private val emphasis = Regex("\\*\\*|__|~~|`|\\*|_")

    fun toPlainText(markdown: String): String {
        var text = markdown.replace("\r\n", "\n")
        text = text.replace(fencedCode) { it.groupValues[1] }
        text = text.replace(image) { it.groupValues[1] }
        text = text.replace(link) { it.groupValues[1] }
        text = text.replace(htmlTag, "")
        text = text.replace(emphasis, "")
        text = text.lineSequence().joinToString("\n") { line ->
            line.replace(taskMarker, "")
                .replace(bulletMarker, "")
                .replace(orderedMarker, "")
                .replace(headingMarker, "")
                .replace(quoteMarker, "")
                .trimEnd()
        }
        return text.trim()
    }
}
