package com.m3notes.app.reader

import org.junit.Assert.*
import org.junit.Test

class TextFilesTest {
    @Test fun recognizesMarkdownAndCode() {
        assertEquals(TextKind.MARKDOWN, TextFiles.kind("NOTES.MD", "text/plain"))
        assertEquals(TextKind.CODE, TextFiles.kind("main.kt", "text/plain"))
        assertEquals(TextKind.PLAIN, TextFiles.kind("unknown.ext", "application/octet-stream"))
    }
    @Test fun utf8AndUtf16BomAreReadWithoutCorruption() {
        assertEquals("Été", TextFiles.decode("Été".toByteArray(Charsets.UTF_8)))
        assertEquals("Été", TextFiles.decode(byteArrayOf(0xff.toByte(), 0xfe.toByte()) + "Été".toByteArray(Charsets.UTF_16LE)))
    }
    @Test fun binaryInvalidEncodingAndLargeFilesAreRejected() {
        assertTrue(runCatching { TextFiles.decode(byteArrayOf(0, 1, 2)) }.isFailure)
        assertTrue(runCatching { TextFiles.decode(byteArrayOf(0xff.toByte())) }.isFailure)
        assertTrue(runCatching { TextFiles.decode(ByteArray(TextFiles.MAX_BYTES + 1)) }.isFailure)
    }
}
