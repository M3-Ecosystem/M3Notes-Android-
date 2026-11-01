package com.m3notes.app.data

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.util.Base64
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.m3notes.app.core.Attachment
import com.m3notes.app.core.Note
import com.m3notes.app.core.VaultMeta
import com.m3notes.app.core.toNote
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.crypto.spec.SecretKeySpec

class BackupRepository(
    private val context: Context,
    private val db: FirebaseFirestore,
    private val drive: DriveRepository,
    private val vault: VaultRepository
) {
    private fun stamp(): String = SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.FRANCE).format(Date())

    private fun noteJson(note: Note): JSONObject = JSONObject()
        .put("id", note.id).put("title", note.title).put("content", note.content)
        .put("labels", JSONArray(note.labels)).put("color", note.color)
        .put("isPinned", note.isPinned).put("isFavorite", note.isFavorite)
        .put("isArchived", note.isArchived).put("isDeleted", note.isDeleted)
        .put("isChecklist", note.isChecklist)
        .put("checklist", JSONArray(note.checklist.map { JSONObject().put("id", it.id).put("text", it.text).put("isChecked", it.isChecked) }))
        .put("createdAt", note.createdAt).put("updatedAt", note.updatedAt).put("deletedAt", note.deletedAt)

    fun exportJson(notes: List<Note>): ByteArray = JSONObject()
        .put("app", "M3Notes").put("version", 2).put("exportedAt", Date().toInstant().toString())
        .put("notes", JSONArray(notes.map(::noteJson))).toString(2).toByteArray()

    private fun body(note: Note, markdown: Boolean): String = if (note.isChecklist) {
        note.checklist.joinToString("\n") { item ->
            if (markdown) "- [${if (item.isChecked) "x" else " "}] ${item.text}"
            else "${if (item.isChecked) "[x]" else "[ ]"} ${item.text}"
        }
    } else note.content

    fun exportMarkdown(notes: List<Note>): ByteArray = buildString {
        appendLine("# M3Notes\n"); appendLine("Export du ${Date()}\n")
        notes.forEach { note ->
            appendLine("# ${note.title.ifBlank { "Sans titre" }}\n")
            appendLine(body(note, true))
            if (note.labels.isNotEmpty()) appendLine("\n**Labels :** ${note.labels.joinToString(" ") { "`$it`" }}")
            appendLine("\n---\n")
        }
    }.toByteArray()

    fun exportText(notes: List<Note>): ByteArray = notes.joinToString("\n\n----------------------------------------\n\n") { note ->
        "${note.title.ifBlank { "Sans titre" }}\n${"=".repeat(maxOf(8, note.title.length))}\n${body(note, false)}"
    }.toByteArray()

    fun exportVaultHeader(meta: VaultMeta): ByteArray = JSONObject()
        .put("format", "m3notes-vault-header").put("version", 1)
        .put("exportedAt", Date().toInstant().toString())
        .put("vaultMeta", JSONObject().put("salt", meta.salt).put("check", meta.check))
        .toString(2).toByteArray()

    fun exportPdf(notes: List<Note>): ByteArray {
        val document = PdfDocument()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
        var y = 50f
        fun newPage() {
            document.finishPage(page)
            pageNumber++
            page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
            y = 50f
        }
        fun line(text: String, size: Float, bold: Boolean = false) {
            paint.textSize = size
            paint.isFakeBoldText = bold
            paint.color = Color.BLACK
            var remaining = text
            while (remaining.isNotEmpty()) {
                if (y > 790f) newPage()
                val count = paint.breakText(remaining, true, 495f, null)
                page.canvas.drawText(remaining.substring(0, count), 50f, y, paint)
                remaining = remaining.substring(count)
                y += size + 6f
            }
            if (text.isEmpty()) y += size + 6f
        }
        line("M3Notes", 22f, true)
        line("Export du ${SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE).format(Date())}", 10f)
        y += 10f
        notes.forEach { note ->
            if (y > 730f) newPage()
            line(note.title.ifBlank { "Sans titre" }, 16f, true)
            body(note, false).split("\n").forEach { line(it, 11f) }
            if (note.labels.isNotEmpty()) line("Labels : ${note.labels.joinToString(", ")}", 9f)
            y += 14f
        }
        document.finishPage(page)
        val output = ByteArrayOutputStream()
        document.writeTo(output)
        document.close()
        return output.toByteArray()
    }

    private fun serialize(value: Any?): Any? = when (value) {
        is Timestamp -> JSONObject().put("__type", "timestamp").put("value", value.toDate().time)
        is Map<*, *> -> JSONObject(value.entries.associate { it.key.toString() to serialize(it.value) })
        is List<*> -> JSONArray(value.map(::serialize))
        null -> JSONObject.NULL
        else -> value
    }

    private fun deserialize(value: Any?): Any? = when (value) {
        JSONObject.NULL -> null
        is JSONObject -> {
            if (value.optString("__type") == "timestamp") Timestamp(Date(value.optLong("value")))
            else {
                val map = mutableMapOf<String, Any?>()
                value.keys().forEach { key -> map[key] = deserialize(value.get(key)) }
                map
            }
        }
        is JSONArray -> (0 until value.length()).map { deserialize(value.get(it)) }
        else -> value
    }

    suspend fun completeBackup(userId: String, token: String): ByteArray = withContext(Dispatchers.IO) {
        val notesSnap = db.collection("notes").whereEqualTo("userId", userId).get().await()
        val notes = JSONArray()
        val histories = JSONObject()
        notesSnap.documents.forEach { doc ->
            notes.put(serialize(doc.data?.plus("id" to doc.id)))
            val versions = doc.reference.collection("history").get().await()
            histories.put(doc.id, JSONArray(versions.documents.map { serialize(it.data?.plus("id" to it.id)) }))
        }
        val metaDoc = db.collection("vaultMeta").document(userId).get().await()
        val userData = JSONObject().put("notes", notes).put("histories", histories)
            .put("vaultMeta", if (metaDoc.exists()) serialize(metaDoc.data) else JSONObject.NULL)
        val files = JSONArray()
        drive.list(token).forEach { file ->
            val bytes = drive.downloadBytes(token, file.getString("id"))
            files.put(JSONObject(file.toString()).put("contentBase64", Base64.encodeToString(bytes, Base64.NO_WRAP)))
        }
        JSONObject().put("app", "M3Notes").put("backupType", "complete-data-and-drive")
            .put("version", 2).put("exportedAt", Date().toInstant().toString())
            .put("userData", userData).put("driveFiles", files)
            .put("security", JSONObject().put("vaultAttachments", "Les fichiers du coffre restent chiffrés."))
            .toString().toByteArray()
    }

    suspend fun importSimple(userId: String, uri: Uri): Int = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: error("Fichier illisible")
        val payload = JSONObject(text)
        val notes = payload.optJSONArray("notes") ?: error("Format M3Notes invalide")
        val batch = db.batch()
        var count = 0
        for (i in 0 until notes.length()) {
            val raw = notes.getJSONObject(i)
            val ref = db.collection("notes").document()
            val now = Timestamp.now()
            val data = mutableMapOf<String, Any?>(
                "userId" to userId, "isVault" to false, "isDeleted" to false, "deletedAt" to null,
                "title" to raw.optString("title"), "content" to raw.optString("content"),
                "color" to raw.optString("color", "DEFAULT"),
                "labels" to (raw.optJSONArray("labels")?.let { array -> (0 until array.length()).map(array::getString) } ?: emptyList<String>()),
                "isPinned" to raw.optBoolean("isPinned"), "isFavorite" to raw.optBoolean("isFavorite"),
                "isArchived" to raw.optBoolean("isArchived"), "isChecklist" to raw.optBoolean("isChecklist"),
                "checklist" to deserialize(raw.optJSONArray("checklist") ?: JSONArray()),
                "attachments" to emptyList<Any>(), "imageUrls" to emptyList<Any>(),
                "createdAt" to now, "updatedAt" to now
            )
            batch.set(ref, data)
            count++
        }
        batch.commit().await()
        count
    }

    suspend fun restoreComplete(userId: String, uri: Uri, vaultKey: SecretKeySpec?): String = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: error("Fichier illisible")
        val payload = JSONObject(text)
        require(payload.optString("backupType") == "complete-data-and-drive") { "Sauvegarde complète attendue" }
        val userData = payload.getJSONObject("userData")
        val sourceNotes = userData.optJSONArray("notes") ?: JSONArray()
        val sourceMeta = userData.optJSONObject("vaultMeta")
        val hasVault = (0 until sourceNotes.length()).any { sourceNotes.getJSONObject(it).optBoolean("isVault") }
        if (hasVault && vaultKey == null) error("Déverrouillez le coffre avant de restaurer cette sauvegarde")
        val currentMeta = vault.meta(userId)
        if (sourceMeta != null && currentMeta != null) {
            if (sourceMeta.optString("salt") != currentMeta.salt || sourceMeta.optString("check") != currentMeta.check) {
                error("Restauration refusée : le coffre de la sauvegarde diffère du coffre actuel")
            }
        }
        val token = driveTokenProvider?.invoke() ?: error("Autorisation Drive nécessaire")
        val driveIds = mutableMapOf<String, String>()
        val driveFiles = payload.optJSONArray("driveFiles") ?: JSONArray()
        for (i in 0 until driveFiles.length()) {
            val file = driveFiles.getJSONObject(i)
            val bytes = Base64.decode(file.optString("contentBase64"), Base64.DEFAULT)
            val newId = drive.uploadBytes(token, file.optString("name", "m3notes-fichier"), file.optString("mimeType", "application/octet-stream"), bytes)
            driveIds[file.optString("id")] = newId
        }
        val noteIds = mutableMapOf<String, String>()
        var restoredNotes = 0
        for (i in 0 until sourceNotes.length()) {
            @Suppress("UNCHECKED_CAST")
            val note = deserialize(sourceNotes.getJSONObject(i)) as MutableMap<String, Any?>
            val oldId = note.remove("id") as? String
            note.remove("userId")
            note["userId"] = userId
            (note["attachments"] as? List<*>)?.let { list ->
                note["attachments"] = list.map { raw ->
                    val map: MutableMap<String, Any?> = (raw as? Map<*, *>)?.entries?.associate { it.key.toString() to it.value }?.toMutableMap() ?: mutableMapOf()
                    val old = map["driveFileId"] as? String
                    if (old != null && driveIds.containsKey(old)) map["driveFileId"] = driveIds[old]
                    map
                }
            }
            if (note["isVault"] == true && vaultKey != null) {
                val enc = note["encAttachments"] as? String
                if (!enc.isNullOrBlank()) {
                    val attachments = vault.decryptAttachments(enc, vaultKey).map { it.copy(driveFileId = driveIds[it.driveFileId] ?: it.driveFileId) }
                    note["encAttachments"] = vault.encryptAttachments(attachments, vaultKey)
                }
            }
            val ref = db.collection("notes").document()
            db.batch().set(ref, note).commit().await()
            if (oldId != null) noteIds[oldId] = ref.id
            restoredNotes++
        }
        val histories = userData.optJSONObject("histories") ?: JSONObject()
        var restoredVersions = 0
        histories.keys().forEach { oldId ->
            val newId = noteIds[oldId] ?: return@forEach
            val versions = histories.optJSONArray(oldId) ?: return@forEach
            for (i in 0 until versions.length()) {
                @Suppress("UNCHECKED_CAST")
                val version = deserialize(versions.getJSONObject(i)) as MutableMap<String, Any?>
                version.remove("id")
                db.collection("notes").document(newId).collection("history").add(version).await()
                restoredVersions++
            }
        }
        if (sourceMeta != null && currentMeta == null) {
            db.collection("vaultMeta").document(userId).set(mapOf("salt" to sourceMeta.optString("salt"), "check" to sourceMeta.optString("check"))).await()
        }
        "$restoredNotes note(s), $restoredVersions version(s) et ${driveIds.size} fichier(s) restaurés"
    }

    var driveTokenProvider: (suspend () -> String)? = null
}
