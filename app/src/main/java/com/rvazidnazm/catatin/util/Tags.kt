package com.rvazidnazm.catatin.util

/**
 * Tag memakai hierarki dengan pemisah `/` (mis. `kerja/proyek`). Disimpan sebagai CSV di
 * kolom `tags`, jadi normalisasi dilakukan di satu tempat saja.
 */
object Tags {

    fun normalize(raw: String): String? {
        val cleaned = raw.trim().removePrefix("#").trim()
        if (cleaned.isEmpty()) return null
        val parts = cleaned.split('/')
            .map { it.trim().removePrefix("#").trim() }
            .filter { it.isNotEmpty() }
        if (parts.isEmpty()) return null
        return parts.joinToString("/").lowercase()
    }

    fun parse(csv: String): List<String> =
        csv.split(',').mapNotNull { normalize(it) }.distinct()

    fun toCsv(tags: List<String>): String = tags.joinToString(",")

    fun ancestors(tag: String): List<String> {
        val parts = tag.split('/').filter { it.isNotEmpty() }
        return (1 until parts.size).map { parts.take(it).joinToString("/") }
    }

    fun leaf(tag: String): String = tag.split('/').last()
}
