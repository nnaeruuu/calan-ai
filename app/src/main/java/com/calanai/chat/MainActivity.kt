package com.calanai.chat

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private val bg = Color.rgb(13, 17, 28)
    private val panel = Color.rgb(25, 31, 47)
    private val accent = Color.rgb(119, 91, 255)
    private val white = Color.rgb(239, 242, 250)
    private lateinit var messages: LinearLayout
    private lateinit var input: EditText
    private lateinit var send: Button
    private lateinit var status: TextView
    private val history = JSONArray()
    private val prefs by lazy { getSharedPreferences("calan", Context.MODE_PRIVATE) }
    private var busy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        buildUi()
        addBubble("Halo! Aku CALAN AI. Ada yang bisa kubantu hari ini?", false)
        if (prefs.getString("api_key", "").isNullOrBlank()) {
            status.text = "Atur Gemini API Key melalui menu ⋮"
        } else status.text = "Siap membantu"
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(10))
            setBackgroundColor(bg)
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
        brand.addView(TextView(this).apply {
            text = "CALAN AI"; textSize = 23f; typeface = Typeface.DEFAULT_BOLD; setTextColor(white)
        })
        status = TextView(this).apply { text = "Asisten AI pribadi"; textSize = 12f; setTextColor(Color.LTGRAY) }
        brand.addView(status)
        header.addView(brand)
        val menu = Button(this).apply {
            text = "⋮"; textSize = 20f; setTextColor(white); background = rounded(panel, 16)
            setOnClickListener { showMenu() }
        }
        header.addView(menu, LinearLayout.LayoutParams(dp(48), dp(44)))
        root.addView(header)
        val divider = View(this).apply { setBackgroundColor(Color.rgb(43, 49, 66)) }
        root.addView(divider, LinearLayout.LayoutParams(-1, dp(1)))
        messages = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(messages)
        }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, 0)
        }
        input = EditText(this).apply {
            hint = "Tulis pesan untuk CALAN AI..."
            setHintTextColor(Color.GRAY); setTextColor(white); textSize = 15f
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = rounded(panel, 22)
            minLines = 1; maxLines = 4
        }
        bottom.addView(input, LinearLayout.LayoutParams(0, dp(52), 1f))
        send = Button(this).apply {
            text = "➤"; textSize = 18f; setTextColor(Color.WHITE); background = rounded(accent, 22)
            setOnClickListener { sendMessage() }
        }
        val bp = LinearLayout.LayoutParams(dp(54), dp(52)); bp.leftMargin = dp(8)
        bottom.addView(send, bp)
        root.addView(bottom)
        setContentView(root)
    }

    private fun showMenu() {
        val items = arrayOf("Atur Gemini API Key", "Chat baru", "Tentang CALAN AI")
        AlertDialog.Builder(this).setTitle("CALAN AI").setItems(items) { _, which ->
            when (which) {
                0 -> apiKeyDialog()
                1 -> { history.length().let { while (history.length() > 0) history.remove(0) }; messages.removeAllViews(); addBubble("Chat baru dimulai. Ada yang ingin kamu tanyakan?", false) }
                2 -> AlertDialog.Builder(this).setMessage("CALAN AI 1.0\nAsisten AI menggunakan Gemini API.").setPositiveButton("OK", null).show()
            }
        }.show()
    }

    private fun apiKeyDialog() {
        val field = EditText(this).apply {
            hint = "Tempel Gemini API Key"; setText(prefs.getString("api_key", "")); inputType = 129
        }
        val wrap = LinearLayout(this).apply { setPadding(dp(20), dp(8), dp(20), 0); addView(field) }
        AlertDialog.Builder(this).setTitle("Gemini API Key").setMessage("Buat kunci di Google AI Studio, lalu tempel di sini. Kunci disimpan di perangkat ini.").setView(wrap)
            .setPositiveButton("Simpan") { _, _ ->
                prefs.edit().putString("api_key", field.text.toString().trim()).apply()
                status.text = if (field.text.isNotBlank()) "API Key tersimpan di perangkat" else "API Key belum diatur"
            }.setNegativeButton("Batal", null)
            .setNeutralButton("Buka AI Studio") { _, _ -> startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/app/apikey"))) }
            .show()
    }

    private fun sendMessage() {
        val prompt = input.text.toString().trim()
        if (prompt.isEmpty() || busy) return
        val key = prefs.getString("api_key", "").orEmpty()
        if (key.isBlank()) { apiKeyDialog(); return }
        input.setText("")
        addBubble(prompt, true)
        history.put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", prompt))))
        busy = true; send.isEnabled = false; status.text = "CALAN AI sedang mengetik..."
        thread {
            try {
                val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:generateContent?key=$key")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"; connectTimeout = 20000; readTimeout = 60000
                    doOutput = true; setRequestProperty("Content-Type", "application/json")
                }
                val body = JSONObject().put("contents", history).toString()
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val response = stream.bufferedReader().use { it.readText() }
                if (code !in 200..299) throw Exception(parseError(response, code))
                val json = JSONObject(response)
                val text = json.getJSONArray("candidates").getJSONObject(0)
                    .getJSONObject("content").getJSONArray("parts").getJSONObject(0).optString("text", "Tidak ada teks balasan.")
                history.put(JSONObject().put("role", "model").put("parts", JSONArray().put(JSONObject().put("text", text))))
                runOnUiThread { addBubble(text, false); status.text = "Siap membantu" }
                conn.disconnect()
            } catch (e: Exception) {
                // Remove the last user turn if the request failed, so it can be retried.
                if (history.length() > 0) history.remove(history.length() - 1)
                runOnUiThread {
                    addBubble("Maaf, terjadi kendala: ${e.message ?: "koneksi gagal"}. Periksa internet, API Key, dan kuota Gemini.", false)
                    status.text = "Gagal menghubungi Gemini"
                }
            } finally {
                runOnUiThread { busy = false; send.isEnabled = true }
            }
        }
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(input.windowToken, 0)
    }

    private fun parseError(body: String, code: Int): String {
        return try { JSONObject(body).getJSONObject("error").optString("message", "HTTP $code") } catch (_: Exception) { "HTTP $code" }
    }

    private fun addBubble(text: String, user: Boolean) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = if (user) Gravity.END else Gravity.START
            setPadding(0, dp(7), 0, dp(7))
        }
        val bubble = TextView(this).apply {
            this.text = text; textSize = 15f; setTextColor(white)
            setPadding(dp(14), dp(11), dp(14), dp(11))
            background = rounded(if (user) accent else panel, 18)
        }
        val params = LinearLayout.LayoutParams((resources.displayMetrics.widthPixels * .82f).toInt(), -2)
        row.addView(bubble, params)
        messages.addView(row)
    }

    private fun rounded(color: Int, radius: Int): GradientDrawable =
        GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
