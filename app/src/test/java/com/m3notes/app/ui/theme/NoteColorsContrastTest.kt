package com.m3notes.app.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Garde-fou d'accessibilité sur la palette de notes.
 *
 * Le thème de l'application est imposé par le Design System, mais les douze
 * couleurs de notes sont une identité produit propre à M3Notes : elles ne
 * suivent donc pas la palette ReadYou. Ce test vérifie que le texte reste
 * lisible (WCAG AA, rapport de contraste >= 4.5:1) sur chaque couple
 * couleur / thème clair ou sombre, pour la carte compacte comme pour la page
 * d'édition.
 */
class NoteColorsContrastTest {

    private fun channel(component: Float): Double {
        val c = component.toDouble()
        return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
    }

    private fun relativeLuminance(color: Color): Double =
        0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)

    private fun contrastRatio(foreground: Color, background: Color): Double {
        val a = relativeLuminance(foreground)
        val b = relativeLuminance(background)
        val lighter = maxOf(a, b)
        val darker = minOf(a, b)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private val minimumRatio = 4.5

    @Test
    fun `note text is readable on every card colour`() {
        val failures = mutableListOf<String>()
        for (dark in listOf(false, true)) {
            for (key in notePalette) {
                val ratio = contrastRatio(noteInk(key, dark), noteContainer(key, dark))
                if (ratio < minimumRatio) {
                    failures += "carte $key (dark=$dark) : ratio ${"%.2f".format(ratio)}"
                }
            }
        }
        assertTrue("Contrastes insuffisants :\n" + failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun `note text is readable on every editor colour`() {
        val failures = mutableListOf<String>()
        for (dark in listOf(false, true)) {
            for (key in notePalette) {
                val ratio = contrastRatio(noteInk(key, dark), noteEditorContainer(key, dark))
                if (ratio < minimumRatio) {
                    failures += "éditeur $key (dark=$dark) : ratio ${"%.2f".format(ratio)}"
                }
            }
        }
        assertTrue("Contrastes insuffisants :\n" + failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun `default note follows the theme surface`() {
        assertTrue(notePalette.first() == "DEFAULT")
        // La note neutre reste distincte du texte dans les deux thèmes.
        for (dark in listOf(false, true)) {
            assertTrue(
                contrastRatio(noteInk("DEFAULT", dark), noteContainer("DEFAULT", dark)) >= minimumRatio
            )
        }
    }
}
