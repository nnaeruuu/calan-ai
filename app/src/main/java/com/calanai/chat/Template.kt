package com.calanai.chat

import android.app.Activity
import android.app.AlertDialog

private val templateNames = arrayOf(
    "Ringkas teks",
    "Terjemahkan ke Inggris",
    "Terjemahkan ke Indonesia",
    "Perbaiki tata bahasa",
    "Jelaskan kode ini",
    "Cari bug di kode ini",
    "Buat kode lebih singkat"
)

private val templateText = arrayOf(
    "Ringkas teks berikut:\n",
    "Terjemahkan ke bahasa Inggris:\n",
    "Terjemahkan ke bahasa Indonesia:\n",
    "Perbaiki tata bahasa dan ejaan teks berikut tanpa mengubah maksudnya:\n",
    "Jelaskan kode berikut baris per baris:\n",
    "Cari bug di kode berikut dan perbaiki:\n",
    "Buat kode berikut lebih singkat dan rapi:\n"
)

fun Activity.templateDialog(onPick: (String) -> Unit) {
    AlertDialog.Builder(this)
        .setTitle("Template")
        .setItems(templateNames) { _, which -> onPick(templateText[which]) }
        .setNegativeButton("Batal", null)
        .show()
}
