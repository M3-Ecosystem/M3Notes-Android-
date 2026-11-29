package com.m3notes.app.ui.components

/** Pure block recognition. Original note text is never modified. */
internal sealed interface MarkdownBlock {
    data class Line(val text: String) : MarkdownBlock
    data class Image(val alt: String, val url: String) : MarkdownBlock
    data class Code(val language: String, val text: String) : MarkdownBlock
    data class Table(val rows: List<List<String>>, val alignments: List<CellAlignment>) : MarkdownBlock
    data class NumberedCards(val items: List<NumberedCard>) : MarkdownBlock
}
internal enum class CellAlignment { LEFT, CENTER, RIGHT }
internal data class NumberedCard(val number: String, val title: String, val bodyLines: List<String>)
private data class CardCandidate(val number: Int, val level: Int, val item: NumberedCard, val next: Int)
private val heading = Regex("^(#{1,6})\\s+(\\d{1,3})\\s*#*\\s*$")
private val fence = Regex("^ {0,3}(`{3,}|~{3,})(.*)$")
private val separator = Regex("^:?-{3,}:?$")

/** Standalone images only; escaped punctuation and balanced URL parentheses are supported. */
internal fun markdownImage(line: String): MarkdownBlock.Image? {
    val text = line.trim()
    if (!text.startsWith("![")) return null
    var i = 2
    val alt = StringBuilder()
    while (i < text.length && text[i] != ']') {
        if (text[i] == '\\' && i + 1 < text.length) i++
        alt.append(text[i++])
    }
    if (i + 1 >= text.length || text[i] != ']' || text[i + 1] != '(') return null
    i += 2
    val url = StringBuilder()
    var depth = 0
    var closed = false
    while (i < text.length) {
        val ch = text[i++]
        if (ch == '\\' && i < text.length && text[i] in "\\()_[]") { url.append(text[i++]); continue }
        if (ch == '(') depth++
        if (ch == ')') {
            if (depth == 0) { closed = true; break }
            depth--
        }
        if (ch.isWhitespace()) return null
        url.append(ch)
    }
    if (!closed || text.substring(i).isNotBlank()) return null
    val target = org.jsoup.parser.Parser.unescapeEntities(url.toString(), false)
    if (!target.startsWith("https://", ignoreCase = true)) return null
    return MarkdownBlock.Image(alt.toString(), target)
}

/** Split a GFM row without treating escaped pipes or pipes inside inline code as separators. */
internal fun tableCells(line: String): List<String> {
    val text = line.trim()
    val parts = mutableListOf<String>()
    val cell = StringBuilder()
    var index = 0
    var ticks = 0
    while (index < text.length) {
        val ch = text[index]
        if (ch == '\\' && index + 1 < text.length) {
            cell.append(ch).append(text[index + 1]); index += 2; continue
        }
        if (ch == '`') {
            var count = 1
            while (index + count < text.length && text[index + count] == '`') count++
            if (ticks == 0) ticks = count else if (ticks == count) ticks = 0
            repeat(count) { cell.append('`') }
            index += count; continue
        }
        if (ch == '|' && ticks == 0) { parts.add(cell.toString().trim()); cell.clear() }
        else cell.append(ch)
        index++
    }
    parts.add(cell.toString().trim())
    if (text.startsWith('|') && parts.isNotEmpty()) parts.removeAt(0)
    if (text.endsWith('|') && !text.endsWith("\\|") && parts.isNotEmpty()) parts.removeAt(parts.lastIndex)
    return parts
}

private fun cardAt(lines: List<String>, start: Int): CardCandidate? {
    val match = heading.matchEntire(lines[start].trim()) ?: return null
    val level = match.groupValues[1].length
    val number = match.groupValues[2]
    var at = start + 1
    while (at < lines.size && lines[at].isBlank()) at++
    if (at >= lines.size) return null
    val title = lines[at].trim()
    if (title.isEmpty() || title.startsWith("#") || title.startsWith("```") || title.startsWith("~~~") || title.startsWith("|")) return null
    at++
    // A separate paragraph is important: do not turn ordinary numbered headings into cards.
    if (at >= lines.size || lines[at].isNotBlank()) return null
    while (at < lines.size && lines[at].isBlank()) at++
    val body = mutableListOf<String>()
    while (at < lines.size && lines[at].isNotBlank()) {
        val line = lines[at].trim()
        if (line.startsWith("#") || line.startsWith("```") || line.startsWith("~~~") || line.startsWith("|")) return null
        body += lines[at]; at++
    }
    if (body.isEmpty()) return null
    return CardCandidate(number.toInt(), level, NumberedCard(number, title, body), at)
}

internal fun parseMarkdown(value: String, cardsEnabled: Boolean = true): List<MarkdownBlock> {
    val lines = value.replace("\r\n", "\n").replace("\r", "\n").split('\n')
    val result = mutableListOf<MarkdownBlock>()
    var i = 0
    while (i < lines.size) {
        val opening = fence.matchEntire(lines[i])
        if (opening != null) {
            val marker = opening.groupValues[1]
            val language = opening.groupValues[2].trim().split(Regex("\\s+")).firstOrNull().orEmpty().take(30)
            val content = mutableListOf<String>(); i++
            while (i < lines.size) {
                val close = lines[i].trim()
                if (close.length >= marker.length && close.all { it == marker[0] }) { i++; break }
                content += lines[i]; i++
            }
            result += MarkdownBlock.Code(language, content.joinToString("\n")); continue
        }
        val image = markdownImage(lines[i])
        if (image != null) { result += image; i++; continue }
        if (cardsEnabled && heading.matches(lines[i].trim())) {
            val first = cardAt(lines, i)
            if (first != null) {
                val candidates = mutableListOf(first)
                var cursor = first.next
                while (true) {
                    while (cursor < lines.size && lines[cursor].isBlank()) cursor++
                    if (cursor >= lines.size) break
                    val candidate = cardAt(lines, cursor) ?: break
                    if (candidate.level != first.level || candidate.number != candidates.last().number + 1) break
                    candidates += candidate; cursor = candidate.next
                }
                if (candidates.size >= 2) {
                    result += MarkdownBlock.NumberedCards(candidates.map { it.item })
                    i = candidates.last().next; continue
                }
            }
        }
        if (i + 1 < lines.size && lines[i].contains('|') && lines[i + 1].contains('-')) {
            val headers = tableCells(lines[i]); val divisions = tableCells(lines[i + 1])
            if (headers.isNotEmpty() && headers.size == divisions.size && divisions.all { separator.matches(it) }) {
                val aligns = divisions.map { when {
                    it.startsWith(':') && it.endsWith(':') -> CellAlignment.CENTER
                    it.endsWith(':') -> CellAlignment.RIGHT
                    else -> CellAlignment.LEFT
                } }
                val rows = mutableListOf(headers); i += 2
                while (i < lines.size && lines[i].isNotBlank() && lines[i].contains('|') && fence.matchEntire(lines[i]) == null) {
                    rows += tableCells(lines[i]); i++
                }
                val width = rows.maxOf { it.size }
                result += MarkdownBlock.Table(rows.map { row -> row + List(width - row.size) { "" } }, aligns + List(width - aligns.size) { CellAlignment.LEFT })
                continue
            }
        }
        result += MarkdownBlock.Line(lines[i]); i++
    }
    return result
}
