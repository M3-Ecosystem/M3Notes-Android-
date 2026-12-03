package com.m3notes.app.ui.screens

import android.app.Activity
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.view.WindowCompat
import com.m3notes.app.core.Attachment
import com.m3notes.app.core.ChecklistItem
import com.m3notes.app.core.NoteDraft
import com.m3notes.app.reminders.Reminders
import com.m3notes.app.reader.CodeModeStore
import com.m3notes.app.reader.LanguageDetector
import com.m3notes.app.reader.NoteViewMode
import com.m3notes.app.reader.NoteViewModeLabels
import com.m3notes.app.reader.colorCode
import com.m3notes.app.data.OnDeviceOcr
import com.m3notes.app.data.FolderItem
import com.m3notes.app.data.FolderScan
import com.m3notes.app.video.VideoDialog
import com.m3notes.app.video.LinkDecision
import com.m3notes.app.video.LinkOutcome
import com.m3notes.app.video.VideoHostCache
import com.m3notes.app.video.decideLink
import com.m3notes.app.video.rememberVerdict
import com.m3.designsystem.components.M3Button
import com.m3.designsystem.theme.M3Dimensions
import com.m3.designsystem.components.M3Dialog
import com.m3.designsystem.components.M3DropdownMenu
import com.m3.designsystem.components.M3SelectionChip
import com.m3.designsystem.components.M3TextField
import com.m3notes.app.ui.AppViewModel
import com.m3notes.app.ui.components.AppIcons
import com.m3notes.app.ui.components.GlassDialog
import com.m3notes.app.ui.components.GlassScaffold
import com.m3notes.app.ui.components.MarkdownText
import com.m3notes.app.ui.components.VoiceNoteDialog
import com.m3notes.app.ui.components.glass
import com.m3notes.app.ui.components.glassBarColors
import com.m3notes.app.ui.components.rememberGlassState
import com.m3notes.app.ui.theme.noteContainer
import com.m3notes.app.ui.theme.noteColorName
import com.m3notes.app.ui.theme.noteEditorContainer
import com.m3notes.app.ui.theme.noteInk
import com.m3notes.app.ui.theme.notePalette
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(vm: AppViewModel, activity: Activity, noteId: String, vault: Boolean, onDownload: (Attachment, Boolean) -> Unit, onBack: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    var currentId by remember(noteId, vault) { mutableStateOf(noteId) }
    val note = if (vault) state.vaultNotes.find { it.id == currentId } else state.notes.find { it.id == currentId && !it.isVault }
    var initialized by remember(noteId, vault) { mutableStateOf(note != null || state.sharedDraft != null) }
    var draft by remember(noteId, vault) { mutableStateOf(note?.toDraft() ?: state.sharedDraft ?: NoteDraft()) }
    var savedDraft by remember(noteId, vault) { mutableStateOf(draft) }
    var editing by remember(noteId, vault) { mutableStateOf(note == null) }
    var saving by remember(noteId, vault) { mutableStateOf(false) }
    var saveError by remember(noteId, vault) { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf(false) }
    var optionsSheet by remember { mutableStateOf(false) }
    var newLabel by remember { mutableStateOf("") }
    var historyDialog by remember { mutableStateOf(false) }
    var confirmAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var confirmTitle by remember { mutableStateOf("") }
    var confirmMessage by remember { mutableStateOf("") }
    var newItem by remember { mutableStateOf("") }
    var draftChecked by remember(noteId, vault) { mutableStateOf(false) }
    var recovery by remember(noteId, vault) { mutableStateOf<NoteDraft?>(null) }
    var draftLoadError by remember(noteId, vault) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val haze = rememberGlassState()
    val modeStore = remember(activity) { CodeModeStore(activity.applicationContext) }
    // Vue de lecture : automatique par défaut, surchargeable par note.
    var viewMode by remember(currentId, state.user?.uid, vault) {
        mutableStateOf(
            state.user?.uid?.takeIf { currentId != "new" }?.let { modeStore.get(it, currentId, vault) }
                ?: NoteViewMode.Auto
        )
    }
    val readingScale = when (state.readingSize) { "small" -> 0.875f; "large" -> 1.25f; else -> 1f }
    // Une seule analyse par contenu : le menu et la vue lisent le même résultat.
    // `remember(content)` évite de relancer les expressions régulières à chaque
    // frappe, tout en se recalculant quand le texte change.
    val detected = remember(draft.content) { LanguageDetector.detect(draft.content) }
    // L'AMOLED change la clarté du fond, donc la couleur de la page d'édition.
    val pageColor = noteEditorContainer(draft.color, state.dark, state.appearance.amoled)
    // Capturé hors du défilement : l'intérieur d'un LazyColumn ne doit pas
    // observer d'état, sinon chaque frappe recompose toutes les lignes.
    val noteDark = state.dark
    val noteAmoled = state.appearance.amoled
    val ink = noteInk(draft.color, state.dark)
    // Restore theme-wide bar contrast when the editor leaves the composition.
    DisposableEffect(activity, state.dark) {
        onDispose {
            WindowCompat.getInsetsController(activity.window, activity.window.decorView).apply {
                isAppearanceLightStatusBars = !state.dark
                isAppearanceLightNavigationBars = !state.dark
            }
        }
    }
    // The editor can have a note-specific background independent of the theme.
    SideEffect {
        WindowCompat.getInsetsController(activity.window, activity.window.decorView).apply {
            isAppearanceLightStatusBars = pageColor.luminance() > 0.5f
            isAppearanceLightNavigationBars = pageColor.luminance() > 0.5f
        }
    }
    val dirty = draft != savedDraft
    var reminderDialog by remember { mutableStateOf(false) }
    var reminderTime by remember(currentId, state.user?.uid, vault) {
        mutableStateOf(state.user?.uid?.takeIf { currentId != "new" }?.let { Reminders.get(activity, it, currentId, vault) })
    }
    var pendingReminderTime by remember { mutableStateOf<Long?>(null) }
    fun setReminder(time: Long) {
        try {
            val user = vm.state.value.user?.uid ?: error("Compte non connecté")
            if (vault && vm.state.value.vaultKey == null) error("Coffre verrouillé")
            Reminders.set(activity, user, currentId, vault, time); reminderTime = time
            Toast.makeText(activity, "Rappel enregistré sur cet appareil", Toast.LENGTH_LONG).show()
        } catch (e: Exception) { Toast.makeText(activity, e.localizedMessage ?: "Rappel impossible", Toast.LENGTH_LONG).show() }
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val time = pendingReminderTime; pendingReminderTime = null
        if (granted && time != null) setReminder(time)
        else Toast.makeText(activity, "Autorise les notifications pour recevoir le rappel.", Toast.LENGTH_LONG).show()
    }
    if (reminderDialog) AlertDialog(onDismissRequest = { reminderDialog = false }, title = { Text("Rappel de la note") },
        text = { Text((reminderTime?.let { "Rappel actuel : " + SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(it)) + "\n\n" } ?: "") +
            "Le rappel reste sur cet appareil et sa notification ne contient ni titre ni texte. L’heure peut être retardée par les économies de batterie. Active les notifications dans les paramètres si nécessaire.") },
        confirmButton = { TextButton(onClick = {
            reminderDialog = false
            val calendar = java.util.Calendar.getInstance().apply { timeInMillis = maxOf(reminderTime ?: 0L, System.currentTimeMillis() + 60_000) }
            android.app.DatePickerDialog(activity, { _, year, month, day ->
                android.app.TimePickerDialog(activity, { _, hour, minute ->
                    calendar.set(year, month, day, hour, minute, 0); calendar.set(java.util.Calendar.MILLISECOND, 0)
                    val time = calendar.timeInMillis
                    if (time <= System.currentTimeMillis()) Toast.makeText(activity, "Choisis une date future", Toast.LENGTH_LONG).show()
                    else if (android.os.Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(activity, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                        pendingReminderTime = time; notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    } else setReminder(time)
                }, calendar.get(java.util.Calendar.HOUR_OF_DAY), calendar.get(java.util.Calendar.MINUTE), true).show()
            }, calendar.get(java.util.Calendar.YEAR), calendar.get(java.util.Calendar.MONTH), calendar.get(java.util.Calendar.DAY_OF_MONTH)).show()
        }) { Text("Choisir date et heure") } },
        dismissButton = { androidx.compose.foundation.layout.Row {
            if (reminderTime != null) TextButton(onClick = { state.user?.uid?.let { Reminders.cancel(activity, it, currentId, vault) }; reminderTime = null; reminderDialog = false }) { Text("Supprimer") }
            TextButton(onClick = { reminderDialog = false }) { Text("Fermer") }
        } })
    var videoUrl by remember(currentId, vault) { mutableStateOf<String?>(null) }
    // « Recherche… » discret : la détection dure au plus trois secondes.
    var searching by remember { mutableStateOf(false) }
    val hostCache = remember(activity) { VideoHostCache(activity.applicationContext) }
    val scopeForLinks = rememberCoroutineScope()
    fun openLinkExternal(link: String) {
        runCatching { activity.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(link))) }
            .onFailure { Toast.makeText(activity, "Impossible d’ouvrir ce lien", Toast.LENGTH_LONG).show() }
    }
    /**
     * Appui sur un lien : lecture directe si c'est une vidéo, ouverture de la page
     * sinon. Aucune carte intermédiaire.
     *
     * Dans le coffre, aucun site n'est contacté : le lien s'ouvre tel quel dans le
     * navigateur, sauf lecteur connu dont l'URL est calculée hors ligne.
     */
    fun onNoteLink(link: String) {
        when (val decision = decideLink(link, if (vault) null else hostCache)) {
            is LinkDecision.Instant -> videoUrl = link
            is LinkDecision.CachedVideo -> videoUrl = decision.source
            LinkDecision.OpenPage -> openLinkExternal(link)
            LinkDecision.Probe -> {
                if (vault) { openLinkExternal(link); return }
                searching = true
                scopeForLinks.launch {
                    val outcome = rememberVerdict(link, hostCache)
                    searching = false
                    when (outcome) {
                        is LinkOutcome.Player -> videoUrl = link
                        LinkOutcome.Plain -> openLinkExternal(link)
                    }
                }
            }
        }
    }
    videoUrl?.let { selected ->
        if (!vault || state.vaultKey != null) VideoDialog(activity, draft.content, vault, initialUrl = selected, autoResolve = true) { videoUrl = null }
    }
    LaunchedEffect(state.vaultKey, state.user?.uid) { if (vault && state.vaultKey == null) { videoUrl = null; searching = false } }
    var showVoice by remember { mutableStateOf(false) }
    var playback by remember { mutableStateOf<android.media.MediaPlayer?>(null) }
    var playingId by remember { mutableStateOf<String?>(null) }
    var playbackUri by remember { mutableStateOf<android.net.Uri?>(null) }
    fun cleanPlaybackFile() {
        val uri = playbackUri; playbackUri = null
        if (vault && uri?.authority == "${activity.packageName}.files" && uri.pathSegments.firstOrNull() == "vault") {
            val name = uri.lastPathSegment.orEmpty()
            val dir = java.io.File(activity.cacheDir, "vault-open")
            val target = java.io.File(dir, name)
            if (target.parentFile?.canonicalFile == dir.canonicalFile) target.delete()
        }
    }
    val microphonePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) showVoice = true else Toast.makeText(activity, "Accès au microphone refusé", Toast.LENGTH_LONG).show()
    }
    DisposableEffect(Unit) { onDispose { runCatching { playback?.release() }; playback = null; cleanPlaybackFile() } }
    LaunchedEffect(state.vaultKey, state.user?.uid) {
        if (vault && state.vaultKey == null) { showVoice = false; runCatching { playback?.release() }; playback = null; playingId = null; cleanPlaybackFile() }
    }
    if (showVoice && currentId != "new" && (!vault || state.vaultKey != null)) {
        VoiceNoteDialog(activity, vault, onClose = { showVoice = false }) { uri, name, size ->
            vm.attachVoice(currentId, vault, uri, name, size, activity)
        }
    }
    var folderPreview by remember { mutableStateOf<List<FolderItem>?>(null) }
    var folderBusy by remember { mutableStateOf(false) }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) scope.launch {
            folderBusy = true
            try { folderPreview = FolderScan.collect(activity, uri) }
            catch (e: Exception) { Toast.makeText(activity, e.localizedMessage ?: "Dossier illisible", Toast.LENGTH_LONG).show() }
            finally { folderBusy = false }
        }
    }
    folderPreview?.let { files ->
        AlertDialog(onDismissRequest = { folderPreview = null }, title = { Text("Ajouter ${files.size} fichier(s) ?") },
            text = { Column(Modifier.verticalScroll(rememberScrollState()).heightIn(max = 300.dp)) {
                Text("Les fichiers seront envoyés sur Google Drive et liés à cette note. Internet est nécessaire. Évite de modifier simultanément les pièces jointes de cette note sur un autre appareil : les listes pourraient se remplacer. Une interruption peut laisser des fichiers sans lien dans Drive.")
                files.forEach { Text("• ${it.path}", style = MaterialTheme.typography.bodySmall) }
            } },
            confirmButton = { TextButton(enabled = files.isNotEmpty() && !state.busy && (!vault || state.vaultKey != null), onClick = {
                folderPreview = null; vm.attachFolderFiles(currentId, vault, files, activity)
            }) { Text("Ajouter") } },
            dismissButton = { TextButton(onClick = { folderPreview = null }) { Text("Annuler") } })
    }
    var ocrText by remember { mutableStateOf<String?>(null) }
    var ocrBusy by remember { mutableStateOf(false) }
    val ocrPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val user = state.user?.uid; val vaultKey = state.vaultKey
            ocrBusy = true
            try {
                val result = OnDeviceOcr.recognize(activity.applicationContext, uri)
                if (vm.state.value.user?.uid == user && (!vault || vm.state.value.vaultKey === vaultKey && vaultKey != null)) ocrText = result
            } catch (e: Exception) {
                Toast.makeText(activity, e.localizedMessage ?: "Reconnaissance impossible", Toast.LENGTH_LONG).show()
            } finally { ocrBusy = false }
        }
    }
    LaunchedEffect(state.vaultKey, state.user?.uid) { if (vault && state.vaultKey == null) ocrText = null }
    if (ocrText != null && (!vault || state.vaultKey != null)) {
        AlertDialog(onDismissRequest = { ocrText = null }, title = { Text("Texte reconnu") },
            text = { OutlinedTextField(value = ocrText.orEmpty(), onValueChange = { ocrText = it },
                label = { Text("Vérifie et corrige le texte") }, modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)) },
            confirmButton = { TextButton(onClick = {
                val recognized = ocrText.orEmpty()
                val combined = draft.content + (if (recognized.isNotEmpty() && draft.content.isNotEmpty() && !draft.content.endsWith("\n")) "\n\n" else "") + recognized
                if (combined.toByteArray(Charsets.UTF_8).size > 256 * 1024) {
                    Toast.makeText(activity, "Texte trop volumineux : limite de 256 Ko après ajout.", Toast.LENGTH_LONG).show()
                } else {
                    if (recognized.isNotEmpty()) draft = draft.copy(content = combined)
                    ocrText = null
                    editing = true
                }
            }) { Text("Ajouter à la note") } },
            dismissButton = { TextButton(onClick = { ocrText = null }) { Text("Annuler") } })
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty() && currentId != "new") vm.attachFiles(currentId, vault, uris, activity)
    }

    LaunchedEffect(note?.id) {
        if (note != null && !initialized) {
            draft = note.toDraft(); savedDraft = draft; editing = false; initialized = true
        }
    }
    LaunchedEffect(note?.attachments) {
        if (initialized && note != null) {
            draft = draft.copy(attachments = note.attachments)
            savedDraft = savedDraft.copy(attachments = note.attachments)
        }
    }

    LaunchedEffect(noteId, vault, state.user?.uid, state.vaultKey, initialized) {
        if (!draftChecked && state.user != null && (!vault || state.vaultKey != null) && (noteId == "new" || initialized)) {
            runCatching { vm.loadDraft(noteId, vault) }
                .onSuccess { found -> recovery = found?.takeIf { it != savedDraft } }
                .onFailure { draftLoadError = "Impossible de lire le brouillon local. Il a été conservé sur l’appareil." }
            draftChecked = true
        }
    }
    LaunchedEffect(draftChecked, recovery, draftLoadError, currentId, state.vaultKey) {
        if (draftChecked && recovery == null && draftLoadError == null && (!vault || state.vaultKey != null)) {
            snapshotFlow { draft to savedDraft }.collect { (current, saved) ->
                vm.queueDraft(currentId, vault, if (current != saved || (currentId == "new" && !current.isEmpty)) current else null)
            }
        }
    }

    fun persist(next: NoteDraft = draft, after: (String) -> Unit = {}) {
        if (saving) return
        if (vm.state.value.busy) { saveError = "Attends la fin de l’opération sur les pièces jointes avant d’enregistrer."; return }
        if (next.isEmpty && currentId == "new") { after(currentId); return }
        saving = true; saveError = null
        scope.launch {
            runCatching { vm.saveEditorAwait(currentId, next, vault) }
                .onSuccess { id ->
                    if (id != currentId) vm.queueDraft(currentId, vault, null)
                    currentId = id
                    savedDraft = next
                    if (draft == next) draft = next
                    saving = false
                    if (draft == next) after(id)
                    else saveError = "Des modifications récentes restent à enregistrer."
                }
                .onFailure {
                    saving = false
                    saveError = it.localizedMessage ?: "Enregistrement impossible"
                }
        }
    }
    fun leave() {
        if (saving) return
        if (dirty || (currentId == "new" && !draft.isEmpty)) persist { onBack() } else onBack()
    }
    BackHandler(enabled = true) { leave() }

    fun share() {
        val text = listOf(draft.title, if (draft.isChecklist) draft.checklist.joinToString("\n") { "- ${it.text}" } else draft.content)
            .filter { it.isNotBlank() }.joinToString("\n\n")
        activity.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }, "Partager la note"))
    }
    fun toggleChecklistItem(item: ChecklistItem, checked: Boolean) {
        val next = draft.copy(checklist = draft.checklist.map { if (it.id == item.id) it.copy(isChecked = checked) else it })
        draft = next
        if (!editing) persist(next)
    }
    fun switchKind() {
        draft = if (draft.isChecklist) draft.copy(isChecklist = false, content = draft.checklist.joinToString("\n") { it.text })
        else draft.copy(isChecklist = true, checklist = draft.content.lines().filter { it.isNotBlank() }.map { ChecklistItem(UUID.randomUUID().toString(), it.trim(), false) }, content = "")
        editing = true
    }
    fun addLabel() {
        val label = newLabel.trim()
        if (label.isNotEmpty()) { draft = draft.copy(labels = (draft.labels + label).distinct()); newLabel = "" }
    }

    if (vault && state.vaultKey == null) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(AppIcons.LockKeyhole, null, Modifier.size(48.dp))
            Spacer(Modifier.height(12.dp)); Text("Coffre verrouillé")
            TextButton(onClick = onBack) { Text("Retour") }
        }
        return
    }

    if (!draftChecked) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Chargement du brouillon…")
        }
        return
    }

    val status = when {
        saving -> "Enregistrement…"
        saveError != null -> "Erreur — réessayer"
        dirty -> "Modifications non enregistrées"
        currentId == "new" -> "Nouvelle note"
        note?.pendingWrites == true || (note == null && currentId != "new") -> "Enregistré sur l’appareil · sync en attente"
        note?.fromCache == true -> "Enregistré sur l’appareil · hors ligne"
        else -> "Enregistré"
    }

    GlassScaffold(
        hazeState = haze,
        containerColor = pageColor,
        topBar = {
            TopAppBar(
                modifier = Modifier.glass(haze, pageColor),
                colors = glassBarColors(ink),
                title = {
                    Column {
                        Text(if (vault) "Note du coffre" else "Note", fontSize = 12.sp, color = ink.copy(alpha = .65f))
                        if (searching) {
                            // Indicateur discret pendant la détection d'un lecteur (≤ 3 s).
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    strokeWidth = 1.5.dp,
                                    color = ink.copy(alpha = .75f)
                                )
                                Text("Recherche…", fontSize = 12.sp, color = ink.copy(alpha = .75f))
                            }
                        } else {
                            Text(status, fontSize = 12.sp, color = if (saveError != null) MaterialTheme.colorScheme.error else ink.copy(alpha = .75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                },
                navigationIcon = { IconButton(onClick = ::leave) { Icon(AppIcons.ArrowLeft, "Retour") } },
                actions = {
                    if (editing) IconButton(enabled = !saving, onClick = { persist { keyboard?.hide(); editing = false } }) { Icon(AppIcons.Check, "Enregistrer et lire") }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(AppIcons.MoreVert, "Menu") }
                        M3DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            if (!editing) {
                                if (currentId != "new") {
                                    // Une seule entrée là où il en fallait treize : le
                                    // langage est reconnu d'après le contenu. Le libellé
                                    // annonce ce qui a été reconnu, pour que le rendu ne
                                    // soit pas une surprise.
                                    val autoLabel = when {
                                        detected != null -> "Lecture automatique · ${detected.label}"
                                        else -> "Lecture automatique · Markdown"
                                    }
                                    DropdownMenuItem(
                                        text = { Text(autoLabel + if (viewMode == NoteViewMode.Auto) " ✓" else "") },
                                        onClick = {
                                            state.user?.uid?.let { modeStore.put(it, currentId, vault, NoteViewMode.Auto) }
                                            viewMode = NoteViewMode.Auto; menu = false
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Forcer Markdown" + if (viewMode == NoteViewMode.Markdown) " ✓" else "") },
                                        onClick = {
                                            state.user?.uid?.let { modeStore.put(it, currentId, vault, NoteViewMode.Markdown) }
                                            viewMode = NoteViewMode.Markdown; menu = false
                                        }
                                    )
                                    // « Forcer le code » n'a de sens que si un langage a
                                    // été reconnu ; sinon on propose le générique.
                                    val forcedIsCode = (viewMode as? NoteViewMode.Code)?.id ?: detected?.id
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                "Forcer le code" +
                                                    if (forcedIsCode != null) " · ${NoteViewModeLabels.label(forcedIsCode)}" else " · générique" +
                                                    if (viewMode is NoteViewMode.Code) " ✓" else ""
                                            )
                                        },
                                        onClick = {
                                            val id = forcedIsCode ?: "code"
                                            val mode = NoteViewMode.Code(id, NoteViewModeLabels.label(id))
                                            state.user?.uid?.let { modeStore.put(it, currentId, vault, mode) }
                                            viewMode = mode; menu = false
                                        }
                                    )
                                }
                                DropdownMenuItem(text = { Text("Texte : petit" + if (state.readingSize == "small") " ✓" else "") }, onClick = { menu = false; vm.setReadingSize("small") })
                                DropdownMenuItem(text = { Text("Texte : normal" + if (state.readingSize == "normal") " ✓" else "") }, onClick = { menu = false; vm.setReadingSize("normal") })
                                DropdownMenuItem(text = { Text("Texte : grand" + if (state.readingSize == "large") " ✓" else "") }, onClick = { menu = false; vm.setReadingSize("large") })
                                DropdownMenuItem(text = { Text(if (state.numberedCards) "Sections numérotées : affichage classique" else "Sections numérotées : affichage en cadre") }, onClick = { menu = false; vm.setNumberedCards(!state.numberedCards) })
                            }
                            if (currentId != "new") DropdownMenuItem(text = { Text("Rappel de la note") }, onClick = { menu = false; reminderDialog = true })
                            if (currentId != "new") DropdownMenuItem(text = { Text("Enregistrer une note vocale") },
                                enabled = !state.busy && !saving, leadingIcon = { Icon(AppIcons.FileText, null) }, onClick = {
                                    menu = false
                                    if (androidx.core.content.ContextCompat.checkSelfPermission(activity, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) showVoice = true
                                    else microphonePermission.launch(android.Manifest.permission.RECORD_AUDIO)
                                })
                            if (currentId != "new") DropdownMenuItem(text = { Text(if (folderBusy) "Lecture du dossier…" else "Ajouter un dossier") },
                                enabled = !folderBusy && !state.busy && !saving, leadingIcon = { Icon(AppIcons.Folder, null) }, onClick = { menu = false; folderPicker.launch(null) })
                            if (!draft.isChecklist) DropdownMenuItem(text = { Text(if (ocrBusy) "Reconnaissance en cours…" else "Extraire le texte d’une image") },
                                enabled = !ocrBusy, leadingIcon = { Icon(AppIcons.Image, null) }, onClick = { menu = false; ocrPicker.launch(arrayOf("image/*")) })
                            DropdownMenuItem(text = { Text("Partager") }, leadingIcon = { Icon(AppIcons.Share, null) }, onClick = { menu = false; share() })
                            if (note != null && !vault) {
                                DropdownMenuItem(text = { Text("Historique") }, leadingIcon = { Icon(AppIcons.History, null) }, onClick = { menu = false; historyDialog = true })
                                DropdownMenuItem(text = { Text("Dupliquer") }, leadingIcon = { Icon(AppIcons.ContentCopy, null) }, onClick = { menu = false; persist { id -> vm.state.value.notes.find { it.id == id }?.let(vm::duplicate); onBack() } })
                                DropdownMenuItem(text = { Text(if (draft.isArchived) "Désarchiver" else "Archiver") }, leadingIcon = { Icon(if (draft.isArchived) AppIcons.Unarchive else AppIcons.Archive, null) }, onClick = {
                                    menu = false
                                    val next = draft.copy(isArchived = !draft.isArchived); draft = next
                                    persist(next) { onBack() }
                                })
                                DropdownMenuItem(text = { Text("Transférer au coffre") }, leadingIcon = { Icon(AppIcons.Lock, null) }, onClick = {
                                    menu = false; confirmTitle = "Transférer au coffre ?"; confirmMessage = "La note sera déplacée vers le coffre. Certaines options ne sont pas prises en charge par le coffre v1."
                                    confirmAction = { persist { id -> vm.state.value.notes.find { it.id == id }?.let(vm::transferToVault); onBack() } }
                                })
                                DropdownMenuItem(text = { Text("Supprimer") }, leadingIcon = { Icon(AppIcons.Delete, null) }, onClick = {
                                    menu = false; confirmTitle = "Déplacer vers la corbeille ?"; confirmMessage = "La note pourra être restaurée depuis la corbeille."
                                    confirmAction = { vm.trash(note); onBack() }
                                })
                            }
                            if (note != null && vault) DropdownMenuItem(text = { Text("Supprimer") }, leadingIcon = { Icon(AppIcons.Delete, null) }, onClick = {
                                menu = false; confirmTitle = "Supprimer cette note du coffre ?"; confirmMessage = "Cette action est définitive."
                                confirmAction = { vm.deleteVaultNote(note, activity); onBack() }
                            })
                        }
                    }
                }
            )
        },
        bottomBar = {
            Surface(color = Color.Transparent, modifier = Modifier.fillMaxWidth().glass(haze, pageColor).windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))) {
                if (editing) {
                    Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (!vault) {
                            EditorTool(if (draft.isChecklist) AppIcons.AlignLeft else AppIcons.ListChecks, if (draft.isChecklist) "Texte" else "Checklist", ink, Modifier.weight(1f), onClick = ::switchKind)
                            EditorTool(AppIcons.Palette, "Couleur", ink, Modifier.weight(1f)) { optionsSheet = true }
                            EditorTool(AppIcons.Tag, "Labels", ink, Modifier.weight(1f)) { optionsSheet = true }
                        }
                        EditorTool(AppIcons.Paperclip, "Fichier", ink, Modifier.weight(1f), enabled = currentId != "new" && !state.busy && state.pendingAttachmentDownload == null && state.downloadingAttachment == null) { picker.launch(arrayOf("*/*")) }
                    }
                } else {
                    Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (!vault && note != null) {
                            IconButton(onClick = { val next = draft.copy(isPinned = !draft.isPinned); draft = next; persist(next) }) { Icon(if (draft.isPinned) AppIcons.PinFilled else AppIcons.Pin, if (draft.isPinned) "Désépingler" else "Épingler", tint = ink) }
                            IconButton(onClick = { val next = draft.copy(isFavorite = !draft.isFavorite); draft = next; persist(next) }) { Icon(if (draft.isFavorite) AppIcons.StarFilled else AppIcons.StarBorder, if (draft.isFavorite) "Retirer des favoris" else "Ajouter aux favoris", tint = ink) }
                        }
                        IconButton(onClick = ::share) { Icon(AppIcons.Share, "Partager", tint = ink) }
                        Spacer(Modifier.weight(1f))
                        // Le bouton suit les formes du thème actif (16 dp en M3 Original,
                        // extraLarge en ReadYou) au lieu d'un rayon fixe.
                        Surface(
                            onClick = { editing = true },
                            shape = MaterialTheme.shapes.large,
                            color = ink,
                            contentColor = pageColor
                        ) {
                            Row(
                                Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(AppIcons.Edit, null, Modifier.size(18.dp))
                                Text("Modifier", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 28.dp, start = 20.dp, end = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            saveError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            (draftLoadError ?: state.draftError)?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            if (editing) {
                BasicTextField(
                    value = draft.title, onValueChange = { draft = draft.copy(title = it) }, singleLine = true,
                    textStyle = MaterialTheme.typography.titleLarge.copy(color = ink), cursorBrush = SolidColor(ink),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    decorationBox = { inner -> Box { if (draft.title.isEmpty()) Text("Titre", style = MaterialTheme.typography.titleLarge, color = ink.copy(alpha = .4f)); inner() } }
                )
            } else {
                Text(draft.title.ifBlank { "Sans titre" }, style = MaterialTheme.typography.titleLarge.copy(fontSize = MaterialTheme.typography.titleLarge.fontSize * readingScale), color = ink, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
            }
            val millis = note?.updatedAt ?: note?.createdAt
            if (millis != null) Text((if (note?.updatedAt != null) "Modifiée " else "Créée ") + SimpleDateFormat("d MMM yyyy · HH:mm", Locale.FRANCE).format(Date(millis)), fontSize = 12.sp, color = ink.copy(alpha = .58f))
            if (draft.labels.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                draft.labels.forEach { label ->
                    Surface(shape = RoundedCornerShape(12.dp), color = ink.copy(alpha = .08f), modifier = Modifier.then(if (editing) Modifier.clickable { optionsSheet = true } else Modifier)) {
                        Text(label, fontSize = 12.sp, color = ink, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                    }
                }
            }
            if (draft.isChecklist) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    draft.checklist.forEach { item ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(item.isChecked, { toggleChecklistItem(item, it) }, colors = CheckboxDefaults.colors(checkedColor = ink, checkmarkColor = pageColor, uncheckedColor = ink.copy(alpha = .6f)))
                            if (editing) {
                                BasicTextField(item.text, { text -> draft = draft.copy(checklist = draft.checklist.map { if (it.id == item.id) it.copy(text = text) else it }) },
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = ink, textDecoration = if (item.isChecked) TextDecoration.LineThrough else null), cursorBrush = SolidColor(ink), modifier = Modifier.weight(1f))
                                IconButton(onClick = { draft = draft.copy(checklist = draft.checklist.filterNot { it.id == item.id }) }) { Icon(AppIcons.X, "Retirer", tint = ink.copy(alpha = .7f), modifier = Modifier.size(18.dp)) }
                            } else {
                                Text(item.text, color = ink, fontSize = MaterialTheme.typography.bodyLarge.fontSize * readingScale, textDecoration = if (item.isChecked) TextDecoration.LineThrough else null, modifier = Modifier.weight(1f).clickable { toggleChecklistItem(item, !item.isChecked) }.padding(vertical = 10.dp))
                            }
                        }
                    }
                    if (editing) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Spacer(Modifier.width(48.dp))
                        BasicTextField(newItem, { newItem = it }, singleLine = true, textStyle = MaterialTheme.typography.bodyLarge.copy(color = ink), cursorBrush = SolidColor(ink), modifier = Modifier.weight(1f),
                            decorationBox = { inner -> Box { if (newItem.isEmpty()) Text("Ajouter un élément", color = ink.copy(alpha = .4f)); inner() } })
                        IconButton(onClick = { if (newItem.isNotBlank()) { draft = draft.copy(checklist = draft.checklist + ChecklistItem(UUID.randomUUID().toString(), newItem.trim(), false)); newItem = "" } }) { Icon(AppIcons.Add, "Ajouter", tint = ink) }
                    }
                }
            } else if (editing) {
                BasicTextField(
                    value = draft.content, onValueChange = { draft = draft.copy(content = it) },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = ink), cursorBrush = SolidColor(ink),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 260.dp).padding(top = 8.dp),
                    decorationBox = { inner -> Box { if (draft.content.isEmpty()) Text("Note", color = ink.copy(alpha = .38f)); inner() } }
                )
            } else {
                // Langage effectif : la surcharge de l'utilisateur l'emporte,
                // sinon la détection (qui peut ne rien trouver).
                val codeLanguage = when (val mode = viewMode) {
                    is NoteViewMode.Code -> mode.id
                    NoteViewMode.Markdown -> null
                    NoteViewMode.Auto -> detected?.id
                }
                if (codeLanguage != null) {
                    val code = remember(draft.content, state.dark, codeLanguage) { colorCode(draft.content, state.dark, codeLanguage) }
                    val label = NoteViewModeLabels.label(codeLanguage)
                    val auto = if (viewMode == NoteViewMode.Auto) " · automatique" else ""
                    Text("Code · $label$auto", color = ink.copy(alpha = .65f), fontSize = 12.sp)
                    androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                        Text(code, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, color = ink,
                            fontSize = MaterialTheme.typography.bodyLarge.fontSize * readingScale, softWrap = false)
                    }
                } else {
                    MarkdownText(draft.content, Modifier.fillMaxWidth().heightIn(min = 160.dp).padding(top = 8.dp), color = ink, scale = readingScale, previewsEnabled = !vault, cardsEnabled = state.numberedCards, sensitive = vault, onLink = ::onNoteLink)
                }
            }
            if (currentId != "new") {
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(AppIcons.Paperclip, null, Modifier.size(16.dp), tint = ink.copy(alpha = .7f)); Spacer(Modifier.width(6.dp))
                    Text("Pièces jointes (${draft.attachments.size})", fontWeight = FontWeight.SemiBold, color = ink, fontSize = 14.sp)
                }
                state.downloadStatus?.let { status ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(status, color = ink.copy(alpha = .75f), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = vm::cancelAttachmentDownload) { Text("Annuler") }
                    }
                }
                draft.attachments.forEach { attachment ->
                    Surface(shape = RoundedCornerShape(12.dp), color = ink.copy(alpha = .06f), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (attachment.mimeType.startsWith("image/")) AppIcons.Image else AppIcons.FileText, null, Modifier.size(22.dp), tint = ink.copy(alpha = .75f))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(attachment.name, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp)
                                Text("${attachment.size / 1024} Ko", color = ink.copy(alpha = .6f), fontSize = 11.sp)
                            }
                            val transferBusy = state.busy || state.pendingAttachmentDownload != null || state.downloadingAttachment != null
                            if (attachment.mimeType.startsWith("audio/")) TextButton(enabled = !transferBusy, onClick = {
                                if (playingId == attachment.driveFileId) { runCatching { playback?.release() }; playback = null; playingId = null; cleanPlaybackFile() }
                                else scope.launch {
                                    try {
                                        runCatching { playback?.release() }; playback = null; playingId = null; cleanPlaybackFile()
                                        val key = state.vaultKey
                                        val playUri = vm.openAttachment(attachment, vault, activity).data ?: error("Audio indisponible")
                                        playbackUri = playUri
                                        if (vault && (key == null || vm.state.value.vaultKey !== key)) error("Coffre verrouillé")
                                        val player = android.media.MediaPlayer()
                                        playback = player; playingId = attachment.driveFileId
                                        player.setDataSource(activity, playUri)
                                        player.setOnCompletionListener { runCatching { it.release() }; playback = null; playingId = null; cleanPlaybackFile() }
                                        player.setOnErrorListener { mp, _, _ -> runCatching { mp.release() }; playback = null; playingId = null; cleanPlaybackFile(); true }
                                        player.setOnPreparedListener { it.start() }; player.prepareAsync()
                                    } catch (e: Exception) {
                                        runCatching { playback?.release() }; playback = null; playingId = null; cleanPlaybackFile()
                                        Toast.makeText(activity, e.localizedMessage ?: "Lecture impossible", Toast.LENGTH_LONG).show()
                                    }
                                }
                            }) { Text(if (playingId == attachment.driveFileId) "Arrêter" else "Lire", fontSize = 12.sp) }
                            IconButton(enabled = !transferBusy, onClick = { scope.launch { runCatching { activity.startActivity(vm.openAttachment(attachment, vault, activity)) }.onFailure { Toast.makeText(activity, it.localizedMessage, Toast.LENGTH_LONG).show() } } }) { Icon(AppIcons.OpenInNew, "Ouvrir", tint = ink, modifier = Modifier.size(20.dp)) }
                            IconButton(enabled = !transferBusy, onClick = {
                                if (vault) {
                                    confirmTitle = "Télécharger hors du coffre ?"
                                    confirmMessage = "Le fichier sera déchiffré et enregistré dans le dossier choisi. Cette copie ne sera plus protégée par le coffre M3Notes."
                                    confirmAction = { onDownload(attachment, true) }
                                } else onDownload(attachment, false)
                            }) { Icon(AppIcons.Download, "Télécharger ${attachment.name}", tint = ink, modifier = Modifier.size(20.dp)) }
                            if (editing) IconButton(enabled = !transferBusy, onClick = { vm.removeAttachment(currentId, vault, attachment, activity) }) { Icon(AppIcons.Delete, "Retirer", tint = ink, modifier = Modifier.size(20.dp)) }
                        }
                    }
                }
            } else if (editing) Text("Enregistre d’abord la note pour ajouter des fichiers.", color = ink.copy(alpha = .6f), style = MaterialTheme.typography.bodySmall)
        }
    }

    recovery?.let { recovered ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Brouillon retrouvé") },
            text = { Text("Des modifications non enregistrées ont été retrouvées sur cet appareil. La note enregistrée a pu changer depuis. Que souhaites-tu faire ?") },
            confirmButton = { TextButton(onClick = { draft = recovered; editing = true; recovery = null }) { Text("Récupérer") } },
            dismissButton = { TextButton(onClick = { vm.queueDraft(currentId, vault, null); recovery = null }) { Text("Écarter le brouillon") } }
        )
    }

    if (optionsSheet) GlassDialog(haze, onDismiss = { optionsSheet = false }, bottomSheet = true) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Personnaliser", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = { optionsSheet = false }) { Icon(AppIcons.X, "Fermer") }
            }
            Text("Couleur", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                notePalette.forEach { color ->
                    Box(Modifier.size(40.dp).clip(CircleShape).clickable { draft = draft.copy(color = color) }, contentAlignment = Alignment.Center) {
                        Box(Modifier.size(28.dp).clip(CircleShape).background(noteContainer(color, noteDark, noteAmoled)).border(if (draft.color == color) 2.dp else 0.dp, MaterialTheme.colorScheme.primary, CircleShape))
                    }
                }
            }
            Text(noteColorName(draft.color), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Labels", style = MaterialTheme.typography.labelLarge)
            if (draft.labels.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                draft.labels.forEach { label ->
                    // Le chip du DS remplace la surface bricolée : taper retire le label.
                    M3SelectionChip(
                        label = label,
                        selected = true,
                        onClick = { draft = draft.copy(labels = draft.labels - label) }
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) {
                    M3TextField(value = newLabel, onValueChange = { newLabel = it }, label = "Nouveau label")
                }
                IconButton(enabled = newLabel.isNotBlank(), onClick = ::addLabel) { Icon(AppIcons.Add, "Ajouter le label") }
            }
            val suggestions = state.notes.filter { !it.isVault }.flatMap { it.labels }.distinct().filter { it !in draft.labels && it.contains(newLabel, ignoreCase = true) }.take(6)
            if (suggestions.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                suggestions.forEach { label -> TextButton(onClick = { draft = draft.copy(labels = (draft.labels + label).distinct()); newLabel = "" }) { Text(label) } }
            }
            M3Button(text = "Terminé", onClick = { optionsSheet = false }, modifier = Modifier.fillMaxWidth())
        }
    }

    if (historyDialog && note != null) {
        val history by vm.history(note.id).collectAsStateWithLifecycle(initialValue = emptyList())
        GlassDialog(haze, onDismiss = { historyDialog = false }, bottomSheet = true) {
            Column(Modifier.navigationBarsPadding().padding(20.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Historique", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = { historyDialog = false }) { Icon(AppIcons.X, "Fermer") }
                }
                if (history.isEmpty()) Text("Aucune ancienne version", modifier = Modifier.padding(vertical = 16.dp))
                else LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(history) { version ->
                        Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                            Text(version.title.ifBlank { "Sans titre" }, fontWeight = FontWeight.SemiBold)
                            Text(version.savedAt?.let { SimpleDateFormat("d MMM yyyy HH:mm", Locale.FRANCE).format(Date(it)) } ?: "Date inconnue", style = MaterialTheme.typography.bodySmall)
                            M3Button(
                                text = "Restaurer cette version",
                                onClick = { vm.restoreHistory(note, version); historyDialog = false; onBack() }
                            )
                        }
                    }
                }
            }
        }
    }

    confirmAction?.let { action ->
        M3Dialog(
            title = confirmTitle,
            message = confirmMessage,
            confirmText = "Confirmer",
            dismissText = "Annuler",
            onConfirm = { confirmAction = null; action() },
            onDismiss = { confirmAction = null }
        )
    }
}

/**
 * Action de la barre d'outils de l'éditeur : icône au-dessus d'un libellé.
 *
 * La hauteur minimale vient de `M3Dimensions.buttonMinHeight` (48 dp), réhaussée
 * à 56 dp pour loger l'icône et l'étiquette sans rogner.
 */
@Composable
private fun EditorTool(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val minHeight = maxOf(M3Dimensions.buttonMinHeight, 56.dp)
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = minHeight),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(4.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Icon(icon, null, Modifier.size(20.dp), tint = if (enabled) tint else tint.copy(alpha = .35f))
            Text(label, fontSize = 10.sp, color = if (enabled) tint else tint.copy(alpha = .35f), maxLines = 1)
        }
    }
}
