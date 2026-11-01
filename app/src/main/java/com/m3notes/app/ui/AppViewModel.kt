package com.m3notes.app.ui

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import com.m3notes.app.auth.AuthRepository
import com.m3notes.app.auth.DriveAuthManager
import com.m3notes.app.core.Attachment
import com.m3notes.app.core.HistoryVersion
import com.m3notes.app.core.Note
import com.m3notes.app.core.NoteDraft
import com.m3notes.app.data.BackupRepository
import com.m3notes.app.data.DriveRepository
import com.m3notes.app.data.NotesRepository
import com.m3notes.app.data.VaultRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.crypto.spec.SecretKeySpec

private val Application.dataStore by preferencesDataStore("m3notes-settings")
private val DARK = booleanPreferencesKey("dark")

data class PendingExport(val filename: String, val mimeType: String, val bytes: ByteArray)

data class UiState(
    val user: FirebaseUser? = null,
    val authLoading: Boolean = true,
    val notes: List<Note> = emptyList(),
    val notesError: String? = null,
    val dark: Boolean = false,
    val viewMode: String = "active",
    val search: String = "",
    val activeLabel: String? = null,
    val sortBy: String = "updatedAt",
    val selectedIds: Set<String> = emptySet(),
    val vaultKey: SecretKeySpec? = null,
    val hasVault: Boolean? = null,
    val vaultNotes: List<Note> = emptyList(),
    val vaultError: String? = null,
    val message: String? = null,
    val busy: Boolean = false,
    val pendingExport: PendingExport? = null,
    val sharedDraft: NoteDraft? = null
)

class AppViewModel(private val app: Application) : AndroidViewModel(app) {
    private val db = FirebaseFirestore.getInstance()
    val auth = AuthRepository(app)
    val driveAuth = DriveAuthManager(app)
    private val notesRepo = NotesRepository(db)
    private val vaultRepo = VaultRepository(db)
    val drive = DriveRepository(app)
    private val backup = BackupRepository(app, db, drive, vaultRepo)

    private val _state = MutableStateFlow(UiState())
    val state = _state.asStateFlow()
    private var notesJob: Job? = null
    private var lockJob: Job? = null

    init {
        drive.clearOldSharedCache()
        viewModelScope.launch {
            app.dataStore.data.collect { prefs -> _state.update { it.copy(dark = prefs[DARK] ?: false) } }
        }
        viewModelScope.launch {
            auth.observe().collect { user ->
                notesJob?.cancel()
                lockVault()
                _state.update { it.copy(user = user, authLoading = false, notes = emptyList(), selectedIds = emptySet(), hasVault = null, vaultError = null) }
                if (user != null) {
                    notesJob = viewModelScope.launch {
                        notesRepo.observe(user.uid)
                            .catch { error -> _state.update { it.copy(notesError = error.localizedMessage ?: "Chargement impossible") } }
                            .collect { notes ->
                                _state.update { current ->
                                    val decrypted = current.vaultKey?.let { key ->
                                        notes.filter { it.isVault }.mapNotNull { raw -> runCatching { vaultRepo.decrypt(raw, key) }.getOrNull() }
                                    } ?: emptyList()
                                    current.copy(notes = notes, notesError = null, vaultNotes = decrypted)
                                }
                            }
                    }
                }
            }
        }
    }

    private fun message(text: String) = _state.update { it.copy(message = text) }
    fun clearMessage() = _state.update { it.copy(message = null) }
    private val onError: (String) -> Unit = { message(it) }
    private fun uid(): String = state.value.user?.uid ?: error("Utilisateur non connecté")

    fun toggleDark() = viewModelScope.launch { app.dataStore.edit { it[DARK] = !(state.value.dark) } }
    fun setView(mode: String) = _state.update { it.copy(viewMode = if (it.viewMode == mode) "active" else mode, selectedIds = emptySet(), activeLabel = null) }
    fun setSearch(value: String) = _state.update { it.copy(search = value) }
    fun setLabel(value: String?) = _state.update { it.copy(activeLabel = if (it.activeLabel == value) null else value) }
    fun setSort(value: String) = _state.update { it.copy(sortBy = value) }
    fun toggleSelect(id: String) = _state.update { it.copy(selectedIds = if (id in it.selectedIds) it.selectedIds - id else it.selectedIds + id) }
    fun clearSelection() = _state.update { it.copy(selectedIds = emptySet()) }

    fun visibleNotes(): List<Note> {
        val s = state.value
        var list = s.notes.filter { !it.isVault }
        list = when (s.viewMode) {
            "trash" -> list.filter { it.isDeleted }
            "archived" -> list.filter { it.isArchived && !it.isDeleted }
            "favorites" -> list.filter { it.isFavorite && !it.isArchived && !it.isDeleted }
            else -> list.filter { !it.isArchived && !it.isDeleted }
        }
        s.activeLabel?.let { label -> list = list.filter { label in it.labels } }
        val query = s.search.trim().lowercase()
        if (query.isNotEmpty()) list = list.filter { note ->
            note.title.lowercase().contains(query) || note.content.lowercase().contains(query) || note.labels.any { it.lowercase().contains(query) }
        }
        return list.sortedWith(compareByDescending<Note> { if (s.viewMode == "active") it.isPinned else false }.thenByDescending {
            if (s.sortBy == "createdAt") it.createdAt ?: 0 else it.updatedAt ?: it.createdAt ?: 0
        })
    }

    fun saveEditor(noteId: String, draft: NoteDraft, vault: Boolean): String? {
        return runCatching {
            if (vault) {
                val key = state.value.vaultKey ?: error("Coffre verrouillé")
                val original = state.value.vaultNotes.find { it.id == noteId }
                if (original == null) vaultRepo.create(uid(), key, draft.title, draft.content, draft.attachments, onError)
                else {
                    vaultRepo.update(original.id, key, draft.title, draft.content, draft.attachments, onError)
                    original.id
                }
            } else {
                val original = state.value.notes.find { it.id == noteId && !it.isVault }
                notesRepo.save(uid(), original, draft, onError)
            }.also { _state.update { current -> current.copy(sharedDraft = null) } }
        }.onFailure { message(it.localizedMessage ?: "Enregistrement impossible") }.getOrNull()
    }

    /** Used by the redesigned editor: waits for the local Firestore commit and surfaces failures. */
    suspend fun saveEditorAwait(noteId: String, draft: NoteDraft, vault: Boolean): String {
        val id = if (vault) {
            val key = state.value.vaultKey ?: error("Coffre verrouillé")
            withContext(Dispatchers.Default) {
                vaultRepo.saveAwait(uid(), noteId.takeIf { it != "new" }, key, draft)
            }
        } else {
            val original = state.value.notes.find { it.id == noteId && !it.isVault }
            notesRepo.saveAwait(uid(), original, draft)
        }
        _state.update { it.copy(sharedDraft = null) }
        return id
    }

    fun togglePin(note: Note) = notesRepo.update(note.id, mapOf("isPinned" to !note.isPinned), onError = onError)
    fun toggleFavorite(note: Note) = notesRepo.update(note.id, mapOf("isFavorite" to !note.isFavorite), onError = onError)
    fun toggleArchive(note: Note) = notesRepo.update(note.id, mapOf("isArchived" to !note.isArchived), onError = onError)
    fun trash(note: Note) { notesRepo.trash(note.id, onError); message("Note déplacée vers la corbeille") }
    fun restore(note: Note) = notesRepo.restore(note.id, onError)
    fun duplicate(note: Note) { notesRepo.duplicate(uid(), note, onError); message("Note dupliquée") }
    fun history(noteId: String) = notesRepo.observeHistory(noteId)
    fun restoreHistory(note: Note, version: HistoryVersion) = notesRepo.restoreHistory(note, version, onError)

    fun bulk(action: String, activity: Activity) {
        val selected = state.value.notes.filter { it.id in state.value.selectedIds }
        if (selected.isEmpty()) return
        when (action) {
            "pin" -> selected.forEach { notesRepo.update(it.id, mapOf("isPinned" to !selected.all { n -> n.isPinned }), onError = onError) }
            "favorite" -> selected.forEach { notesRepo.update(it.id, mapOf("isFavorite" to !selected.all { n -> n.isFavorite }), onError = onError) }
            "archive" -> selected.forEach { notesRepo.update(it.id, mapOf("isArchived" to true), onError = onError) }
            "unarchive" -> selected.forEach { notesRepo.update(it.id, mapOf("isArchived" to false), onError = onError) }
            "trash" -> selected.forEach { notesRepo.trash(it.id, onError) }
            "restore" -> selected.forEach { notesRepo.restore(it.id, onError) }
            "delete" -> viewModelScope.launch {
                _state.update { it.copy(busy = true) }
                runCatching {
                    val needsDrive = selected.any { it.attachments.isNotEmpty() }
                    val token = if (needsDrive) driveAuth.token(activity) else null
                    selected.forEach { note ->
                        notesRepo.deleteForever(note.id) {
                            if (token != null) note.attachments.forEach { drive.delete(token, it.driveFileId) }
                        }
                    }
                }.onFailure { message(it.localizedMessage ?: "Suppression impossible") }
                _state.update { it.copy(busy = false) }
            }
        }
        clearSelection()
    }

    fun transferToVault(note: Note) {
        val key = state.value.vaultKey
        if (key == null) { message("Ouvrez d’abord le coffre"); return }
        if (note.attachments.isNotEmpty() || note.imageUrls.isNotEmpty() || note.isChecklist || note.labels.isNotEmpty() || note.color != "DEFAULT") {
            message("Transfert refusé : pièces jointes, images, checklists, labels et couleurs ne sont pas pris en charge par le coffre v1")
            return
        }
        viewModelScope.launch {
            runCatching {
                vaultRepo.create(uid(), key, note.title, note.content, emptyList(), onError)
                notesRepo.deleteForever(note.id) {}
                message("Note transférée dans le coffre")
            }.onFailure { message(it.localizedMessage ?: "Transfert impossible") }
        }
    }

    fun checkVault() = viewModelScope.launch {
        runCatching { vaultRepo.meta(uid()) != null }
            .onSuccess { exists -> _state.update { it.copy(hasVault = exists, vaultError = null) } }
            .onFailure { _state.update { it.copy(vaultError = "Impossible de vérifier le coffre") } }
    }

    fun setupVault(password: String, confirm: String) {
        if (password.length < 4) { message("Code trop court : 4 caractères minimum"); return }
        if (password != confirm) { message("Les codes ne correspondent pas"); return }
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            runCatching { withContext(Dispatchers.Default) { vaultRepo.setup(uid(), password) } }
                .onSuccess { key -> _state.update { it.copy(vaultKey = key, hasVault = true, vaultError = null) }; scheduleLock() }
                .onFailure { message(it.localizedMessage ?: "Création du coffre impossible") }
            _state.update { it.copy(busy = false) }
        }
    }

    fun unlockVault(password: String) = viewModelScope.launch {
        _state.update { it.copy(busy = true) }
        runCatching { withContext(Dispatchers.Default) { vaultRepo.unlock(uid(), password) } }
            .onSuccess { key ->
                if (key == null) _state.update { it.copy(vaultError = "Code incorrect") }
                else {
                    val decrypted = state.value.notes.filter { it.isVault }.mapNotNull { raw -> runCatching { vaultRepo.decrypt(raw, key) }.getOrNull() }
                    _state.update { it.copy(vaultKey = key, vaultNotes = decrypted, vaultError = null) }
                    scheduleLock()
                }
            }
            .onFailure { _state.update { it.copy(vaultError = "Déverrouillage impossible") } }
        _state.update { it.copy(busy = false) }
    }

    private fun scheduleLock() {
        lockJob?.cancel()
        lockJob = viewModelScope.launch { delay(5 * 60 * 1000); lockVault() }
    }

    fun lockVault() {
        lockJob?.cancel()
        drive.clearDecryptedCache()
        _state.update { it.copy(vaultKey = null, vaultNotes = emptyList()) }
    }

    fun deleteVaultNote(note: Note, activity: Activity) = viewModelScope.launch {
        runCatching {
            val key = state.value.vaultKey ?: error("Coffre verrouillé")
            val attachments = vaultRepo.decryptAttachments(note.encAttachments, key)
            val token = if (attachments.isNotEmpty()) driveAuth.token(activity) else null
            vaultRepo.delete(note, key) { if (token != null) drive.delete(token, it.driveFileId) }
        }.onFailure { message(it.localizedMessage ?: "Suppression impossible") }
    }

    fun attachFiles(noteId: String, vault: Boolean, uris: List<Uri>, activity: Activity) = viewModelScope.launch {
        _state.update { it.copy(busy = true) }
        runCatching {
            val token = driveAuth.token(activity)
            val key = if (vault) state.value.vaultKey ?: error("Coffre verrouillé") else null
            val original = if (vault) state.value.vaultNotes.find { it.id == noteId } else state.value.notes.find { it.id == noteId }
            val current = original?.attachments ?: emptyList()
            val added = uris.map { drive.upload(token, drive.describe(it), noteId, key) }
            val next = current + added
            if (vault) vaultRepo.updateAttachments(noteId, key!!, next, onError)
            else notesRepo.update(noteId, mapOf("attachments" to next.map { it.toMap() }), onError = onError)
            message("${added.size} fichier(s) ajouté(s)")
        }.onFailure { message(it.localizedMessage ?: "Ajout impossible") }
        _state.update { it.copy(busy = false) }
    }

    fun removeAttachment(noteId: String, vault: Boolean, attachment: Attachment, activity: Activity) = viewModelScope.launch {
        runCatching {
            val token = driveAuth.token(activity)
            drive.delete(token, attachment.driveFileId)
            val original = if (vault) state.value.vaultNotes.find { it.id == noteId } else state.value.notes.find { it.id == noteId }
            val next = (original?.attachments ?: emptyList()).filterNot { it.driveFileId == attachment.driveFileId }
            if (vault) vaultRepo.updateAttachments(noteId, state.value.vaultKey!!, next, onError)
            else notesRepo.update(noteId, mapOf("attachments" to next.map { it.toMap() }), onError = onError)
        }.onFailure { message(it.localizedMessage ?: "Suppression impossible") }
    }

    suspend fun openAttachment(attachment: Attachment, vault: Boolean, activity: Activity): Intent {
        val token = driveAuth.token(activity)
        return drive.openIntent(token, attachment, if (vault) state.value.vaultKey else null)
    }

    fun prepareExport(format: String, activity: Activity) = viewModelScope.launch {
        _state.update { it.copy(busy = true) }
        runCatching {
            val active = state.value.notes.filter { !it.isVault && !it.isArchived && !it.isDeleted }
            val pending = when (format) {
                "json" -> PendingExport("m3notes-sauvegarde.json", "application/json", backup.exportJson(active))
                "markdown" -> PendingExport("m3notes.md", "text/markdown", backup.exportMarkdown(active))
                "text" -> PendingExport("m3notes.txt", "text/plain", backup.exportText(active))
                "pdf" -> PendingExport("m3notes.pdf", "application/pdf", withContext(Dispatchers.Default) { backup.exportPdf(active) })
                "complete" -> {
                    val token = driveAuth.token(activity)
                    PendingExport("m3notes-sauvegarde-complete.json", "application/json", backup.completeBackup(uid(), token))
                }
                "vault-header" -> {
                    val meta = vaultRepo.meta(uid()) ?: error("Aucun coffre à exporter")
                    PendingExport("vault-header.json", "application/json", backup.exportVaultHeader(meta))
                }
                else -> error("Format inconnu")
            }
            _state.update { it.copy(pendingExport = pending) }
        }.onFailure { message(it.localizedMessage ?: "Export impossible") }
        _state.update { it.copy(busy = false) }
    }

    fun writeExport(uri: Uri) = viewModelScope.launch {
        val pending = state.value.pendingExport ?: return@launch
        runCatching {
            withContext(Dispatchers.IO) { app.contentResolver.openOutputStream(uri)?.use { it.write(pending.bytes) } ?: error("Écriture impossible") }
            message("Export enregistré")
        }.onFailure { message(it.localizedMessage ?: "Export impossible") }
        _state.update { it.copy(pendingExport = null) }
    }

    fun cancelExport() = _state.update { it.copy(pendingExport = null) }

    fun importBackup(uri: Uri, activity: Activity) = viewModelScope.launch {
        _state.update { it.copy(busy = true) }
        runCatching {
            val text = withContext(Dispatchers.IO) { app.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: error("Fichier illisible") }
            backup.driveTokenProvider = { driveAuth.token(activity) }
            if (text.contains("complete-data-and-drive")) message(backup.restoreComplete(uid(), uri, state.value.vaultKey))
            else message("${backup.importSimple(uid(), uri)} note(s) importée(s)")
        }.onFailure { message(it.localizedMessage ?: "Import impossible") }
        _state.update { it.copy(busy = false) }
    }

    fun receiveShare(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND || intent.type != "text/plain") return
        val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT) ?: ""
        val title = subject.ifBlank { text.lineSequence().firstOrNull { it.isNotBlank() } ?: "" }.take(120)
        _state.update { it.copy(sharedDraft = NoteDraft(title = title, content = text)) }
    }

    fun signOut() {
        lockVault()
        driveAuth.clear()
        auth.signOut()
    }
}
