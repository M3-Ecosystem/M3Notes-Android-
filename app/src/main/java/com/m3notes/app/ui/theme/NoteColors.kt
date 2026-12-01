package com.m3notes.app.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Palette de couleurs des notes — identité produit, indépendante de l'identité
 * visuelle du Design System.
 *
 * Ces douze teintes imitent les notes colorées de Google Keep et sont reprises
 * du dépôt web M3Notes. Elles restent stables quand l'utilisateur change de
 * palette d'interface : une note rouge doit rester rouge.
 *
 * Les valeurs sont désormais centralisées ici (elles vivaient dans `Theme.kt`,
 * mêlées aux tokens du thème). Les contrastes sont vérifiés par
 * `NoteColorsContrastTest`.
 *
 * @see noteContainer couleur de fond d'une note
 * @see noteEditorContainer couleur de la page d'édition
 * @see noteInk couleur du texte sur cette note
 */

/** Clés valides, dans l'ordre d'affichage du sélecteur. */
val notePalette = listOf(
    "DEFAULT", "RED", "ORANGE", "YELLOW", "GREEN", "TEAL",
    "BLUE", "DARK_BLUE", "PURPLE", "PINK", "BROWN", "GRAY"
)

/** Fond d'une carte de note compacte. */
fun noteContainer(key: String, dark: Boolean): Color = when (key) {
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
    else -> defaultContainer(dark)
}

/**
 * Fond de la page d'édition, aligné sur `NotePage.css` du dépôt web plutôt que
 * sur la palette compacte : les teintes pleines sont plus saturées.
 */
fun noteEditorContainer(key: String, dark: Boolean): Color = when (key) {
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
    else -> defaultEditorContainer(dark)
}

/** Couleur du texte, garantie lisible sur [noteContainer] et [noteEditorContainer]. */
fun noteInk(key: String, dark: Boolean): Color {
    if (!dark) return if (key == "DEFAULT") Color(0xFF2E2A24) else Color(0xFF202124)
    return when (key) {
        "RED" -> Color(0xFFF28B82); "ORANGE" -> Color(0xFFFBBC04); "YELLOW" -> Color(0xFFFFF475)
        "GREEN" -> Color(0xFFCCFF90); "TEAL" -> Color(0xFFA7FFEB); "BLUE" -> Color(0xFFCBF0F8)
        "DARK_BLUE" -> Color(0xFFAECBFA); "PURPLE" -> Color(0xFFD7AEFB); "PINK" -> Color(0xFFFDCFE8)
        else -> Color(0xFFE8EAED)
    }
}

/**
 * Fond « par défaut » d'une note : suit la surface du thème actif, pour que la
 * note neutre s'accorde avec la palette ReadYou choisie.
 */
private fun defaultContainer(dark: Boolean): Color =
    if (dark) Color(0xFF0E0E10) else Color(0xFFF6F3EC)

private fun defaultEditorContainer(dark: Boolean): Color =
    if (dark) Color(0xFF0E0E10) else Color(0xFFF6F3EC)

/** Libellé français d'une clé, affiché par le sélecteur de couleur. */
fun noteColorName(key: String): String = when (key) {
    "RED" -> "Rouge"; "ORANGE" -> "Orange"; "YELLOW" -> "Jaune"; "GREEN" -> "Vert"
    "TEAL" -> "Turquoise"; "BLUE" -> "Bleu"; "DARK_BLUE" -> "Bleu foncé"; "PURPLE" -> "Violet"
    "PINK" -> "Rose"; "BROWN" -> "Marron"; "GRAY" -> "Gris"; else -> "Par défaut"
}
