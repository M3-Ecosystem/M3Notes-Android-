package com.m3notes.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m3notes.app.data.LinkPreview
import com.m3notes.app.data.LinkPreviewRepository
import com.m3notes.app.data.MarkdownImageRepository

private val inlinePattern = Regex("""(\\[\\`*_{}\[\]()#+\-.!|>~]|\*\*[^*]+\*\*|__[^_]+__|\*[^*]+\*|_[^_]+_|`[^`]+`|\[[^\]]+\]\(https?://[^\s)]+\)|https?://[^\s<>]+)""")
private val markdownLink = Regex("""^\[([^\]]+)]\((https?://[^\s)]+)\)$""")
private val escapedPunctuation = Regex("""\\([\\`*_{}\[\]()#+\-.!|>~])""")
private fun unescape(text: String): String = escapedPunctuation.replace(text) { it.groupValues[1] }

internal fun inline(text: String, color: Color): AnnotatedString = buildAnnotatedString {
    var last = 0
    inlinePattern.findAll(text).forEach { match ->
        append(unescape(text.substring(last, match.range.first)))
        val part = match.value; val start = length
        when {
            part.startsWith("\\") -> append(part.drop(1))
            part.startsWith("**") || part.startsWith("__") -> { append(unescape(part.substring(2, part.length - 2))); addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, length) }
            part.startsWith("*") || part.startsWith("_") -> { append(unescape(part.substring(1, part.length - 1))); addStyle(SpanStyle(fontStyle = FontStyle.Italic), start, length) }
            part.startsWith("`") -> { append(part.substring(1, part.length - 1)); addStyle(SpanStyle(fontFamily = FontFamily.Monospace), start, length) }
            part.startsWith("[") -> {
                val link = markdownLink.matchEntire(part)
                if (link == null) append(part) else {
                    append(unescape(link.groupValues[1])); addStyle(SpanStyle(color = color, textDecoration = TextDecoration.Underline), start, length)
                    addStringAnnotation("URL", link.groupValues[2], start, length)
                }
            }
            else -> {
                val url = part.trimEnd('.', ',', ';', ':', '!', '?', ')', ']', '}')
                append(url); addStyle(SpanStyle(color = color, textDecoration = TextDecoration.Underline), start, length)
                addStringAnnotation("URL", url, start, length); append(part.drop(url.length))
            }
        }
        last = match.range.last + 1
    }
    append(unescape(text.substring(last)))
}

@Composable
private fun PreviewCard(url: String, ink: Color, onLink: ((String) -> Unit)? = null) {
    val uri = LocalUriHandler.current
    val preview by produceState<LinkPreview?>(initialValue = null, url) { value = LinkPreviewRepository.get(url) }
    preview?.let { p ->
        Surface(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp).clickable { if (onLink != null) onLink(url) else runCatching { uri.openUri(url) } }, shape = RoundedCornerShape(12.dp), color = ink.copy(alpha = .07f)) {
            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(p.host, color = ink.copy(alpha = .65f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(p.title, color = ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (p.description.isNotBlank()) Text(p.description, color = ink.copy(alpha = .72f), fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                p.image?.let { image ->
                    Spacer(Modifier.width(10.dp))
                    Image(image.asImageBitmap(), contentDescription = null, modifier = Modifier.size(64.dp).clip(RoundedCornerShape(8.dp)))
                }
            }
        }
    }
}

@Composable
private fun ReadingLine(raw: String, color: Color, scale: Float, previewsEnabled: Boolean, shown: MutableSet<String>, onLink: ((String) -> Unit)?) {
    val uri = LocalUriHandler.current
    val line = raw.trim()
    if (line.isEmpty()) { Spacer(Modifier.height(6.dp)); return }
    val header = Regex("^#{1,6}\\s+").find(line)?.value?.trim()?.length ?: 0
    val checkbox = Regex("^[-*+]\\s+\\[[ xX]]\\s+").containsMatchIn(line)
    val checked = checkbox && Regex("\\[[xX]]").containsMatchIn(line)
    val rendered = when {
        header > 0 -> line.drop(header).trim()
        line.startsWith(">") -> line.removePrefix(">").trim()
        checkbox -> (if (checked) "☑ " else "☐ ") + line.replace(Regex("^[-*+]\\s+\\[[ xX]]\\s+"), "")
        Regex("^[-*+]\\s+").containsMatchIn(line) -> "• " + line.replace(Regex("^[-*+]\\s+"), "")
        Regex("^(-{3,}|\\*{3,}|_{3,})$").matches(line) -> "────────"
        else -> line
    }
    val annotated = inline(rendered, color)
    val style = MaterialTheme.typography.bodyLarge.copy(
        color = color,
        fontSize = (if (header > 0) (24 - header * 2).toFloat() else MaterialTheme.typography.bodyLarge.fontSize.value).times(scale).sp,
        fontWeight = if (header > 0) FontWeight.Bold else FontWeight.Normal,
        fontStyle = if (line.startsWith(">")) FontStyle.Italic else FontStyle.Normal,
        textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None
    )
    ClickableText(annotated, modifier = if (line.startsWith(">")) Modifier.padding(start = 12.dp) else Modifier, style = style) { offset ->
        annotated.getStringAnnotations("URL", offset, offset).firstOrNull()?.let { if (onLink != null) onLink(it.item) else runCatching { uri.openUri(it.item) } }
    }
    if (previewsEnabled) annotated.getStringAnnotations("URL", 0, annotated.length).forEach { annotation ->
        if (shown.size < 5 && shown.add(annotation.item)) PreviewCard(annotation.item, color, onLink)
    }
}

@Composable
private fun ReadingImage(block: MarkdownBlock.Image, color: Color, sensitive: Boolean) {
    var requested by remember(block.url, sensitive) { mutableStateOf(!sensitive) }
    var attempt by remember(block.url, sensitive) { mutableStateOf(0) }
    var finished by remember(block.url, sensitive, attempt) { mutableStateOf(false) }
    val bitmap by produceState<android.graphics.Bitmap?>(null, block.url, requested, attempt) {
        value = null
        if (requested) {
            value = MarkdownImageRepository.load(block.url)
            finished = true
        }
    }
    Surface(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), shape = RoundedCornerShape(12.dp), color = color.copy(alpha = .05f)) {
        Column(Modifier.fillMaxWidth().padding(8.dp)) {
            when {
                !requested -> {
                    Text(block.alt.ifBlank { "Image distante" }, color = color)
                    Text("Le chargement contacte le site de l’image.", color = color.copy(alpha = .7f), fontSize = 12.sp)
                    androidx.compose.material3.TextButton(onClick = { requested = true }) { Text("Charger l’image") }
                }
                bitmap != null -> Image(bitmap!!.asImageBitmap(), contentDescription = block.alt.ifBlank { "Image" },
                    modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp).clip(RoundedCornerShape(8.dp)),
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit)
                !finished -> Text("Chargement de l’image…", color = color.copy(alpha = .7f))
                else -> {
                    Text(block.alt.ifBlank { "Image indisponible" }, color = color)
                    Text("Image indisponible ou lien expiré.", color = color.copy(alpha = .7f), fontSize = 12.sp)
                    androidx.compose.material3.TextButton(onClick = { attempt++ }) { Text("Réessayer") }
                }
            }
        }
    }
}

@Composable
private fun CodeBlock(block: MarkdownBlock.Code, color: Color, scale: Float, sensitive: Boolean) {
    val context = androidx.compose.ui.platform.LocalContext.current
    Surface(Modifier.fillMaxWidth().padding(vertical = 6.dp), shape = RoundedCornerShape(12.dp), color = color.copy(alpha = .07f)) {
        Column {
            Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(block.language.ifBlank { "Code" }, color = color.copy(alpha = .7f), fontSize = 12.sp, modifier = Modifier.weight(1f))
                androidx.compose.material3.IconButton(onClick = {
                    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    val clip = android.content.ClipData.newPlainText("Code M3Notes", block.text)
                    if (sensitive && android.os.Build.VERSION.SDK_INT >= 33) {
                        clip.description.extras = android.os.PersistableBundle().apply { putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE, true) }
                    }
                    clipboard.setPrimaryClip(clip)
                    android.widget.Toast.makeText(context, "Code copié", android.widget.Toast.LENGTH_SHORT).show()
                }) { androidx.compose.material3.Icon(AppIcons.ContentCopy, "Copier le code", tint = color, modifier = Modifier.size(20.dp)) }
            }
            Text(block.text, fontFamily = FontFamily.Monospace, fontSize = (13 * scale).sp, color = color,
                softWrap = false, modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 12.dp, end = 12.dp, bottom = 12.dp))
        }
    }
}

@Composable
private fun ReadingTable(block: MarkdownBlock.Table, color: Color, scale: Float, previewsEnabled: Boolean, shown: MutableSet<String>, onLink: ((String) -> Unit)?) {
    val uri = LocalUriHandler.current
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        val columns = block.alignments.size
        val width = maxOf(150.dp, maxWidth / columns)
        Column(Modifier.horizontalScroll(rememberScrollState()).clip(RoundedCornerShape(8.dp))) {
            block.rows.forEachIndexed { index, row ->
                Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
                    row.forEachIndexed { column, cell ->
                        val annotated = inline(cell, color)
                        val align = when (block.alignments[column]) {
                            CellAlignment.LEFT -> androidx.compose.ui.text.style.TextAlign.Start
                            CellAlignment.CENTER -> androidx.compose.ui.text.style.TextAlign.Center
                            CellAlignment.RIGHT -> androidx.compose.ui.text.style.TextAlign.End
                        }
                        androidx.compose.foundation.layout.Box(
                            Modifier.width(width).fillMaxHeight().border(0.5.dp, color.copy(alpha = .25f))
                                .background(if (index == 0) color.copy(alpha = .08f) else Color.Transparent).padding(10.dp)
                        ) {
                            ClickableText(annotated, modifier = Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge.copy(
                                color = color, fontSize = MaterialTheme.typography.bodyLarge.fontSize * scale,
                                fontWeight = if (index == 0) FontWeight.SemiBold else FontWeight.Normal, textAlign = align
                            )) { offset ->
                                annotated.getStringAnnotations("URL", offset, offset).firstOrNull()?.let { if (onLink != null) onLink(it.item) else runCatching { uri.openUri(it.item) } }
                            }
                        }
                    }
                }
            }
        }
    }
    if (previewsEnabled) block.rows.flatten().forEach { cell ->
        val annotated = inline(cell, color)
        annotated.getStringAnnotations("URL", 0, annotated.length).forEach { annotation ->
            if (shown.size < 5 && shown.add(annotation.item)) PreviewCard(annotation.item, color, onLink)
        }
    }
}

@Composable
private fun ReadingCards(block: MarkdownBlock.NumberedCards, color: Color, scale: Float, previewsEnabled: Boolean, shown: MutableSet<String>, onLink: ((String) -> Unit)?) {
    Surface(Modifier.fillMaxWidth().padding(vertical = 6.dp).border(1.dp, color.copy(alpha = .18f), RoundedCornerShape(12.dp)),
        shape = RoundedCornerShape(12.dp), color = color.copy(alpha = .025f)) {
        Column {
            block.items.forEachIndexed { index, item ->
                if (index > 0) androidx.compose.material3.HorizontalDivider(color = color.copy(alpha = .14f))
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.Top) {
                    Text(item.number, fontWeight = FontWeight.Bold, fontSize = (19 * scale).sp,
                        color = color.copy(alpha = .6f), modifier = Modifier.width(48.dp))
                    Column(Modifier.weight(1f)) {
                        val uri = LocalUriHandler.current
                        val title = inline(item.title, color)
                        ClickableText(title, style = MaterialTheme.typography.bodyLarge.copy(color = color, fontWeight = FontWeight.SemiBold,
                            fontSize = MaterialTheme.typography.bodyLarge.fontSize * scale)) { offset ->
                            title.getStringAnnotations("URL", offset, offset).firstOrNull()?.let { if (onLink != null) onLink(it.item) else runCatching { uri.openUri(it.item) } }
                        }
                        Spacer(Modifier.height(6.dp))
                        item.bodyLines.forEach { ReadingLine(it, color, scale, previewsEnabled, shown, onLink) }
                    }
                }
            }
        }
    }
}

@Composable
fun MarkdownText(value: String, modifier: Modifier = Modifier, color: Color = LocalContentColor.current, scale: Float = 1f,
                 previewsEnabled: Boolean = false, cardsEnabled: Boolean = true, sensitive: Boolean = false, onLink: ((String) -> Unit)? = null) {
    val blocks = remember(value, cardsEnabled) { parseMarkdown(value, cardsEnabled) }
    val shown = mutableSetOf<String>()
    Column(modifier) {
        blocks.forEach { block -> when (block) {
            is MarkdownBlock.Line -> ReadingLine(block.text, color, scale, previewsEnabled, shown, onLink)
            is MarkdownBlock.Image -> ReadingImage(block, color, sensitive)
            is MarkdownBlock.Code -> CodeBlock(block, color, scale, sensitive)
            is MarkdownBlock.Table -> ReadingTable(block, color, scale, previewsEnabled, shown, onLink)
            is MarkdownBlock.NumberedCards -> ReadingCards(block, color, scale, previewsEnabled, shown, onLink)
        } }
    }
}
