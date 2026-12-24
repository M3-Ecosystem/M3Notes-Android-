package com.m3notes.app.video

import com.m3notes.app.data.PublicAddress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Dns
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.io.ByteArrayOutputStream
import java.net.Proxy
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/**
 * Seul un lien https, sans identifiants, sur le port 443 est accepté.
 * Un fichier vidéo direct n'est jamais traité comme un lecteur intégrable.
 */
internal fun safeVideoUrl(raw: String): HttpUrl? = raw.toHttpUrlOrNull()?.takeIf {
    it.isHttps && it.port == 443 && it.username.isEmpty() && it.password.isEmpty() &&
        it.host != "localhost" && !it.host.endsWith(".local") && !it.host.endsWith(".localhost") &&
        !it.encodedPath.lowercase().matches(Regex(".*\\.(mp4|m4v|webm|mov|m3u8|mpd)(?:$)"))
}

/** Lecteur direct d'un fichier vidéo : il s'ouvre dans le navigateur, pas dans l'intégration. */
internal fun isDirectVideoFile(raw: String): Boolean {
    val url = raw.toHttpUrlOrNull() ?: return false
    return url.encodedPath.lowercase().matches(Regex(".*\\.(mp4|m4v|webm|mov|m3u8|mpd)(?:$)"))
}

/**
 * Lecteurs dont l'URL d'intégration est prévisible : aucun accès réseau n'est
 * nécessaire pour les reconnaître. Ce n'est qu'un raccourci, pas la liste des
 * sites pris en charge — voir [VideoResolver.resolve] pour la détection générique.
 */
internal fun knownVideoEmbed(raw: String): String? {
    val url = safeVideoUrl(raw) ?: return null
    val host = url.host.removePrefix("www.").removePrefix("m.")
    val parts = url.pathSegments.filter { it.isNotEmpty() }
    val id = when (host) {
        "youtu.be" -> parts.firstOrNull()
        "youtube.com", "youtube-nocookie.com" -> when (parts.firstOrNull()) {
            "watch" -> url.queryParameter("v")
            "embed", "shorts", "live" -> parts.getOrNull(1)
            else -> null
        }
        else -> null
    }
    if (id != null && id.matches(Regex("[A-Za-z0-9_-]{11}"))) return "https://www.youtube-nocookie.com/embed/$id"
    if (host == "vimeo.com" || host == "player.vimeo.com") {
        val number = if (parts.firstOrNull() == "video") parts.getOrNull(1) else parts.firstOrNull()
        if (number != null && number.matches(Regex("[0-9]{1,20}"))) return "https://player.vimeo.com/video/$number"
    }
    if (host == "dailymotion.com" || host == "dai.ly") {
        val video = if (host == "dai.ly") parts.firstOrNull() else if (parts.firstOrNull() in setOf("video", "embed")) parts.lastOrNull() else null
        if (video != null && video.matches(Regex("[A-Za-z0-9]{1,20}"))) return "https://www.dailymotion.com/embed/video/$video"
    }
    return null
}

/**
 * Hôtes d'intégration acceptés sans analyse de la page. Volontairement limité
 * aux lecteurs qui savent s'afficher dans une iframe et dont l'URL se déduit du
 * lien d'origine — les autres passent par la détection générique.
 */
private val FRAMEABLE_HOSTS = setOf(
    "youtube.com", "youtube-nocookie.com", "vimeo.com", "dailymotion.com", "dai.ly",
    "twitch.tv", "player.twitch.tv", "clips.twitch.tv",
    "facebook.com", "fb.watch",
    "ok.ru", "vk.com", "rutube.ru",
    "bilibili.com", "streamable.com", "rumble.com", "odysee.com",
    "arte.tv", "francetv.fr", "ina.fr",
    "loom.com", "wistia.com", "wistia.net", "vidyard.com", "mux.com",
    "jwplayer.com", "brightcove.net", "dacast.com",
    "player.vimeo.com", "cdn.jwplayer.com", "iframe.dacast.com",
    "videopress.com", "wordpress.com", "spotify.com", "soundcloud.com", "deezer.com",
)

/** Un hôte est « intégrable » s'il figure sur la liste ou s'il est un sous-domaine d'un hôte listé. */
internal fun isFrameableHost(host: String): Boolean {
    val h = host.lowercase().removePrefix("www.")
    return FRAMEABLE_HOSTS.any { allowed -> h == allowed || h.endsWith(".$allowed") }
}

internal object VideoResolver {
    private val dns = object : Dns {
        override fun lookup(hostname: String): List<java.net.InetAddress> = Dns.SYSTEM.lookup(hostname).also {
            if (it.isEmpty() || it.any { address -> !PublicAddress.isAllowed(address) }) throw UnknownHostException("Adresse privée interdite")
        }
    }

    /** Délais courts : mieux vaut ouvrir le navigateur que faire attendre. */
    private val client = OkHttpClient.Builder().dns(dns).proxy(Proxy.NO_PROXY).followRedirects(false).followSslRedirects(false)
        .connectTimeout(2500, TimeUnit.MILLISECONDS).readTimeout(2500, TimeUnit.MILLISECONDS).callTimeout(3000, TimeUnit.MILLISECONDS).build()

    private data class Page(val url: HttpUrl, val type: String, val body: String)

    private fun get(raw: String, limit: Int): Page? {
        var url = safeVideoUrl(raw) ?: return null
        repeat(4) {
            runCatching {
                client.newCall(
                    Request.Builder().url(url).header("User-Agent", "M3Notes-Android/0.5 video-discovery")
                        .header("Accept", "text/html,application/json;q=0.9").build()
                ).execute().use { response ->
                    if (response.code in 300..399) {
                        url = response.header("Location")?.let(url::resolve)?.toString()?.let(::safeVideoUrl) ?: return null
                    } else {
                        if (!response.isSuccessful) return null
                        val body = response.body ?: return null
                        if (body.contentLength() > limit) return null
                        val result = ByteArrayOutputStream()
                        body.byteStream().use { input ->
                            val buffer = ByteArray(8192)
                            while (true) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                if (result.size() + count > limit) return null
                                result.write(buffer, 0, count)
                            }
                        }
                        return Page(url, response.header("Content-Type").orEmpty(), result.toString("UTF-8"))
                    }
                }
            }.onFailure { return null }
        }
        return null
    }

    /**
     * Détecte si une page contient une vidéo intégrable, quel que soit le site.
     *
     * Ordre de confiance décroissant :
     * 1. balises OpenGraph vidéo (`og:video:secure_url`, `og:video:url`, `og:video`,
     *    `og:video:type`, `og:video:iframe`) ;
     * 2. microdonnées Schema.org media potential (`VideoObject`) ;
     * 3. lecteurs courants présents dans la page (YouTube/Vimeo embarqués, jwplayer,
     *    videojs, Brightcove, Kaltura, JW, Flowplayer, Plyr, Vidstack…) lus dans
     *    le HTML : le lien du lecteur est reconstruit, jamais le script exécuté ;
     * 4. iframe `/embed`, `/player`, `/video` dont l'hôte est réputé intégrable ;
     * 5. oEmbed déclaré par la page (ancien comportement, conservé) ;
     * 6. `.m3u8` / HLS direct trouvé dans la page.
     */
    private fun detect(page: Page): String? {
        val doc = Jsoup.parse(page.body, page.url.toString())
        val base = page.url

        fun candidate(raw: String?): String? =
            raw?.let { base.resolve(it) }?.toString()?.let(::safeVideoUrl)?.takeIf { isFrameableHost(it.host) }?.toString()

        // 1. OpenGraph vidéo
        val ogType = doc.selectFirst("meta[property=og:video:type]")?.attr("content").orEmpty()
        if (ogType.startsWith("text/html", true) || ogType.isBlank()) {
            candidate(
                doc.selectFirst("meta[property=og:video:secure_url]")?.attr("content")
                    ?: doc.selectFirst("meta[property=og:video:url]")?.attr("content")
                    ?: doc.selectFirst("meta[property=og:video]")?.attr("content")
                    ?: doc.selectFirst("meta[property=og:video:iframe]")?.attr("content")
            )?.let { return it }
        }

        // 2. Schema.org VideoObject / MediaObject
        doc.select("[itemtype*=VideoObject], [itemtype*=MediaObject]").forEach { node ->
            val url = node.attr("contentUrl").ifBlank { node.selectFirst("[itemprop=embedUrl]")?.attr("content").orEmpty() }
                .ifBlank { node.selectFirst("[itemprop=contentUrl]")?.attr("content").orEmpty() }
            candidate(url.ifBlank { null })?.let { return it }
        }

        // 3. Lecteurs courants dans le HTML (aucune exécution de script)
        PLAYER_PATTERNS.forEach { (pattern, extract) ->
            Regex(pattern, RegexOption.IGNORE_CASE).find(page.body)?.let { match ->
                extract(match)?.let(::candidate)?.let { return it }
            }
        }

        // 4. iframe d'intégration
        doc.select("iframe[src], iframe[data-src]").forEach { frame ->
            val src = frame.attr("src").ifBlank { frame.attr("data-src") }
            val resolved = base.resolve(src)?.toString()?.let(::safeVideoUrl) ?: return@forEach
            val looksLikePlayer = PLAYER_PATH_HINTS.any { resolved.encodedPath.contains(it, true) }
            if (looksLikePlayer || isFrameableHost(resolved.host)) return resolved.toString()
        }

        // 5. oEmbed déclaré par la page
        val link = doc.select("link[rel=alternate][type]").firstOrNull { it.attr("type").startsWith("application/json+oembed", true) }
        val endpoint = link?.absUrl("href").orEmpty().let(::safeVideoUrl)
        if (endpoint != null) {
            val reply = get(endpoint.toString(), 128 * 1024)
            if (reply != null) {
                val json = JSONObject(reply.body)
                if (json.optString("type") == "video") {
                    val iframe = Jsoup.parseBodyFragment(json.optString("html"), reply.url.toString()).selectFirst("iframe[src]")
                    iframe?.absUrl("src").orEmpty().let(::safeVideoUrl)?.let { return it.toString() }
                }
            }
        }

        // 6. flux HLS/DASH direct dans la page
        Regex("https://[^\"'\\s<>\\\\]+\\.m3u8[^\"'\\s<>\\\\]*", RegexOption.IGNORE_CASE)
            .find(page.body)?.let { match ->
                safeVideoUrl(match.value)?.let { if (isFrameableHost(it.host)) return it.toString() }
            }

        return null
    }

    /** Indices de lecture vidéo attendus dans le chemin d'une iframe. */
    private val PLAYER_PATH_HINTS = listOf("/embed", "/player", "/video", "/watch", "/v/", "/e/")

    /**
     * Motifs de lecteurs répandus. Chaque entrée renvoie l'URL d'intégration
     * construite à partir de l'identifiant lu dans le HTML.
     */
    private val PLAYER_PATTERNS: List<Pair<String, (MatchResult) -> String?>> = listOf(
        "<iframe[^>]+(?:src|data-src)\\s*=\\s*[\"'](https?://[^\"']*(?:youtube|youtu\\.be)[^\"']*)[\"']" to { m -> m.groupValues[1] },
        "<iframe[^>]+(?:src|data-src)\\s*=\\s*[\"'](https?://[^\"']*vimeo[^\"']*)[\"']" to { m -> m.groupValues[1] },
        "\"?(?:file|source|src)\"?\\s*[:=]\\s*[\"'](https?://[^\"']+\\.m3u8[^\"']*)[\"']" to { m -> m.groupValues[1] },
        "https?://(?:[a-z0-9-]+\\.)*jwplatform\\.com/[^\"'\\s]+" to { m -> m.value },
        "https?://(?:[a-z0-9-]+\\.)*brightcove\\.net/[^\"'\\s]+" to { m -> m.value },
        "https?://(?:[a-z0-9-]+\\.)*kaltura\\.com/[^\"'\\s]+" to { m -> m.value },
        "player\\.vimeo\\.com/video/\\d+" to { m -> m.value },
        "youtube(?:-nocookie)?\\.com/embed/[A-Za-z0-9_-]{11}" to { m -> "https://www.${m.value.removePrefix("https://").removePrefix("www.")}" },
    )

    /**
     * Résout un lecteur pour [raw], avec un budget de temps court.
     * Toute erreur (réseau, DNS, page trop lourde, non-HTML) renvoie `null`,
     * et l'appelant ouvre alors le lien dans le navigateur.
     */
    suspend fun resolve(raw: String): String? = withContext(Dispatchers.IO) {
        knownVideoEmbed(raw)?.let { return@withContext it }
        runCatching {
            val page = get(raw, 512 * 1024) ?: return@runCatching null
            if (!page.type.contains("text/html", true) && !page.type.contains("application/xhtml", true)) return@runCatching null
            detect(page)
        }.getOrNull()
    }
}
