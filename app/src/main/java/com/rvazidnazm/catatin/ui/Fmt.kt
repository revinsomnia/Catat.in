package com.rvazidnazm.catatin.ui

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Fmt {

    fun snippet(text: String, max: Int = 110): String {
        val normalized = text.replace(Regex("\\s+"), " ").trim()
        if (normalized.length <= max) return normalized
        return normalized.take(max).trimEnd() + "…"
    }

    fun relative(now: Long, then: Long): String {
        val diff = (now - then).coerceAtLeast(0)
        val minutes = diff / 60_000
        val hours = diff / 3_600_000
        return when {
            diff < 60_000 -> "baru saja"
            minutes < 60 -> "$minutes menit lalu"
            hours < 24 -> "$hours jam lalu"
            hours < 48 -> "kemarin"
            else -> SimpleDateFormat("d MMM yyyy", Locale("id", "ID")).format(Date(then))
        }
    }

    fun plural(count: Int, word: String): String = "$count $word"
}
