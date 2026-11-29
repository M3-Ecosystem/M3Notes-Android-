package com.m3notes.app.ui.components

import org.junit.Assert.*
import org.junit.Test

class MarkdownImageTest {
    @Test fun standaloneImageRecognizedWithQueryAndEscapes() {
        val image = markdownImage("![Un \\] exemple](https://images.example/test\\_a.jpg?x=1&amp;y=2)")!!
        assertEquals("Un ] exemple", image.alt)
        assertEquals("https://images.example/test_a.jpg?x=1&y=2", image.url)
    }
    @Test fun balancedParenthesesInUrl() {
        assertEquals("https://example.com/a(b).jpg", markdownImage("![alt](https://example.com/a(b).jpg)")!!.url)
    }
    @Test fun imageInsideCodeIsNotParsed() {
        val result = parseMarkdown("```\n![alt](https://example.com/x.jpg)\n```")
        assertEquals(1, result.size)
        assertTrue(result[0] is MarkdownBlock.Code)
    }
    @Test fun externalImageIsSeparateBlock() {
        val result = parseMarkdown("avant\n![texte](https://example.com/x.jpg)\naprès")
        assertEquals(MarkdownBlock.Line("avant"), result[0])
        assertEquals(MarkdownBlock.Image("texte", "https://example.com/x.jpg"), result[1])
        assertEquals(MarkdownBlock.Line("après"), result[2])
    }
    @Test fun otherTextAndUnsafeOrMalformedUrlsRemainText() {
        assertNull(markdownImage("texte ![alt](https://example.com/x)"))
        assertNull(markdownImage("\\![alt](https://example.com/x)"))
        assertNull(markdownImage("![alt](http://example.com/x)"))
        assertNull(markdownImage("![alt](file:///data/x)"))
        assertNull(markdownImage("![alt](https://example.com/x"))
    }
}
