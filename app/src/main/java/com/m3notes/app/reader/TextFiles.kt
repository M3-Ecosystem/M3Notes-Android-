package com.m3notes.app.reader

import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

/** Nature d'un fichier texte. Public : l'éditeur s'en sert pour choisir sa vue. */
enum class TextKind { MARKDOWN, CODE, PLAIN }
object TextFiles {
    const val MAX_NOTE_BYTES = 256 * 1024
    const val MAX_READER_BYTES = 2 * 1024 * 1024
    const val PAGE_CHARS = 32 * 1024

    /** Split without dropping characters or splitting UTF-16 surrogate pairs. */
    fun pages(text: String, maxChars: Int = PAGE_CHARS): List<String> {
        require(maxChars >= 2)
        if (text.isEmpty()) return listOf("")
        val pages = mutableListOf<String>(); var start = 0
        while (start < text.length) {
            var end = minOf(start + maxChars, text.length)
            if (end < text.length) {
                val newline = text.lastIndexOf('\n', end - 1)
                if (newline >= start + maxChars / 2) end = newline + 1
                if (Character.isHighSurrogate(text[end - 1]) && Character.isLowSurrogate(text[end])) end--
            }
            pages += text.substring(start, end); start = end
        }
        return pages
    }
    private val code = setOf("kt", "kts", "java", "py", "js", "jsx", "ts", "tsx", "css", "html", "htm", "xml", "json", "yaml", "yml", "sh", "bash", "c", "h", "cpp", "rs", "go", "sql", "php", "rb", "swift", "toml")
    fun kind(name: String, mime: String?): TextKind {
        val ext = name.substringAfterLast('.', "").lowercase()
        return when {
            ext in setOf("md", "markdown", "mdown") || mime == "text/markdown" -> TextKind.MARKDOWN
            ext in code || mime in setOf("application/json", "application/xml", "text/xml", "text/html", "text/css", "text/javascript", "application/javascript") -> TextKind.CODE
            else -> TextKind.PLAIN
        }
    }
    fun language(name: String, mime: String?): String {
        val extension = name.substringAfterLast('.', "").lowercase()
        if (extension in code) return extension
        return when (mime?.lowercase()) {
            "application/json" -> "json"
            "application/xml", "text/xml" -> "xml"
            "text/html" -> "html"
            "text/css" -> "css"
            "text/javascript", "application/javascript" -> "js"
            else -> "code"
        }
    }
    fun decode(bytes: ByteArray): String {
        require(bytes.size <= MAX_READER_BYTES) { "Fichier texte trop volumineux (limite de lecture : 2 Mo)." }
        val (charset, offset) = when {
            bytes.size >= 3 && bytes[0] == 0xef.toByte() && bytes[1] == 0xbb.toByte() && bytes[2] == 0xbf.toByte() -> Charsets.UTF_8 to 3
            bytes.size >= 2 && bytes[0] == 0xff.toByte() && bytes[1] == 0xfe.toByte() -> Charsets.UTF_16LE to 2
            bytes.size >= 2 && bytes[0] == 0xfe.toByte() && bytes[1] == 0xff.toByte() -> Charsets.UTF_16BE to 2
            else -> Charsets.UTF_8 to 0
        }
        val text = try { charset.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes, offset, bytes.size - offset)).toString() }
        catch (e: Exception) { throw IllegalArgumentException("Encodage non reconnu : UTF-8 ou UTF-16 avec BOM requis.") }
        require(text.none { it == '\u0000' || (it.code < 32 && it !in "\n\r\t\u000c") }) { "Ce fichier ne semble pas être du texte lisible." }
        return text
    }
}
