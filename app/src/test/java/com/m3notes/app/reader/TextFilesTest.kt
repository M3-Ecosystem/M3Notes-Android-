package com.m3notes.app.reader

import org.junit.Assert.*
import org.junit.Test

class TextFilesTest {
    @Test fun recognizesMarkdownAndCode() {
        assertEquals(TextKind.MARKDOWN, TextFiles.kind("NOTES.MD", "text/plain"))
        assertEquals(TextKind.CODE, TextFiles.kind("main.kt", "text/plain"))
        assertEquals(TextKind.PLAIN, TextFiles.kind("unknown.ext", "application/octet-stream"))
    }
    @Test fun detectsLanguageFromExtensionOrMime() {
        assertEquals("html", TextFiles.language("index.html", "text/plain"))
        assertEquals("json", TextFiles.language("no_extension", "application/json"))
        assertEquals(TextKind.CODE, TextFiles.kind("no_extension", "application/javascript"))
    }
    @Test fun acceptsLargeButBoundedText() {
        val text = "A".repeat(TextFiles.MAX_NOTE_BYTES + 100)
        assertEquals(text, TextFiles.decode(text.toByteArray()))
        assertEquals(text, TextFiles.pages(text).joinToString(""))
    }
    @Test fun utf8AndUtf16BomAreReadWithoutCorruption() {
        assertEquals("Été", TextFiles.decode("Été".toByteArray(Charsets.UTF_8)))
        assertEquals("Été", TextFiles.decode(byteArrayOf(0xff.toByte(), 0xfe.toByte()) + "Été".toByteArray(Charsets.UTF_16LE)))
    }
    @Test fun paginationPreservesAllCharactersAndUnicode() {
        val input = "abcde\n😀fghij\nklmnopqrst"
        val pages = TextFiles.pages(input, 7)
        assertEquals(input, pages.joinToString(""))
        pages.forEach { page ->
            assertFalse(page.isNotEmpty() && Character.isHighSurrogate(page.last()))
            assertFalse(page.isNotEmpty() && Character.isLowSurrogate(page.first()))
        }
    }
    @Test fun binaryInvalidEncodingAndLargeFilesAreRejected() {
        assertTrue(runCatching { TextFiles.decode(byteArrayOf(0, 1, 2)) }.isFailure)
        assertTrue(runCatching { TextFiles.decode(byteArrayOf(0xff.toByte())) }.isFailure)
        assertTrue(runCatching { TextFiles.decode(ByteArray(TextFiles.MAX_READER_BYTES + 1)) }.isFailure)
    }
}
