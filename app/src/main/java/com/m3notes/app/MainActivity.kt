package com.m3notes.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.m3notes.app.reader.ReaderActivity
import com.m3notes.app.ui.AppViewModel
import com.m3notes.app.ui.screens.BackupScreen
import com.m3notes.app.ui.screens.EditorScreen
import com.m3notes.app.ui.screens.LoginScreen
import com.m3notes.app.ui.screens.NotesScreen
import com.m3notes.app.ui.screens.SettingsScreen
import com.m3notes.app.ui.screens.VaultScreen
import com.m3notes.app.ui.theme.M3NotesTheme

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()
    private var pendingReminder by mutableStateOf<Intent?>(null)
    private fun readReminder(intent: Intent?) {
        if (intent?.action == "com.m3notes.app.OPEN_REMINDER") pendingReminder = Intent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val driveLauncher = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { vm.driveAuth.handleResult(it) }
        vm.driveAuth.launcher = driveLauncher
        val exportLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
            if (uri != null) vm.writeExport(uri) else vm.cancelExport()
        }
        val readerLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) startActivity(Intent(this, ReaderActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                setDataAndType(uri, contentResolver.getType(uri) ?: "application/octet-stream")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            })
        }
        val attachmentDownloadLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            vm.attachmentDestinationChosen(if (result.resultCode == Activity.RESULT_OK) result.data?.data else null, this)
        }
        vm.receiveShare(intent)
        readReminder(intent)
        setContent {
            val state by vm.state.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            LaunchedEffect(systemDark) { vm.setSystemDark(systemDark) }
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !state.dark
                    isAppearanceLightNavigationBars = !state.dark
                }
            }
            M3NotesTheme(state.dark, state.appearance) {
                val snackbar = remember { SnackbarHostState() }
                val nav = rememberNavController()
                LaunchedEffect(state.message) {
                    state.message?.let { snackbar.showSnackbar(it); vm.clearMessage() }
                }
                LaunchedEffect(state.pendingExport) {
                    state.pendingExport?.let { exportLauncher.launch(it.filename) }
                }
                LaunchedEffect(pendingReminder, state.user?.uid, state.authLoading) {
                    val reminder = pendingReminder
                    if (reminder != null && !state.authLoading && state.user != null) {
                        pendingReminder = null
                        if (reminder.getStringExtra("reminder_user") != state.user?.uid) {
                            android.widget.Toast.makeText(this@MainActivity, "Ce rappel appartient à un autre compte.", android.widget.Toast.LENGTH_LONG).show()
                        } else if (reminder.getBooleanExtra("reminder_vault", false)) {
                            nav.navigate("vault") { launchSingleTop = true }
                        } else {
                            val id = reminder.getStringExtra("reminder_note").orEmpty()
                            if (id.isNotBlank()) nav.navigate("editor/${android.net.Uri.encode(id)}?vault=false") { launchSingleTop = true }
                        }
                    }
                }
                LaunchedEffect(state.sharedDraft, state.user) {
                    if (state.sharedDraft != null && state.user != null) nav.navigate("editor/new?vault=false") { launchSingleTop = true }
                }
                Scaffold(snackbarHost = { SnackbarHost(snackbar) }, contentWindowInsets = WindowInsets(0, 0, 0, 0)) { _ ->
                    Box(Modifier.fillMaxSize()) {
                        when {
                            state.authLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                            state.user == null -> LoginScreen(vm, this@MainActivity)
                            else -> NavHost(nav, startDestination = "notes") {
                                composable("notes") {
                                    NotesScreen(
                                        vm, this@MainActivity,
                                        onOpenNote = { id, vault -> nav.navigate("editor/$id?vault=$vault") },
                                        onVault = { nav.navigate("vault") },
                                        onBackup = { nav.navigate("backup") },
                                        onSettings = { nav.navigate("settings") },
                                        onReadFile = { readerLauncher.launch(arrayOf("*/*")) }
                                    )
                                }
                                composable("editor/{noteId}?vault={vault}", arguments = listOf(navArgument("noteId") { type = NavType.StringType }, navArgument("vault") { type = NavType.BoolType; defaultValue = false })) { entry ->
                                    EditorScreen(
                                        vm, this@MainActivity, entry.arguments?.getString("noteId") ?: "new", entry.arguments?.getBoolean("vault") ?: false,
                                        onDownload = { attachment, vault ->
                                            vm.prepareAttachmentDownload(attachment, vault)?.let { request ->
                                                runCatching { attachmentDownloadLauncher.launch(request) }.onFailure { vm.attachmentPickerFailed() }
                                            }
                                        },
                                        onBack = { nav.popBackStack() }
                                    )
                                }
                                composable("vault") { VaultScreen(vm, this@MainActivity, onOpenNote = { id -> nav.navigate("editor/$id?vault=true") }) { nav.popBackStack() } }
                                composable("backup") { BackupScreen(vm, this@MainActivity) { nav.popBackStack() } }
                                composable("settings") {
                                    SettingsScreen(
                                        vm, this@MainActivity,
                                        onBack = { nav.popBackStack() },
                                        onVault = { nav.navigate("vault") },
                                        onBackup = { nav.navigate("backup") }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        vm.receiveShare(intent)
        readReminder(intent)
    }
}
