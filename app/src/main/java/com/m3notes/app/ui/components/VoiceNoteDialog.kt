package com.m3notes.app.ui.components

import android.app.Activity
import android.media.MediaRecorder
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.core.content.FileProvider
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

/** Private temporary recording; leaving this dialog discards an unconfirmed recording. */
@Composable
fun VoiceNoteDialog(activity: Activity, vault: Boolean, onClose: () -> Unit,
                    onUpload: suspend (android.net.Uri, String, Long) -> Unit) {
    val scope = rememberCoroutineScope()
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var file by remember { mutableStateOf<File?>(null) }
    var ready by remember { mutableStateOf(false) }
    var uploading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    fun discard() { runCatching { recorder?.stop() }; runCatching { recorder?.release() }; recorder = null; file?.delete(); file = null; ready = false }
    DisposableEffect(Unit) { onDispose { discard() } }
    BackHandler(enabled = true) { if (!uploading) { discard(); onClose() } }
    AlertDialog(onDismissRequest = { if (!uploading) { discard(); onClose() } }, title = { Text("Note vocale") },
        text = { Column {
            Text(if (recorder != null) "Enregistrement en cours…" else if (ready) "Enregistrement prêt. Ajouter l’audio à la note ?" else "Le microphone ne démarre que lorsque tu appuies sur Enregistrer.")
            Text(if (vault) "Le fichier temporaire est privé mais en clair sur l’appareil pendant l’enregistrement. Il sera chiffré avant l’envoi au coffre." else "L’enregistrement est temporaire sur l’appareil puis envoyé à Google Drive après confirmation.")
            error?.let { Text(it) }
        } },
        confirmButton = {
            when {
                recorder != null -> TextButton(onClick = {
                    try { recorder?.stop(); recorder?.release(); recorder = null; ready = file?.length()?.let { it > 0 } == true }
                    catch (e: Exception) { discard(); error = "Enregistrement trop court ou impossible." }
                }) { Text("Arrêter") }
                ready -> TextButton(enabled = !uploading, onClick = {
                    val current = file ?: return@TextButton
                    uploading = true; error = null
                    scope.launch {
                        try {
                            val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.files", current)
                            onUpload(uri, "Note-vocale-${System.currentTimeMillis()}.m4a", current.length())
                            current.delete(); file = null; ready = false; onClose()
                        } catch (e: Exception) { error = e.localizedMessage ?: "Envoi impossible" }
                        finally { uploading = false }
                    }
                }) { Text(if (uploading) "Envoi…" else "Ajouter à la note") }
                else -> TextButton(onClick = {
                    try {
                        val dir = File(activity.cacheDir, "voice").apply { mkdirs() }
                        val target = File(dir, "voice-${UUID.randomUUID()}.m4a")
                        file = target
                        @Suppress("DEPRECATION") val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(activity) else MediaRecorder()
                        recorder = r
                        r.setAudioSource(MediaRecorder.AudioSource.MIC)
                        r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                        r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                        r.setAudioEncodingBitRate(96000)
                        r.setAudioSamplingRate(44100)
                        r.setMaxDuration(10 * 60 * 1000)
                        r.setOutputFile(target.absolutePath)
                        r.setOnInfoListener { _, what, _ ->
                            if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) {
                                runCatching { recorder?.stop() }; runCatching { recorder?.release() }
                                recorder = null; ready = target.length() > 0
                                error = "Durée maximale : 10 minutes."
                            }
                        }
                        r.prepare(); r.start(); error = null
                    } catch (e: Exception) { discard(); error = e.localizedMessage ?: "Microphone indisponible" }
                }) { Text("Enregistrer") }
            }
        },
        dismissButton = { TextButton(enabled = !uploading, onClick = { discard(); onClose() }) { Text("Annuler") } })
}
