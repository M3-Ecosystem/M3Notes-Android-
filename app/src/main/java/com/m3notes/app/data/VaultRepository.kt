package com.m3notes.app.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.m3notes.app.core.Attachment
import com.m3notes.app.core.Note
import com.m3notes.app.core.VaultCrypto
import com.m3notes.app.core.VaultMeta
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import javax.crypto.spec.SecretKeySpec

class VaultRepository(private val db: FirebaseFirestore) {
    private val notes get() = db.collection("notes")

    suspend fun meta(userId: String): VaultMeta? {
        val snapshot = db.collection("vaultMeta").document(userId).get().await()
        if (!snapshot.exists()) return null
        return VaultMeta(snapshot.getString("salt") ?: "", snapshot.getString("check") ?: "")
    }

    suspend fun setup(userId: String, password: String): SecretKeySpec {
        val (meta, key) = VaultCrypto.createMeta(password)
        db.collection("vaultMeta").document(userId).set(mapOf("salt" to meta.salt, "check" to meta.check)).await()
        return key
    }

    suspend fun unlock(userId: String, password: String): SecretKeySpec? {
        val meta = meta(userId) ?: return null
        return VaultCrypto.unlock(password, meta)
    }

    private fun attachmentsJson(attachments: List<Attachment>): String {
        val array = JSONArray()
        attachments.forEach { array.put(JSONObject(it.toMap())) }
        return array.toString()
    }

    fun decryptAttachments(payload: String, key: SecretKeySpec): List<Attachment> {
        if (payload.isBlank()) return emptyList()
        val array = JSONArray(VaultCrypto.decryptText(key, payload))
        return (0 until array.length()).mapNotNull { index ->
            val obj = array.optJSONObject(index) ?: return@mapNotNull null
            Attachment(
                driveFileId = obj.optString("driveFileId"),
                name = obj.optString("name", "Fichier"),
                mimeType = obj.optString("mimeType", "application/octet-stream"),
                size = obj.optLong("size", 0),
                relativePath = obj.optString("relativePath").takeIf { it.isNotBlank() },
                webViewLink = obj.optString("webViewLink").takeIf { it.isNotBlank() }
            )
        }.filter { it.driveFileId.isNotBlank() }
    }

    fun encryptAttachments(attachments: List<Attachment>, key: SecretKeySpec): String =
        VaultCrypto.encryptText(key, attachmentsJson(attachments))

    fun decrypt(note: Note, key: SecretKeySpec): Note = note.copy(
        title = if (note.encTitle.isBlank()) "" else VaultCrypto.decryptText(key, note.encTitle),
        content = if (note.encContent.isBlank()) "" else VaultCrypto.decryptText(key, note.encContent),
        attachments = decryptAttachments(note.encAttachments, key)
    )

    fun create(userId: String, key: SecretKeySpec, title: String, content: String, attachments: List<Attachment>, onError: (String) -> Unit): String {
        val ref = notes.document()
        val now = Timestamp.now()
        ref.set(mapOf(
            "userId" to userId, "isVault" to true,
            "isPinned" to false, "isArchived" to false, "isDeleted" to false, "deletedAt" to null,
            "encTitle" to VaultCrypto.encryptText(key, title.trim()),
            "encContent" to VaultCrypto.encryptText(key, content),
            "encAttachments" to VaultCrypto.encryptText(key, attachmentsJson(attachments)),
            "createdAt" to now, "updatedAt" to now
        )).addOnFailureListener { onError(it.localizedMessage ?: "Enregistrement du coffre impossible") }
        return ref.id
    }

    fun update(noteId: String, key: SecretKeySpec, title: String, content: String, attachments: List<Attachment>, onError: (String) -> Unit) {
        notes.document(noteId).update(mapOf(
            "encTitle" to VaultCrypto.encryptText(key, title.trim()),
            "encContent" to VaultCrypto.encryptText(key, content),
            "encAttachments" to VaultCrypto.encryptText(key, attachmentsJson(attachments)),
            "updatedAt" to Timestamp.now()
        )).addOnFailureListener { onError(it.localizedMessage ?: "Enregistrement du coffre impossible") }
    }

    suspend fun saveAwait(userId: String, noteId: String?, key: SecretKeySpec, draft: com.m3notes.app.core.NoteDraft, onSyncError: (String) -> Unit): String {
        val timestamp = nextLocalWriteTimestamp()
        val payload = mapOf(
            "encTitle" to VaultCrypto.encryptText(key, draft.title.trim()),
            "encContent" to VaultCrypto.encryptText(key, draft.content),
            "encAttachments" to encryptAttachments(draft.attachments, key),
            "updatedAt" to timestamp
        )
        return if (noteId == null) {
            val ref = notes.document()
            val now = Timestamp.now()
            val data = payload + mapOf(
                "userId" to userId, "isVault" to true, "isPinned" to false, "isArchived" to false,
                "isDeleted" to false, "deletedAt" to null, "createdAt" to now
            )
            awaitLocalWrite(ref, timestamp, onSyncError) { ref.set(data) }
            ref.id
        } else {
            val ref = notes.document(noteId)
            awaitLocalWrite(ref, timestamp, onSyncError) { ref.update(payload) }
            noteId
        }
    }

    suspend fun updateAttachmentsAwait(noteId: String, key: SecretKeySpec, attachments: List<Attachment>, onSyncError: (String) -> Unit) {
        val ref = notes.document(noteId); val timestamp = nextLocalWriteTimestamp()
        val payload = mapOf("encAttachments" to encryptAttachments(attachments, key), "updatedAt" to timestamp)
        awaitLocalWrite(ref, timestamp, onSyncError) { ref.update(payload) }
    }

    fun updateAttachments(noteId: String, key: SecretKeySpec, attachments: List<Attachment>, onError: (String) -> Unit) {
        notes.document(noteId).update(mapOf(
            "encAttachments" to VaultCrypto.encryptText(key, attachmentsJson(attachments)),
            "updatedAt" to Timestamp.now()
        )).addOnFailureListener { onError(it.localizedMessage ?: "Mise à jour des pièces jointes impossible") }
    }

    suspend fun delete(note: Note, key: SecretKeySpec?, deleteAttachment: suspend (Attachment) -> Unit) {
        val attachments = if (key != null && note.encAttachments.isNotBlank()) decryptAttachments(note.encAttachments, key) else emptyList()
        attachments.forEach { deleteAttachment(it) }
        notes.document(note.id).delete().await()
    }
}
