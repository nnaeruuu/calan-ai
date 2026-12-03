package com.calanai.chat

import android.app.Activity
import android.app.AlertDialog
import android.content.Context

private val sizeNames = arrayOf("Kecil", "Sedang (default)", "Besar")
private val sizeValues = floatArrayOf(13f, 15f, 18f)

fun Activity.bubbleTextSize(): Float {
    val i = getSharedPreferences("calan", Context.MODE_PRIVATE).getInt("font_size", 1)
    return sizeValues[i.coerceIn(0, sizeValues.size - 1)]
}

fun Activity.fontDialog(onDone: () -> Unit) {
    val prefs = getSharedPreferences("calan", Context.MODE_PRIVATE)
    val now = prefs.getInt("font_size", 1).coerceIn(0, sizeValues.size - 1)
    AlertDialog.Builder(this)
        .setTitle("Ukuran huruf")
        .setSingleChoiceItems(sizeNames, now) { d, which ->
            prefs.edit().putInt("font_size", which).apply()
            d.dismiss()
            onDone()
        }
        .setNegativeButton("Batal", null)
        .show()
}
