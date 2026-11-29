package com.m3notes.app.reader

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString

/** Lightweight, non-executing syntax highlighting; not a full language parser. */
internal fun colorCode(text: String, dark: Boolean): AnnotatedString = buildAnnotatedString {
    append(text)
    // Limit total work to protect UI on large or adversarial text.
    val pattern = Regex("""(?m)(//[^\n]*|#[^\n]*|/\*[\s\S]*?\*/|\"(?:\\.|[^\"\\])*\"|'(?:\\.|[^'\\])*'|\b(?:fun|val|var|class|object|interface|import|package|return|if|else|for|while|when|try|catch|throw|new|public|private|static|void|def|async|await|function|const|let|export|from|true|false|null|None|self|this|int|float|boolean|return)\b|\b\d+(?:\.\d+)?\b)""")
    val comment = if (dark) Color(0xff98a19d) else Color(0xff6f7773)
    val string = if (dark) Color(0xffb3d98c) else Color(0xff457329)
    val key = if (dark) Color(0xffd6a8ff) else Color(0xff7847a2)
    val number = if (dark) Color(0xffffc591) else Color(0xffa45c22)
    pattern.findAll(text.take(64 * 1024)).take(3000).forEach { m ->
        val token = m.value
        val color = when { token.startsWith("//") || token.startsWith("#") || token.startsWith("/*") -> comment
            token.startsWith("\"") || token.startsWith("'") -> string
            token.firstOrNull()?.isDigit() == true -> number
            else -> key }
        addStyle(SpanStyle(color = color), m.range.first, m.range.last + 1)
    }
}
