package com.m3notes.app.data

import android.content.Context
import android.util.AtomicFile
import com.m3notes.app.core.Attachment
import com.m3notes.app.core.ChecklistItem
import com.m3notes.app.core.NoteDraft
import com.m3notes.app.core.VaultCrypto
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import javax.crypto.spec.SecretKeySpec

/** Private, device-local drafts. Vault drafts are encrypted with the unlocked vault key. */
class DraftStore(context: Context) {
    private val directory = File(context.filesDir, "editor-drafts").apply { mkdirs() }
    private fun file(user: String, note: String, vault: Boolean): AtomicFile {
        val digest = MessageDigest.getInstance("SHA-256").digest("$user\u0000$note\u0000$vault".toByteArray())
        return AtomicFile(File(directory, digest.joinToString("") { "%02x".format(it) } + ".draft"))
    }
    fun load(user: String, note: String, vault: Boolean, key: SecretKeySpec?): NoteDraft? {
        val file = file(user, note, vault)
        if (!file.baseFile.exists()) return null
        val payload = file.openRead().bufferedReader(Charsets.UTF_8).use { it.readText() }
        val json = if (vault) VaultCrypto.decryptText(requireNotNull(key), payload) else payload
        return DraftCodec.decode(JSONObject(json))
    }
    fun write(user: String, note: String, vault: Boolean, key: SecretKeySpec?, draft: NoteDraft?) {
        val file = file(user, note, vault)
        if (draft == null) { file.delete(); return }
        val json = DraftCodec.encode(draft).toString()
        val payload = if (vault) VaultCrypto.encryptText(requireNotNull(key), json) else json
        val output = file.startWrite()
        try { output.write(payload.toByteArray(Charsets.UTF_8)); file.finishWrite(output) }
        catch (e: Exception) { file.failWrite(output); throw e }
    }
}

internal object DraftCodec {
    fun encode(d: NoteDraft): JSONObject = JSONObject().apply {
        put("version", 1); put("title", d.title); put("content", d.content); put("color", d.color)
        put("labels", JSONArray(d.labels)); put("isPinned", d.isPinned); put("isFavorite", d.isFavorite)
        put("isArchived", d.isArchived); put("isChecklist", d.isChecklist)
        put("checklist", JSONArray().apply { d.checklist.forEach { put(JSONObject().put("id", it.id).put("text", it.text).put("checked", it.isChecked)) } })
        put("attachments", JSONArray().apply { d.attachments.forEach { put(JSONObject(it.toMap())) } })
        put("imageUrls", JSONArray(d.imageUrls))
    }
    fun decode(o: JSONObject): NoteDraft {
        require(o.optInt("version") == 1) { "Brouillon d’une version inconnue" }
        fun strings(name: String): List<String> = o.optJSONArray(name)?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()
        val checks = o.optJSONArray("checklist")?.let { a -> (0 until a.length()).map { i -> a.getJSONObject(i).let { ChecklistItem(it.getString("id"), it.optString("text"), it.optBoolean("checked")) } } } ?: emptyList()
        val attachments = o.optJSONArray("attachments")?.let { a -> (0 until a.length()).map { i -> a.getJSONObject(i).let { item ->
            Attachment(item.getString("driveFileId"), item.optString("name", "Fichier"), item.optString("mimeType", "application/octet-stream"), item.optLong("size", 0), item.optString("relativePath").takeIf(String::isNotEmpty), item.optString("webViewLink").takeIf(String::isNotEmpty))
        } } } ?: emptyList()
        return NoteDraft(o.optString("title"), o.optString("content"), o.optString("color", "DEFAULT"), strings("labels"), o.optBoolean("isPinned"), o.optBoolean("isFavorite"), o.optBoolean("isArchived"), o.optBoolean("isChecklist"), checks, attachments, strings("imageUrls"))
    }
}
