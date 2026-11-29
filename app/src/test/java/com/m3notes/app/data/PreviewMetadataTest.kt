package com.m3notes.app.data

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class PreviewMetadataTest {
    @Test fun extractsOpenGraphWithFallbacks() {
        val page = Jsoup.parse("""<html><head><title>Titre de secours</title><meta property="og:title" content="Titre OG"><meta property="og:description" content="Description"><meta property="og:image" content="/image.png"></head></html>""")
        assertEquals(PreviewMetadata("Titre OG", "Description", "/image.png"), readPreviewMetadata(page))
        assertEquals("Titre de secours", readPreviewMetadata(Jsoup.parse("<title>Titre de secours</title>"))?.title)
        assertNull(readPreviewMetadata(Jsoup.parse("<html><body>Sans titre</body></html>")))
    }
}
