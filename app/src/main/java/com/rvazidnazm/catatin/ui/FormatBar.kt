package com.rvazidnazm.catatin.ui

import android.util.TypedValue
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.rvazidnazm.catatin.R
import com.rvazidnazm.catatin.util.MarkdownInserts

/** Tombol format markdown untuk editor. Semua aksi bekerja pada seleksi atau baris kursor. */
object FormatBar {

    fun attach(bar: LinearLayout, editor: EditText, onLink: () -> Unit, onImage: () -> Unit) {
        bar.removeAllViews()

        fun button(label: String, action: () -> Unit) {
            val text = ContextCompat.getColor(bar.context, R.color.brand_primary)
            val button = TextView(bar.context).apply {
                this.text = label
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setTextColor(text)
                gravity = Gravity.CENTER
                setPadding(22, 8, 22, 8)
                isClickable = true
                isFocusable = true
                background = ContextCompat.getDrawable(bar.context, R.drawable.bg_format_button)
                setOnClickListener {
                    action()
                    editor.requestFocus()
                }
            }
            bar.addView(button)
        }

        button("B") { wrap(editor, "**") }
        button("I") { wrap(editor, "*") }
        button("S") { wrap(editor, "~~") }
        button("U") { wrap(editor, "<u>", "</u>") }
        button("H") { wrap(editor, "<mark>", "</mark>") }
        button("H1") { prefix(editor, "# ") }
        button("H2") { prefix(editor, "## ") }
        button("H3") { prefix(editor, "### ") }
        button("•") { prefix(editor, "- ") }
        button("1.") { prefix(editor, "1. ") }
        button("☑") { prefix(editor, "- [ ] ") }
        button("❝") { prefix(editor, "> ") }
        button("</>") { wrap(editor, "`") }
        button("Taut") { onLink() }
        button("Gambar") { onImage() }
        button("Kiri") { align(editor, "left") }
        button("Tengah") { align(editor, "center") }
        button("Kanan") { align(editor, "right") }
    }

    private fun selection(editor: EditText): Pair<Int, Int> {
        val start = editor.selectionStart.coerceAtLeast(0)
        val end = editor.selectionEnd.coerceAtLeast(0)
        return minOf(start, end) to maxOf(start, end)
    }

    private fun wrap(editor: EditText, left: String, right: String = left) {
        val (start, end) = selection(editor)
        val selected = editor.text.substring(start, end)
        val (text, caret) = MarkdownInserts.wrap(selected, left, right)
        editor.text.replace(start, end, text)
        editor.setSelection((start + caret).coerceAtMost(editor.text.length))
    }

    private fun prefix(editor: EditText, prefix: String) {
        val position = editor.selectionStart.coerceAtLeast(0)
        val text = editor.text
        val lineStart = if (position == 0) 0 else text.lastIndexOf('\n', position - 1) + 1
        val lineEnd = text.indexOf('\n', lineStart).let { if (it < 0) text.length else it }
        val line = text.substring(lineStart, lineEnd)

        if (line.startsWith(prefix)) {
            text.delete(lineStart, lineStart + prefix.length)
            editor.setSelection((position - prefix.length).coerceAtLeast(lineStart))
        } else {
            val (newLine, caret) = MarkdownInserts.prefixLine(line, prefix)
            text.replace(lineStart, lineEnd, newLine)
            val offset = (position - lineStart).coerceAtLeast(0)
            editor.setSelection((lineStart + caret + offset).coerceAtMost(editor.text.length))
        }
    }

    private fun align(editor: EditText, alignment: String) {
        val (selectionStart, selectionEnd) = selection(editor)
        val text = editor.text
        var start = selectionStart
        var end = selectionEnd

        if (start == end) {
            start = if (start == 0) 0 else text.lastIndexOf('\n', start - 1) + 1
            end = text.indexOf('\n', start).let { if (it < 0) text.length else it }
        }

        val wrapped = MarkdownInserts.align(text.substring(start, end), alignment)
        text.replace(start, end, wrapped)
        editor.setSelection((start + wrapped.length).coerceAtMost(text.length))
    }
}
