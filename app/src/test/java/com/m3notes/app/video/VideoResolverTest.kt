package com.m3notes.app.video

import org.junit.Assert.*
import org.junit.Test

class VideoResolverTest {
    @Test fun youtubeVariantsUseTheOfficialEmbed() {
        val target = "https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ"
        assertEquals(target, knownVideoEmbed("https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=5"))
        assertEquals(target, knownVideoEmbed("https://youtu.be/dQw4w9WgXcQ"))
        assertEquals(target, knownVideoEmbed("https://m.youtube.com/shorts/dQw4w9WgXcQ"))
    }
    @Test fun handlesTheUsersShortYoutubeLink() {
        assertEquals("https://www.youtube-nocookie.com/embed/Czvc0HAOAAQ", knownVideoEmbed("https://youtu.be/Czvc0HAOAAQ?si=YWtrYBgtwqKYBiJo"))
    }
    @Test fun vimeoAndDailymotionAreRecognized() {
        assertEquals("https://player.vimeo.com/video/12345", knownVideoEmbed("https://vimeo.com/12345"))
        assertEquals("https://www.dailymotion.com/embed/video/x123", knownVideoEmbed("https://dai.ly/x123"))
    }
    @Test fun rejectsImpersonationAndDirectFiles() {
        assertNull(knownVideoEmbed("https://youtube.com.attacker.test/watch?v=dQw4w9WgXcQ"))
        assertNull(knownVideoEmbed("https://www.youtube.com/watch?v=../../bad"))
        assertNull(safeVideoUrl("http://youtube.com/watch?v=dQw4w9WgXcQ"))
        assertNull(safeVideoUrl("https://user:pass@example.com/video"))
        assertNull(safeVideoUrl("https://example.com:8443/video"))
        assertNull(safeVideoUrl("https://example.com/film.mp4?token=secret"))
        assertNull(safeVideoUrl("https://localhost/a"))
    }
    @Test fun routesVideoLinksAndProtectsVault() {
        val video = "https://youtu.be/Czvc0HAOAAQ?si=example"
        assertEquals(NoteLinkAction.PLAYER, noteLinkAction(video, false))
        assertEquals(NoteLinkAction.CHOOSE, noteLinkAction(video, true))
        assertEquals(NoteLinkAction.CHOOSE, noteLinkAction("https://example.com/story", false))
        assertEquals(NoteLinkAction.EXTERNAL, noteLinkAction("https://example.com/film.mp4", false))
    }
    @Test fun noteLinksDoNotAlterTheNote() {
        assertEquals(listOf("https://youtu.be/dQw4w9WgXcQ", "https://vimeo.com/123"), noteVideoLinks("[video](https://youtu.be/dQw4w9WgXcQ)\nhttps://vimeo.com/123."))
    }
}
