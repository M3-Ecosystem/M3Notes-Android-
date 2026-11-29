package com.m3notes.app.data

import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Stage the whole file privately. For vault files, reaching EOF checks the GCM tag
 * before any byte is copied to the document provider. Failed stages are removed.
 */
internal object AttachmentTransfer {
    /** Unique-looking name: never intentionally select an existing document. */
    fun newName(original: String, randomSuffix: String): String {
        require(randomSuffix.matches(Regex("[a-f0-9]{32}")))
        val safe = original.replace(Regex("[/\\\\\u0000-\u001f]"), "_").trim().take(150).ifBlank { "m3notes-fichier" }
        val dot = safe.lastIndexOf('.').takeIf { it > 0 && safe.length - it <= 16 } ?: safe.length
        return safe.substring(0, dot) + "-m3notes-" + randomSuffix + safe.substring(dot)
    }

    fun requireFreshId(existingIds: Set<String>, createdId: String) {
        require(createdId.isNotBlank() && createdId !in existingIds) { "Le fournisseur a retourné un fichier existant : opération arrêtée" }
    }

    fun copy(input: InputStream, output: OutputStream, checkpoint: () -> Unit = {}) {
        val buffer = ByteArray(32 * 1024)
        while (true) {
            checkpoint()
            val count = input.read(buffer)
            checkpoint()
            if (count < 0) break
            if (count > 0) output.write(buffer, 0, count)
        }
        checkpoint()
    }

    fun stage(
        input: InputStream,
        privateFile: File,
        key: SecretKeySpec?,
        maxBufferedVaultBytes: Long = (Runtime.getRuntime().maxMemory() / 8).coerceIn(8L * 1024 * 1024, 128L * 1024 * 1024),
        checkpoint: () -> Unit = {}
    ) {
        try {
            input.use { source ->
                FileOutputStream(privateFile).use { output ->
                    if (key == null) {
                        copy(source, output, checkpoint)
                    } else {
                        val iv = ByteArray(12)
                        var position = 0
                        while (position < iv.size) {
                            checkpoint()
                            val count = source.read(iv, position, iv.size - position)
                            if (count < 0) throw IllegalArgumentException("Fichier du coffre incomplet")
                            if (count > 0) position += count
                        }
                        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
                        val encrypted = ByteArray(32 * 1024)
                        var encryptedRead = 0L
                        var plaintextWritten = 0L
                        while (true) {
                            checkpoint()
                            val count = source.read(encrypted)
                            checkpoint()
                            if (count < 0) break
                            if (count > 0) {
                                encryptedRead += count
                                // Some Android GCM providers retain all input until authentication.
                                // Abort before an unbounded internal buffer can exhaust the app heap.
                                if (encryptedRead - plaintextWritten > maxBufferedVaultBytes) {
                                    error("Ce fichier du coffre est trop volumineux pour être déchiffré en sécurité sur cet appareil")
                                }
                                cipher.update(encrypted, 0, count)?.let { output.write(it); plaintextWritten += it.size }
                            }
                        }
                        // doFinal is mandatory: it validates the GCM authentication tag.
                        checkpoint()
                        cipher.doFinal()?.let { output.write(it) }
                        checkpoint()
                    }
                    output.flush()
                }
            }
        } catch (error: Throwable) {
            privateFile.delete()
            throw error
        }
    }
}
