package com.m3notes.app.reader

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.m3notes.app.MainActivity
import com.m3notes.app.auth.DriveAuthManager
import com.m3notes.app.core.NoteDraft
import com.m3notes.app.data.DriveRepository
import com.m3notes.app.data.NotesRepository
import com.m3notes.app.ui.components.MarkdownText
import com.m3notes.app.ui.theme.M3NotesTheme
import kotlinx.coroutines.launch

class ReaderActivity : ComponentActivity() {
    private val reader: ReaderViewModel by viewModels()
    private lateinit var driveAuth: DriveAuthManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        driveAuth = DriveAuthManager(this)
        val authLauncher = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { driveAuth.handleResult(it) }
        driveAuth.launcher = authLauncher
        reader.init(intent)
        setContent { M3NotesTheme(isSystemInDarkTheme()) { ReaderScreen() } }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun ReaderScreen() {
        val s by reader.state.collectAsStateWithLifecycle()
        val scope = rememberCoroutineScope()
        var currentUser by remember { mutableStateOf(FirebaseAuth.getInstance().currentUser) }
        DisposableEffect(Unit) {
            val auth = FirebaseAuth.getInstance()
            val listener = FirebaseAuth.AuthStateListener { currentUser = it.currentUser }
            auth.addAuthStateListener(listener)
            onDispose { auth.removeAuthStateListener(listener) }
        }
        var confirmExit by remember { mutableStateOf(false) }
        val dark = isSystemInDarkTheme()
        fun exit() { if (!s.saving) { if (s.editing && !s.created) confirmExit = true else finish() } }
        BackHandler { exit() }
        if (confirmExit) AlertDialog(onDismissRequest = { confirmExit = false }, title = { Text("Quitter sans enregistrer ?") },
            text = { Text("Le contenu de cet aperçu ne sera pas enregistré dans M3Notes. Le fichier d’origine ne sera pas modifié.") },
            confirmButton = { TextButton(onClick = { confirmExit = false; finish() }) { Text("Quitter") } },
            dismissButton = { TextButton(onClick = { confirmExit = false }) { Text("Continuer") } })
        Scaffold(topBar = { TopAppBar(title = { Text(s.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            navigationIcon = { TextButton(onClick = ::exit, enabled = !s.saving) { Text("Retour") } }) },
            bottomBar = {
                Column(Modifier.navigationBarsPadding().imePadding().fillMaxWidth().padding(8.dp)) {
                    if (s.pdf) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                        TextButton(enabled = !s.loading && s.page > 0, onClick = { reader.page(s.page - 1) }) { Text("Précédent") }
                        Text("${s.page + 1} / ${s.pages}")
                        TextButton(enabled = !s.loading && s.page + 1 < s.pages, onClick = { reader.page(s.page + 1) }) { Text("Suivant") }
                    }
                    if (!s.editing && !s.loading && !s.created) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        if (s.text != null) Button(onClick = reader::edit) { Text("Créer une note") }
                        else if (s.uri != null) Button(onClick = reader::edit) { Text("Ajouter à une note") }
                        if (s.uri != null) TextButton(onClick = {
                            runCatching { startActivity(Intent.createChooser(Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(s.uri, s.mime.ifBlank { "*/*" }); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }, "Ouvrir avec une autre application").putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS,
                                arrayOf(android.content.ComponentName(this@ReaderActivity, ReaderActivity::class.java)))) }.onFailure { reader.showError("Aucune application compatible trouvée.") }
                        }) { Text("Ouvrir avec…") }
                    }
                    if (s.editing && !s.created) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        TextButton(enabled = !s.saving, onClick = reader::cancelEdit) { Text("Annuler") }
                        Button(enabled = !s.saving, onClick = {
                            val user = FirebaseAuth.getInstance().currentUser
                            if (user == null) { reader.showError("Connecte-toi à M3Notes avant d’enregistrer."); return@Button }
                            if (s.content.toByteArray(Charsets.UTF_8).size > TextFiles.MAX_BYTES) { reader.showError("Note trop volumineuse (limite : 256 Ko)."); return@Button }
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
                                    repo.saveImportedAwait(user.uid, NoteDraft(title = snapshot.title, content = snapshot.content, attachments = attachments)) {
                                        reader.showError("Synchronisation : $it")
                                    }
                                    reader.created()
                                } catch (e: Exception) {
                                    reader.showError((e.localizedMessage ?: "Enregistrement impossible") + if (uploaded) ". Le fichier a pu rester dans Drive sans note ; vérifie avant de réessayer." else "")
                                }
                            }
                        }) { Text(if (s.saving) "Enregistrement…" else "Enregistrer") }
                    }
                }
            }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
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
                        if (s.kind == TextKind.MARKDOWN) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                            // No automatic previews in a locally opened document: avoid unexpected network requests.
                            MarkdownText(s.text!!, Modifier.fillMaxWidth(), previewsEnabled = false, sensitive = true)
                        } else {
                            val code = remember(s.text, dark) { if (s.kind == TextKind.CODE) colorCode(s.text!!, dark) else androidx.compose.ui.text.AnnotatedString(s.text!!) }
                            Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState())) {
                                Text(code, fontFamily = FontFamily.Monospace, softWrap = false)
                            }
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
