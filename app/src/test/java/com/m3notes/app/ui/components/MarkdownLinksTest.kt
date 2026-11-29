package com.m3notes.app.ui.components

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class MarkdownLinksTest {
    @Test fun recognizesBareAndMarkdownLinksWithoutCodeOrPunctuation() {
        val text = inline("Site https://example.org/path, et [Documentation](https://example.com/a) puis `https://secret.invalid`", Color.Black)
        val links = text.getStringAnnotations("URL", 0, text.length).map { it.item }
        assertEquals(listOf("https://example.org/path", "https://example.com/a"), links)
    }
}
