package com.m3notes.app.reader

import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

internal enum class TextKind { MARKDOWN, CODE, PLAIN }
internal object TextFiles {
    const val MAX_BYTES = 256 * 1024
    private val code = setOf("kt", "kts", "java", "py", "js", "jsx", "ts", "tsx", "css", "html", "htm", "xml", "json", "yaml", "yml", "sh", "bash", "c", "h", "cpp", "rs", "go", "sql", "php", "rb", "swift", "toml")
    fun kind(name: String, mime: String?): TextKind {
        val ext = name.substringAfterLast('.', "").lowercase()
        return when {
            ext in setOf("md", "markdown", "mdown") || mime == "text/markdown" -> TextKind.MARKDOWN
            ext in code || mime in setOf("application/json", "application/xml", "text/html", "text/css", "text/javascript") -> TextKind.CODE
            else -> TextKind.PLAIN
        }
    }
    fun decode(bytes: ByteArray): String {
        require(bytes.size <= MAX_BYTES) { "Fichier texte trop volumineux (limite : 256 Ko)." }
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
