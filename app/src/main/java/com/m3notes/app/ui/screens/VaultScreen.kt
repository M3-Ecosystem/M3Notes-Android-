package com.m3notes.app.ui.screens

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m3notes.app.ui.AppViewModel
import com.m3notes.app.ui.components.AppIcons
import com.m3notes.app.ui.components.GlassScaffold
import com.m3notes.app.ui.components.glass
import com.m3notes.app.ui.components.rememberGlassState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultScreen(vm: AppViewModel, activity: Activity, onOpenNote: (String) -> Unit, onBack: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    var code by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    val haze = rememberGlassState()
    LaunchedEffect(Unit) { vm.checkVault() }
    GlassScaffold(
        hazeState = haze, containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                modifier = Modifier.glass(haze, MaterialTheme.colorScheme.surface, 16.dp, .90f),
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text("Coffre", fontWeight = FontWeight.SemiBold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(AppIcons.ArrowLeft, "Retour") } },
                actions = { if (state.vaultKey != null) IconButton(onClick = vm::lockVault) { Icon(AppIcons.LockKeyhole, "Verrouiller") } }
            )
        },
        floatingActionButton = { if (state.vaultKey != null) FloatingActionButton(onClick = { onOpenNote("new") }, shape = RoundedCornerShape(16.dp)) { Icon(AppIcons.Add, "Nouvelle note du coffre") } }
    ) { padding ->
        if (state.vaultKey == null) {
            Column(Modifier.fillMaxSize().padding(padding).padding(28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
                    Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(AppIcons.LockKeyhole, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(16.dp))
                        Text(if (state.hasVault == true) "Ouvrir le coffre" else "Créer le coffre", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        if (state.hasVault != true) Text("Ce code ne peut pas être récupéré si tu l’oublies.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
                        Spacer(Modifier.height(16.dp))
                        OutlinedTextField(code, { code = it }, label = { Text("Code") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth())
                        if (state.hasVault != true) OutlinedTextField(confirm, { confirm = it }, label = { Text("Confirmer le code") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                        state.vaultError?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall) }
                        Button(enabled = !state.busy, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().padding(top = 16.dp), onClick = { if (state.hasVault == true) vm.unlockVault(code) else vm.setupVault(code, confirm) }) {
                            Text(if (state.hasVault == true) "Déverrouiller" else "Créer le coffre")
                        }
                    }
                }
            }
        } else {
            val notes = state.vaultNotes.sortedWith(compareByDescending<com.m3notes.app.core.Note> { it.isPinned }.thenByDescending { it.sortTime })
            if (notes.isEmpty()) Column(Modifier.fillMaxSize().padding(padding), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(AppIcons.Lock, null, Modifier.size(36.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .6f)); Spacer(Modifier.height(8.dp)); Text("Coffre vide", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else LazyVerticalGrid(
                columns = GridCells.Adaptive(240.dp), modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 12.dp, bottom = padding.calculateBottomPadding() + 96.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(notes, key = { it.id }) { note ->
                    Card(onClick = { onOpenNote(note.id) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(note.title.ifBlank { "(sans titre)" }, fontWeight = FontWeight.Bold)
                                Text(note.content.take(100), style = MaterialTheme.typography.bodySmall, maxLines = 3, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { vm.deleteVaultNote(note, activity) }) { Icon(AppIcons.Delete, "Supprimer", Modifier.size(20.dp)) }
                        }
                    }
                }
            }
        }
    }
}
