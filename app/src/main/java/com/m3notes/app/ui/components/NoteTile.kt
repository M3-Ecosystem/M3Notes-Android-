package com.m3notes.app.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m3notes.app.core.Note
import com.m3notes.app.ui.theme.noteContainer
import com.m3notes.app.ui.theme.noteInk
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Carte de note de l'écran d'accueil.
 *
 * Remplace l'ancien `NoteCard`. Différences visibles :
 * - le rayon vient de `MaterialTheme.shapes` (24 dp en ReadYou) au lieu de 12 dp
 *   codés en dur ;
 * - la sélection est un contour de `colorScheme.primary` sur ce même rayon,
 *   au lieu d'une bordure à rayon différent de celui de la carte ;
 * - les couleurs viennent de `ui/theme/NoteColors.kt` (palette produit), le
 *   texte de `colorScheme` pour tout ce qui n'est pas la note elle-même.
 *
 * Le corps de la note garde volontairement une police à empattements : c'est un
 * choix de lecture long, pas un oubli de thème.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteTile(
    note: Note,
    dark: Boolean,
    amoled: Boolean,
    selected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ink = noteInk(note.color, dark)
    val container = noteContainer(note.color, dark, amoled)
    val shape = MaterialTheme.shapes.extraLarge
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(container, shape)
            .then(
                if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape)
                else Modifier
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selectionMode) {
                    Icon(
                        if (selected) AppIcons.CheckCircle else AppIcons.Circle,
                        contentDescription = if (selected) "Note sélectionnée" else "Note non sélectionnée",
                        modifier = Modifier.size(20.dp),
                        tint = ink
                    )
                }
                when {
                    note.title.isNotBlank() -> Text(
                        text = note.title,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = ink,
                        modifier = Modifier.weight(1f).padding(start = if (selectionMode) 8.dp else 0.dp)
                    )
                    selectionMode -> Text(
                        "Sans titre",
                        modifier = Modifier.weight(1f).padding(start = 8.dp),
                        color = ink.copy(alpha = 0.6f),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    else -> Box(Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (note.isPinned) {
                        Icon(
                            AppIcons.PinFilled,
                            contentDescription = "Note épinglée",
                            modifier = Modifier.size(16.dp),
                            tint = ink.copy(alpha = 0.8f)
                        )
                        androidx.compose.foundation.layout.Spacer(Modifier.size(4.dp))
                    }
                    if (!selectionMode) {
                        IconButton(onClick = onFavorite, modifier = Modifier.size(48.dp)) {
                            Icon(
                                if (note.isFavorite) AppIcons.StarFilled else AppIcons.StarBorder,
                                contentDescription = if (note.isFavorite) "Retirer des favoris" else "Ajouter aux favoris",
                                modifier = Modifier.size(20.dp),
                                tint = ink.copy(alpha = if (note.isFavorite) 1f else 0.65f)
                            )
                        }
                    }
                }
            }

            note.updatedAt?.let { millis ->
                Text(
                    text = formattedDate(millis),
                    fontSize = 11.sp,
                    color = ink.copy(alpha = 0.58f)
                )
            }

            if (note.isChecklist) {
                note.checklist.take(6).forEach { item ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            if (item.isChecked) AppIcons.CheckCircle else AppIcons.Square,
                            contentDescription = if (item.isChecked) "Coché" else "Non coché",
                            modifier = Modifier.size(14.dp),
                            tint = ink.copy(alpha = 0.7f)
                        )
                        Text(
                            item.text,
                            fontFamily = FontFamily.Serif,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = ink
                        )
                    }
                }
                if (note.checklist.size > 6) {
                    Text("+${note.checklist.size - 6}…", fontSize = 12.sp, color = ink.copy(alpha = 0.7f))
                }
            } else if (note.content.isNotBlank()) {
                Text(
                    text = note.content,
                    fontFamily = FontFamily.Serif,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis,
                    color = ink
                )
            }

            if (note.labels.isNotEmpty()) {
                Text(
                    note.labels.take(3).joinToString(" · "),
                    fontSize = 11.sp,
                    color = ink.copy(alpha = 0.7f)
                )
            }

            if (note.pendingWrites) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        AppIcons.Cloud,
                        contentDescription = null,
                        modifier = Modifier.size(12.dp),
                        tint = ink.copy(alpha = 0.6f)
                    )
                    Text(
                        "En attente de synchronisation",
                        fontSize = 10.sp,
                        color = ink.copy(alpha = 0.6f)
                    )
                }
            }
        }
    }
}

private fun formattedDate(millis: Long): String =
    SimpleDateFormat("d MMM yyyy · HH:mm", Locale.FRANCE).format(Date(millis))
