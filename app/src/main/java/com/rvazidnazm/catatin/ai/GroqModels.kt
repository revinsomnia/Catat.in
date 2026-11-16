package com.rvazidnazm.catatin.ai

data class GroqModel(val id: String, val label: String)

/** Daftar model Groq yang dipakai aplikasi; id harus valid di API Groq. */
val GROQ_MODELS: List<GroqModel> = listOf(
    GroqModel("openai/gpt-oss-120b", "GPT-OSS 120B"),
    GroqModel("openai/gpt-oss-20b", "GPT-OSS 20B"),
    GroqModel("llama-3.3-70b-versatile", "Llama 3.3 70B"),
)
