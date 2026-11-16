package com.rvazidnazm.notesai.util

/** Operasi sisip markdown untuk toolbar editor. Hasil: teks baru + offset caret. */
object MarkdownInserts {

    fun wrap(selection: String, left: String, right: String = left): Pair<String, Int> =
        left + selection + right to left.length

    fun prefixLine(line: String, prefix: String): Pair<String, Int> = prefix + line to prefix.length

    fun link(selection: String, url: String): String =
        if (selection.isBlank()) "[$url]($url)" else "[$selection]($url)"

    fun align(paragraph: String, align: String): String = "<p align=\"$align\">$paragraph</p>"
}
