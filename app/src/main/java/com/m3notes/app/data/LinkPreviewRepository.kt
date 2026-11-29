package com.m3notes.app.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Dns
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import java.io.ByteArrayOutputStream
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.Proxy
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

data class LinkPreview(val title: String, val description: String, val host: String, val image: Bitmap?)

/** No cookies, no credentials, no proxy, no private-network requests and no vault traffic. */
object LinkPreviewRepository {
    private val memory = object : LruCache<String, LinkPreview>(24) {}
    private val publicDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val addresses = Dns.SYSTEM.lookup(hostname)
            if (addresses.isEmpty() || addresses.any { !PublicAddress.isAllowed(it) }) throw UnknownHostException("Private address blocked")
            return addresses
        }
    }
    private val client = OkHttpClient.Builder().dns(publicDns).proxy(Proxy.NO_PROXY)
        .followRedirects(false).followSslRedirects(false).connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS).callTimeout(8, TimeUnit.SECONDS).build()

    private fun safeUrl(url: String): HttpUrl? = url.toHttpUrlOrNull()?.takeIf {
        it.scheme in listOf("http", "https") && it.username.isEmpty() && it.password.isEmpty() && it.port in listOf(80, 443)
    }
    private data class Download(val url: HttpUrl, val type: String, val bytes: ByteArray)
    private fun download(raw: String, limit: Int): Download? {
        var url = safeUrl(raw) ?: return null
        repeat(4) {
            val request = Request.Builder().url(url).header("User-Agent", "M3Notes-Android/0.3 link-preview").header("Accept", "text/html,image/*;q=0.8").build()
            client.newCall(request).execute().use { response ->
                if (response.code in 300..399) {
                    val next = response.header("Location")?.let { url.resolve(it) } ?: return null
                    if (url.isHttps && !next.isHttps) return null
                    url = safeUrl(next.toString()) ?: return null
                } else {
                    if (!response.isSuccessful) return null
                    val body = response.body ?: return null
                    if (body.contentLength() > limit) return null
                    val out = ByteArrayOutputStream(); val buffer = ByteArray(8192)
                    body.byteStream().use { input ->
                        while (true) {
                            val n = input.read(buffer); if (n < 0) break
                            if (out.size() + n > limit) return null
                            out.write(buffer, 0, n)
                        }
                    }
                    return Download(url, response.header("Content-Type") ?: "", out.toByteArray())
                }
            }
        }
        return null
    }
    suspend fun get(url: String): LinkPreview? = withContext(Dispatchers.IO) {
        synchronized(memory) { memory.get(url) }?.let { return@withContext it }
        runCatching {
            val page = download(url, 512 * 1024) ?: return@runCatching null
            if (!page.type.contains("text/html", true) && !page.type.contains("application/xhtml", true)) return@runCatching null
            val html = Jsoup.parse(page.bytes.inputStream(), null, page.url.toString())
            val metadata = readPreviewMetadata(html) ?: return@runCatching null
            val imageUrl = metadata.imageUrl
            val resolved = page.url.resolve(imageUrl)
            val image = if (imageUrl.isNotEmpty() && resolved != null && (!page.url.isHttps || resolved.isHttps)) runCatching {
                val img = download(resolved.toString(), 1024 * 1024)
                if (img == null || !img.type.startsWith("image/", true)) null else {
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(img.bytes, 0, img.bytes.size, opts)
                    if (opts.outWidth <= 0 || opts.outHeight <= 0 || opts.outWidth > 16000 || opts.outHeight > 16000) null else {
                        var sample = 1
                        while (opts.outWidth / sample > 400 || opts.outHeight / sample > 400) sample *= 2
                        BitmapFactory.decodeByteArray(img.bytes, 0, img.bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
                    }
                }
            }.getOrNull() else null
            LinkPreview(metadata.title, metadata.description, page.url.host, image).also { synchronized(memory) { memory.put(url, it) } }
        }.getOrNull()
    }
}

internal object PublicAddress {
    fun isAllowed(a: InetAddress): Boolean {
        if (a.isAnyLocalAddress || a.isLoopbackAddress || a.isLinkLocalAddress || a.isSiteLocalAddress || a.isMulticastAddress) return false
        val b = a.address.map { it.toInt() and 255 }
        if (a is Inet4Address) {
            if (b[0] == 0 || b[0] == 10 || b[0] == 127 || b[0] >= 224 || b[0] == 169 && b[1] == 254 ||
                b[0] == 172 && b[1] in 16..31 || b[0] == 192 && b[1] == 168 ||
                b[0] == 100 && b[1] in 64..127 || b[0] == 198 && b[1] in 18..19) return false
        }
        if (a is Inet6Address && (b[0] and 0xfe) == 0xfc) return false
        return true
    }
}
