package com.m3notes.app.data

import com.m3notes.app.core.Attachment
import com.m3notes.app.core.ChecklistItem
import com.m3notes.app.core.NoteDraft
import com.m3notes.app.core.VaultCrypto
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import javax.crypto.spec.SecretKeySpec

class DraftCodecTest {
    @Test fun roundTripRetainsAllDraftFieldsAndVaultCiphertextIsNotPlaintext() {
        val original = NoteDraft("Titre é", "Contenu confidentiel ✓", "BLUE", listOf("label"), true, true, true, true,
            listOf(ChecklistItem("id", "élément", true)), listOf(Attachment("drive-id", "test.txt", "text/plain", 12, "a/b", "https://example.com")), listOf("https://example.com/image"))
        val json = DraftCodec.encode(original).toString()
        assertEquals(original, DraftCodec.decode(JSONObject(json)))
        val key = SecretKeySpec(ByteArray(32) { it.toByte() }, "AES")
        val encrypted = VaultCrypto.encryptText(key, json)
        assertFalse(encrypted.contains("Contenu confidentiel"))
        assertEquals(original, DraftCodec.decode(JSONObject(VaultCrypto.decryptText(key, encrypted))))
    }
}
