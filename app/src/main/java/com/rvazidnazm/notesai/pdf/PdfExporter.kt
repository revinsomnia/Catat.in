package com.rvazidnazm.notesai.pdf

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.view.View
import android.widget.TextView
import com.rvazidnazm.notesai.util.MarkwonFactory
import java.io.OutputStream

/** Ekspor catatan markdown ke PDF A4 (595 x 842 pt) memakai render Markwon. */
object PdfExporter {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 40
    private const val HEADER_HEIGHT = 56

    /** Rentang baris layout per halaman. Dipisah agar bisa diuji tanpa Android. */
    fun paginate(lineCount: Int, lineHeight: Int, pageHeight: Int): List<IntRange> {
        if (lineCount <= 0) return emptyList()
        val perPage = (pageHeight / lineHeight.coerceAtLeast(1)).coerceAtLeast(1)
        return (0 until lineCount step perPage).map { start ->
            start until minOf(start + perPage, lineCount)
        }
    }

    fun export(
        context: Context,
        title: String,
        tags: List<String>,
        markdown: String,
        out: OutputStream,
    ) {
        val contentWidth = PAGE_WIDTH - MARGIN * 2
        val bodyHeight = PAGE_HEIGHT - MARGIN * 2 - HEADER_HEIGHT

        val view = TextView(context).apply {
            setTextColor(Color.BLACK)
            textSize = 11f
            setText(MarkwonFactory.render(MarkwonFactory.create(context), markdown, context))
        }
        view.measure(
            View.MeasureSpec.makeMeasureSpec(contentWidth, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        view.layout(0, 0, contentWidth, view.measuredHeight)
        val layout = view.layout

        val pages = if (layout == null || layout.lineCount == 0) {
            listOf(0..0)
        } else {
            splitByHeight(layout, bodyHeight)
        }

        val titlePaint = TextPaint().apply {
            color = Color.BLACK
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val metaPaint = TextPaint().apply {
            color = Color.DKGRAY
            textSize = 9f
        }

        val document = PdfDocument()
        try {
            pages.forEachIndexed { index, range ->
                val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, index + 1).create()
                val page = document.startPage(info)
                val canvas = page.canvas
                drawHeader(canvas, title, tags, index + 1, pages.size, titlePaint, metaPaint)

                if (layout != null && layout.lineCount > 0) {
                    val offset = layout.getLineTop(range.first)
                    canvas.save()
                    canvas.translate(MARGIN.toFloat(), (MARGIN + HEADER_HEIGHT - offset).toFloat())
                    canvas.clipRect(0f, offset.toFloat(), contentWidth.toFloat(), (offset + bodyHeight).toFloat())
                    layout.draw(canvas)
                    canvas.restore()
                }

                document.finishPage(page)
            }
            document.writeTo(out)
        } finally {
            document.close()
        }
    }

    private fun splitByHeight(layout: android.text.Layout, bodyHeight: Int): List<IntRange> {
        val pages = mutableListOf<IntRange>()
        var start = 0
        var used = 0
        for (line in 0 until layout.lineCount) {
            val lineHeight = layout.getLineBottom(line) - layout.getLineTop(line)
            if (used + lineHeight > bodyHeight && line > start) {
                pages += start until line
                start = line
                used = 0
            }
            used += lineHeight
        }
        if (start < layout.lineCount) pages += start until layout.lineCount
        return pages
    }

    private fun drawHeader(
        canvas: Canvas,
        title: String,
        tags: List<String>,
        page: Int,
        total: Int,
        titlePaint: Paint,
        metaPaint: Paint,
    ) {
        val heading = title.ifBlank { "Catatan" }
        canvas.drawText(heading.take(70), MARGIN.toFloat(), (MARGIN + 18).toFloat(), titlePaint)
        val meta = buildString {
            if (tags.isNotEmpty()) append(tags.joinToString(" ") { "#$it" }).append("   ")
            append("$page/$total")
        }
        canvas.drawText(meta, MARGIN.toFloat(), (MARGIN + 34).toFloat(), metaPaint)
        canvas.drawLine(
            MARGIN.toFloat(),
            (MARGIN + HEADER_HEIGHT - 10).toFloat(),
            (PAGE_WIDTH - MARGIN).toFloat(),
            (MARGIN + HEADER_HEIGHT - 10).toFloat(),
            metaPaint,
        )
    }
}
