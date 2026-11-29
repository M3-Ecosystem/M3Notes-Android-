package com.m3notes.app.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.m3notes.app.core.Attachment
import com.m3notes.app.core.HistoryVersion
import com.m3notes.app.core.Note
import com.m3notes.app.core.NoteDraft
import com.m3notes.app.core.historyFields
import com.m3notes.app.core.toHistory
import com.m3notes.app.core.toNote
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class NotesRepository(private val db: FirebaseFirestore) {
    private val notes get() = db.collection("notes")

    fun observe(userId: String): Flow<List<Note>> = callbackFlow {
        val registration = notes.whereEqualTo("userId", userId)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    close(error)
                } else {
                    trySend(snapshot?.documents?.map { it.toNote() } ?: emptyList()).isSuccess
                }
            }
        awaitClose { registration.remove() }
    }

    fun observeHistory(noteId: String): Flow<List<HistoryVersion>> = callbackFlow {
        val registration = notes.document(noteId).collection("history")
            .orderBy("savedAt", Query.Direction.DESCENDING)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) close(error)
                else trySend(snapshot?.documents?.map { it.toHistory() } ?: emptyList()).isSuccess
            }
        awaitClose { registration.remove() }
    }

    fun create(userId: String, draft: NoteDraft, onError: (String) -> Unit): String {
        val ref = notes.document()
        val now = Timestamp.now()
        val data = draft.fields() + mapOf(
            "userId" to userId,
            "isVault" to false,
            "isDeleted" to false,
            "deletedAt" to null,
            "createdAt" to now,
            "updatedAt" to now
        )
        ref.set(data).addOnFailureListener { onError(it.localizedMessage ?: "Enregistrement impossible") }
        return ref.id
    }

    fun save(userId: String, original: Note?, draft: NoteDraft, onError: (String) -> Unit): String {
        if (original == null) return create(userId, draft, onError)
        val ref = notes.document(original.id)
        val batch = db.batch()
        val changed = original.historyFields() != (original.toDraft().let {
            original.copy(
                title = draft.title.trim(), content = if (draft.isChecklist) "" else draft.content,
                color = draft.color, labels = draft.labels, isPinned = draft.isPinned,
                isFavorite = draft.isFavorite, isArchived = draft.isArchived,
                isChecklist = draft.isChecklist,
                checklist = if (draft.isChecklist) draft.checklist.filter { it.text.isNotBlank() } else emptyList()
            ).historyFields()
        })
        if (changed) {
            val history = ref.collection("history").document()
            batch.set(history, original.historyFields() + ("savedAt" to Timestamp.now()))
        }
        batch.update(ref, draft.fields() + ("updatedAt" to Timestamp.now()))
        batch.commit().addOnFailureListener { onError(it.localizedMessage ?: "Enregistrement impossible") }
        return original.id
    }

    /** Imports preserve leading/trailing whitespace; they do not use the editor's trimmed fields. */
    suspend fun saveImportedAwait(userId: String, draft: NoteDraft, onSyncError: (String) -> Unit): String {
        val ref = notes.document()
        val now = nextLocalWriteTimestamp()
        val data = draft.fields() + mapOf("content" to draft.content, "userId" to userId, "isVault" to false,
            "isDeleted" to false, "deletedAt" to null, "createdAt" to now, "updatedAt" to now)
        awaitLocalWrite(ref, now, onSyncError) { ref.set(data) }
        return ref.id
    }

    /** Returns once the write is visible locally; server errors are reported asynchronously. */
    suspend fun saveAwait(userId: String, original: Note?, draft: NoteDraft, onSyncError: (String) -> Unit): String {
        if (original == null) {
            val ref = notes.document()
            val now = nextLocalWriteTimestamp()
            val data = draft.fields() + mapOf(
                "userId" to userId, "isVault" to false, "isDeleted" to false, "deletedAt" to null,
                "createdAt" to now, "updatedAt" to now
            )
            awaitLocalWrite(ref, now, onSyncError) { ref.set(data) }
            return ref.id
        }
        val ref = notes.document(original.id)
        val batch = db.batch()
        val next = original.copy(
            title = draft.title.trim(), content = if (draft.isChecklist) "" else draft.content,
            color = draft.color, labels = draft.labels, isPinned = draft.isPinned,
            isFavorite = draft.isFavorite, isArchived = draft.isArchived,
            isChecklist = draft.isChecklist,
            checklist = if (draft.isChecklist) draft.checklist.filter { it.text.isNotBlank() } else emptyList()
        )
        if (original.historyFields() != next.historyFields()) {
            batch.set(ref.collection("history").document(), original.historyFields() + ("savedAt" to Timestamp.now()))
        }
        val now = nextLocalWriteTimestamp()
        batch.update(ref, draft.fields() + ("updatedAt" to now))
        awaitLocalWrite(ref, now, onSyncError) { batch.commit() }
        return original.id
    }

    /** Firestore arrayUnion avoids replacing another device's newly added attachment. */
    suspend fun appendAttachmentAwait(noteId: String, attachment: Attachment, onSyncError: (String) -> Unit) {
        val ref = notes.document(noteId); val now = nextLocalWriteTimestamp()
        awaitLocalWrite(ref, now, onSyncError) { ref.update(mapOf("attachments" to FieldValue.arrayUnion(attachment.toMap()), "updatedAt" to now)) }
    }

    fun update(noteId: String, fields: Map<String, Any?>, touch: Boolean = true, onError: (String) -> Unit) {
        val payload = if (touch) fields + ("updatedAt" to Timestamp.now()) else fields
        notes.document(noteId).update(payload).addOnFailureListener { onError(it.localizedMessage ?: "Modification impossible") }
    }

    fun trash(noteId: String, onError: (String) -> Unit) =
        update(noteId, mapOf("isDeleted" to true, "deletedAt" to Timestamp.now()), touch = false, onError = onError)

    fun restore(noteId: String, onError: (String) -> Unit) =
        update(noteId, mapOf("isDeleted" to false, "deletedAt" to null), onError = onError)

    fun duplicate(userId: String, note: Note, onError: (String) -> Unit): String =
        create(userId, note.toDraft().copy(isPinned = false, isFavorite = false, isArchived = false), onError)

    fun restoreHistory(note: Note, version: HistoryVersion, onError: (String) -> Unit) {
        val ref = notes.document(note.id)
        val batch = db.batch()
        batch.set(ref.collection("history").document(), note.historyFields() + ("savedAt" to Timestamp.now()))
        batch.update(ref, mapOf(
            "title" to version.title, "content" to version.content, "color" to version.color,
            "labels" to version.labels, "isPinned" to version.isPinned, "isFavorite" to version.isFavorite,
            "isArchived" to version.isArchived, "isChecklist" to version.isChecklist,
            "checklist" to version.checklist.map { mapOf("id" to it.id, "text" to it.text, "isChecked" to it.isChecked) },
            "updatedAt" to Timestamp.now()
        ))
        batch.commit().addOnFailureListener { onError(it.localizedMessage ?: "Restauration impossible") }
    }

    suspend fun deleteForever(note: String, deleteAttachments: suspend () -> Unit) {
        deleteAttachments()
        val ref = notes.document(note)
        val history = ref.collection("history").get().await()
        val batch = db.batch()
        history.documents.forEach { batch.delete(it.reference) }
        batch.delete(ref)
        batch.commit().await()
    }
}
