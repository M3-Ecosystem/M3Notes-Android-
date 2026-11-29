package com.m3notes.app.reader

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

internal data class ReaderState(
    val loading: Boolean = true, val name: String = "Fichier", val mime: String = "", val uri: Uri? = null,
    val text: String? = null, val kind: TextKind = TextKind.PLAIN, val image: Bitmap? = null,
    val pdf: Boolean = false, val page: Int = 0, val pages: Int = 0, val error: String? = null,
    val editing: Boolean = false, val title: String = "", val content: String = "", val saving: Boolean = false,
    val created: Boolean = false
)

internal class ReaderViewModel(private val app: Application) : AndroidViewModel(app) {
    private val mutable = MutableStateFlow(ReaderState())
    val state = mutable.asStateFlow()
    private var initialized = false
    private var renderer: PdfRenderer? = null
    private val pdfLock = Any()
    fun setTitle(v: String) = mutable.update { it.copy(title = v.take(120)) }
    fun setContent(v: String) = mutable.update { it.copy(content = v) }
    fun edit() = mutable.update { it.copy(editing = true) }
    fun cancelEdit() = mutable.update { it.copy(editing = false) }
    fun saving(v: Boolean) = mutable.update { it.copy(saving = v) }
    fun created() = mutable.update { it.copy(created = true, saving = false) }
    fun showError(message: String) = mutable.update { it.copy(error = message, saving = false) }

    fun init(intent: Intent?) {
        if (initialized) return
        initialized = true
        val action = intent?.action
        val uri = when (action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> runCatching { @Suppress("DEPRECATION") (intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)) }.getOrNull()
            else -> null
        }
        if (uri == null && action == Intent.ACTION_SEND) {
            val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
            if (text == null) { showError("Aucun texte reçu."); mutable.update { it.copy(loading = false) }; return }
            if (text.toByteArray(Charsets.UTF_8).size > TextFiles.MAX_NOTE_BYTES) { showError("Texte partagé trop volumineux (limite : 256 Ko)."); mutable.update { it.copy(loading = false) }; return }
            val title = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.take(120).orEmpty().ifBlank { text.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty().take(120) }
            mutable.update { it.copy(loading = false, name = "Texte partagé", text = text, title = title, content = text, editing = true) }
            return
        }
        if (uri == null || uri.scheme != "content") {
            mutable.update { it.copy(loading = false, error = "Fichier inaccessible : sélectionne-le depuis un gestionnaire de fichiers.") }; return
        }
        viewModelScope.launch {
            val loaded = runCatching { withContext(Dispatchers.IO) {
                val resolver = app.contentResolver
                val mime = (resolver.getType(uri) ?: intent?.type ?: "application/octet-stream").lowercase()
                var name = "Fichier"
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) name = c.getString(0) ?: name }
                val title = name.substringBeforeLast('.', name).take(120).ifBlank { "Fichier" }
                when {
                    mime == "application/pdf" || name.endsWith(".pdf", true) -> {
                        val fd = resolver.openFileDescriptor(uri, "r") ?: error("PDF illisible")
                        val pdf = try { PdfRenderer(fd) } catch (e: Exception) { fd.close(); throw e }
                        synchronized(pdfLock) { renderer = pdf }
                        if (pdf.pageCount <= 0) error("PDF sans page")
                        val image = render(pdf, 0)
                        ReaderState(loading = false, name = name, title = title, uri = uri, mime = mime, pdf = true, pages = pdf.pageCount, image = image)
                    }
                    mime.startsWith("image/") || name.substringAfterLast('.', "").lowercase() in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp") -> {
                        val bytes = read(uri, 12 * 1024 * 1024)
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                        require(bounds.outWidth in 1..16000 && bounds.outHeight in 1..16000) { "Image illisible ou trop grande" }
                        var sample = 1
                        while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) sample *= 2
                        val image = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample }) ?: error("Format d’image non pris en charge")
                        ReaderState(loading = false, name = name, title = title, uri = uri, mime = mime, image = image)
                    }
                    else -> {
                        // Office and binary formats remain attachable/openable but never decoded as text.
                        if (name.substringAfterLast('.', "").lowercase() in setOf("doc", "docx", "xls", "xlsx", "ppt", "pptx", "zip", "apk"))
                            ReaderState(loading = false, name = name, title = title, uri = uri, mime = mime, error = "Aperçu non disponible pour ce format.")
                        else {
                            val text = TextFiles.decode(read(uri, TextFiles.MAX_READER_BYTES))
                            ReaderState(loading = false, name = name, title = title, uri = uri, mime = mime, text = text, content = text, kind = TextFiles.kind(name, mime))
                        }
                    }
                }
            } }
            loaded.onSuccess { mutable.value = it }.onFailure { e ->
                mutable.update { it.copy(loading = false, uri = uri, name = "Fichier", mime = intent?.type.orEmpty(), error = e.localizedMessage ?: "Fichier illisible") }
            }
        }
    }

    private fun read(uri: Uri, limit: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val input = app.contentResolver.openInputStream(uri) ?: error("Fichier inaccessible")
        input.use {
            val buffer = ByteArray(8192)
            while (true) { val n = it.read(buffer); if (n < 0) break
                require(output.size() + n <= limit) { "Fichier trop volumineux pour l’aperçu." }
                output.write(buffer, 0, n)
            }
        }
        return output.toByteArray()
    }
    private fun render(pdf: PdfRenderer, index: Int): Bitmap = synchronized(pdfLock) {
        pdf.openPage(index).use { page ->
            val ratio = minOf(1400f / page.width, 1800f / page.height, 2f)
            val bitmap = Bitmap.createBitmap((page.width * ratio).toInt().coerceAtLeast(1), (page.height * ratio).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(android.graphics.Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bitmap
        }
    }
    fun page(next: Int) {
        val pdf = renderer ?: return
        if (next !in 0 until pdf.pageCount || state.value.loading) return
        mutable.update { it.copy(loading = true) }
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { render(pdf, next) } }
                .onSuccess { image -> mutable.update { it.copy(page = next, image = image, loading = false) } }
                .onFailure { e -> mutable.update { it.copy(loading = false, error = e.localizedMessage ?: "Page illisible") } }
        }
    }
    override fun onCleared() { synchronized(pdfLock) { renderer?.close(); renderer = null }; super.onCleared() }
}
