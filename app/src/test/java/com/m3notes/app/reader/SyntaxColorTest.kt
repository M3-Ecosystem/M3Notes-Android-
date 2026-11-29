package com.m3notes.app.reader

import org.junit.Assert.*
import org.junit.Test

class SyntaxColorTest {
    @Test fun syntaxNeverChangesTheSource() {
        val source = "  <p>é 😀</p>\n<script>const x = 1;</script>\n"
        val highlighted = colorCode(source, false, "html")
        assertEquals(source, highlighted.text)
        assertTrue(highlighted.spanStyles.isNotEmpty())
    }
    @Test fun commentsDependOnTheLanguage() {
        val text = "#abc\nfalse"
        val python = colorCode(text, false, "py")
        val json = colorCode(text, false, "json")
        assertTrue(python.spanStyles.any { it.start == 0 && it.end == 4 })
        assertFalse(json.spanStyles.any { it.start == 0 })
        assertTrue(json.spanStyles.any { it.start == 5 && it.end == 10 })
    }
}
