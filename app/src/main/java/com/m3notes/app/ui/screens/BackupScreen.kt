package com.m3notes.app.ui.screens

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m3notes.app.ui.AppViewModel
import com.m3notes.app.ui.components.AppIcons
import com.m3notes.app.ui.components.GlassScaffold
import com.m3notes.app.ui.components.glass
import com.m3notes.app.ui.components.rememberGlassState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(vm: AppViewModel, activity: Activity, onBack: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val haze = rememberGlassState()
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { vm.importBackup(it, activity) } }
    GlassScaffold(
        hazeState = haze, containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                modifier = Modifier.glass(haze, MaterialTheme.colorScheme.surface, 14.dp),
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text("Export & sauvegarde", fontWeight = FontWeight.SemiBold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(AppIcons.ArrowLeft, "Retour") } }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = padding.calculateTopPadding() + 12.dp, bottom = padding.calculateBottomPadding() + 24.dp, start = 16.dp, end = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Notes actives normales", style = MaterialTheme.typography.titleMedium)
            Button(enabled = !state.busy, onClick = { vm.prepareExport("json", activity) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) { Icon(AppIcons.FileText, null, Modifier.size(18.dp)); Text("  JSON — notes actives") }
            Button(enabled = !state.busy, onClick = { vm.prepareExport("markdown", activity) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) { Icon(AppIcons.FileText, null, Modifier.size(18.dp)); Text("  Markdown") }
            Button(enabled = !state.busy, onClick = { vm.prepareExport("text", activity) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) { Icon(AppIcons.AlignLeft, null, Modifier.size(18.dp)); Text("  Texte") }
            Button(enabled = !state.busy, onClick = { vm.prepareExport("pdf", activity) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) { Icon(AppIcons.FileText, null, Modifier.size(18.dp)); Text("  PDF natif") }
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Icon(AppIcons.Cloud, null, Modifier.size(20.dp)); Text("Sauvegarde complète", style = MaterialTheme.typography.titleMedium) }
                    Text("Inclut Firestore et les fichiers M3Notes sur Drive. Les fichiers du coffre restent chiffrés. Une autorisation Google Drive sera demandée.", style = MaterialTheme.typography.bodySmall)
                    Button(enabled = !state.busy, onClick = { vm.prepareExport("complete", activity) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) { Icon(AppIcons.Download, null, Modifier.size(18.dp)); Text("  Sauvegarde complète") }
                    OutlinedButton(enabled = !state.busy, onClick = { vm.prepareExport("vault-header", activity) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) { Text("En-tête du coffre") }
                }
            }
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Icon(AppIcons.Upload, null, Modifier.size(20.dp)); Text("Restaurer", style = MaterialTheme.typography.titleMedium) }
                    Text("Import JSON simple ou sauvegarde complète. Une sauvegarde complète dont le coffre diffère du coffre actuel sera refusée.", style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(enabled = !state.busy, onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) { Icon(AppIcons.Upload, null, Modifier.size(18.dp)); Text("  Importer une sauvegarde JSON") }
                }
            }
            if (state.busy) CircularProgressIndicator(Modifier.padding(16.dp))
        }
    }
}
