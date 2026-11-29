package com.m3notes.app.data

import org.jsoup.nodes.Document

internal data class PreviewMetadata(val title: String, val description: String, val imageUrl: String)

internal fun readPreviewMetadata(html: Document): PreviewMetadata? {
    fun meta(selector: String): String = html.selectFirst(selector)?.attr("content")?.trim()?.take(400) ?: ""
    val title = meta("meta[property=og:title]").ifEmpty { meta("meta[name=twitter:title]") }.ifEmpty { html.title().trim().take(200) }
    if (title.isBlank()) return null
    val description = meta("meta[property=og:description]").ifEmpty { meta("meta[name=description]") }.take(220)
    val imageUrl = meta("meta[property=og:image]").ifEmpty { meta("meta[name=twitter:image]") }
    return PreviewMetadata(title.take(200), description, imageUrl)
}
