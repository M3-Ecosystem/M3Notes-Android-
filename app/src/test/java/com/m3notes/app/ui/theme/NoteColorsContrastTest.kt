package com.m3notes.app.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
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

    /**
     * Le trou par lequel l'incohérence de fonds est passée : le test vérifiait
     * seulement texte / carte, jamais carte / fond de page. Une carte définie
     * par une valeur figée pouvait donc devenir plus sombre que la page en
     * thème sombre sans qu'aucun test ne bronche.
     */
    @Test
    fun `every card stands out from the page in all three modes`() {
        val failures = mutableListOf<String>()
        for (tone in NoteTone.entries) {
            val page = pageBackground(tone)
            for (key in notePalette) {
                val ratio = contrastRatio(noteContainer(key, tone), page)
                // En dessous de 1,10 la carte se confond avec la page ;
                // au-delà de 2,00 elle « flotte » comme une alerte.
                if (ratio < 1.10 || ratio > 2.00) {
                    failures += "carte $key / fond $tone : ratio ${"%.2f".format(ratio)}"
                }
            }
        }
        assertTrue("Cartes mal détachées du fond :\n" + failures.joinToString("\n"), failures.isEmpty())
    }

    /**
     * L'écart carte / fond doit être comparable d'une couleur à l'autre.
     * Avant correction, il allait de 1,01 (gris) à 2,55 (jaune) en sombre.
     */
    @Test
    fun `card to page contrast is consistent across colours`() {
        val failures = mutableListOf<String>()
        for (tone in NoteTone.entries) {
            val page = pageBackground(tone)
            val ratios = notePalette.associateWith { contrastRatio(noteContainer(it, tone), page) }
            val lowest = ratios.minOf { it.value }
            val highest = ratios.maxOf { it.value }
            if (highest / lowest > 1.65) {
                failures += "$tone : de ${"%.2f".format(lowest)} à ${"%.2f".format(highest)}"
            }
        }
        assertTrue("Écart carte / fond trop variable :\n" + failures.joinToString("\n"), failures.isEmpty())
    }

    /** L'éditeur partage la clarté de la carte : seul le texte doit encore tenir. */
    @Test
    fun `note text is readable on the editor in amoled`() {
        val failures = mutableListOf<String>()
        for (key in notePalette) {
            val ratio = contrastRatio(noteInk(key, true), noteEditorContainer(key, NoteTone.Amoled))
            if (ratio < minimumRatio) {
                failures += "éditeur AMOLED $key : ratio ${"%.2f".format(ratio)}"
            }
        }
        assertTrue("Contrastes insuffisants :\n" + failures.joinToString("\n"), failures.isEmpty())
    }

    /** Le réglage AMOLED ne doit rien changer en thème clair. */
    @Test
    fun `amoled is ignored in light theme`() {
        for (key in notePalette) {
            assertEquals(noteContainer(key, dark = false), noteContainer(key, dark = false, amoled = true))
        }
    }

    /**
     * Fonds de page de référence : ce que `unifiedSurfaceScheme` produit pour
     * la palette par défaut de l'application. Si le thème change de fond, ces
     * trois valeurs doivent être mises à jour — c'est volontaire, cela force à
     * revérifier les cartes.
     */
    private fun pageBackground(tone: NoteTone): Color = when (tone) {
        NoteTone.Light -> Color(0xFFFAFAFA)
        NoteTone.Dark -> Color(0xFF121212)
        NoteTone.Amoled -> Color(0xFF000000)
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
