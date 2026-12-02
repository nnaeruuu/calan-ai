package com.calanai.chat
import android.animation.ValueAnimator
import android.view.animation.LinearInterpolator
import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import android.graphics.Typeface
import android.view.View
import android.widget.ScrollView
import android.widget.FrameLayout
import io.noties.markwon.Markwon
import io.noties.markwon.AbstractMarkwonPlugin
import io.noties.markwon.core.MarkwonTheme
import io.noties.markwon.ext.tables.TablePlugin
import io.noties.markwon.ext.strikethrough.StrikethroughPlugin
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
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
    private val bg = Color.rgb(255, 228, 240)
    private val panel = Color.rgb(255, 255, 255)
    private val accent = Color.rgb(255, 105, 180)
    private val white = Color.rgb(90, 30, 70)
    private lateinit var messages: LinearLayout
    private lateinit var input: EditText
    private lateinit var send: Button
    private lateinit var status: TextView
    private val history = JSONArray()
    private val prefs by lazy { getSharedPreferences("calan", Context.MODE_PRIVATE) }
    private var busy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        scope.launch { ModelFetcher.refresh(prefs, prefs.getString("api_key", "").orEmpty()) }
        window.statusBarColor = bg
        window.navigationBarColor = bg
        buildUi()
        addBubble("Halo! Aku CALAN AI. Ada yang bisa kubantu hari ini?", false)
        if (prefs.getString("api_key", "").isNullOrBlank()) {
            status.text = "Atur Groq API Key melalui menu ⋮"
        } else status.text = "Siap membantu"
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(10))
            setBackgroundColor(Color.TRANSPARENT)
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
        brand.addView(TextView(this).apply {
            text = "CALAN AI"; textSize = 23f; typeface = Typeface.DEFAULT_BOLD; setTextColor(white)
        })
        status = TextView(this).apply { text = "Asisten AI pribadi"; textSize = 12f; setTextColor(Color.rgb(176, 80, 130)) }
        brand.addView(status)
        header.addView(brand)
        val menu = Button(this).apply {
            text = "⋮"; textSize = 20f; setTextColor(white); background = rounded(panel, 16)
            setOnClickListener { showMenu() }
        }
        header.addView(menu, LinearLayout.LayoutParams(dp(48), dp(44)))
        root.addView(header)
        val divider = View(this).apply { setBackgroundColor(Color.rgb(255, 170, 208)) }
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
        setContentView(FrameLayout(this).apply { addView(DoodleView(this@MainActivity), FrameLayout.LayoutParams(-1, -1)); addView(root, FrameLayout.LayoutParams(-1, -1)) })
    }

    private fun showMenu() {
        val items = arrayOf("Atur Groq API Key", "Chat baru", "Tentang CALAN AI")
        AlertDialog.Builder(this).setTitle("CALAN AI").setItems(items) { _, which ->
            when (which) {
                0 -> apiKeyDialog()
                1 -> { history.length().let { while (history.length() > 0) history.remove(0) }; messages.removeAllViews(); addBubble("Chat baru dimulai. Ada yang ingin kamu tanyakan?", false) }
                2 -> AlertDialog.Builder(this).setMessage("CALAN AI 1.0\nAsisten AI menggunakan Groq API.").setPositiveButton("OK", null).show()
            }
        }.show()
    }

    private fun apiKeyDialog() {
        val field = EditText(this).apply {
            hint = "Tempel Groq API Key"; setText(prefs.getString("api_key", "")); inputType = 129
        }
        val wrap = LinearLayout(this).apply { setPadding(dp(20), dp(8), dp(20), 0); addView(field) }
        AlertDialog.Builder(this).setTitle("Groq API Key").setMessage("Buat kunci di console.groq.com, lalu tempel di sini. Kunci disimpan di perangkat ini.").setView(wrap)
            .setPositiveButton("Simpan") { _, _ ->
                prefs.edit().putString("api_key", field.text.toString().trim()).apply()
                status.text = if (field.text.isNotBlank()) "API Key tersimpan di perangkat" else "API Key belum diatur"
            }.setNegativeButton("Batal", null)
            .setNeutralButton("Buka Groq Console") { _, _ -> startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://console.groq.com/keys"))) }
            .show()
    }

    private val scope = MainScope()

    private fun sendMessage() {
        val prompt = input.text.toString().trim()
        if (prompt.isEmpty() || busy) return
        val key = prefs.getString("api_key", "").orEmpty()
        if (key.isBlank()) { apiKeyDialog(); return }
        input.setText("")
        addBubble(prompt, true)
        showTyping()
        busy = true
        send.isEnabled = false
        status.text = "CALAN AI sedang mengetik..."
        val past = (0 until history.length()).map { i ->
            val o = history.getJSONObject(i)
            GeminiClient.Message(o.getString("role"),
                o.getJSONArray("parts").getJSONObject(0).optString("text"))
        }
        scope.launch {
            try {
                val reply = GeminiClient(key).send(past, prompt)
                history.put(JSONObject().put("role", "user")
                    .put("parts", JSONArray().put(JSONObject().put("text", prompt))))
                history.put(JSONObject().put("role", "model")
                    .put("parts", JSONArray().put(JSONObject().put("text", reply))))
                addBubble(reply, false)
                status.text = "Siap membantu"
            } catch (e: GeminiClient.GeminiException) {
                val msg = when (e.code) {
                    400, 401, 403 -> "API Key tidak valid. Cek lagi lewat menu ⋮."
                    429 -> "Kuota Gemini habis sementara. Coba lagi sebentar lagi."
                    500, 503 -> "Server Gemini sedang sibuk. Coba lagi beberapa saat."
                    else -> e.message ?: "Terjadi kendala."
                }
                addBubble("Maaf, $msg", false)
                status.text = "Gagal menghubungi Groq"
            } finally {
                busy = false
                send.isEnabled = true
            }
        }
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(input.windowToken, 0)
    }

    private fun parseError(body: String, code: Int): String {
        return try { JSONObject(body).getJSONObject("error").optString("message", "HTTP $code") } catch (_: Exception) { "HTTP $code" }
    }

    private val markwon by lazy {
        Markwon.builder(this)
            .usePlugin(TablePlugin.create(this))
            .usePlugin(StrikethroughPlugin.create())
            .usePlugin(object : AbstractMarkwonPlugin() {
                override fun configureTheme(builder: MarkwonTheme.Builder) {
                    builder
                        .codeTextColor(0xFFE6E6F0.toInt())
                        .codeBlockTextColor(0xFFE6E6F0.toInt())
                        .codeBackgroundColor(0xFF0B0E17.toInt())
                        .codeBlockBackgroundColor(0xFF0B0E17.toInt())
                        .headingBreakHeight(0)
                        .linkColor(accent)
                        .blockQuoteColor(accent)
                        .listItemColor(accent)
                }
            })
            .build()
    }

    private var typingRow: View? = null
    private var typingAnim: ValueAnimator? = null

    private fun aiLabel() = TextView(this).apply {
        text = "✦ CALAN AI"
        textSize = 12f
        setTextColor(accent)
        typeface = Typeface.DEFAULT_BOLD
        setPadding(dp(6), 0, 0, dp(4))
    }

    private fun bubbleBg(user: Boolean) = GradientDrawable().apply {
        setColor(if (user) accent else panel)
        val r = dp(18).toFloat()
        val s = dp(4).toFloat()
        cornerRadii = if (user) floatArrayOf(r, r, s, s, r, r, r, r)
                      else floatArrayOf(s, s, r, r, r, r, r, r)
    }

    private fun scrollDown() {
        (messages.parent as? ScrollView)?.let { sv -> sv.post { sv.fullScroll(View.FOCUS_DOWN) } }
    }

    private fun showTyping() {
        hideTypingNow()
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.START
            setPadding(0, dp(6), 0, dp(6))
        }
        row.addView(aiLabel())
        val dots = TextView(this).apply {
            textSize = 16f
            setTextColor(accent)
            text = "●  ○  ○"
            setPadding(dp(18), dp(12), dp(18), dp(12))
            background = bubbleBg(false)
        }
        row.addView(dots, LinearLayout.LayoutParams(-2, -2))
        messages.addView(row)
        typingRow = row
        val frames = arrayOf("●  ○  ○", "○  ●  ○", "○  ○  ●")
        typingAnim = ValueAnimator.ofInt(0, 3).apply {
            duration = 900
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { dots.text = frames[(it.animatedValue as Int) % 3] }
            start()
        }
        scrollDown()
    }

    private fun hideTypingNow() {
        typingAnim?.cancel()
        typingAnim = null
        typingRow?.let { messages.removeView(it) }
        typingRow = null
    }

    private fun addBubble(text: String, user: Boolean) {
        if (!user) hideTypingNow()
        val raw = text
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = if (user) Gravity.END else Gravity.START
            setPadding(0, dp(6), 0, dp(6))
        }
        if (!user) row.addView(aiLabel())
        val bubble = TextView(this).apply {
            textSize = 15f
            setTextColor(white)
            setLineSpacing(dp(3).toFloat(), 1f)
            setTextIsSelectable(true)
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            maxWidth = (resources.displayMetrics.widthPixels * .82f).toInt()
            background = bubbleBg(user)
        }
        if (user) bubble.text = raw else markwon.setMarkdown(bubble, raw.trim())
        row.addView(bubble, LinearLayout.LayoutParams(-2, -2))
        if (!user && raw.length > 60) {
            row.addView(TextView(this).apply {
                this.text = "⧉ Salin"
                textSize = 12f
                setTextColor(accent)
                typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(8), dp(6), dp(8), dp(2))
                setOnClickListener {
                    (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager)
                        .setPrimaryClip(ClipData.newPlainText("CALAN AI", raw))
                    Toast.makeText(this@MainActivity, "Jawaban disalin", Toast.LENGTH_SHORT).show()
                }
            })
        }
        messages.addView(row)
        scrollDown()
    }

    private fun rounded(color: Int, radius: Int): GradientDrawable =
        GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
