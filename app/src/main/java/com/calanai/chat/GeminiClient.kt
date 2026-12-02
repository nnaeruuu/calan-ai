package com.calanai.chat

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL

class GeminiClient(private val apiKey: String) {

    var models = listOf(
        "gemini-3.5-flash-lite",
        "gemini-3.1-flash-lite",
        "gemini-3.5-flash",
    )

    var systemInstruction: String? =
        "Kamu adalah CALAN AI, asisten yang ramah. Jawab dalam bahasa Indonesia yang santai dan jelas."

    private val maxRetriesPerModel = 3

    data class Message(val role: String, val text: String)

    class GeminiException(message: String, val code: Int = -1) : Exception(message)

    suspend fun send(history: List<Message>, userText: String): String =
        withContext(Dispatchers.IO) {
            val body = buildBody(history + Message("user", userText))
            var lastError: GeminiException? = null
            for (model in models) {
                var waitMs = 2000L
                for (attempt in 1..maxRetriesPerModel) {
                    try {
                        return@withContext request(model, body)
                    } catch (e: GeminiException) {
                        lastError = e
                        when (e.code) {
                            429, 500, 503 -> if (attempt < maxRetriesPerModel) { delay(waitMs); waitMs *= 2 }
                            404 -> break
                            400, 401, 403 -> throw e
                            else -> if (attempt < maxRetriesPerModel) delay(waitMs)
                        }
                    } catch (e: SocketTimeoutException) {
                        lastError = GeminiException("Koneksi timeout")
                        if (attempt < maxRetriesPerModel) delay(waitMs)
                    } catch (e: IOException) {
                        throw GeminiException("Tidak ada koneksi internet")
                    }
                }
            }
            throw lastError ?: GeminiException("Gagal menghubungi Gemini")
        }

    private fun buildBody(messages: List<Message>): String {
        val contents = JSONArray()
        for (m in messages) {
            contents.put(JSONObject().put("role", m.role)
                .put("parts", JSONArray().put(JSONObject().put("text", m.text))))
        }
        val root = JSONObject().put("contents", contents)
        systemInstruction?.let {
            root.put("systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", it))))
        }
        return root.toString()
    }

    private fun request(model: String, body: String): String {
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 60_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("x-goog-api-key", apiKey)
        }
        try {
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val msg = runCatching {
                    JSONObject(text).getJSONObject("error").getString("message")
                }.getOrDefault("HTTP $code")
                throw GeminiException(msg, code)
            }
            val json = JSONObject(text)
            val candidates = json.optJSONArray("candidates")
            if (candidates == null || candidates.length() == 0)
                throw GeminiException("Respons kosong", 0)
            val parts = candidates.getJSONObject(0).optJSONObject("content")?.optJSONArray("parts")
                ?: throw GeminiException("Respons tanpa teks", 0)
            return buildString {
                for (i in 0 until parts.length()) append(parts.getJSONObject(i).optString("text"))
            }.trim()
        } finally {
            conn.disconnect()
        }
    }
}
