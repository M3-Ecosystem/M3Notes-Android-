package com.m3notes.app.reader

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString

/** Bounded, approximate highlighter; code is never interpreted or executed. */
internal fun colorCode(text: String, dark: Boolean, language: String = "code"): AnnotatedString = buildAnnotatedString {
    append(text)
    val lang = language.lowercase()
    val markup = lang in setOf("html", "htm", "xml")
    val hashComments = lang in setOf("py", "sh", "bash", "rb", "yaml", "yml", "toml")
    val json = lang == "json"
    val words = when (lang) {
        "py" -> "def class import from as return if elif else for while in is not and or try except finally raise with lambda yield async await True False None self pass break continue"
        "kt", "kts" -> "fun val var class object interface import package return if else for while when try catch throw null true false this is in as suspend data sealed override private public companion"
        "js", "jsx", "ts", "tsx" -> "function const let var class import export from return if else for while try catch throw new null true false this async await typeof interface type extends"
        "java" -> "class interface import package return if else for while try catch throw new null true false this public private protected static final void int boolean extends implements"
        "json" -> "true false null"
        "css" -> "important inherit initial unset none auto"
        "sql" -> "SELECT FROM WHERE AND OR NOT NULL JOIN ON GROUP BY ORDER INSERT UPDATE DELETE CREATE TABLE VALUES AS LIMIT"
        "sh", "bash" -> "if then else fi for do done case esac while function in export local return"
        else -> "fun val var class object interface import package return if else for while when try catch throw new public private static void def async await function const let export from true false null None self this int float boolean"
    }
    val keyword = "\\b(?:" + words.split(' ').filter { it.isNotBlank() }.joinToString("|") { Regex.escape(it) } + ")\\b"
    val comments = when { markup -> "<!--[\\s\\S]*?-->"; json -> "(?!)"; hashComments -> "#[^\\n]*"; lang == "sql" -> "--[^\\n]*|/\\*[\\s\\S]*?\\*/"; else -> "//[^\\n]*|/\\*[\\s\\S]*?\\*/" }
    val string = "\"(?:\\\\.|[^\"\\\\])*\"|'(?:\\\\.|[^'\\\\])*'"
    val tags = if (markup) "|</?[A-Za-z][A-Za-z0-9:_-]*|/?>" else ""
    val pattern = Regex("(?m)(?:$comments|$string|$keyword|\\b\\d+(?:\\.\\d+)?\\b$tags)", if (lang == "sql") setOf(RegexOption.IGNORE_CASE) else emptySet())
    val commentColor = if (dark) Color(0xff98a19d) else Color(0xff6f7773)
    val stringColor = if (dark) Color(0xffb3d98c) else Color(0xff457329)
    val keyColor = if (dark) Color(0xffd6a8ff) else Color(0xff7847a2)
    val numberColor = if (dark) Color(0xffffc591) else Color(0xffa45c22)
    pattern.findAll(text.take(64 * 1024)).take(3000).forEach { m ->
        val token = m.value
        val color = when {
            token.startsWith("//") || token.startsWith("#") || token.startsWith("/*") || token.startsWith("<!--") || token.startsWith("--") -> commentColor
            token.startsWith("\"") || token.startsWith("'") -> stringColor
            token.firstOrNull()?.isDigit() == true -> numberColor
            else -> keyColor
        }
        addStyle(SpanStyle(color = color), m.range.first, m.range.last + 1)
    }
}
