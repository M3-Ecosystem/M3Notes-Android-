package com.m3notes.app.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteCard(
    note: Note, dark: Boolean, selected: Boolean, selectionMode: Boolean,
    onClick: () -> Unit, onLongClick: () -> Unit, onFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ink = noteInk(note.color, dark)
    Card(
        modifier = modifier.fillMaxWidth()
            .border(if (selected) 2.dp else 0.dp, if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(12.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = noteContainer(note.color, dark), contentColor = ink),
        elevation = CardDefaults.cardElevation(defaultElevation = if (selected) 4.dp else 1.dp)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                if (selectionMode) Icon(if (selected) AppIcons.CheckCircle else AppIcons.Circle, null, modifier = Modifier.size(20.dp))
                if (note.title.isNotBlank()) Text(note.title, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = if (selectionMode) 8.dp else 0.dp))
                else if (selectionMode) Text("Sans titre", modifier = Modifier.weight(1f).padding(start = 8.dp), color = ink.copy(alpha = .6f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (note.isPinned) Icon(AppIcons.PinFilled, null, modifier = Modifier.size(16.dp), tint = ink.copy(alpha = .8f))
                    if (!selectionMode) IconButton(onClick = onFavorite, modifier = Modifier.size(32.dp)) {
                        Icon(if (note.isFavorite) AppIcons.StarFilled else AppIcons.StarBorder, if (note.isFavorite) "Retirer des favoris" else "Ajouter aux favoris", modifier = Modifier.size(18.dp), tint = ink.copy(alpha = if (note.isFavorite) 1f else .65f))
                    }
                }
            }
            note.updatedAt?.let { millis ->
                Text(SimpleDateFormat("d MMM yyyy · HH:mm", Locale.FRANCE).format(Date(millis)), fontSize = 11.sp, color = ink.copy(alpha = .58f))
            }
            if (note.isChecklist) {
                note.checklist.take(6).forEach { item ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(if (item.isChecked) AppIcons.CheckCircle else AppIcons.Square, null, Modifier.size(14.dp), tint = ink.copy(alpha = .7f))
                        Text(item.text, fontFamily = FontFamily.Serif, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (note.checklist.size > 6) Text("+${note.checklist.size - 6}…", fontSize = 12.sp)
            } else if (note.content.isNotBlank()) {
                Text(note.content, fontFamily = FontFamily.Serif, fontSize = 13.sp, lineHeight = 19.sp, maxLines = 5, overflow = TextOverflow.Ellipsis)
            }
            if (note.labels.isNotEmpty()) Text(note.labels.take(3).joinToString(" · "), fontSize = 11.sp, color = ink.copy(alpha = .7f))
            if (note.pendingWrites) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(AppIcons.Cloud, null, Modifier.size(12.dp), tint = ink.copy(alpha = .6f)); Text("En attente de synchronisation", fontSize = 10.sp, color = ink.copy(alpha = .6f))
            }
        }
    }
}
