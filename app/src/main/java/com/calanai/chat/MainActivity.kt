package com.calanai.chat
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.content.ActivityNotFoundException
import android.content.Intent
import java.util.Locale
import android.widget.Toast
import kotlinx.coroutines.Job
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import java.text.SimpleDateFormat
import java.util.Date
import android.content.ClipData
import android.content.ClipboardManager
import android.animation.ValueAnimator
import android.view.animation.LinearInterpolator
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
import android.content.Context
import android.net.Uri
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private val dark by lazy { (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES }
    private val bg by lazy { if (dark) Color.rgb(24, 20, 12) else Color.rgb(255, 250, 238) }
    private val panel by lazy { if (dark) Color.rgb(40, 34, 22) else Color.rgb(255, 255, 255) }
    private val accent by lazy { if (dark) Color.rgb(212, 175, 55) else Color.rgb(191, 146, 48) }
    private val white by lazy { if (dark) Color.rgb(245, 235, 210) else Color.rgb(74, 55, 30) }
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
        restoreChat()
        setupVoice()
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
        status = TextView(this).apply { text = "Asisten AI pribadi"; textSize = 12f; setTextColor(if (dark) Color.rgb(214, 160, 190) else Color.rgb(176, 80, 130)) }
        brand.addView(status)
        header.addView(brand)
        val menu = Button(this).apply {
            text = "⋮"; textSize = 20f; setTextColor(white); background = rounded(panel, 16)
            setOnClickListener { showMenu() }
        }
        header.addView(menu, LinearLayout.LayoutParams(dp(48), dp(44)))
        root.addView(header)
        val divider = View(this).apply { setBackgroundColor(if (dark) Color.rgb(70, 58, 36) else Color.rgb(255, 170, 208)) }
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
        AlertDialog.Builder(this).setTitle("CALAN AI").setItems(items + arrayOf("Riwayat chat", "Persona", "Model", "Template", "Bagikan chat")) { _, which ->
            when (which) {
                0 -> apiKeyDialog()
                1 -> newChat()
                3 -> showHistory()
                4 -> personaDialog()
                5 -> modelDialog()
                6 -> templateDialog { t -> input.setText(t); input.setSelection(t.length); input.requestFocus() }
                7 -> shareChat()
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
        if (prefs.getString("api_key", "").orEmpty().isBlank()) { apiKeyDialog(); return }
        input.setText("")
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(input.windowToken, 0)
        ask(prompt, true)
    }

    private fun ask(prompt: String, showUser: Boolean) {
        val key = prefs.getString("api_key", "").orEmpty()
        if (key.isBlank()) { apiKeyDialog(); return }
        if (showUser) addBubble(prompt, true)
        lastPrompt = prompt
        busy = true
        send.isEnabled = false
        status.text = "CALAN AI sedang mengetik..."
        showTyping()
        val past = (0 until history.length()).map { i ->
            val o = history.getJSONObject(i)
            GeminiClient.Message(o.getString("role"), partText(o))
        }
        currentJob = scope.launch {
            try {
                val reply = GeminiClient(key).apply { systemInstruction += this@MainActivity.personaSuffix(); this@MainActivity.applyPreferredModel(this) }.send(past, prompt)
                history.put(JSONObject().put("role", "user")
                    .put("parts", JSONArray().put(JSONObject().put("text", prompt))))
                history.put(JSONObject().put("role", "model")
                    .put("parts", JSONArray().put(JSONObject().put("text", reply))))
                saveCurrent()
                addBubble(reply, false)
                attachRetry(true)
                if (speakNext) { speakNext = false; speak(reply) }
                status.text = "Siap membantu"
            } catch (e: GeminiClient.GeminiException) {
                addBubble("Maaf, ${e.message ?: "terjadi kendala."}", false)
                attachRetry(false)
                speakNext = false
                status.text = "Gagal menghubungi Groq"
            } finally {
                if (currentJob === coroutineContext[Job]) {
                    busy = false
                    send.isEnabled = true
                    currentJob = null
                }
            }
        }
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
                        .codeTypeface(android.graphics.Typeface.MONOSPACE)
                        .codeBlockTypeface(android.graphics.Typeface.MONOSPACE)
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
    private var currentJob: Job? = null
    private var lastAiRow: View? = null
    private var lastActions: LinearLayout? = null
    private var retryView: View? = null
    private var lastPrompt = ""
    private var lastOk = false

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

    private fun iconAction(res: Int, onClick: () -> Unit) = android.widget.ImageView(this).apply { setImageResource(res); setColorFilter(white); setPadding(dp(6), dp(6), dp(6), dp(6)); layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)); setOnClickListener { onClick() } }

    private fun actionText(label: String, onClick: () -> Unit) = TextView(this).apply {
        text = label
        textSize = 12f
        setTextColor(accent)
        typeface = Typeface.DEFAULT_BOLD
        setPadding(dp(8), dp(6), dp(10), dp(2))
        setOnClickListener { onClick() }
    }

    private fun showTyping() {
        hideTypingNow()
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.START
            setPadding(0, dp(6), 0, dp(6))
        }
        row.addView(aiLabel())
        val line = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val dots = TextView(this).apply {
            textSize = 16f
            setTextColor(accent)
            text = "●  ○  ○"
            setPadding(dp(18), dp(12), dp(18), dp(12))
            background = bubbleBg(false)
        }
        line.addView(dots, LinearLayout.LayoutParams(-2, -2))
        line.addView(actionText("■ Stop") { stopAnswer() })
        row.addView(line)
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
        if (!user) {
            retryView?.let { (it.parent as? ViewGroup)?.removeView(it) }
            retryView = null
            val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            if (raw.length > 60) {
                actions.addView(actionText("⧉ Salin") {
                    (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager)
                        .setPrimaryClip(ClipData.newPlainText("CALAN AI", raw))
                    Toast.makeText(this@MainActivity, "Jawaban disalin", Toast.LENGTH_SHORT).show()
                })
            }
            if (raw.contains("```")) {
                actions.addView(actionText("📄 Salin kode") {
                    val blocks = Regex("```[^\\n]*\\n(.*?)```", RegexOption.DOT_MATCHES_ALL)
                        .findAll(raw).map { it.groupValues[1].trimEnd() }.toList()
                    val code = if (blocks.isEmpty()) raw else blocks.joinToString("\n\n")
                    (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager)
                        .setPrimaryClip(ClipData.newPlainText("Kode", code))
                    Toast.makeText(this@MainActivity, "Kode disalin", Toast.LENGTH_SHORT).show()
                })
            }
            actions.addView(iconAction(R.drawable.ic_speaker) { speak(raw) })
            row.addView(actions)
            lastAiRow = row
            lastActions = actions
        }
        messages.addView(row)
        scrollDown()
    }

    private fun attachRetry(ok: Boolean) {
        lastOk = ok
        retryView?.let { (it.parent as? ViewGroup)?.removeView(it) }
        val v = actionText("↻ Ulangi") { regenerate() }
        lastActions?.addView(v)
        retryView = v
    }

    private fun cancelRunning() {
        val job = currentJob ?: return
        currentJob = null
        job.cancel()
        busy = false
        send.isEnabled = true
        hideTypingNow()
    }

    private fun stopAnswer() {
        if (currentJob == null) return
        cancelRunning()
        addBubble("⏹ Jawaban dihentikan.", false)
        attachRetry(false)
        speakNext = false
        status.text = "Dihentikan"
    }

    private fun regenerate() {
        if (busy || lastPrompt.isEmpty()) return
        if (lastOk && history.length() >= 2) {
            history.remove(history.length() - 1)
            history.remove(history.length() - 1)
            saveCurrent()
        }
        lastAiRow?.let { messages.removeView(it) }
        lastAiRow = null
        lastActions = null
        retryView = null
        ask(lastPrompt, false)
    }

    private fun partText(o: JSONObject): String =
        o.getJSONArray("parts").getJSONObject(0).optString("text")

    private fun saveCurrent() {
        prefs.edit().putString("chat_current", history.toString()).apply()
    }

    private fun loadArchive(): JSONArray =
        try { JSONArray(prefs.getString("chat_archive", "[]")) } catch (e: Exception) { JSONArray() }

    private fun clearHistory() {
        while (history.length() > 0) history.remove(0)
    }

    private fun archiveCurrent() {
        if (history.length() == 0) return
        var title = "Chat"
        for (i in 0 until history.length()) {
            val o = history.getJSONObject(i)
            if (o.getString("role") == "user") { title = partText(o); break }
        }
        title = title.replace("\n", " ")
        if (title.length > 40) title = title.take(40) + "…"
        val item = JSONObject().put("title", title)
            .put("time", System.currentTimeMillis())
            .put("data", history.toString())
        val old = loadArchive()
        val arr = JSONArray().put(item)
        for (i in 0 until minOf(old.length(), 19)) arr.put(old.get(i))
        prefs.edit().putString("chat_archive", arr.toString()).apply()
    }

    private fun renderChat() {
        hideTypingNow()
        messages.removeAllViews()
        lastAiRow = null
        lastActions = null
        retryView = null
        lastPrompt = ""
        if (history.length() == 0) {
            addBubble("Halo! Aku CALAN AI. Ada yang bisa kubantu hari ini?", false)
            return
        }
        for (i in 0 until history.length()) {
            val o = history.getJSONObject(i)
            val isUser = o.getString("role") == "user"
            val t = partText(o)
            addBubble(t, isUser)
            if (isUser) lastPrompt = t
        }
        if (history.getJSONObject(history.length() - 1).getString("role") != "user") attachRetry(true)
    }

    private fun restoreChat() {
        val saved = prefs.getString("chat_current", null) ?: return
        try {
            val arr = JSONArray(saved)
            if (arr.length() == 0) return
            clearHistory()
            for (i in 0 until arr.length()) history.put(arr.get(i))
            renderChat()
        } catch (e: Exception) { }
    }

    private fun newChat() {
        cancelRunning()
        archiveCurrent()
        clearHistory()
        saveCurrent()
        renderChat()
        status.text = "Chat baru dimulai"
    }

    private fun showHistory() {
        val arr = loadArchive()
        if (arr.length() == 0) {
            Toast.makeText(this, "Belum ada riwayat chat", Toast.LENGTH_SHORT).show()
            return
        }
        val fmt = SimpleDateFormat("dd MMM, HH:mm", Locale("id"))
        val titles = Array(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            o.optString("title") + "\n" + fmt.format(Date(o.optLong("time")))
        }
        val dlg = AlertDialog.Builder(this).setTitle("Riwayat chat")
            .setItems(titles) { _, i -> openArchived(i) }
            .setNeutralButton("Hapus semua") { _, _ ->
                AlertDialog.Builder(this).setTitle("Hapus semua riwayat?")
                    .setMessage("Semua riwayat chat akan dihapus dan tidak bisa dikembalikan.")
                    .setPositiveButton("Hapus") { _, _ ->
                        prefs.edit().remove("chat_archive").apply()
                        Toast.makeText(this, "Riwayat dihapus", Toast.LENGTH_SHORT).show()
                    }
                    .setNegativeButton("Batal", null).show()
            }
            .setPositiveButton("Cari") { _, _ -> searchHistory() }
            .setNegativeButton("Tutup", null)
            .show()
        dlg.listView.setOnItemLongClickListener { _, _, pos, _ ->
            AlertDialog.Builder(this).setTitle("Hapus chat ini?")
                .setPositiveButton("Hapus") { _, _ ->
                    val cur = loadArchive()
                    val rest = JSONArray()
                    for (k in 0 until cur.length()) if (k != pos) rest.put(cur.get(k))
                    prefs.edit().putString("chat_archive", rest.toString()).apply()
                    dlg.dismiss()
                    if (rest.length() > 0) showHistory()
                    else Toast.makeText(this, "Riwayat kosong", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("Batal", null).show()
            true
        }
    }

    private fun searchHistory() {
        val q = android.widget.EditText(this).apply { hint = "Kata kunci" }
        AlertDialog.Builder(this).setTitle("Cari riwayat").setView(q)
            .setPositiveButton("Cari") { _, _ ->
                val key = q.text.toString().trim().lowercase()
                if (key.isEmpty()) return@setPositiveButton
                val arr = loadArchive()
                val hits = ArrayList<Int>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    if (o.optString("title").lowercase().contains(key) ||
                        o.optString("data").lowercase().contains(key)) hits.add(i)
                }
                if (hits.isEmpty()) {
                    Toast.makeText(this, "Tidak ada hasil", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val fmt = SimpleDateFormat("dd MMM, HH:mm", Locale("id"))
                val names = Array(hits.size) { k ->
                    val o = arr.getJSONObject(hits[k])
                    o.optString("title") + "\n" + fmt.format(Date(o.optLong("time")))
                }
                AlertDialog.Builder(this).setTitle("Hasil: " + hits.size)
                    .setItems(names) { _, k -> openArchived(hits[k]) }
                    .setNegativeButton("Tutup", null).show()
            }
            .setNegativeButton("Batal", null).show()
    }

    private fun shareChat() {
        if (history.length() == 0) {
            Toast.makeText(this, "Belum ada chat untuk dibagikan", Toast.LENGTH_SHORT).show()
            return
        }
        val sb = StringBuilder()
        for (i in 0 until history.length()) {
            val o = history.getJSONObject(i)
            val who = if (o.getString("role") == "user") "Saya" else "CALAN AI"
            sb.append(who).append(":\n").append(partText(o).trim()).append("\n\n")
        }
        val share = android.content.Intent(android.content.Intent.ACTION_SEND)
        share.type = "text/plain"
        share.putExtra(android.content.Intent.EXTRA_TEXT, sb.toString().trim())
        startActivity(android.content.Intent.createChooser(share, "Bagikan chat"))
    }

    private fun openArchived(index: Int) {
        cancelRunning()
        val arr = loadArchive()
        val data = JSONArray(arr.getJSONObject(index).getString("data"))
        val rest = JSONArray()
        for (k in 0 until arr.length()) if (k != index) rest.put(arr.get(k))
        prefs.edit().putString("chat_archive", rest.toString()).apply()
        archiveCurrent()
        clearHistory()
        for (k in 0 until data.length()) history.put(data.get(k))
        saveCurrent()
        renderChat()
        status.text = "Chat dibuka dari riwayat"
    }

    private val voiceReq = 7001
    private var speakNext = false
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private fun setupVoice() {
        val bar = input.parent as? LinearLayout ?: return
        if (bar.orientation != LinearLayout.HORIZONTAL) return
        val mic = android.widget.ImageView(this).apply {
        setImageResource(R.drawable.ic_mic); setColorFilter(white); setPadding(dp(12), dp(12), dp(12), dp(12))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(panel)
            }
            setOnClickListener { startVoice() }
        }
        val size = dp(48)
        val lp = LinearLayout.LayoutParams(size, size).apply {
            marginStart = dp(6)
            marginEnd = dp(6)
            gravity = Gravity.CENTER_VERTICAL
        }
        bar.addView(mic, bar.indexOfChild(input) + 1, lp)
    }

    private fun startVoice() {
        if (busy) return
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Silakan bicara…")
        }
        try {
            startActivityForResult(i, voiceReq)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, "Pengenal suara tidak tersedia di HP ini", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == voiceReq && resultCode == RESULT_OK) {
            val text = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull() ?: return
            input.setText(text)
            input.setSelection(text.length)
            speakNext = true
            sendMessage()
        }
    }

    private fun ensureTts(then: () -> Unit) {
        if (tts != null) {
            if (ttsReady) then()
            return
        }
        tts = TextToSpeech(this) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                val r = tts?.setLanguage(Locale("id", "ID"))
                if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                    Toast.makeText(this, "Suara Bahasa Indonesia belum terpasang di HP", Toast.LENGTH_LONG).show()
                }
                then()
            } else {
                Toast.makeText(this, "Fitur suara tidak tersedia", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun speak(raw: String) {
        ensureTts {
            val t = tts ?: return@ensureTts
            if (t.isSpeaking) { t.stop(); return@ensureTts }
            val clean = raw
                .replace(Regex("\\[(.*?)\\]\\(.*?\\)"), "$1")
                .replace(Regex("[*#`>_~|]"), "")
            val parts = clean.split(Regex("\n+")).map { it.trim() }.filter { it.isNotEmpty() }
            parts.forEachIndexed { i, p ->
                t.speak(p.take(3900),
                    if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD,
                    null, "calan$i")
            }
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }

    private fun rounded(color: Int, radius: Int): GradientDrawable =
        GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
