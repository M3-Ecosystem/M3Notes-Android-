package com.m3notes.app.reader

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.m3notes.app.MainActivity
import com.m3notes.app.auth.DriveAuthManager
import com.m3notes.app.core.NoteDraft
import com.m3notes.app.data.DriveRepository
import com.m3notes.app.data.NotesRepository
import com.m3notes.app.ui.dataStore
import com.m3notes.app.ui.components.AppIcons
import com.m3notes.app.ui.components.GlassScaffold
import com.m3notes.app.ui.components.MarkdownText
import com.m3notes.app.ui.components.glass
import com.m3notes.app.ui.components.glassBarColors
import com.m3notes.app.ui.components.rememberGlassState
import com.m3notes.app.ui.theme.AppearanceSettings
import com.m3notes.app.ui.theme.M3NotesTheme
import com.m3notes.app.ui.theme.LocalAppearance
import com.m3notes.app.ui.theme.noteEditorContainer
import com.m3notes.app.ui.theme.noteInk
import kotlinx.coroutines.launch

class ReaderActivity : ComponentActivity() {
    private val reader: ReaderViewModel by viewModels()
    private lateinit var driveAuth: DriveAuthManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        driveAuth = DriveAuthManager(this)
        val authLauncher = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { driveAuth.handleResult(it) }
        driveAuth.launcher = authLauncher
        reader.init(intent)
        setContent {
            val preferences by application.dataStore.data.collectAsState(initial = emptyPreferences())
            val systemDark = isSystemInDarkTheme()
            val dark = when (preferences[stringPreferencesKey("theme_mode")]) {
                "light" -> false
                "dark" -> true
                else -> systemDark
            }
            val readingScale = when (preferences[stringPreferencesKey("reading_size")]) {
                "small" -> 0.875f
                "large" -> 1.25f
                else -> 1f
            }
            // Mêmes réglages d'apparence que l'écran principal : la palette ReadYou,
            // l'AMOLED et l'accent viennent du même DataStore.
            val appearance = AppearanceSettings(
                paletteIndex = AppearanceSettings.normalizePalette(
                    preferences[intPreferencesKey("appearance_palette_index")]
                        ?: AppearanceSettings.DEFAULT_PALETTE_INDEX
                ),
                amoled = preferences[booleanPreferencesKey("appearance_amoled")] ?: false,
                accent = preferences[stringPreferencesKey("appearance_accent")]?.let { hex ->
                    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrNull()
                }
            )
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            M3NotesTheme(dark, appearance) { ReaderScreen(dark, readingScale) }
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun ReaderScreen(dark: Boolean, readingScale: Float) {
        val s by reader.state.collectAsStateWithLifecycle()
        val scope = rememberCoroutineScope()
        val textPages = remember(s.text) { s.text?.let { TextFiles.pages(it) }.orEmpty() }
        var textPage by remember(s.text) { mutableIntStateOf(0) }
        val oversizedNote = remember(s.text) { (s.text?.toByteArray(Charsets.UTF_8)?.size ?: 0) > TextFiles.MAX_NOTE_BYTES }
        var currentUser by remember { mutableStateOf(FirebaseAuth.getInstance().currentUser) }
        DisposableEffect(Unit) {
            val auth = FirebaseAuth.getInstance()
            val listener = FirebaseAuth.AuthStateListener { currentUser = it.currentUser }
            auth.addAuthStateListener(listener)
            onDispose { auth.removeAuthStateListener(listener) }
        }
        var confirmExit by remember { mutableStateOf(false) }
        val pageColor = noteEditorContainer("DEFAULT", dark, LocalAppearance.current.amoled)
        val ink = noteInk("DEFAULT", dark)
        val haze = rememberGlassState()
        fun exit() { if (!s.saving) { if (s.editing && !s.created) confirmExit = true else finish() } }
        BackHandler { exit() }
        if (confirmExit) AlertDialog(onDismissRequest = { confirmExit = false }, title = { Text("Quitter sans enregistrer ?") },
            text = { Text("Le contenu de cet aperçu ne sera pas enregistré dans M3Notes. Le fichier d’origine ne sera pas modifié.") },
            confirmButton = { TextButton(onClick = { confirmExit = false; finish() }) { Text("Quitter") } },
            dismissButton = { TextButton(onClick = { confirmExit = false }) { Text("Continuer") } })
        GlassScaffold(
            hazeState = haze,
            containerColor = pageColor,
            topBar = {
                TopAppBar(
                    modifier = Modifier.glass(haze, pageColor),
                    colors = glassBarColors(ink),
                    title = {
                        Column {
                            Text(if (s.name == "Texte partagé") "Texte partagé" else "Fichier", fontSize = 12.sp, color = ink.copy(alpha = .65f))
                            Text(when {
                                s.saving -> "Enregistrement…"
                                s.created -> "Note enregistrée sur l’appareil"
                                s.editing -> "Nouvelle note"
                                s.loading -> "Chargement…"
                                else -> "Aperçu · fichier d’origine inchangé"
                            }, fontSize = 12.sp, color = ink.copy(alpha = .75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    },
                    navigationIcon = { IconButton(onClick = ::exit, enabled = !s.saving) { Icon(AppIcons.ArrowLeft, "Retour") } }
                )
            },
            bottomBar = {
                Surface(color = Color.Transparent, modifier = Modifier.fillMaxWidth().glass(haze, pageColor)
                    .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                    if (textPages.size > 1 && !s.editing && !s.created) Row(Modifier.fillMaxWidth().height(48.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                        TextButton(enabled = textPage > 0, onClick = { textPage-- }) { Text("Précédent") }
                        Text("${textPage + 1} / ${textPages.size}")
                        TextButton(enabled = textPage + 1 < textPages.size, onClick = { textPage++ }) { Text("Suivant") }
                    }
                    if (s.pdf) Row(Modifier.fillMaxWidth().height(48.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                        TextButton(enabled = !s.loading && s.page > 0, onClick = { reader.page(s.page - 1) }) { Text("Précédent") }
                        Text("${s.page + 1} / ${s.pages}")
                        TextButton(enabled = !s.loading && s.page + 1 < s.pages, onClick = { reader.page(s.page + 1) }) { Text("Suivant") }
                    }
                    if (!s.editing && !s.loading && !s.created) Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (s.uri != null) IconButton(onClick = {
                            runCatching { startActivity(Intent.createChooser(Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(s.uri, s.mime.ifBlank { "*/*" }); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }, "Ouvrir avec une autre application").putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS,
                                arrayOf(android.content.ComponentName(this@ReaderActivity, ReaderActivity::class.java)))) }.onFailure { reader.showError("Aucune application compatible trouvée.") }
                        }) { Icon(AppIcons.OpenInNew, contentDescription = "Ouvrir avec une autre application", tint = ink, modifier = Modifier.size(22.dp)) }
                        Spacer(Modifier.weight(1f))
                        if (s.text != null || s.uri != null) Button(onClick = { if (oversizedNote) reader.showError("Ce fichier peut être lu, mais dépasse la limite de 256 Ko pour créer une note.") else reader.edit() }, shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ink, contentColor = pageColor)) {
                            Icon(if (s.text != null) AppIcons.Edit else AppIcons.Paperclip, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp)); Text(if (s.text != null) "Créer une note" else "Ajouter à une note")
                        }
                    }
                    if (s.editing && !s.created) Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(enabled = !s.saving, onClick = reader::cancelEdit) { Text("Annuler", color = ink) }
                        Spacer(Modifier.weight(1f))
                        Button(enabled = !s.saving, shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ink, contentColor = pageColor), onClick = {
                            val user = FirebaseAuth.getInstance().currentUser
                            if (user == null) { reader.showError("Connecte-toi à M3Notes avant d’enregistrer."); return@Button }
                            if (s.content.toByteArray(Charsets.UTF_8).size > TextFiles.MAX_NOTE_BYTES) { reader.showError("Note trop volumineuse (limite : 256 Ko)."); return@Button }
                            reader.saving(true)
                            val snapshot = s
                            scope.launch {
                                var uploaded = false
                                try {
                                    val attachments = if (snapshot.text == null && snapshot.uri != null) {
                                        val token = driveAuth.token(this@ReaderActivity)
                                        if (FirebaseAuth.getInstance().currentUser?.uid != user.uid) error("Le compte a changé")
                                        val drive = DriveRepository(application)
                                        val result = drive.upload(token, drive.describe(snapshot.uri), null)
                                        uploaded = true
                                        listOf(result)
                                    } else emptyList()
                                    if (FirebaseAuth.getInstance().currentUser?.uid != user.uid) error("Le compte a changé")
                                    val repo = NotesRepository(FirebaseFirestore.getInstance())
                                    val createdId = repo.saveImportedAwait(user.uid, NoteDraft(title = snapshot.title, content = snapshot.content, attachments = attachments)) {
                                        reader.showError("Synchronisation : $it")
                                    }
                                    if (snapshot.kind == TextKind.CODE && snapshot.text != null) {
                                        // L'extension du fichier reste l'indice le plus fiable :
                                        // on enregistre un choix explicite, qui l'emporte sur la
                                        // détection automatique du contenu.
                                        val id = TextFiles.language(snapshot.name, snapshot.mime)
                                        CodeModeStore(applicationContext).put(
                                            user.uid,
                                            createdId,
                                            false,
                                            NoteViewMode.Code(id, NoteViewModeLabels.label(id))
                                        )
                                    }
                                    reader.created()
                                } catch (e: Exception) {
                                    reader.showError((e.localizedMessage ?: "Enregistrement impossible") + if (uploaded) ". Le fichier a pu rester dans Drive sans note ; vérifie avant de réessayer." else "")
                                }
                            }
                        }) { Text(if (s.saving) "Enregistrement…" else "Enregistrer") }
                    }
                }
                }
            }) { padding ->
            Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding(), start = 20.dp, end = 20.dp)) {
                Text(s.name.ifBlank { "Sans titre" }, style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = MaterialTheme.typography.titleLarge.fontSize * readingScale),
                    color = ink, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
                Spacer(Modifier.height(10.dp))
                s.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 8.dp)) }
                if (currentUser == null && s.editing) TextButton(onClick = {
                    startActivity(Intent(this@ReaderActivity, MainActivity::class.java))
                }) { Text("Ouvrir M3Notes pour se connecter") }
                when {
                    s.created -> { Text("Note enregistrée sur l’appareil ; synchronisation selon l’état du réseau."); TextButton(onClick = { finish() }) { Text("Terminer") } }
                    s.editing -> {
                        if (s.text == null) Text("Le fichier sera envoyé sur Google Drive et joint à une note normale. Une connexion et une autorisation Drive sont nécessaires.", style = MaterialTheme.typography.bodySmall)
                        OutlinedTextField(s.title, reader::setTitle, label = { Text("Titre") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(s.content, reader::setContent, label = { Text(if (s.text == null) "Description facultative" else "Contenu") }, modifier = Modifier.fillMaxWidth().weight(1f).padding(top = 8.dp))
                    }
                    s.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    s.image != null -> ZoomImage(s.image!!)
                    s.text != null -> {
                        if (textPages.size > 1 && s.kind == TextKind.MARKDOWN) Text("Fichier volumineux : affichage en texte brut par pages.", color = ink.copy(alpha = .7f), style = MaterialTheme.typography.bodySmall)
                        if (s.kind == TextKind.MARKDOWN && textPages.size == 1) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                            // No automatic previews in a locally opened document: avoid unexpected network requests.
                            MarkdownText(s.text!!, Modifier.fillMaxWidth(), previewsEnabled = false, sensitive = true)
                        } else {
                            val pageText = textPages.getOrElse(textPage) { "" }
                            val code = remember(pageText, dark, s.kind) { if (s.kind == TextKind.CODE) colorCode(pageText, dark, TextFiles.language(s.name, s.mime)) else androidx.compose.ui.text.AnnotatedString(pageText) }
                            key(textPage) { Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState())) {
                                Text(code, fontFamily = FontFamily.Monospace, softWrap = false, color = ink)
                            } }
                        }
                    }
                    else -> Text("Pas d’aperçu intégré. Tu peux joindre le fichier à une note ou l’ouvrir avec une autre application.")
                }
            }
        }
    }
}

@Composable
private fun ZoomImage(bitmap: android.graphics.Bitmap) {
    var scale by remember(bitmap) { mutableFloatStateOf(1f) }
    var x by remember(bitmap) { mutableFloatStateOf(0f) }
    var y by remember(bitmap) { mutableFloatStateOf(0f) }
    Box(Modifier.fillMaxSize().clipToBounds().background(MaterialTheme.colorScheme.surfaceVariant)
        .pointerInput(bitmap) { detectTransformGestures { _, pan, zoom, _ ->
            scale = (scale * zoom).coerceIn(1f, 4f)
            if (scale > 1f) { x += pan.x; y += pan.y } else { x = 0f; y = 0f }
        } }, contentAlignment = Alignment.Center) {
        Image(bitmap.asImageBitmap(), contentDescription = "Aperçu du fichier", modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = scale; scaleY = scale; translationX = x; translationY = y }, contentScale = androidx.compose.ui.layout.ContentScale.Fit)
    }
}
