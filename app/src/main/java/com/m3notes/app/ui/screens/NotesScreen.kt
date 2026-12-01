package com.m3notes.app.ui.screens

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m3notes.app.ui.AppViewModel
import com.m3notes.app.ui.components.AppIcons
import com.m3notes.app.ui.components.GlassScaffold
import com.m3notes.app.ui.components.EmptyState
import com.m3notes.app.ui.components.NoteTile
import com.m3notes.app.ui.components.glass
import com.m3notes.app.ui.components.rememberGlassState

private fun emptyTitle(viewMode: String): String = when (viewMode) {
    "favorites" -> "Aucun favori"
    "archived" -> "Aucune archive"
    "trash" -> "Corbeille vide"
    else -> "Aucune note"
}

private fun emptyDescription(viewMode: String): String = when (viewMode) {
    "favorites" -> "Touchez l’étoile d’une note pour la retrouver ici."
    "archived" -> "Les notes archivées n’encombrent plus l’écran principal."
    "trash" -> "Les notes supprimées restent récupérables ici."
    else -> "Créez une note avec le bouton ci-dessous."
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(vm: AppViewModel, activity: Activity, onOpenNote: (String, Boolean) -> Unit, onVault: () -> Unit, onBackup: () -> Unit, onReadFile: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val notes = vm.visibleNotes()
    val selection = state.selectedIds.isNotEmpty()
    var menu by remember { mutableStateOf(false) }
    val haze = rememberGlassState()
    val title = when (state.viewMode) { "archived" -> "Archives"; "trash" -> "Corbeille"; "favorites" -> "Favoris"; else -> "M3Notes" }
    GlassScaffold(
        hazeState = haze,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                modifier = Modifier.glass(haze, MaterialTheme.colorScheme.surface),
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text(if (selection) "${state.selectedIds.size} sélectionnée(s)" else title, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, maxLines = 1) },
                actions = {
                    if (selection) {
                        if (state.viewMode == "trash") {
                            IconButton(onClick = { vm.bulk("restore", activity) }) { Icon(AppIcons.Restore, "Restaurer") }
                            IconButton(onClick = { vm.bulk("delete", activity) }) { Icon(AppIcons.Delete, "Supprimer définitivement") }
                        } else {
                            IconButton(onClick = { vm.bulk("pin", activity) }) { Icon(AppIcons.Pin, "Épingler") }
                            IconButton(onClick = { vm.bulk("favorite", activity) }) { Icon(AppIcons.StarFilled, "Favoris") }
                            IconButton(onClick = { vm.bulk(if (state.viewMode == "archived") "unarchive" else "archive", activity) }) { Icon(if (state.viewMode == "archived") AppIcons.Unarchive else AppIcons.Archive, "Archiver") }
                            IconButton(onClick = { vm.bulk("trash", activity) }) { Icon(AppIcons.Delete, "Supprimer") }
                        }
                        TextButton(onClick = vm::clearSelection) { Text("Annuler") }
                    } else {
                        IconButton(onClick = { vm.setView("favorites") }) { Icon(if (state.viewMode == "favorites") AppIcons.StarFilled else AppIcons.StarBorder, "Favoris") }
                        IconButton(onClick = { vm.setView("archived") }) { Icon(AppIcons.Archive, "Archives") }
                        IconButton(onClick = { vm.setView("trash") }) { Icon(AppIcons.Delete, "Corbeille") }
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(AppIcons.MoreVert, "Menu") }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = RoundedCornerShape(12.dp)) {
                                DropdownMenuItem(text = { Text("Ouvrir un fichier") }, leadingIcon = { Icon(AppIcons.OpenInNew, null) }, onClick = { menu = false; onReadFile() })
                                DropdownMenuItem(text = { Text("Coffre") }, leadingIcon = { Icon(AppIcons.LockKeyhole, null) }, onClick = { menu = false; onVault() })
                                DropdownMenuItem(text = { Text("Exporter / sauvegarder") }, leadingIcon = { Icon(AppIcons.Download, null) }, onClick = { menu = false; onBackup() })
                                DropdownMenuItem(text = { Text("Thème : suivre le téléphone" + if (state.themeMode == "system") " ✓" else "") }, onClick = { menu = false; vm.setThemeMode("system") })
                                DropdownMenuItem(text = { Text("Thème clair" + if (state.themeMode == "light") " ✓" else "") }, leadingIcon = { Icon(AppIcons.Sun, null) }, onClick = { menu = false; vm.setThemeMode("light") })
                                DropdownMenuItem(text = { Text("Thème sombre" + if (state.themeMode == "dark") " ✓" else "") }, leadingIcon = { Icon(AppIcons.Moon, null) }, onClick = { menu = false; vm.setThemeMode("dark") })
                                DropdownMenuItem(text = { Text("Se déconnecter") }, leadingIcon = { Icon(AppIcons.LogOut, null) }, onClick = { menu = false; vm.signOut() })
                            }
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (!selection && state.viewMode == "active") FloatingActionButton(
                onClick = { onOpenNote("new", false) }, shape = RoundedCornerShape(16.dp),
                containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp)
            ) { Icon(AppIcons.Add, "Nouvelle note", Modifier.size(26.dp)) }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
            OutlinedTextField(
                state.search, vm::setSearch,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = { Text("Rechercher…") }, leadingIcon = { Icon(AppIcons.Search, null, Modifier.size(20.dp)) },
                trailingIcon = { if (state.search.isNotEmpty()) IconButton(onClick = { vm.setSearch("") }) { Icon(AppIcons.X, "Effacer", Modifier.size(18.dp)) } },
                singleLine = true, shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = MaterialTheme.colorScheme.surface, focusedContainerColor = MaterialTheme.colorScheme.surface, unfocusedBorderColor = MaterialTheme.colorScheme.outline, focusedBorderColor = MaterialTheme.colorScheme.primary)
            )
            val labels = notes.flatMap { it.labels }.distinct().sorted()
            if (labels.isNotEmpty() && !selection) LazyRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(labels) { label ->
                    FilterChip(selected = state.activeLabel == label, onClick = { vm.setLabel(label) }, label = { Text(label) }, shape = RoundedCornerShape(16.dp),
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = MaterialTheme.colorScheme.onPrimary))
                }
            }
            if (!selection && state.viewMode == "active") Row(Modifier.padding(horizontal = 16.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Tri", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { vm.setSort(if (state.sortBy == "updatedAt") "createdAt" else "updatedAt") }, shape = RoundedCornerShape(20.dp)) {
                    Text(if (state.sortBy == "updatedAt") "Dernière modification" else "Date de création", fontSize = 13.sp)
                    Icon(AppIcons.ChevronDown, null, Modifier.size(16.dp))
                }
            }
            if (state.viewMode == "trash") Text("Les notes peuvent être restaurées ou supprimées définitivement.", Modifier.padding(horizontal = 16.dp, vertical = 4.dp), style = MaterialTheme.typography.bodySmall)
            state.notesError?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp)) }
            if (notes.isEmpty()) Box(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding()).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                EmptyState(
                    icon = AppIcons.StickyNote,
                    title = emptyTitle(state.viewMode),
                    description = emptyDescription(state.viewMode)
                )
            } else LazyVerticalGrid(
                columns = GridCells.Adaptive(240.dp), modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = padding.calculateBottomPadding() + 96.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(notes, key = { it.id }) { note ->
                    NoteTile(note, state.dark, note.id in state.selectedIds, selection,
                        onClick = { if (selection) vm.toggleSelect(note.id) else if (state.viewMode != "trash") onOpenNote(note.id, false) },
                        onLongClick = { vm.toggleSelect(note.id) }, onFavorite = { vm.toggleFavorite(note) })
                }
            }
        }
    }
}
