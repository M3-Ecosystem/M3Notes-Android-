package com.m3notes.app.ui.screens

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m3.designsystem.components.M3Button
import com.m3.designsystem.components.M3SegmentedButton
import com.m3.designsystem.components.M3SegmentOption
import com.m3.designsystem.components.M3SectionHeader
import com.m3.designsystem.components.M3SettingItem
import com.m3.designsystem.components.M3SwitchSettingItem
import com.m3.designsystem.components.M3Tips
import com.m3.designsystem.theme.Space
import com.m3notes.app.ui.AppViewModel
import com.m3notes.app.ui.components.AppIcons
import com.m3notes.app.ui.components.GlassScaffold
import com.m3notes.app.ui.components.glass
import com.m3notes.app.ui.components.rememberGlassState
import com.m3notes.app.ui.theme.AppearanceSettings
import com.m3notes.app.video.VideoHostCache

/**
 * Écran Réglages — nouveau avec la refonte.
 *
 * Il reprend toutes les préférences qui vivaient dans le menu `⋮` de l'écran
 * d'accueil (thème clair/sombre, déconnexion) et celles qui n'avaient aucune
 * interface (palette, AMOLED, taille de lecture, cartes numérotées), plus les
 * accès au coffre et aux sauvegardes.
 *
 * Aucune préférence n'est inventée : chaque ligne écrit dans une clé DataStore
 * déjà existante ou ajoutée au lot L1, et les actions métier appellent les
 * méthodes existantes du ViewModel.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    vm: AppViewModel,
    activity: Activity,
    onBack: () -> Unit,
    onVault: () -> Unit,
    onBackup: () -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val haze = rememberGlassState()

    GlassScaffold(
        hazeState = haze,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                modifier = Modifier.glass(haze, MaterialTheme.colorScheme.surface),
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text("Réglages", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(AppIcons.ArrowLeft, "Retour") }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding())
                .verticalScroll(rememberScrollState())
                .padding(bottom = padding.calculateBottomPadding() + Space.s8)
        ) {
            // --- Apparence ---------------------------------------------------
            M3SectionHeader("Apparence")

            SettingRow {
                Text(
                    "Thème",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                M3SegmentedButton(
                    options = listOf(
                        M3SegmentOption("Système", "system"),
                        M3SegmentOption("Clair", "light"),
                        M3SegmentOption("Sombre", "dark")
                    ),
                    selectedValue = state.themeMode,
                    onSelectionChange = vm::setThemeMode,
                    modifier = Modifier.fillMaxWidth().widthIn(min = 280.dp)
                )
            }

            SettingRow {
                Text(
                    "Palette",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    paletteDescription(state.appearance.paletteIndex),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = Space.s2)
                )
                M3SegmentedButton(
                    options = listOf(
                        M3SegmentOption("Bleu", "0"),
                        M3SegmentOption("Rose", "1"),
                        M3SegmentOption("Violet", "2")
                    ),
                    selectedValue = state.appearance.paletteIndex.toString(),
                    onSelectionChange = { vm.setPaletteIndex(it.toInt()) },
                    modifier = Modifier.fillMaxWidth().widthIn(min = 280.dp)
                )
                M3SegmentedButton(
                    options = listOf(
                        M3SegmentOption("Jaune", "3"),
                        M3SegmentOption("Vert", "4"),
                        M3SegmentOption("Écran", "5")
                    ),
                    selectedValue = state.appearance.paletteIndex.toString(),
                    onSelectionChange = { vm.setPaletteIndex(it.toInt()) },
                    modifier = Modifier.fillMaxWidth().widthIn(min = 280.dp).padding(top = Space.s2)
                )
            }

            M3SwitchSettingItem(
                title = "Noir AMOLED",
                description = "Fonds entièrement noirs en thème sombre.",
                checked = state.appearance.amoled,
                onCheckedChange = vm::setAmoled
            )

            // --- Lecture -----------------------------------------------------
            M3SectionHeader("Lecture")
            SettingRow {
                Text(
                    "Taille du texte de lecture",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                M3SegmentedButton(
                    options = listOf(
                        M3SegmentOption("Petit", "small"),
                        M3SegmentOption("Normal", "normal"),
                        M3SegmentOption("Grand", "large")
                    ),
                    selectedValue = state.readingSize,
                    onSelectionChange = vm::setReadingSize,
                    modifier = Modifier.fillMaxWidth().widthIn(min = 280.dp)
                )
            }
            M3SwitchSettingItem(
                title = "Cartes numérotées",
                description = "Encadre les suites numérotées reconnaissables en lecture.",
                checked = state.numberedCards,
                onCheckedChange = vm::setNumberedCards
            )

            // Mémoire des domaines visités lors d'un appui sur un lien de note.
            // La vider force une nouvelle analyse : utile si un site a changé
            // d'avis (vidéo ajoutée ou retirée).
            val hostCache = remember(activity) { VideoHostCache(activity.applicationContext) }
            var memorised by remember { mutableIntStateOf(hostCache.size()) }
            M3SettingItem(
                title = "Lecteurs vidéo mémorisés",
                description = if (memorised == 0) "Aucun site analysé pour l’instant." else
                    "$memorised site(s) : appui direct sans nouvelle recherche.",
                icon = { Icon(AppIcons.Visibility, contentDescription = null) },
                trailing = {
                    if (memorised > 0) M3Button(text = "Oublier", onClick = {
                        hostCache.clear(); memorised = 0
                    })
                }
            )

            // --- Coffre ------------------------------------------------------
            M3SectionHeader("Coffre")
            M3SettingItem(
                title = "Coffre chiffré",
                description = if (state.vaultKey != null) "Déverrouillé" else "Verrouillé",
                icon = { Icon(AppIcons.LockKeyhole, contentDescription = null) },
                onClick = onVault
            )
            M3Tips(
                text = "Le coffre utilise PBKDF2-HMAC-SHA256 et AES-256-GCM. " +
                    "Le mot de passe n’est jamais envoyé sur le réseau.",
                modifier = Modifier.padding(horizontal = 24.dp, vertical = Space.s2)
            )

            // --- Données -----------------------------------------------------
            M3SectionHeader("Données")
            M3SettingItem(
                title = "Exporter / sauvegarder",
                description = "JSON, Markdown, texte, PDF, sauvegarde complète.",
                icon = { Icon(AppIcons.Download, contentDescription = null) },
                onClick = onBackup
            )

            // --- Compte ------------------------------------------------------
            M3SectionHeader("Compte")
            // M3SettingItem utilise titleLarge (22 sp) : une adresse e-mail y
            // déborde sur deux lignes. On garde la ligne de réglage standard pour
            // l'icône et la description, et l'adresse passe en dessous, en
            // typographie de corps, tronquée si nécessaire.
            M3SettingItem(
                title = "Compte",
                description = "Firebase",
                icon = { Icon(AppIcons.FileText, contentDescription = null) }
            )
            if (state.user?.email != null) {
                Text(
                    text = state.user?.email.orEmpty(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 88.dp, vertical = Space.s1)
                )
            }
            M3SettingItem(
                title = "Se déconnecter",
                icon = { Icon(AppIcons.LogOut, contentDescription = null) },
                onClick = { vm.signOut() }
            )
        }
    }
}

/** Ligne de réglage à contenu libre, alignée sur les marges de `M3SettingItem`. */
@Composable
private fun SettingRow(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = Space.s3),
        verticalArrangement = Arrangement.spacedBy(Space.s2)
    ) {
        content()
    }
}

private fun paletteDescription(index: Int): String = when (index) {
    0 -> "Palette bleue fixe."
    1 -> "Palette rose fixe."
    2 -> "Palette violette fixe."
    3 -> "Palette jaune fixe."
    AppearanceSettings.BRAND_PALETTE_INDEX -> "Vert M3Notes, l’ancienne teinte de l’application."
    else -> "Couleurs du fond d’écran, comme le thème ReadYou."
}
