package com.rvazidnazm.catatin.util

enum class MarkType { UNDERLINE, HIGHLIGHT, ALIGN_CENTER, ALIGN_RIGHT, ALIGN_JUSTIFY }

data class Mark(val type: MarkType, val start: Int, val end: Int)

data class Stripped(val text: String, val marks: List<Mark>)

/**
 * Markwon tidak punya padanan markdown untuk underline, highlight, dan perataan blok,
 * jadi sintaks HTML-nya diganti penanda karakter sebelum dirender, lalu rentangnya
 * dipetakan kembali ke span Android setelah render.
 */
object InlineMarks {

    // Zona Private Use Area: dulu \u000A bentrok dengan newline sehingga baris baru hilang.
    private const val S_UNDER = '\uE000'
    private const val E_UNDER = '\uE001'
    private const val S_MARK = '\uE002'
    private const val E_MARK = '\uE003'
    private const val S_CENTER = '\uE004'
    private const val E_CENTER = '\uE005'
    private const val S_RIGHT = '\uE006'
    private const val E_RIGHT = '\uE007'
    private const val S_JUSTIFY = '\uE008'
    private const val E_JUSTIFY = '\uE009'

    private val alignCenter = Regex("<p align=\"center\">([\\s\\S]*?)</p>", RegexOption.IGNORE_CASE)
    private val alignRight = Regex("<p align=\"right\">([\\s\\S]*?)</p>", RegexOption.IGNORE_CASE)
    private val alignJustify = Regex("<p align=\"justify\">([\\s\\S]*?)</p>", RegexOption.IGNORE_CASE)
    private val underline = Regex("<u>([\\s\\S]*?)</u>", RegexOption.IGNORE_CASE)
    private val highlight = Regex("<mark>([\\s\\S]*?)</mark>", RegexOption.IGNORE_CASE)

    fun toMarkup(markdown: String): String {
        var text = markdown
        text = alignCenter.replace(text) { "$S_CENTER${it.groupValues[1]}$E_CENTER" }
        text = alignRight.replace(text) { "$S_RIGHT${it.groupValues[1]}$E_RIGHT" }
        text = alignJustify.replace(text) { "$S_JUSTIFY${it.groupValues[1]}$E_JUSTIFY" }
        text = underline.replace(text) { "$S_UNDER${it.groupValues[1]}$E_UNDER" }
        text = highlight.replace(text) { "$S_MARK${it.groupValues[1]}$E_MARK" }
        return text
    }

    fun strip(markdown: String): Stripped {
        val markup = toMarkup(markdown)
        val out = StringBuilder(markup.length)
        val marks = mutableListOf<Mark>()
        val stack = ArrayDeque<Pair<MarkType, Int>>()

        for (char in markup) {
            val type = startType(char)
            if (type != null) {
                stack.addLast(type to out.length)
                continue
            }
            val endType = endType(char)
            if (endType != null) {
                val index = stack.indexOfLast { it.first == endType }
                if (index >= 0) {
                    val (foundType, start) = stack.removeAt(index)
                    marks += Mark(foundType, start, out.length)
                }
                continue
            }
            out.append(char)
        }

        marks.sortWith(compareBy<Mark> { it.start }.thenBy { it.type.ordinal }.thenByDescending { it.end })
        return Stripped(out.toString(), marks)
    }

    private fun startType(char: Char): MarkType? = when (char) {
        S_UNDER -> MarkType.UNDERLINE
        S_MARK -> MarkType.HIGHLIGHT
        S_CENTER -> MarkType.ALIGN_CENTER
        S_RIGHT -> MarkType.ALIGN_RIGHT
        S_JUSTIFY -> MarkType.ALIGN_JUSTIFY
        else -> null
    }

    private fun endType(char: Char): MarkType? = when (char) {
        E_UNDER -> MarkType.UNDERLINE
        E_MARK -> MarkType.HIGHLIGHT
        E_CENTER -> MarkType.ALIGN_CENTER
        E_RIGHT -> MarkType.ALIGN_RIGHT
        E_JUSTIFY -> MarkType.ALIGN_JUSTIFY
        else -> null
    }
}
