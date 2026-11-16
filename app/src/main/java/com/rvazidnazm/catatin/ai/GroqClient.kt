package com.rvazidnazm.catatin.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Error Groq dengan pesan siap tampil (bahasa Indonesia). */
class GroqException(message: String) : Exception(message)

class GroqClient(private val apiKey: String) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(120, TimeUnit.SECONDS)
        .build()

    fun stream(model: String, system: String, prompt: String): Flow<String> = flow {
        val request = request(model = model, system = system, prompt = prompt, stream = true)
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw GroqException(messageFor(response.code))
            val source = response.body?.source() ?: throw GroqException("Balasan Groq kosong")

            while (true) {
                currentCoroutineContext().ensureActive()
                val line = source.readUtf8Line() ?: break
                if (line.trim() == "data: [DONE]") break
                Sse.parseLine(line)?.let { emit(it) }
            }
        }
    }.flowOn(Dispatchers.IO)

    /** null bila key valid; selain itu pesan error Indonesia. */
    fun testKey(): String? = try {
        val request = request(
            model = GROQ_MODELS.first().id,
            system = "Balas satu kata.",
            prompt = "ping",
            stream = false,
            maxTokens = 1,
        )
        client.newCall(request).execute().use { response ->
            if (response.isSuccessful) null else messageFor(response.code)
        }
    } catch (e: IOException) {
        "Koneksi gagal: ${e.message ?: "tidak ada jaringan"}"
    } catch (e: Exception) {
        "Gagal menghubungi Groq: ${e.message}"
    }

    fun fetchModels(): List<GroqModel> = try {
        val request = Request.Builder()
            .url("https://api.groq.com/openai/v1/models")
            .addHeader("Authorization", "Bearer $apiKey")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return GROQ_MODELS
            val json = JSONObject(response.body?.string() ?: return GROQ_MODELS)
            val data = json.getJSONArray("data")
            val list = mutableListOf<GroqModel>()
            for (i in 0 until data.length()) {
                val item = data.getJSONObject(i)
                val id = item.getString("id")
                if (!id.contains("embedding") && !id.contains("whisper") && !id.contains("guard")) {
                    list.add(GroqModel(id, id))
                }
            }
            if (list.isEmpty()) GROQ_MODELS else list.sortedBy { it.id }
        }
    } catch (e: Exception) {
        GROQ_MODELS
    }

    private fun request(
        model: String,
        system: String,
        prompt: String,
        stream: Boolean,
        maxTokens: Int? = null,
    ): Request {
        val messages = JSONArray()
            .put(JSONObject().put("role", "system").put("content", system))
            .put(JSONObject().put("role", "user").put("content", prompt))
        val body = JSONObject()
            .put("model", model)
            .put("stream", stream)
            .put("temperature", 0.6)
            .put("messages", messages)
        maxTokens?.let { body.put("max_tokens", it) }

        return Request.Builder()
            .url("https://api.groq.com/openai/v1/chat/completions")
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Accept", if (stream) "text/event-stream" else "application/json")
            .post(body.toString().toRequestBody(JSON))
            .build()
    }

    companion object {
        private val JSON = "application/json; charset=utf-8".toMediaType()

        fun messageFor(code: Int): String = when (code) {
            401, 403 -> "API key Groq ditolak. Periksa di Pengaturan."
            404 -> "Model Groq tidak ditemukan."
            413 -> "Teks terlalu panjang untuk model ini."
            429 -> "Kuota Groq tercapai. Coba lagi beberapa saat."
            in 500..599 -> "Server Groq sedang bermasalah (kode $code)."
            else -> "Groq menolak permintaan (kode $code)."
        }
    }
}
