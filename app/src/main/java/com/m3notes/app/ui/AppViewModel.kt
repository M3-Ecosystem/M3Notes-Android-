package com.m3notes.app.ui

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.net.Uri
import android.content.res.Configuration
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import androidx.compose.ui.graphics.Color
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
import com.m3notes.app.data.DraftStore
import com.m3notes.app.data.FolderItem
import com.m3notes.app.data.NotesRepository
import com.m3notes.app.data.VaultRepository
import com.m3notes.app.ui.theme.AppearanceSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.Job
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.crypto.spec.SecretKeySpec

internal val Application.dataStore by preferencesDataStore("m3notes-settings")
private val THEME = stringPreferencesKey("theme_mode")
private val READING_SIZE = stringPreferencesKey("reading_size")
private val NUMBERED_CARDS = booleanPreferencesKey("numbered_cards")
// Apparence — ajouté par la refonte Design System. Les valeurs existantes
// (theme_mode, reading_size, numbered_cards) ne changent pas.
private val PALETTE_INDEX = intPreferencesKey("appearance_palette_index")
private val AMOLED = booleanPreferencesKey("appearance_amoled")
private val ACCENT = stringPreferencesKey("appearance_accent")

/**
 * Délai maximal accordé à Firebase pour restaurer la session avant de conclure
 * à une déconnexion. Voir `AppViewModel.awaitSettledAuthState`.
 *
 * Le cache local répond en général en moins de 100 ms ; 1,5 s couvre un
 * démarrage à froid sur un appareil chargé tout en restant imperceptible
 * quand on est vraiment déconnecté.
 */
private const val AUTH_SETTLE_TIMEOUT_MS = 1_500L

data class PendingExport(val filename: String, val mimeType: String, val bytes: ByteArray)
data class PendingAttachmentDownload(val attachment: Attachment, val vault: Boolean, val userId: String)

data class UiState(
    val user: FirebaseUser? = null,
    val authLoading: Boolean = true,
    val notes: List<Note> = emptyList(),
    val notesError: String? = null,
    val dark: Boolean = false,
    val themeMode: String = "system",
    /** Palette, AMOLED et accent du thème ReadYou (voir ui/theme/M3NotesTheme.kt). */
    val appearance: AppearanceSettings = AppearanceSettings(),
    val readingSize: String = "normal",
    val numberedCards: Boolean = true,
    val draftError: String? = null,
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
    val pendingAttachmentDownload: PendingAttachmentDownload? = null,
    val downloadingAttachment: PendingAttachmentDownload? = null,
    val downloadStatus: String? = null,
    val sharedDraft: NoteDraft? = null
)

class AppViewModel(private val app: Application) : AndroidViewModel(app) {
    private val db = FirebaseFirestore.getInstance()
    val auth = AuthRepository(app)
    val driveAuth = DriveAuthManager(app)
    private val notesRepo = NotesRepository(db)
    private val vaultRepo = VaultRepository(db)
    private val draftStore = DraftStore(app)
    private sealed interface DraftCommand {
        data class Write(val key: SecretKeySpec?, val draft: NoteDraft?) : DraftCommand
        data class Read(val key: SecretKeySpec?, val result: CompletableDeferred<Result<NoteDraft?>>) : DraftCommand
    }
    private val draftChannels = mutableMapOf<String, Channel<DraftCommand>>()
    val drive = DriveRepository(app)
    private val backup = BackupRepository(app, db, drive, vaultRepo)

    private var systemDark = (app.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    private val _state = MutableStateFlow(UiState(dark = systemDark))
    val state = _state.asStateFlow()
    private var notesJob: Job? = null
    private var lockJob: Job? = null
    private var downloadJob: Job? = null
    /** Job qui tranche « déconnecté » après un délai, voir [awaitSettledAuthState]. */
    private var authSettleJob: Job? = null
    /** Vrai dès qu'un état d'authentification fiable (utilisateur ou absence confirmée) a été reçu. */
    private var authSettled = false

    init {
        drive.clearOldSharedCache()
        drive.clearAbandonedAttachmentDownloads()
        viewModelScope.launch {
            app.dataStore.data.collect { prefs ->
                val mode = prefs[THEME]?.takeIf { it in setOf("system", "light", "dark") } ?: "system"
                _state.update {
                    it.copy(
                        themeMode = mode,
                        dark = if (mode == "system") systemDark else mode == "dark",
                        readingSize = prefs[READING_SIZE]?.takeIf { size -> size in setOf("small", "normal", "large") } ?: "normal",
                        numberedCards = prefs[NUMBERED_CARDS] ?: true,
                        appearance = AppearanceSettings(
                            paletteIndex = AppearanceSettings.normalizePalette(
                                prefs[PALETTE_INDEX] ?: AppearanceSettings.DEFAULT_PALETTE_INDEX
                            ),
                            amoled = prefs[AMOLED] ?: false,
                            accent = prefs[ACCENT]?.let { hex -> runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrNull() }
                        )
                    )
                }
            }
        }
        viewModelScope.launch {
            auth.observe().collect { user ->
                // Un `null` ne veut pas dire « déconnecté » : Firebase émet `null`
                // tant qu'il n'a pas fini de restaurer la session depuis son cache.
                // Tant que ce n'est pas tranché, on garde l'écran de chargement au
                // lieu d'afficher le formulaire de connexion — c'était le flash
                // constaté en entrant dans le coffre.
                if (user == null && !awaitSettledAuthState()) return@collect
                // Un utilisateur, ou une absence confirmée : plus besoin d'attendre.
                markAuthSettled()
                if (state.value.user?.uid != user?.uid) cancelAttachmentDownload()
                notesJob?.cancel()
                lockVault()
                _state.update {
                    it.copy(
                        user = user,
                        authLoading = false,
                        hasVault = null,
                        notes = emptyList(),
                        selectedIds = emptySet(),
                        vaultKey = null,
                        vaultNotes = emptyList(),
                        vaultError = null
                    )
                }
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

    /**
     * Décide si un `null` d'authentification signifie vraiment « déconnecté ».
     *
     * `FirebaseAuth` émet `null` à l'abonnement **avant** d'avoir restauré la
     * session persistée. Traiter ce `null` comme une déconnexion affichait
     * l'écran de connexion (e-mail, mot de passe, Google) pendant que Firebase
     * finissait son travail, puis l'écran réel reprenait la main : c'est le
     * clignotement observé en entrant dans le coffre, et plus généralement
     * après un retour d'arrière-plan quand Android a recréé l'activité.
     *
     * On attend donc un état stable avant de conclure :
     * - un utilisateur a déjà été vu → le `null` est une vraie déconnexion ;
     * - sinon, on laisse passer les `null` courts, et on ne conclut
     *   « déconnecté » qu'après [AUTH_SETTLE_TIMEOUT_MS] sans session. Le cache
     *   local de Firebase répond en général en moins de 100 ms ; un appareil
     *   froid ou très chargé peut dépasser 1 s.
     *
     * @return `true` si le `null` doit être pris pour une déconnexion réelle.
     */
    private suspend fun awaitSettledAuthState(): Boolean {
        if (authSettled) return true
        // Une seule échéance, partagée : on ne veut pas repartir le compte à
        // chaque événement, sinon une suite de `null` rapprochés repousserait
        // indéfiniment l'affichage de l'écran de connexion.
        val job = authSettleJob ?: viewModelScope.launch {
            delay(AUTH_SETTLE_TIMEOUT_MS)
            markAuthSettled()
        }.also { authSettleJob = it }
        // `join` ne lève pas : l'attente s'arrête aussi si le job est annulé,
        // par exemple parce qu'une session vient d'arriver. On ne conclut donc
        // « déconnecté » que si le délai est vraiment allé à son terme.
        job.join()
        return authSettled
    }

    /** Enregistre l'état d'authentification comme fiable, et arrête l'échéance. */
    private fun markAuthSettled() {
        authSettled = true
        // On ne s'annule pas soi-même : annuler le job en cours ferait lever
        // l'exception d'annulation à l'intérieur du job lui-même.
        authSettleJob?.let { if (it.isActive) it.cancel() }
        authSettleJob = null
    }

    private fun message(text: String) = _state.update { it.copy(message = text) }
    fun clearMessage() = _state.update { it.copy(message = null) }
    private val onError: (String) -> Unit = { message(it) }
    private fun uid(): String = state.value.user?.uid ?: error("Utilisateur non connecté")

    fun setSystemDark(dark: Boolean) {
        systemDark = dark
        _state.update { if (it.themeMode == "system") it.copy(dark = dark) else it }
    }

    fun setThemeMode(mode: String) = viewModelScope.launch {
        require(mode in setOf("system", "light", "dark"))
        app.dataStore.edit { it[THEME] = mode }
    }
    fun setReadingSize(size: String) = viewModelScope.launch {
        require(size in setOf("small", "normal", "large"))
        app.dataStore.edit { it[READING_SIZE] = size }
    }

    fun setNumberedCards(enabled: Boolean) = viewModelScope.launch {
        app.dataStore.edit { it[NUMBERED_CARDS] = enabled }
    }

    // --- Apparence (refonte Design System) -----------------------------------
    // Trois setters additifs : aucune méthode existante n'est modifiée.

    fun setPaletteIndex(index: Int) = viewModelScope.launch {
        app.dataStore.edit { it[PALETTE_INDEX] = AppearanceSettings.normalizePalette(index) }
    }

    fun setAmoled(enabled: Boolean) = viewModelScope.launch {
        app.dataStore.edit { it[AMOLED] = enabled }
    }

    /** @param hex couleur au format `#RRGGBB`, ou null pour revenir à la palette seule. */
    fun setAccent(hex: String?) = viewModelScope.launch {
        app.dataStore.edit {
            if (hex == null) it.remove(ACCENT) else it[ACCENT] = hex
        }
    }

    private fun draftChannel(user: String, noteId: String, vault: Boolean): Channel<DraftCommand> {
        val channelKey = "$user/$vault/$noteId"
        return draftChannels.getOrPut(channelKey) {
            Channel<DraftCommand>(Channel.UNLIMITED).also { queue ->
                viewModelScope.launch(Dispatchers.IO) {
                    var buffered: DraftCommand? = null
                    while (true) {
                        var operation = buffered ?: queue.receiveCatching().getOrNull() ?: break
                        buffered = null
                        // Coalesce consecutive writes without overtaking a queued read.
                        if (operation is DraftCommand.Write) {
                            while (true) {
                                val next = queue.tryReceive().getOrNull() ?: break
                                if (next is DraftCommand.Write) operation = next else { buffered = next; break }
                            }
                        }
                        when (val command = operation) {
                            is DraftCommand.Write -> runCatching { draftStore.write(user, noteId, vault, command.key, command.draft) }
                                .onFailure { error -> _state.update { it.copy(draftError = "Impossible de conserver le brouillon sur cet appareil : ${error.localizedMessage ?: "erreur"}") } }
                            is DraftCommand.Read -> command.result.complete(runCatching { draftStore.load(user, noteId, vault, command.key) })
                        }
                    }
                }
            }
        }
    }

    // Reads follow all preceding writes for the same note, even during a quick reopen.
    suspend fun loadDraft(noteId: String, vault: Boolean): NoteDraft? {
        val user = uid()
        val key = if (vault) state.value.vaultKey ?: error("Coffre verrouillé") else null
        val result = CompletableDeferred<Result<NoteDraft?>>()
        draftChannel(user, noteId, vault).send(DraftCommand.Read(key, result))
        return result.await().getOrThrow()
    }

    fun queueDraft(noteId: String, vault: Boolean, draft: NoteDraft?) {
        val user = state.value.user?.uid ?: return
        val key = if (vault) state.value.vaultKey ?: return else null
        draftChannel(user, noteId, vault).trySend(DraftCommand.Write(key, draft))
    }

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

    /** Confirms that the specific write is visible in Firestore’s local cache. */
    suspend fun saveEditorAwait(noteId: String, draft: NoteDraft, vault: Boolean): String {
        val id = if (vault) {
            val key = state.value.vaultKey ?: error("Coffre verrouillé")
            withContext(Dispatchers.Default) {
                vaultRepo.saveAwait(uid(), noteId.takeIf { it != "new" }, key, draft, onError)
            }
        } else {
            val original = state.value.notes.find { it.id == noteId && !it.isVault }
            if (noteId != "new" && original == null) error("Note introuvable : impossible de l’enregistrer")
            notesRepo.saveAwait(uid(), original, draft, onError)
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

    /**
     * Demande l'état du coffre (existe / n'existe pas encore).
     *
     * `hasVault` est d'abord remis à `null`, qui signifie « inconnu » :
     * l'écran affiche alors un indicateur au lieu du formulaire. Sans cette
     * remise à zéro, l'écran réutilisait la valeur de la visite précédente et
     * pouvait proposer « Créer le coffre » à quelqu'un dont le coffre existe
     * déjà, pendant le temps de la requête Firestore.
     */
    fun checkVault() {
        // Garde unifiée : `uid()` lève si la session n'est pas prête. Ici on
        // préfère ne rien faire, l'écran réessaiera au retour de session.
        if (state.value.user == null) return
        // Si le coffre est déjà déverrouillé, on ne sait pas encore s'il existe
        // côté serveur : remettre `hasVault` à null ferait disparaître la liste
        // des notes. C'est aussi ce qui se passait à chaque entrée dans le
        // coffre, parce que la connexion remet `hasVault` à zéro.
        if (state.value.vaultKey != null) return
        _state.update { it.copy(hasVault = null, vaultError = null) }
        viewModelScope.launch {
            runCatching { vaultRepo.meta(uid()) != null }
                .onSuccess { exists -> _state.update { it.copy(hasVault = exists, vaultError = null) } }
                // `error` nommé explicitement : un `it` interne masquerait
                // l'exception derrière l'état.
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            hasVault = null,
                            vaultError = "Impossible de vérifier le coffre : ${error.localizedMessage ?: "connexion requise"}"
                        )
                    }
                }
        }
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
        if (state.value.downloadingAttachment?.vault == true) cancelAttachmentDownload()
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

    /** Recordings are attached only after confirmation; temporary source stays private. */
    suspend fun attachVoice(noteId: String, vault: Boolean, uri: Uri, name: String, size: Long, activity: Activity) {
        check(!state.value.busy && state.value.downloadingAttachment == null) { "Une opération est déjà en cours" }
        val user = state.value.user?.uid ?: error("Compte non connecté")
        val key = if (vault) state.value.vaultKey ?: error("Coffre verrouillé") else null
        val original = (if (vault) state.value.vaultNotes else state.value.notes).find { it.id == noteId } ?: error("Note introuvable")
        _state.update { it.copy(busy = true) }
        var uploaded = false
        try {
            val token = driveAuth.token(activity)
            if (state.value.user?.uid != user || (vault && state.value.vaultKey !== key)) error("Compte ou coffre modifié")
            val local = DriveRepository.LocalFile(uri, name, "audio/mp4", size)
            val attachment = drive.upload(token, local, noteId, key)
            uploaded = true
            if (state.value.user?.uid != user || (vault && state.value.vaultKey !== key)) error("Compte ou coffre modifié")
            val next = original.attachments + attachment
            if (vault) vaultRepo.updateAttachmentsAwait(noteId, key!!, next, onError) else notesRepo.appendAttachmentAwait(noteId, attachment, onError)
            message("Note vocale ajoutée")
        } catch (e: Exception) {
            if (uploaded) throw IllegalStateException((e.localizedMessage ?: "Enregistrement impossible") + ". Le fichier peut rester sans lien dans Drive ; vérifie avant de réessayer.", e)
            throw e
        } finally { _state.update { it.copy(busy = false) } }
    }

    /** Upload one item at a time, persisting each before starting the next. */
    internal fun attachFolderFiles(noteId: String, vault: Boolean, files: List<FolderItem>, activity: Activity) = viewModelScope.launch {
        if (state.value.busy || state.value.downloadingAttachment != null) { message("Une opération est déjà en cours"); return@launch }
        val user = state.value.user?.uid ?: run { message("Compte non connecté"); return@launch }
        val key = if (vault) state.value.vaultKey ?: run { message("Coffre verrouillé"); return@launch } else null
        val original = (if (vault) state.value.vaultNotes else state.value.notes).find { it.id == noteId }
            ?: run { message("Note introuvable"); return@launch }
        _state.update { it.copy(busy = true) }
        var count = 0
        var orphan = false
        try {
            val token = driveAuth.token(activity)
            var attachments = original.attachments
            for (file in files) {
                currentCoroutineContext().ensureActive()
                if (state.value.user?.uid != user || (vault && state.value.vaultKey !== key)) error("Compte ou coffre modifié")
                val local = drive.describe(file.uri).copy(relativePath = file.path)
                val added = drive.upload(token, local, noteId, key)
                orphan = true
                if (state.value.user?.uid != user || (vault && state.value.vaultKey !== key)) error("Compte ou coffre modifié après l’envoi")
                val next = attachments + added
                if (vault) vaultRepo.updateAttachmentsAwait(noteId, key!!, next, onError)
                else notesRepo.appendAttachmentAwait(noteId, added, onError)
                orphan = false; attachments = next; count++
            }
            message("$count fichier(s) ajouté(s) à la note")
        } catch (e: Exception) {
            message("Import arrêté : $count fichier(s) ajouté(s). ${e.localizedMessage ?: "Erreur"}" +
                if (orphan) " Un fichier envoyé peut rester sans lien dans Drive." else "")
        } finally { _state.update { it.copy(busy = false) } }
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

    /** Called only after the vault warning (when applicable). */
    fun prepareAttachmentDownload(attachment: Attachment, vault: Boolean): Intent? {
        val current = state.value
        val user = current.user?.uid ?: run { message("Utilisateur non connecté"); return null }
        if (current.busy || current.pendingAttachmentDownload != null || current.downloadingAttachment != null) {
            message("Une opération est déjà en cours")
            return null
        }
        if (vault && current.vaultKey == null) { message("Déverrouille d’abord le coffre"); return null }
        if (attachment.driveFileId.isBlank()) { message("Fichier Drive introuvable"); return null }
        _state.update { it.copy(pendingAttachmentDownload = PendingAttachmentDownload(attachment, vault, user)) }
        return Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
    }

    fun attachmentPickerFailed() {
        _state.update { it.copy(pendingAttachmentDownload = null) }
        message("Impossible d’ouvrir le sélecteur de fichiers")
    }

    fun attachmentDestinationChosen(uri: Uri?, activity: Activity) {
        val request = state.value.pendingAttachmentDownload
        _state.update { it.copy(pendingAttachmentDownload = null) }
        if (request == null) {
            if (uri != null) message("Téléchargement interrompu : aucun dossier utilisé")
            return
        }
        if (uri == null) return // Picker cancelled: no document was selected.
        _state.update { it.copy(downloadingAttachment = request, downloadStatus = "Préparation…") }
        val job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            try {
                if (state.value.user?.uid != request.userId) error("Le compte a changé")
                val key = if (request.vault) state.value.vaultKey ?: error("Le coffre est verrouillé") else null
                val token = driveAuth.token(activity)
                currentCoroutineContext().ensureActive()
                if (state.value.user?.uid != request.userId || (request.vault && state.value.vaultKey !== key)) error("Le compte ou le coffre a changé")
                drive.downloadToFolder(token, request.attachment, uri, key) { phase -> _state.update { it.copy(downloadStatus = phase) } }
                currentCoroutineContext().ensureActive()
                message("Fichier enregistré dans l’emplacement choisi")
            } catch (error: Throwable) {
                if (error is Error) throw error
                val cancelled = error is CancellationException || !currentCoroutineContext().isActive
                val integrityError = generateSequence(error) { it.cause }.any { it is javax.crypto.AEADBadTagException }
                val reason = when {
                    cancelled -> "Téléchargement annulé"
                    integrityError -> "Impossible de vérifier l’intégrité du fichier du coffre"
                    else -> "Téléchargement impossible : ${error.localizedMessage ?: "erreur inconnue"}"
                }
                message(reason + ". Un nouveau fichier vide ou incomplet peut rester dans le dossier choisi ; vérifie-le.")
            } finally {
                _state.update { it.copy(downloadingAttachment = null, downloadStatus = null) }
            }
        }
        downloadJob = job
        job.start()
    }

    fun cancelAttachmentDownload() {
        downloadJob?.cancel()
        drive.cancelAttachmentDownload()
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
        cancelAttachmentDownload()
        lockVault()
        driveAuth.clear()
        auth.signOut()
    }
}
