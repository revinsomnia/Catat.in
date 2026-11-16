package com.rvazidnazm.notesai.util

import android.content.Context
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.AlignmentSpan
import android.text.style.BackgroundColorSpan
import android.text.style.UnderlineSpan
import androidx.core.content.ContextCompat
import com.rvazidnazm.notesai.R
import io.noties.markwon.Markwon
import io.noties.markwon.ext.strikethrough.StrikethroughPlugin
import io.noties.markwon.ext.tables.TablePlugin
import io.noties.markwon.ext.tasklist.TaskListPlugin
import io.noties.markwon.html.HtmlPlugin
import io.noties.markwon.image.ImagesPlugin
import io.noties.markwon.image.file.FileSchemeHandler
import io.noties.markwon.linkify.LinkifyPlugin

object MarkwonFactory {

    fun create(context: Context): Markwon =
        Markwon.builder(context)
            .usePlugin(HtmlPlugin.create())
            .usePlugin(
                ImagesPlugin.create { plugin ->
                    plugin.addSchemeHandler(FileSchemeHandler.create())
                },
            )
            .usePlugin(LinkifyPlugin.create())
            .usePlugin(StrikethroughPlugin.create())
            .usePlugin(TablePlugin.create(context))
            .usePlugin(TaskListPlugin.create(context))
            .build()

    /** Render markdown + span underline/highlight/align yang tidak dikenal Markwon. */
    fun render(markwon: Markwon, markdown: String, context: Context): CharSequence {
        // Path `images/...` di markdown relatif; Markwon butuh file:// absolut.
        val resolved = markdown.replace(
            "](images/",
            "](file://${context.filesDir.absolutePath}/images/",
        )
        val stripped = InlineMarks.strip(resolved)
        val builder = SpannableStringBuilder(markwon.toMarkdown(stripped.text))
        val highlight = ContextCompat.getColor(context, R.color.accent_soft)

        for (mark in stripped.marks) {
            val start = mark.start.coerceIn(0, builder.length)
            val end = mark.end.coerceIn(start, builder.length)
            if (start == end) continue
            val span: Any = when (mark.type) {
                MarkType.UNDERLINE -> UnderlineSpan()
                MarkType.HIGHLIGHT -> BackgroundColorSpan(highlight)
                MarkType.ALIGN_CENTER -> AlignmentSpan.Standard(Layout.Alignment.ALIGN_CENTER)
                MarkType.ALIGN_RIGHT -> AlignmentSpan.Standard(Layout.Alignment.ALIGN_OPPOSITE)
                MarkType.ALIGN_JUSTIFY -> AlignmentSpan.Standard(Layout.Alignment.ALIGN_NORMAL)
            }
            builder.setSpan(span, start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return builder
    }
}
