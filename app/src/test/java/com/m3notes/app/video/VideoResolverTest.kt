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
    @Test fun knownPlayersOpenInstantly() {
        // YouTube, Vimeo, Dailymotion : URL calculée hors ligne, aucune requête.
        assertEquals(LinkDecision.Instant("https://www.youtube-nocookie.com/embed/Czvc0HAOAAQ"), decideLink("https://youtu.be/Czvc0HAOAAQ?si=example"))
        assertTrue(decideLink("https://vimeo.com/12345") is LinkDecision.Instant)
        assertTrue(decideLink("https://dai.ly/x123") is LinkDecision.Instant)
    }

    @Test fun unknownSitesAreProbed() {
        // Un site inconnu n'est pas exclu : il est analysé, quel qu'il soit.
        assertEquals(LinkDecision.Probe, decideLink("https://www.majesticcinema.ci/film.html#/m-media/653"))
        assertEquals(LinkDecision.Probe, decideLink("https://exemple-inedit.example/page"))
    }

    @Test fun directFilesOpenTheBrowser() {
        assertEquals(LinkDecision.OpenPage, decideLink("https://example.com/film.mp4"))
        assertEquals(LinkDecision.OpenPage, decideLink("https://example.com/live.m3u8"))
        assertEquals(LinkDecision.OpenPage, decideLink("http://example.com/page"))
    }

    @Test fun frameableHostsCoverMoreThanThreeSites() {
        assertTrue(isFrameableHost("www.youtube.com"))
        assertTrue(isFrameableHost("player.vimeo.com"))
        assertTrue(isFrameableHost("player.twitch.tv"))
        assertTrue(isFrameableHost("www.facebook.com"))
        assertFalse(isFrameableHost("mystream.example"))
        // un sous-domaine d'un hôte listé reste accepté
        assertTrue(isFrameableHost("vod.brightcove.net"))
        // un domaine qui imite un hôte listé ne l'est pas
        assertFalse(isFrameableHost("youtube.com.attaquant.test"))
    }
    @Test fun noteLinksDoNotAlterTheNote() {
        assertEquals(listOf("https://youtu.be/dQw4w9WgXcQ", "https://vimeo.com/123"), noteVideoLinks("[video](https://youtu.be/dQw4w9WgXcQ)\nhttps://vimeo.com/123."))
    }
}
