package com.m3notes.app

import com.m3notes.app.core.VaultCrypto
import com.m3notes.app.core.VaultMeta
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultCryptoTest {
    @Test
    fun decryptsWebV1Vector() {
        val key = VaultCrypto.deriveKey("test-vault-é", "MDEyMzQ1Njc4OWFiY2RlZg==")
        val payload = "AAECAwQFBgcICQoL:BzgtECFNbgzlj5RODedGVPArxD/iQxfFoT0Z8JSfUJH6tAY="
        assertEquals("Bonjour M3Notes ✓", VaultCrypto.decryptText(key, payload))
    }

    @Test
    fun textRoundTrip() {
        val salt = VaultCrypto.newSalt()
        val key = VaultCrypto.deriveKey("code-secret", salt)
        val plain = "Titre\nContenu avec accents éàù et emoji 🔒"
        assertEquals(plain, VaultCrypto.decryptText(key, VaultCrypto.encryptText(key, plain)))
    }

    @Test
    fun bytesRoundTrip() {
        val salt = VaultCrypto.newSalt()
        val key = VaultCrypto.deriveKey("code-secret", salt)
        val bytes = ByteArray(1024) { (it % 251).toByte() }
        assertArrayEquals(bytes, VaultCrypto.decryptBytes(key, VaultCrypto.encryptBytes(key, bytes)))
    }

    @Test
    fun wrongPasswordFails() {
        val (meta, _) = VaultCrypto.createMeta("bon-code")
        assertNull(VaultCrypto.unlock("mauvais-code", meta))
        assertTrue(VaultCrypto.unlock("bon-code", meta) != null)
    }

    @Test
    fun unicodeIsNotNormalized() {
        val salt = VaultCrypto.newSalt()
        val composed = "e\u0301"
        val precomposed = "é"
        val key = VaultCrypto.deriveKey(composed, salt)
        val other = VaultCrypto.deriveKey(precomposed, salt)
        val payload = VaultCrypto.encryptText(key, "test")
        assertFalse(runCatching { VaultCrypto.decryptText(other, payload) }.isSuccess)
    }
}
