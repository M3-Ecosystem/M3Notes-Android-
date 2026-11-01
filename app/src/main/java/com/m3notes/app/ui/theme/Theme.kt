package com.m3notes.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Light = lightColorScheme(
    primary = Color(0xFF4F6F9F), onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6F5), onPrimaryContainer = Color(0xFF172B47),
    background = Color(0xFFEEEAE1), onBackground = Color(0xFF2E2A24),
    surface = Color(0xFFF6F3EC), onSurface = Color(0xFF2E2A24),
    surfaceVariant = Color(0xFFE4DED2), onSurfaceVariant = Color(0xFF6B655B),
    outline = Color(0xFFDDD8CC), outlineVariant = Color(0xFFE7E1D6)
)
private val Dark = darkColorScheme(
    primary = Color(0xFF8AB4F8), onPrimary = Color(0xFF10233F),
    primaryContainer = Color(0xFF1E3A5F), onPrimaryContainer = Color(0xFFD6E4FF),
    background = Color(0xFF000000), onBackground = Color(0xFFE8EAED),
    surface = Color(0xFF0E0E10), onSurface = Color(0xFFE8EAED),
    surfaceVariant = Color(0xFF1C1C1E), onSurfaceVariant = Color(0xFF9AA0A6),
    outline = Color(0xFF26262A), outlineVariant = Color(0xFF1C1C1E)
)

/** M3Notes Web radii: 4 / 8 / 12 / 16 / 24. */
val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

private val AppTypography = Typography(
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 34.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 24.sp, lineHeight = 30.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp)
)

val notePalette = listOf(
    "DEFAULT", "RED", "ORANGE", "YELLOW", "GREEN", "TEAL",
    "BLUE", "DARK_BLUE", "PURPLE", "PINK", "BROWN", "GRAY"
)

fun noteColor(key: String, dark: Boolean): Color = when (key) {
    "RED" -> if (dark) Color(0xFF5C2B29) else Color(0xFFF2C9C3)
    "ORANGE" -> if (dark) Color(0xFF614A19) else Color(0xFFF3D3A0)
    "YELLOW" -> if (dark) Color(0xFF635D19) else Color(0xFFF2E7AD)
    "GREEN" -> if (dark) Color(0xFF345920) else Color(0xFFD4E2BF)
    "TEAL" -> if (dark) Color(0xFF16504B) else Color(0xFFC3DFD8)
    "BLUE" -> if (dark) Color(0xFF2D555E) else Color(0xFFC9DBE8)
    "DARK_BLUE" -> if (dark) Color(0xFF1E3A5F) else Color(0xFFC2D0E2)
    "PURPLE" -> if (dark) Color(0xFF42275A) else Color(0xFFD9C9E2)
    "PINK" -> if (dark) Color(0xFF5B2C40) else Color(0xFFEAD0DC)
    "BROWN" -> if (dark) Color(0xFF442F19) else Color(0xFFDFCDB8)
    "GRAY" -> if (dark) Color(0xFF1C1C1E) else Color(0xFFE2E0DC)
    else -> if (dark) Color(0xFF0E0E10) else Color(0xFFF6F3EC)
}

/** Full-page editor colors, aligned with NotePage.css rather than the compact card palette. */
fun noteEditorColor(key: String, dark: Boolean): Color = when (key) {
    "RED" -> if (dark) Color(0xFF5C2B29) else Color(0xFFF28B82)
    "ORANGE" -> if (dark) Color(0xFF614A19) else Color(0xFFFBBC04)
    "YELLOW" -> if (dark) Color(0xFF635D19) else Color(0xFFFFF475)
    "GREEN" -> if (dark) Color(0xFF345920) else Color(0xFFCCFF90)
    "TEAL" -> if (dark) Color(0xFF16504B) else Color(0xFFA7FFEB)
    "BLUE" -> if (dark) Color(0xFF2D555E) else Color(0xFFCBF0F8)
    "DARK_BLUE" -> if (dark) Color(0xFF1E3A5F) else Color(0xFFAECBFA)
    "PURPLE" -> if (dark) Color(0xFF42275A) else Color(0xFFD7AEFB)
    "PINK" -> if (dark) Color(0xFF5B2C40) else Color(0xFFFDCFE8)
    "BROWN" -> if (dark) Color(0xFF442F19) else Color(0xFFE6C9A8)
    "GRAY" -> if (dark) Color(0xFF1C1C1E) else Color(0xFFE8EAED)
    else -> if (dark) Color(0xFF0E0E10) else Color(0xFFF6F3EC)
}

fun noteInk(key: String, dark: Boolean): Color {
    if (!dark) return if (key == "DEFAULT") Color(0xFF2E2A24) else Color(0xFF202124)
    return when (key) {
        "RED" -> Color(0xFFF28B82); "ORANGE" -> Color(0xFFFBBC04); "YELLOW" -> Color(0xFFFFF475)
        "GREEN" -> Color(0xFFCCFF90); "TEAL" -> Color(0xFFA7FFEB); "BLUE" -> Color(0xFFCBF0F8)
        "DARK_BLUE" -> Color(0xFFAECBFA); "PURPLE" -> Color(0xFFD7AEFB); "PINK" -> Color(0xFFFDCFE8)
        else -> Color(0xFFE8EAED)
    }
}

fun noteColorName(key: String): String = when (key) {
    "RED" -> "Rouge"; "ORANGE" -> "Orange"; "YELLOW" -> "Jaune"; "GREEN" -> "Vert"
    "TEAL" -> "Turquoise"; "BLUE" -> "Bleu"; "DARK_BLUE" -> "Bleu foncé"; "PURPLE" -> "Violet"
    "PINK" -> "Rose"; "BROWN" -> "Marron"; "GRAY" -> "Gris"; else -> "Par défaut"
}

@Composable
fun M3NotesTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) Dark else Light, shapes = AppShapes, typography = AppTypography, content = content)
}
