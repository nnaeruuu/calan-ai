package com.calanai.chat

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.widget.Toast

fun Activity.modelDialog() {
    val prefs = getSharedPreferences("calan", Context.MODE_PRIVATE)
    val list = ModelFetcher.current()
    val names = arrayOf("Otomatis (urutan default)") + list.toTypedArray()
    val saved = prefs.getString("model_pref", null)
    val now = if (saved == null) 0 else list.indexOf(saved).let { if (it < 0) 0 else it + 1 }
    AlertDialog.Builder(this)
        .setTitle("Model AI")
        .setSingleChoiceItems(names, now) { d, which ->
            if (which == 0) prefs.edit().remove("model_pref").apply()
            else prefs.edit().putString("model_pref", list[which - 1]).apply()
            Toast.makeText(this, "Model: " + names[which], Toast.LENGTH_SHORT).show()
            d.dismiss()
        }
        .setNegativeButton("Batal", null)
        .show()
}

fun Activity.applyPreferredModel(client: GeminiClient) {
    val pm = getSharedPreferences("calan", Context.MODE_PRIVATE)
        .getString("model_pref", null) ?: return
    if (client.models.contains(pm)) {
        client.models = listOf(pm) + client.models.filter { it != pm }
    }
}
