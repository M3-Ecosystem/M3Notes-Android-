package com.m3notes.app.reader

import android.content.Context
import java.security.MessageDigest

/** Only a display preference, local to this device and account; note content is unchanged. */
internal class CodeModeStore(context: Context) {
    private val prefs = context.getSharedPreferences("code-display-v1", Context.MODE_PRIVATE)
    private fun key(user: String, note: String, vault: Boolean): String = MessageDigest.getInstance("SHA-256")
        .digest("$user\u0000$note\u0000$vault".toByteArray()).joinToString("") { "%02x".format(it) }
    fun get(user: String, note: String, vault: Boolean): String? = prefs.getString(key(user, note, vault), null)
    fun put(user: String, note: String, vault: Boolean, language: String?) {
        val edit = prefs.edit(); if (language == null) edit.remove(key(user, note, vault))
        else edit.putString(key(user, note, vault), language.take(16).lowercase())
        edit.apply()
    }
}
