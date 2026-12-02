package com.m3notes.app.ui.screens

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.material3.LocalAppBarColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m3.designsystem.components.M3Banner
import com.m3.designsystem.components.M3DropdownMenu
import com.m3.designsystem.components.M3ExtendedFab
import com.m3.designsystem.components.M3LargeTopBar
import com.m3.designsystem.components.M3NavigationBar
import com.m3.designsystem.components.M3NavigationItem
import com.m3.designsystem.components.M3SearchField
import com.m3.designsystem.components.M3SelectionChip
import com.m3notes.app.ui.AppViewModel
import com.m3notes.app.ui.components.AppIcons
import com.m3notes.app.ui.components.EmptyState
import com.m3notes.app.ui.components.GlassScaffold
import com.m3notes.app.ui.components.NoteTile
import com.m3notes.app.ui.components.glass
import com.m3notes.app.ui.components.glassBarColors
import com.m3notes.app.ui.components.rememberGlassState

private fun screenTitle(viewMode: String): String = when (viewMode) {
    "favorites" -> "Favoris"
    "archived" -> "Archives"
    "trash" -> "Corbeille"
    else -> "Notes"
}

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
    else -> "Créez une note avec le bouton Nouvelle note."
}

/**
 * Écran d'accueil.
 *
 * Ce qui a changé avec la refonte :
 * - les quatre boutons de la barre haute (favoris, archives, corbeille, menu)
 *   sont remplacés par une barre de navigation basse [M3NavigationBar] ;
 * - le menu `⋮` ne garde que trois entrées : ouvrir un fichier, exporter,
 *   se déconnecter. Thème, palette, coffre et préférences sont partis dans
 *   l'écran Réglages ;
 * - la recherche, les labels et le tri utilisent les composants du Design
 *   System au lieu de composants Material recolorés à la main.
 *
 * La sélection multiple reste gérée par la barre haute contextuelle, dont les
 * actions dépendent de la vue courante (corbeille : restaurer / supprimer).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    vm: AppViewModel,
    activity: Activity,
    onOpenNote: (String, Boolean) -> Unit,
    onVault: () -> Unit,
    onBackup: () -> Unit,
    onSettings: () -> Unit,
    onReadFile: () -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val notes = vm.visibleNotes()
    val selection = state.selectedIds.isNotEmpty()
    var menu by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    val haze = rememberGlassState()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val title = if (selection) "${state.selectedIds.size} sélectionnée(s)" else screenTitle(state.viewMode)

    // Index de la barre basse : la corbeille n'y figure pas (elle vit dans le menu).
    val barIndex = when (state.viewMode) {
        "favorites" -> 1
        "archived" -> 2
        else -> 0
    }

    GlassScaffold(
        hazeState = haze,
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            // M3LargeTopBar du Design System n'expose pas `colors` (sous-module
            // figé) : on garde le composant pour sa typographie et son repli au
            // défilement, et on annule sa peinture par composition.
            CompositionLocalProvider(LocalAppBarColors provides glassBarColors()) {
                M3LargeTopBar(
                title = title,
                modifier = Modifier.glass(haze, MaterialTheme.colorScheme.surface),
                scrollBehavior = scrollBehavior,
                actions = {
                    if (selection) {
                        if (state.viewMode == "trash") {
                            IconButton(onClick = { vm.bulk("restore", activity) }) {
                                Icon(AppIcons.Restore, "Restaurer")
                            }
                            IconButton(onClick = { vm.bulk("delete", activity) }) {
                                Icon(AppIcons.Delete, "Supprimer définitivement")
                            }
                        } else {
                            IconButton(onClick = { vm.bulk("pin", activity) }) {
                                Icon(AppIcons.Pin, "Épingler")
                            }
                            IconButton(onClick = { vm.bulk("favorite", activity) }) {
                                Icon(AppIcons.StarFilled, "Favoris")
                            }
                            IconButton(onClick = { vm.bulk(if (state.viewMode == "archived") "unarchive" else "archive", activity) }) {
                                Icon(if (state.viewMode == "archived") AppIcons.Unarchive else AppIcons.Archive, "Archiver")
                            }
                            IconButton(onClick = { vm.bulk("trash", activity) }) {
                                Icon(AppIcons.Delete, "Supprimer")
                            }
                        }
                        TextButton(onClick = vm::clearSelection) { Text("Annuler") }
                    } else {
                        Box {
                            IconButton(onClick = { menu = true }) {
                                Icon(AppIcons.MoreVert, "Plus d’options")
                            }
                            M3DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Ouvrir un fichier") },
                                    leadingIcon = { Icon(AppIcons.OpenInNew, null) },
                                    onClick = { menu = false; onReadFile() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Corbeille") },
                                    leadingIcon = { Icon(AppIcons.Delete, null) },
                                    onClick = { menu = false; vm.setView("trash") }
                                )
                                DropdownMenuItem(
                                    text = { Text("Exporter / sauvegarder") },
                                    leadingIcon = { Icon(AppIcons.Download, null) },
                                    onClick = { menu = false; onBackup() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Se déconnecter") },
                                    leadingIcon = { Icon(AppIcons.LogOut, null) },
                                    onClick = { menu = false; vm.signOut() }
                                )
                            }
                        }
                    }
                }
                )
            }
        },
        bottomBar = {
            if (!selection) {
                M3NavigationBar(
                    items = listOf(
                        M3NavigationItem("Notes", AppIcons.StickyNote),
                        M3NavigationItem("Favoris", AppIcons.StarBorder, AppIcons.StarFilled),
                        M3NavigationItem("Archives", AppIcons.Archive),
                        M3NavigationItem("Coffre", AppIcons.LockKeyhole),
                        M3NavigationItem("Réglages", AppIcons.Palette)
                    ),
                    selectedIndex = barIndex,
                    onItemSelected = { index ->
                        when (index) {
                            0 -> if (state.viewMode != "active") vm.setView("active") else Unit
                            1 -> vm.setView("favorites")
                            2 -> vm.setView("archived")
                            3 -> onVault()
                            else -> onSettings()
                        }
                    },
                    modifier = Modifier.glass(haze, MaterialTheme.colorScheme.surface)
                )
            }
        },
        floatingActionButton = {
            if (!selection && state.viewMode == "active") {
                M3ExtendedFab(
                    text = "Nouvelle note",
                    icon = AppIcons.Add,
                    onClick = { onOpenNote("new", false) }
                )
            }
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding())
                .nestedScroll(scrollBehavior.nestedScrollConnection)
        ) {
            M3SearchField(
                value = state.search,
                onValueChange = vm::setSearch,
                placeholder = "Rechercher une note…",
                onClear = { vm.setSearch("") },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )

            val labels = notes.flatMap { it.labels }.distinct().sorted()
            if (labels.isNotEmpty() && !selection) {
                LazyRow(
                    Modifier.padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(labels) { label ->
                        M3SelectionChip(
                            label = label,
                            selected = state.activeLabel == label,
                            onClick = { vm.setLabel(label) }
                        )
                    }
                }
            }

            if (!selection && state.viewMode == "active") {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Tri",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Box {
                        TextButton(onClick = { sortMenu = true }) {
                            Text(if (state.sortBy == "updatedAt") "Dernière modification" else "Date de création")
                            Icon(AppIcons.ChevronDown, null, Modifier.size(16.dp))
                        }
                        M3DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Dernière modification") },
                                onClick = { sortMenu = false; vm.setSort("updatedAt") }
                            )
                            DropdownMenuItem(
                                text = { Text("Date de création") },
                                onClick = { sortMenu = false; vm.setSort("createdAt") }
                            )
                        }
                    }
                }
            }

            if (state.viewMode == "trash") {
                M3Banner(
                    title = "Corbeille",
                    desc = "Les notes peuvent être restaurées ou supprimées définitivement.",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            state.notesError?.let { error ->
                M3Banner(
                    title = "Chargement impossible",
                    desc = error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            if (notes.isEmpty()) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(bottom = padding.calculateBottomPadding())
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyState(
                        icon = AppIcons.StickyNote,
                        title = emptyTitle(state.viewMode),
                        description = emptyDescription(state.viewMode)
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(240.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = padding.calculateBottomPadding() + 96.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(notes, key = { it.id }) { note ->
                        NoteTile(
                            note = note,
                            dark = state.dark,
                            amoled = state.appearance.amoled,
                            selected = note.id in state.selectedIds,
                            selectionMode = selection,
                            onClick = {
                                if (selection) vm.toggleSelect(note.id)
                                else if (state.viewMode != "trash") onOpenNote(note.id, false)
                            },
                            onLongClick = { vm.toggleSelect(note.id) },
                            onFavorite = { vm.toggleFavorite(note) }
                        )
                    }
                }
            }
        }
    }
}
