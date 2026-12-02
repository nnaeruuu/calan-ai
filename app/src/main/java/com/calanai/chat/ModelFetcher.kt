package com.calanai.chat

import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object ModelFetcher {
    private const val TTL = 3_600_000L
    private val DEFAULT = listOf("openai/gpt-oss-120b", "openai/gpt-oss-20b")
    private val skip = listOf("whisper", "orpheus", "guard", "tts")

    @Volatile private var live: List<String> = emptyList()

    fun current(): List<String> = if (live.isEmpty()) DEFAULT else live

    private fun set(fetched: List<String>) {
        if (fetched.isEmpty()) return
        live = DEFAULT.filter { it in fetched } + fetched.filter { it !in DEFAULT }
    }

    suspend fun refresh(prefs: SharedPreferences, apiKey: String) =
        withContext(Dispatchers.IO) {
            val cached = prefs.getString("models_cache", null)
            val ts = prefs.getLong("models_ts", 0L)
            if (cached != null) set(cached.split(",").filter { it.isNotBlank() })
            if (cached != null && System.currentTimeMillis() - ts < TTL) return@withContext
            try {
                val conn = URL("https://api.groq.com/openai/v1/models")
                    .openConnection() as HttpURLConnection
                conn.setRequestProperty("Authorization", "Bearer $apiKey")
                conn.connectTimeout = 10000
                conn.readTimeout = 10000
                if (conn.responseCode != 200) return@withContext
                val arr = JSONObject(conn.inputStream.bufferedReader().readText())
                    .getJSONArray("data")
                val fetched = (0 until arr.length())
                    .map { arr.getJSONObject(it) }
                    .filter { it.optBoolean("active", true) }
                    .map { it.getString("id") }
                    .filter { id -> skip.none { id.contains(it) } }
                    .sorted()
                if (fetched.isNotEmpty()) {
                    prefs.edit()
                        .putString("models_cache", fetched.joinToString(","))
                        .putLong("models_ts", System.currentTimeMillis())
                        .apply()
                    set(fetched)
                }
            } catch (e: Exception) {
                // gagal: tetap pakai daftar lama
            }
        }
}
