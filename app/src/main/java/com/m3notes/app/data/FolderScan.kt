package com.m3notes.app.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal data class FolderItem(val uri: Uri, val path: String)

/** SAF traversal, bounded and read-only; nothing is uploaded during inspection. */
internal object FolderScan {
    suspend fun collect(context: Context, tree: Uri): List<FolderItem> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val job = currentCoroutineContext()
        val found = mutableListOf<FolderItem>()
        val seen = mutableSetOf<String>()
        var visited = 0
        fun walk(id: String, prefix: String, depth: Int) {
            require(depth <= 8) { "Dossier trop profond (8 niveaux maximum)" }
            require(seen.add(id)) { "Le fournisseur contient une boucle de dossiers" }
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, id)
            val columns = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE)
            val cursor = resolver.query(children, columns, null, null, null) ?: error("Impossible de lire ce dossier")
            cursor.use { c ->
                val idCol = c.getColumnIndexOrThrow(columns[0]); val nameCol = c.getColumnIndexOrThrow(columns[1]); val mimeCol = c.getColumnIndexOrThrow(columns[2])
                while (c.moveToNext()) {
                    job.ensureActive()
                    require(++visited <= 500) { "Dossier trop grand : 500 éléments maximum" }
                    val childId = c.getString(idCol) ?: error("Identifiant de fichier manquant")
                    val name = c.getString(nameCol)?.replace('/', '_')?.take(180)?.ifBlank { "fichier" } ?: "fichier"
                    val path = if (prefix.isEmpty()) name else "$prefix/$name"
                    val mime = c.getString(mimeCol).orEmpty()
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) walk(childId, path, depth + 1)
                    else {
                        require(found.size < 100) { "Dossier trop grand : 100 fichiers maximum" }
                        found += FolderItem(DocumentsContract.buildDocumentUriUsingTree(tree, childId), path)
                    }
                }
            }
        }
        walk(DocumentsContract.getTreeDocumentId(tree), "", 0)
        found.toList()
    }
}
