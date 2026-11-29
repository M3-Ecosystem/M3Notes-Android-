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
import java.io.ByteArrayOutputStream
import java.net.Proxy
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/** Only https, no credentials, standard port. Never treat a direct video file as an embed. */
internal fun safeVideoUrl(raw: String): HttpUrl? = raw.toHttpUrlOrNull()?.takeIf {
    it.isHttps && it.port == 443 && it.username.isEmpty() && it.password.isEmpty() &&
        it.host != "localhost" && !it.host.endsWith(".local") && !it.host.endsWith(".localhost") &&
        !it.encodedPath.lowercase().matches(Regex(".*\\.(mp4|m4v|webm|mov|m3u8|mpd)(?:$)"))
}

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

internal enum class NoteLinkAction { PLAYER, CHOOSE, EXTERNAL }
/** Known video links can open directly; a vault or unknown link always requires a choice. */
internal fun noteLinkAction(raw: String, vault: Boolean): NoteLinkAction = when {
    knownVideoEmbed(raw) != null && !vault -> NoteLinkAction.PLAYER
    safeVideoUrl(raw) != null -> NoteLinkAction.CHOOSE
    else -> NoteLinkAction.EXTERNAL
}

internal object VideoResolver {
    private val dns = object : Dns {
        override fun lookup(hostname: String): List<java.net.InetAddress> = Dns.SYSTEM.lookup(hostname).also {
            if (it.isEmpty() || it.any { address -> !PublicAddress.isAllowed(address) }) throw UnknownHostException("Adresse privée interdite")
        }
    }
    private val client = OkHttpClient.Builder().dns(dns).proxy(Proxy.NO_PROXY).followRedirects(false).followSslRedirects(false)
        .connectTimeout(6, TimeUnit.SECONDS).readTimeout(8, TimeUnit.SECONDS).callTimeout(12, TimeUnit.SECONDS).build()
    private data class Page(val url: HttpUrl, val type: String, val body: String)
    private fun get(raw: String, limit: Int): Page? {
        var url = safeVideoUrl(raw) ?: return null
        repeat(4) {
            client.newCall(Request.Builder().url(url).header("User-Agent", "M3Notes-Android/0.5 video-discovery")
                .header("Accept", "text/html,application/json;q=0.9").build()).execute().use { response ->
                if (response.code in 300..399) {
                    url = response.header("Location")?.let(url::resolve)?.toString()?.let(::safeVideoUrl) ?: return null
                } else {
                    if (!response.isSuccessful) return null
                    val body = response.body ?: return null
                    if (body.contentLength() > limit) return null
                    val result = ByteArrayOutputStream()
                    body.byteStream().use { input ->
                        val buffer = ByteArray(8192)
                        while (true) { val count = input.read(buffer); if (count < 0) break; if (result.size() + count > limit) return null; result.write(buffer, 0, count) }
                    }
                    return Page(url, response.header("Content-Type").orEmpty(), result.toString("UTF-8"))
                }
            }
        }
        return null
    }
    /** Discover an official iframe only; never execute oEmbed HTML or load the original page in WebView. */
    suspend fun resolve(raw: String): String? = withContext(Dispatchers.IO) {
        knownVideoEmbed(raw)?.let { return@withContext it }
        runCatching {
            val page = get(raw, 512 * 1024) ?: return@runCatching null
            if (!page.type.contains("text/html", true) && !page.type.contains("application/xhtml", true)) return@runCatching null
            val doc = Jsoup.parse(page.body, page.url.toString())
            val link = doc.select("link[rel=alternate][type]").firstOrNull { it.attr("type").startsWith("application/json+oembed", true) }
            val endpoint = link?.absUrl("href").orEmpty().let(::safeVideoUrl)
            if (endpoint != null) {
                val reply = get(endpoint.toString(), 128 * 1024)
                if (reply != null) {
                    val json = JSONObject(reply.body)
                    if (json.optString("type") == "video") {
                        val html = json.optString("html")
                        val iframe = Jsoup.parseBodyFragment(html, reply.url.toString()).selectFirst("iframe[src]")
                        val candidate = iframe?.absUrl("src").orEmpty().let(::safeVideoUrl)
                        if (candidate != null) return@runCatching candidate.toString()
                    }
                }
            }
            val type = doc.selectFirst("meta[property=og:video:type]")?.attr("content").orEmpty()
            if (!type.startsWith("text/html", true)) return@runCatching null
            val src = doc.selectFirst("meta[property=og:video:secure_url]")?.attr("content")
                ?: doc.selectFirst("meta[property=og:video:url]")?.attr("content")
                ?: doc.selectFirst("meta[property=og:video]")?.attr("content")
            src?.let { page.url.resolve(it) }?.toString()?.let(::safeVideoUrl)?.toString()
        }.getOrNull()
    }
}
