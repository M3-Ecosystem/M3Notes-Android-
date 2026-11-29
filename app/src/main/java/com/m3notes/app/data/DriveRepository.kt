package com.m3notes.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.provider.DocumentsContract
import androidx.core.content.FileProvider
import com.m3notes.app.core.Attachment
import com.m3notes.app.core.VaultCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Call
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import okio.source
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.SecureRandom
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class DriveRepository(private val context: Context) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()
    private val jsonType = "application/json; charset=utf-8".toMediaTypeOrNull()

    data class LocalFile(val uri: Uri, val name: String, val mimeType: String, val size: Long, val relativePath: String? = null)

    fun describe(uri: Uri): LocalFile {
        var name = "fichier"
        var size = 0L
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIndex >= 0) name = cursor.getString(nameIndex) ?: name
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
            }
        }
        val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
        return LocalFile(uri, name, mime, size)
    }

    private fun initSession(token: String, metadata: JSONObject, contentType: String, length: Long): String {
        val request = Request.Builder()
            .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=resumable")
            .header("Authorization", "Bearer $token")
            .header("X-Upload-Content-Type", contentType)
            .apply { if (length > 0) header("X-Upload-Content-Length", length.toString()) }
            .post(metadata.toString().toRequestBody(jsonType))
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw driveError(response.body?.string(), response.code)
            return response.header("Location") ?: error("Session d’envoi Drive absente")
        }
    }

    private fun put(token: String, session: String, body: RequestBody): String {
        val request = Request.Builder().url(session).header("Authorization", "Bearer $token").put(body).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw driveError(response.body?.string(), response.code)
            val json = JSONObject(response.body?.string() ?: "{}")
            if (json.optString("id").isBlank()) error("Identifiant Drive absent")
            return json.getString("id")
        }
    }

    suspend fun upload(token: String, file: LocalFile, noteId: String?, vaultKey: SecretKeySpec? = null): Attachment = withContext(Dispatchers.IO) {
        val encrypted = vaultKey != null
        val driveName = if (encrypted) "m3notes-vault-${UUID.randomUUID()}.bin" else file.name
        val mime = if (encrypted) "application/octet-stream" else file.mimeType
        val metadata = JSONObject()
            .put("name", driveName)
            .put("mimeType", mime)
            .put("appProperties", JSONObject().put("m3notes", "attachment").apply { noteId?.let { put("noteId", it) } })
        val temp = if (encrypted) encryptToTemp(file.uri, vaultKey!!) else null
        try {
            val length = temp?.length() ?: file.size
            val session = initSession(token, metadata, mime, length)
            val body = if (temp != null) {
                object : RequestBody() {
                    override fun contentType() = mime.toMediaTypeOrNull()
                    override fun contentLength() = temp.length()
                    override fun writeTo(sink: BufferedSink) { temp.inputStream().use { sink.writeAll(it.source()) } }
                }
            } else {
                object : RequestBody() {
                    override fun contentType() = mime.toMediaTypeOrNull()
                    override fun contentLength() = if (file.size > 0) file.size else -1
                    override fun writeTo(sink: BufferedSink) {
                        context.contentResolver.openInputStream(file.uri)?.use { sink.writeAll(it.source()) } ?: error("Fichier illisible")
                    }
                }
            }
            val uploadedId = put(token, session, body)
            Attachment(uploadedId, file.name, file.mimeType, file.size, file.relativePath)
        } finally {
            temp?.delete()
        }
    }

    private fun encryptToTemp(uri: Uri, key: SecretKeySpec): File {
        val file = File.createTempFile("m3-upload-", ".bin", context.cacheDir)
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(file).use { output ->
                output.write(iv)
                CipherOutputStream(output, cipher).use { encrypted -> input.copyTo(encrypted) }
            }
        } ?: error("Fichier illisible")
        return file
    }

    suspend fun uploadBytes(token: String, name: String, mimeType: String, bytes: ByteArray): String = withContext(Dispatchers.IO) {
        val metadata = JSONObject().put("name", name).put("mimeType", mimeType)
            .put("appProperties", JSONObject().put("m3notes", "attachment"))
        val session = initSession(token, metadata, mimeType, bytes.size.toLong())
        put(token, session, bytes.toRequestBody(mimeType.toMediaTypeOrNull()))
    }

    suspend fun delete(token: String, fileId: String) = withContext(Dispatchers.IO) {
        val request = Request.Builder().url("https://www.googleapis.com/drive/v3/files/$fileId")
            .header("Authorization", "Bearer $token").delete().build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful && response.code != 404) throw driveError(response.body?.string(), response.code)
        }
    }

    suspend fun list(token: String): List<JSONObject> = withContext(Dispatchers.IO) {
        val result = mutableListOf<JSONObject>()
        var pageToken = ""
        do {
            val url = android.net.Uri.parse("https://www.googleapis.com/drive/v3/files").buildUpon()
                .appendQueryParameter("q", "appProperties has { key='m3notes' and value='attachment' } and trashed = false")
                .appendQueryParameter("spaces", "drive")
                .appendQueryParameter("pageSize", "100")
                .appendQueryParameter("fields", "nextPageToken,files(id,name,mimeType,size,createdTime,modifiedTime,appProperties)")
                .apply { if (pageToken.isNotBlank()) appendQueryParameter("pageToken", pageToken) }
                .build().toString()
            val request = Request.Builder().url(url).header("Authorization", "Bearer $token").get().build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw driveError(response.body?.string(), response.code)
                val json = JSONObject(response.body?.string() ?: "{}")
                val files = json.optJSONArray("files") ?: JSONArray()
                for (i in 0 until files.length()) result += files.getJSONObject(i)
                pageToken = json.optString("nextPageToken")
            }
        } while (pageToken.isNotBlank())
        result
    }

    suspend fun downloadBytes(token: String, fileId: String): ByteArray = withContext(Dispatchers.IO) {
        val request = Request.Builder().url("https://www.googleapis.com/drive/v3/files/$fileId?alt=media")
            .header("Authorization", "Bearer $token").get().build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw driveError(response.body?.string(), response.code)
            response.body?.bytes() ?: error("Fichier vide")
        }
    }

    @Volatile private var activeAttachmentDownload: Call? = null

    fun cancelAttachmentDownload() { activeAttachmentDownload?.cancel() }

    /** Stages into private cache, authenticates vault data, then writes the selected document. */
    suspend fun downloadToFolder(token: String, attachment: Attachment, tree: Uri, vaultKey: SecretKeySpec?, onPhase: (String) -> Unit) = withContext(Dispatchers.IO) {
        val job = currentCoroutineContext()
        val directory = File(context.cacheDir, "attachment-downloads").apply { mkdirs() }
        val temp = File.createTempFile("transfer-", ".tmp", directory)
        try {
            job.ensureActive()
            onPhase(if (vaultKey != null) "Téléchargement et vérification…" else "Téléchargement…")
            val url = android.net.Uri.parse("https://www.googleapis.com/drive/v3/files").buildUpon()
                .appendPath(attachment.driveFileId).appendQueryParameter("alt", "media").build().toString()
            val request = Request.Builder().url(url).header("Authorization", "Bearer $token").get().build()
            val call = client.newCall(request)
            activeAttachmentDownload = call
            job.ensureActive()
            call.execute().use { response ->
                if (!response.isSuccessful) throw driveError(response.body?.string(), response.code)
                val input = response.body?.byteStream() ?: error("Réponse Drive vide")
                AttachmentTransfer.stage(input, temp, vaultKey) { job.ensureActive() }
            }
            job.ensureActive()
            onPhase("Enregistrement…")
            // Do not accept a pre-existing destination. Enumerate IDs first and demand
            // a freshly created, randomly named document in the user-selected directory.
            val resolver = context.contentResolver
            val treeId = DocumentsContract.getTreeDocumentId(tree)
            val parent = DocumentsContract.buildDocumentUriUsingTree(tree, treeId)
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, treeId)
            val existingIds = mutableSetOf<String>()
            val cursor = resolver.query(children, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID), null, null, null)
                ?: error("Impossible de vérifier les fichiers existants dans ce dossier")
            cursor.use {
                val column = it.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                while (it.moveToNext()) existingIds.add(it.getString(column) ?: error("Identifiant de fichier indisponible"))
            }
            job.ensureActive()
            val filename = AttachmentTransfer.newName(attachment.name, UUID.randomUUID().toString().replace("-", ""))
            val mime = attachment.mimeType.takeIf { it.matches(Regex("[A-Za-z0-9!#$&^_.+\\-]+/[A-Za-z0-9!#$&^_.+\\-]+")) } ?: "application/octet-stream"
            val destination = DocumentsContract.createDocument(resolver, parent, mime, filename)
                ?: error("Impossible de créer le nouveau fichier")
            val newId = DocumentsContract.getDocumentId(destination)
            AttachmentTransfer.requireFreshId(existingIds, newId)
            job.ensureActive()
            // Never delete the provider's URI, even on failure. SAF is not transactional.
            val output = resolver.openOutputStream(destination, "w") ?: error("Impossible d’ouvrir le nouveau fichier")
            output.use { dest -> temp.inputStream().use { source -> AttachmentTransfer.copy(source, dest) { job.ensureActive() } }; dest.flush() }
            job.ensureActive()
        } finally {
            activeAttachmentDownload = null
            temp.delete()
        }
    }

    fun clearAbandonedAttachmentDownloads() {
        File(context.cacheDir, "attachment-downloads").deleteRecursively()
    }

    suspend fun openIntent(token: String, attachment: Attachment, vaultKey: SecretKeySpec?): Intent = withContext(Dispatchers.IO) {
        val directory = File(context.cacheDir, if (vaultKey != null) "vault-open" else "shared").apply { mkdirs() }
        val safeName = attachment.name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(100).ifBlank { "fichier" }
        val target = File(directory, "${UUID.randomUUID()}_$safeName")
        val request = Request.Builder().url("https://www.googleapis.com/drive/v3/files/${attachment.driveFileId}?alt=media")
            .header("Authorization", "Bearer $token").get().build()
        try { client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw driveError(response.body?.string(), response.code)
            val input = response.body?.byteStream() ?: error("Fichier vide")
            if (vaultKey != null) {
                val iv = ByteArray(12)
                var read = 0
                while (read < 12) {
                    val n = input.read(iv, read, 12 - read)
                    if (n < 0) error("Fichier du coffre invalide")
                    read += n
                }
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, vaultKey, GCMParameterSpec(128, iv))
                CipherInputStream(input, cipher).use { decrypted -> FileOutputStream(target).use { decrypted.copyTo(it) } }
            } else {
                input.use { source -> FileOutputStream(target).use { source.copyTo(it) } }
            }
        }
        } catch (e: Exception) { target.delete(); throw e }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", target)
        Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, attachment.mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun clearDecryptedCache() {
        File(context.cacheDir, "vault-open").deleteRecursively()
    }

    fun clearOldSharedCache() {
        val cutoff = System.currentTimeMillis() - 60 * 60 * 1000
        File(context.cacheDir, "shared").listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }
    }

    private fun driveError(body: String?, code: Int): Exception {
        val message = runCatching { JSONObject(body ?: "{}").optJSONObject("error")?.optString("message") }.getOrNull()
        return IllegalStateException(message?.takeIf { it.isNotBlank() } ?: "Erreur Google Drive ($code)")
    }
}
