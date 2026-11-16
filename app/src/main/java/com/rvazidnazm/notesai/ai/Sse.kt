package com.rvazidnazm.notesai.ai

import org.json.JSONObject

/** Parser baris Server-Sent Events milik endpoint chat completions Groq. */
object Sse {

    /** Delta teks, atau null untuk baris kosong, komentar, [DONE], dan JSON rusak. */
    fun parseLine(line: String): String? {
        val trimmed = line.trim()
        if (trimmed.isEmpty() || trimmed.startsWith(":")) return null
        if (!trimmed.startsWith("data:")) return null
        val payload = trimmed.removePrefix("data:").trim()
        if (payload == "[DONE]") return null
        return runCatching {
            val choices = JSONObject(payload).optJSONArray("choices") ?: return null
            if (choices.length() == 0) return null
            val delta = choices.getJSONObject(0).optJSONObject("delta") ?: return null
            if (!delta.has("content")) return null
            delta.optString("content").ifEmpty { null }
        }.getOrNull()
    }
}
