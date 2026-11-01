package com.m3notes.app.core

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Compatibility with M3Notes web vault v1. Do not normalize the password. */
object VaultCrypto {
    const val ITERATIONS = 250_000
    private const val CHECK_PLAINTEXT = "VAULT_OK"
    private val random = SecureRandom()
    private val encoder = Base64.getEncoder()
    private val decoder = Base64.getDecoder()

    fun deriveKey(password: String, saltBase64: String): SecretKeySpec {
        val salt = decoder.decode(saltBase64)
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val bytes = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(bytes, "AES")
    }

    fun newSalt(): String {
        val bytes = ByteArray(16)
        random.nextBytes(bytes)
        return encoder.encodeToString(bytes)
    }

    fun encryptText(key: SecretKeySpec, plaintext: String): String {
        val iv = ByteArray(12).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return encoder.encodeToString(iv) + ":" + encoder.encodeToString(ciphertext)
    }

    fun decryptText(key: SecretKeySpec, payload: String): String {
        val parts = payload.split(":")
        require(parts.size == 2) { "Format de valeur chiffrée invalide" }
        val iv = decoder.decode(parts[0])
        val ciphertext = decoder.decode(parts[1])
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }

    fun encryptBytes(key: SecretKeySpec, bytes: ByteArray): ByteArray {
        val iv = ByteArray(12).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        return iv + cipher.doFinal(bytes)
    }

    fun decryptBytes(key: SecretKeySpec, bytes: ByteArray): ByteArray {
        require(bytes.size >= 13) { "Fichier du coffre invalide" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
        return cipher.doFinal(bytes.copyOfRange(12, bytes.size))
    }

    fun createMeta(password: String): Pair<VaultMeta, SecretKeySpec> {
        val salt = newSalt()
        val key = deriveKey(password, salt)
        return VaultMeta(salt, encryptText(key, CHECK_PLAINTEXT)) to key
    }

    fun unlock(password: String, meta: VaultMeta): SecretKeySpec? = runCatching {
        val key = deriveKey(password, meta.salt)
        if (decryptText(key, meta.check) == CHECK_PLAINTEXT) key else null
    }.getOrNull()
}
