package com.m3notes.app.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.net.Proxy
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/** Unauthenticated, bounded downloads. No persistent cache, including for vault images. */
object MarkdownImageRepository {
    private const val MAX_BYTES = 8 * 1024 * 1024
    private val slots = Semaphore(2)
    private val dns = object : Dns {
        override fun lookup(hostname: String): List<java.net.InetAddress> =
            Dns.SYSTEM.lookup(hostname).also { addresses ->
                if (addresses.isEmpty() || addresses.any { !PublicAddress.isAllowed(it) }) throw UnknownHostException("Adresse non autorisée")
            }
    }
    private val client = OkHttpClient.Builder().dns(dns).proxy(Proxy.NO_PROXY)
        .followRedirects(false).followSslRedirects(false).connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS).callTimeout(25, TimeUnit.SECONDS).build()

    private fun safeUrl(raw: String) = raw.toHttpUrlOrNull()?.takeIf {
        it.scheme == "https" && it.port == 443 && it.username.isEmpty() && it.password.isEmpty()
    }

    suspend fun load(raw: String): Bitmap? = slots.withPermit { withContext(Dispatchers.IO) {
        try {
            var url = safeUrl(raw) ?: return@withContext null
            repeat(5) {
                val request = Request.Builder().url(url).header("User-Agent", "M3Notes-Android/0.3 image")
                    .header("Accept", "image/*").build()
                client.newCall(request).execute().use { response ->
                    if (response.code in 300..399) {
                        url = response.header("Location")?.let { url.resolve(it) }?.toString()?.let(::safeUrl) ?: return@withContext null
                    } else {
                        if (!response.isSuccessful || !response.header("Content-Type").orEmpty().startsWith("image/", ignoreCase = true)) return@withContext null
                        val body = response.body ?: return@withContext null
                        if (body.contentLength() > MAX_BYTES) return@withContext null
                        val out = ByteArrayOutputStream(); val buffer = ByteArray(8192)
                        body.byteStream().use { input ->
                            while (true) {
                                val n = input.read(buffer); if (n < 0) break
                                if (out.size() + n > MAX_BYTES) return@withContext null
                                out.write(buffer, 0, n)
                            }
                        }
                        val bytes = out.toByteArray()
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                        if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || bounds.outWidth > 16000 || bounds.outHeight > 16000) return@withContext null
                        var sample = 1
                        while (bounds.outWidth / sample > 1024 || bounds.outHeight / sample > 1024) sample *= 2
                        return@withContext BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
                    }
                }
            }
            null
        } catch (e: java.io.IOException) { null } catch (e: IllegalArgumentException) { null }
    } }
}
