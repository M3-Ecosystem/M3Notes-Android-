package com.m3notes.app.core

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import java.util.UUID

data class ChecklistItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String = "",
    val isChecked: Boolean = false
)

data class Attachment(
    val driveFileId: String,
    val name: String,
    val mimeType: String = "application/octet-stream",
    val size: Long = 0,
    val relativePath: String? = null,
    val webViewLink: String? = null
) {
    fun toMap(): Map<String, Any?> = buildMap {
        put("driveFileId", driveFileId)
        put("name", name)
        put("mimeType", mimeType)
        put("size", this@Attachment.size)
        relativePath?.let { put("relativePath", it) }
        webViewLink?.let { put("webViewLink", it) }
    }

    companion object {
        fun fromMap(value: Any?): Attachment? {
            val map = value as? Map<*, *> ?: return null
            val id = map["driveFileId"] as? String ?: return null
            return Attachment(
                driveFileId = id,
                name = map["name"] as? String ?: "Fichier",
                mimeType = map["mimeType"] as? String ?: "application/octet-stream",
                size = (map["size"] as? Number)?.toLong() ?: 0,
                relativePath = map["relativePath"] as? String,
                webViewLink = map["webViewLink"] as? String
            )
        }
    }
}

data class Note(
    val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val color: String = "DEFAULT",
    val labels: List<String> = emptyList(),
    val isPinned: Boolean = false,
    val isFavorite: Boolean = false,
    val isArchived: Boolean = false,
    val isDeleted: Boolean = false,
    val isChecklist: Boolean = false,
    val checklist: List<ChecklistItem> = emptyList(),
    val attachments: List<Attachment> = emptyList(),
    val imageUrls: List<String> = emptyList(),
    val isVault: Boolean = false,
    val encTitle: String = "",
    val encContent: String = "",
    val encAttachments: String = "",
    val createdAt: Long? = null,
    val updatedAt: Long? = null,
    val deletedAt: Long? = null,
    val pendingWrites: Boolean = false,
    val fromCache: Boolean = false
) {
    val sortTime: Long get() = updatedAt ?: createdAt ?: 0
    fun toDraft() = NoteDraft(title, content, color, labels, isPinned, isFavorite, isArchived, isChecklist, checklist, attachments, imageUrls)
}

data class NoteDraft(
    val title: String = "",
    val content: String = "",
    val color: String = "DEFAULT",
    val labels: List<String> = emptyList(),
    val isPinned: Boolean = false,
    val isFavorite: Boolean = false,
    val isArchived: Boolean = false,
    val isChecklist: Boolean = false,
    val checklist: List<ChecklistItem> = emptyList(),
    val attachments: List<Attachment> = emptyList(),
    val imageUrls: List<String> = emptyList()
) {
    val isEmpty: Boolean get() = title.isBlank() && content.isBlank() && checklist.none { it.text.isNotBlank() }
    fun fields(): Map<String, Any?> = mapOf(
        "title" to title.trim(),
        "content" to if (isChecklist) "" else content.trim(),
        "color" to color,
        "labels" to labels,
        "isPinned" to isPinned,
        "isFavorite" to isFavorite,
        "isArchived" to isArchived,
        "isChecklist" to isChecklist,
        "checklist" to if (isChecklist) checklist.filter { it.text.isNotBlank() }.map { mapOf("id" to it.id, "text" to it.text, "isChecked" to it.isChecked) } else emptyList<Any>(),
        "attachments" to attachments.map { it.toMap() },
        "imageUrls" to imageUrls
    )
}

data class HistoryVersion(
    val id: String,
    val title: String,
    val content: String,
    val color: String,
    val labels: List<String>,
    val isPinned: Boolean,
    val isFavorite: Boolean,
    val isArchived: Boolean,
    val isChecklist: Boolean,
    val checklist: List<ChecklistItem>,
    val savedAt: Long?
)

data class VaultMeta(val salt: String, val check: String)

fun DocumentSnapshot.toNote(): Note {
    fun bool(key: String) = getBoolean(key) == true
    fun strings(key: String): List<String> = (get(key) as? List<*>)?.filterIsInstance<String>() ?: emptyList()
    fun millis(key: String): Long? = (get(key) as? Timestamp)?.toDate()?.time
    val items = (get("checklist") as? List<*>)?.mapNotNull { raw ->
        val map = raw as? Map<*, *> ?: return@mapNotNull null
        ChecklistItem(
            id = map["id"] as? String ?: UUID.randomUUID().toString(),
            text = map["text"] as? String ?: "",
            isChecked = map["isChecked"] == true
        )
    } ?: emptyList()
    return Note(
        id = id,
        userId = getString("userId") ?: "",
        title = getString("title") ?: "",
        content = getString("content") ?: "",
        color = getString("color") ?: "DEFAULT",
        labels = strings("labels"),
        isPinned = bool("isPinned"),
        isFavorite = bool("isFavorite"),
        isArchived = bool("isArchived"),
        isDeleted = bool("isDeleted"),
        isChecklist = bool("isChecklist"),
        checklist = items,
        attachments = (get("attachments") as? List<*>)?.mapNotNull(Attachment::fromMap) ?: emptyList(),
        imageUrls = strings("imageUrls"),
        isVault = bool("isVault"),
        encTitle = getString("encTitle") ?: "",
        encContent = getString("encContent") ?: "",
        encAttachments = getString("encAttachments") ?: "",
        createdAt = millis("createdAt"),
        updatedAt = millis("updatedAt"),
        deletedAt = millis("deletedAt"),
        pendingWrites = metadata.hasPendingWrites(),
        fromCache = metadata.isFromCache
    )
}

fun Note.historyFields(): Map<String, Any?> = mapOf(
    "title" to title,
    "content" to content,
    "color" to color,
    "isPinned" to isPinned,
    "isFavorite" to isFavorite,
    "isArchived" to isArchived,
    "isChecklist" to isChecklist,
    "checklist" to checklist.map { mapOf("id" to it.id, "text" to it.text, "isChecked" to it.isChecked) },
    "labels" to labels
)

fun DocumentSnapshot.toHistory(): HistoryVersion {
    val items = (get("checklist") as? List<*>)?.mapNotNull { raw ->
        val map = raw as? Map<*, *> ?: return@mapNotNull null
        ChecklistItem(map["id"] as? String ?: "", map["text"] as? String ?: "", map["isChecked"] == true)
    } ?: emptyList()
    return HistoryVersion(
        id = id,
        title = getString("title") ?: "",
        content = getString("content") ?: "",
        color = getString("color") ?: "DEFAULT",
        labels = (get("labels") as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
        isPinned = getBoolean("isPinned") == true,
        isFavorite = getBoolean("isFavorite") == true,
        isArchived = getBoolean("isArchived") == true,
        isChecklist = getBoolean("isChecklist") == true,
        checklist = items,
        savedAt = (get("savedAt") as? Timestamp)?.toDate()?.time
    )
}
