package com.calanai.chat

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.widget.Toast

private val personaNames = arrayOf("Santai (default)", "Formal", "Guru", "Singkat")

private val personaExtra = arrayOf(
    "",
    " Gunakan bahasa Indonesia yang formal dan sopan.",
    " Jelaskan seperti guru yang sabar: langkah demi langkah dengan contoh sederhana.",
    " Jawab sangat singkat, maksimal 3 kalimat."
)

fun Activity.personaSuffix(): String {
    val i = getSharedPreferences("calan", Context.MODE_PRIVATE).getInt("persona", 0)
    return personaExtra[i.coerceIn(0, personaExtra.size - 1)]
}

fun Activity.personaDialog() {
    val prefs = getSharedPreferences("calan", Context.MODE_PRIVATE)
    val now = prefs.getInt("persona", 0)
    AlertDialog.Builder(this)
        .setTitle("Persona")
        .setSingleChoiceItems(personaNames, now) { d, which ->
            prefs.edit().putInt("persona", which).apply()
            Toast.makeText(this, "Persona: ${personaNames[which]}", Toast.LENGTH_SHORT).show()
            d.dismiss()
        }
        .setNegativeButton("Batal", null)
        .show()
}
