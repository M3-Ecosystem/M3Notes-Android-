package com.m3notes.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private fun inline(text: String, linkColor: Color): AnnotatedString = buildAnnotatedString {
    val pattern = Regex("(\\*\\*[^*]+\\*\\*|__[^_]+__|\\*[^*]+\\*|_[^_]+_|`[^`]+`|https?://[^\\s]+|\\[[^\\]]+\\]\\(https?://[^\\s)]+\\))")
    var last = 0
    pattern.findAll(text).forEach { match ->
        append(text.substring(last, match.range.first))
        val part = match.value
        val start = length
        when {
            part.startsWith("**") || part.startsWith("__") -> { append(part.substring(2, part.length - 2)); addStyle(SpanStyle(fontWeight = FontWeight.Bold, color = linkColor), start, length) }
            part.startsWith("*") || part.startsWith("_") -> { append(part.substring(1, part.length - 1)); addStyle(SpanStyle(fontStyle = FontStyle.Italic, color = linkColor), start, length) }
            part.startsWith("`") -> { append(part.substring(1, part.length - 1)); addStyle(SpanStyle(fontFamily = FontFamily.Monospace), start, length) }
            part.startsWith("[") -> {
                val link = Regex("^\\[([^\\]]+)]\\((https?://[^\\s)]+)\\)$").find(part)
                if (link != null) {
                    append(link.groupValues[1]); addStyle(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline), start, length)
                    addStringAnnotation("URL", link.groupValues[2], start, length)
                } else append(part)
            }
            else -> { append(part); addStyle(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline), start, length); addStringAnnotation("URL", part, start, length) }
        }
        last = match.range.last + 1
    }
    append(text.substring(last))
}

@Composable
fun MarkdownText(value: String, modifier: Modifier = Modifier, color: Color = LocalContentColor.current) {
    val uriHandler = LocalUriHandler.current
    val linkColor = color
    val lines = value.replace("\r\n", "\n").replace("\r", "\n").split("\n")
    var inCode = false
    val code = StringBuilder()
    Column(modifier) {
        lines.forEach { raw ->
            val line = raw.trim()
            if (line.startsWith("```")) {
                if (inCode) {
                    Text(code.toString(), fontFamily = FontFamily.Monospace, fontSize = 13.sp, color = color,
                        modifier = Modifier.fillMaxWidth().background(color.copy(alpha = .08f)).padding(8.dp))
                    code.clear()
                }
                inCode = !inCode
                return@forEach
            }
            if (inCode) { code.appendLine(raw); return@forEach }
            when {
                line.isEmpty() -> Text("", fontSize = 6.sp)
                Regex("^#{1,6}\\s+").containsMatchIn(line) -> {
                    val level = line.takeWhile { it == '#' }.length
                    Text(inline(line.drop(level).trim(), linkColor), fontSize = (24 - level * 2).sp, fontWeight = FontWeight.Bold, color = color)
                }
                Regex("^>\\s?").containsMatchIn(line) -> Text(inline(line.removePrefix(">").trim(), linkColor),
                    modifier = Modifier.padding(start = 12.dp), fontStyle = FontStyle.Italic, color = color)
                Regex("^[-*+]\\s+\\[[ xX]]\\s+").containsMatchIn(line) -> {
                    val checked = Regex("\\[[xX]]").containsMatchIn(line)
                    val text = line.replace(Regex("^[-*+]\\s+\\[[ xX]]\\s+"), "")
                    Text((if (checked) "☑ " else "☐ ") + inline(text, linkColor),
                        textDecoration = if (checked) TextDecoration.LineThrough else null, color = color)
                }
                Regex("^[-*+]\\s+").containsMatchIn(line) -> Text("• " + inline(line.replace(Regex("^[-*+]\\s+"), ""), linkColor), color = color)
                Regex("^\\d+[.)]\\s+").containsMatchIn(line) -> Text(inline(line, linkColor), color = color)
                Regex("^(-{3,}|\\*{3,}|_{3,})$").matches(line) -> Text("────────", color = color.copy(alpha = .35f))
                else -> ClickableText(inline(line, linkColor), style = MaterialTheme.typography.bodyLarge.copy(color = color)) { offset ->
                    val annotated = inline(line, linkColor)
                    annotated.getStringAnnotations("URL", offset, offset).firstOrNull()?.let { uriHandler.openUri(it.item) }
                }
            }
        }
    }
}
