package com.m3notes.app.data

import com.m3notes.app.core.VaultCrypto
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.util.concurrent.CancellationException
import javax.crypto.spec.SecretKeySpec

class AttachmentTransferTest {
    private val key = SecretKeySpec(ByteArray(32) { it.toByte() }, "AES")
    private val bytes = ByteArray(257_231) { (it % 251).toByte() }

    private fun temporaryFile() = Files.createTempFile("m3notes-test-", ".tmp").toFile()

    @Test fun existingDocumentIdIsRejectedBeforeWriting() {
        val ids = setOf("existing", "other")
        assertTrue(runCatching { AttachmentTransfer.requireFreshId(ids, "existing") }.isFailure)
        assertTrue(runCatching { AttachmentTransfer.requireFreshId(ids, "") }.isFailure)
        assertTrue(runCatching { AttachmentTransfer.requireFreshId(ids, "new") }.isSuccess)
    }

    @Test fun exportNameIsUniqueAndDoesNotPermitPaths() {
        val suffix = "0123456789abcdef0123456789abcdef"
        assertEquals("rapport-m3notes-$suffix.pdf", AttachmentTransfer.newName("rapport.pdf", suffix))
        assertTrue(AttachmentTransfer.newName("../test.txt", suffix).contains("_"))
        assertTrue(runCatching { AttachmentTransfer.newName("x", "bad") }.isFailure)
    }

    @Test fun stagesPlainFileWithoutModifyingItsBytes() {
        val file = temporaryFile()
        try {
            AttachmentTransfer.stage(ByteArrayInputStream(bytes), file, null)
            assertArrayEquals(bytes, file.readBytes())
            val out = ByteArrayOutputStream()
            file.inputStream().use { AttachmentTransfer.copy(it, out) }
            assertArrayEquals(bytes, out.toByteArray())
        } finally { file.delete() }
    }

    @Test fun stagesAndAuthenticatesCompatibleVaultFile() {
        val file = temporaryFile()
        try {
            AttachmentTransfer.stage(ByteArrayInputStream(VaultCrypto.encryptBytes(key, bytes)), file, key)
            assertArrayEquals(bytes, file.readBytes())
        } finally { file.delete() }
    }

    @Test fun supportsEmptyPlainAndVaultFiles() {
        val file = temporaryFile()
        try {
            AttachmentTransfer.stage(ByteArrayInputStream(byteArrayOf()), file, null)
            assertEquals(0L, file.length())
            AttachmentTransfer.stage(ByteArrayInputStream(VaultCrypto.encryptBytes(key, byteArrayOf())), file, key)
            assertEquals(0L, file.length())
        } finally { file.delete() }
    }

    @Test fun tamperedVaultFileFailsAndRemovesPrivateStage() {
        val file = temporaryFile()
        val encrypted = VaultCrypto.encryptBytes(key, bytes)
        encrypted[encrypted.lastIndex] = (encrypted.last().toInt() xor 1).toByte()
        assertTrue(runCatching { AttachmentTransfer.stage(ByteArrayInputStream(encrypted), file, key) }.isFailure)
        assertFalse(file.exists())
    }

    @Test fun truncatedVaultFileFailsAndRemovesPrivateStage() {
        val file = temporaryFile()
        assertTrue(runCatching { AttachmentTransfer.stage(ByteArrayInputStream(ByteArray(9)), file, key) }.isFailure)
        assertFalse(file.exists())
    }

    @Test fun refusesUnboundedGcmBufferAndRemovesPrivateStage() {
        val file = temporaryFile()
        val result = runCatching { AttachmentTransfer.stage(ByteArrayInputStream(VaultCrypto.encryptBytes(key, bytes)), file, key, maxBufferedVaultBytes = 1024) }
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("trop volumineux") == true)
        assertFalse(file.exists())
    }

    @Test fun cancellationRemovesPrivateStage() {
        val file = temporaryFile(); var checkpoints = 0
        assertTrue(runCatching {
            AttachmentTransfer.stage(ByteArrayInputStream(bytes), file, null) {
                if (++checkpoints > 3) throw CancellationException("test")
            }
        }.isFailure)
        assertFalse(file.exists())
    }
}
