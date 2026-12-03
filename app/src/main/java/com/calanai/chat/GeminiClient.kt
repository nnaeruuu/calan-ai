package com.calanai.chat

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Pengganti GeminiClient.kt: nama kelas & fungsi dibiarkan SAMA supaya
 * MainActivity tidak perlu diubah, tetapi isinya sekarang memanggil Groq.
 * Key yang ditempel lewat menu "Atur API Key" harus key Groq (diawali gsk_).
 */
class GeminiClient(private val apiKey: String) {

    data class Message(val role: String, val text: String)

    class GeminiException(message: String, val code: Int = 0) : Exception(message)

    /** Urutan model: kalau yang pertama sibuk/kena limit, pindah ke berikutnya. */
    var models: List<String> = ModelFetcher.current()

    var systemInstruction: String =
        "Kamu adalah CALAN AI, asisten yang ramah dan membantu. Jawab dalam bahasa Indonesia yang santai, jelas, dan ringkas. Gunakan Markdown yang rapi: paragraf pendek, daftar poin atau bernomor bila perlu, **tebal** untuk istilah penting, dan judul ### hanya untuk jawaban yang panjang. Jangan bertele-tele. JANGAN pernah memakai tabel. Untuk resep, tulis judul tebal, bahan dengan bullet (- item), dan langkah dengan daftar bernomor (1. 2. 3.), satu item per baris, dengan baris kosong antar bagian."

    private val maxRetriesPerModel = 2

    suspend fun send(history: List<Message>, userText: String): String =
        withContext(Dispatchers.IO) {
            val body = buildBody(history, userText)
            var lastError: GeminiException? = null

            for (model in models) {
                var wait = 2000L
                for (attempt in 0..maxRetriesPerModel) {
                    try {
                        return@withContext request(model, body)
                    } catch (e: GeminiException) {
                        lastError = e
                        val retryable = e.code == 429 || e.code >= 500 || e.code == -1
                        if (!retryable) throw e               // 401, 400, dll: berhenti
                        if (attempt < maxRetriesPerModel) {
                            delay(wait)
                            wait *= 2
                        }
                    }
                }
                // model ini habis percobaan -> lanjut ke model berikutnya
            }
            throw lastError ?: GeminiException("Gagal menghubungi Groq.", -1)
        }

    private fun buildBody(history: List<Message>, userText: String): String {
        val msgs = JSONArray()
        msgs.put(JSONObject().put("role", "system").put("content", systemInstruction))
        for (m in history) {
            // Gemini memakai role "model"; Groq/OpenAI memakai "assistant"
            val role = if (m.role == "model" || m.role == "assistant") "assistant" else "user"
            msgs.put(JSONObject().put("role", role).put("content", m.text))
        }
        msgs.put(JSONObject().put("role", "user").put("content", userText))
        return JSONObject().put("messages", msgs).toString()
    }

    private fun request(model: String, bodyWithoutModel: String): String {
        val payload = JSONObject(bodyWithoutModel).put("model", model).toString()
        val conn = (URL("https://api.groq.com/openai/v1/chat/completions").openConnection()
                as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 60000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Authorization", "Bearer ${apiKey.trim()}")
        }
        try {
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()

            if (code in 200..299) {
                return JSONObject(text)
                    .getJSONArray("choices").getJSONObject(0)
                    .getJSONObject("message").getString("content").trim()
            }
            val detail = runCatching {
                JSONObject(text).getJSONObject("error").getString("message")
            }.getOrDefault("")
            val msg = when (code) {
                401 -> "API Key Groq tidak valid. Pastikan key diawali gsk_."
                429 -> "Kuota Groq habis sementara. Coba lagi sebentar lagi."
                in 500..599 -> "Server Groq sedang sibuk. Coba lagi beberapa saat."
                else -> "Error $code: $detail"
            }
            throw GeminiException(msg, code)
        } catch (e: GeminiException) {
            throw e
        } catch (e: Exception) {
            throw GeminiException("Gagal menghubungi Groq: ${e.message}", -1)
        } finally {
            conn.disconnect()
        }
    }
}
