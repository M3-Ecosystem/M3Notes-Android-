package com.m3notes.app.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Le détecteur doit être utile sans être bavard : reconnaître du vrai code,
 * et surtout **ne rien décider** pour de la prose.
 */
class LanguageDetectorTest {

    @Test
    fun `recognizes kotlin`() {
        val text = """
            package com.m3notes.app

            import androidx.compose.runtime.Composable

            data class Point(val x: Int, val y: Int)

            fun distance(a: Point, b: Point): Double {
                val dx = (a.x - b.x)
                val dy = (a.y - b.y)
                return Math.sqrt((dx * dx + dy * dy).toDouble())
            }
        """.trimIndent()
        assertEquals("kt", LanguageDetector.detect(text)?.id)
    }

    @Test
    fun `recognizes python`() {
        val text = """
            import os

            def read_config(path):
                with open(path) as f:
                    return f.read()

            class Loader(object):
                def __init__(self, path):
                    self.path = path
        """.trimIndent()
        assertEquals("py", LanguageDetector.detect(text)?.id)
    }

    @Test
    fun `recognizes json`() {
        val text = """
            {
              "nom": "M3Notes",
              "version": "0.5.3",
              "actif": true,
              "tags": ["notes", "android"]
            }
        """.trimIndent()
        assertEquals("json", LanguageDetector.detect(text)?.id)
    }

    @Test
    fun `recognizes sql`() {
        val text = """
            SELECT id, titre, date_creation
            FROM notes
            WHERE utilisateur = 'abc'
            ORDER BY date_creation DESC
            LIMIT 50;
        """.trimIndent()
        assertEquals("sql", LanguageDetector.detect(text)?.id)
    }

    @Test
    fun `recognizes xml but not plain html`() {
        val xml = """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <string name="app_name">M3Notes</string>
            </resources>
        """.trimIndent()
        assertEquals("xml", LanguageDetector.detect(xml)?.id)

        val html = """
            <!DOCTYPE html>
            <html>
            <body>
                <h1>Bonjour</h1>
            </body>
            </html>
        """.trimIndent()
        assertEquals("html", LanguageDetector.detect(html)?.id)
    }

    @Test
    fun `recognizes shell and css`() {
        val shell = """
            #!/bin/bash
            set -e
            cd /home/user
            echo "installation"
            npm install
        """.trimIndent()
        assertEquals("sh", LanguageDetector.detect(shell)?.id)

        val css = """
            .carte {
                display: flex;
                padding: 16px;
                border-radius: 24px;
            }
        """.trimIndent()
        assertEquals("css", LanguageDetector.detect(css)?.id)
    }

    @Test
    fun `recognizes javascript and java`() {
        val js = """
            const app = require('express')();

            function demarrer(port) {
              console.log("écoute sur " + port);
              return app.listen(port);
            }
        """.trimIndent()
        assertEquals("js", LanguageDetector.detect(js)?.id)

        val java = """
            package com.exemple;

            public class Main {
                public static void main(String[] args) {
                    System.out.println("bonjour");
                }
            }
        """.trimIndent()
        assertEquals("java", LanguageDetector.detect(java)?.id)
    }

    @Test
    fun `leaves prose alone`() {
        val prose = """
            Paramètres de signature :
            Mot de passe du keystore : défini sur le poste d'origine.
            Alias : androiddebugkey.

            Il faut retrouver ces informations avant de publier une mise à jour,
            sinon Google Sign-In répond que les identifiants sont indisponibles.
        """.trimIndent()
        assertNull(LanguageDetector.detect(prose))
    }

    @Test
    fun `does not mistake french sentences containing code words`() {
        val prose = """
            En Kotlin, le mot fun sert à déclarer une fonction, et val à déclarer
            une valeur immuable. C'est plus court qu'en Java, où l'on écrit
            public static void. Mais cela reste une note de lecture, pas du code.
        """.trimIndent()
        assertNull(LanguageDetector.detect(prose))
    }

    @Test
    fun `ignores short texts and markdown`() {
        assertNull(LanguageDetector.detect(""))
        assertNull(LanguageDetector.detect("Bonjour"))
        val markdown = """
            ## Objectifs d'ici 2029

            - Acheter un terrain en Côte d'Ivoire
            - Être marié
            - Avoir un enfant
        """.trimIndent()
        assertNull(LanguageDetector.detect(markdown))
    }

    @Test
    fun `refuses to choose between two equally plausible languages`() {
        // Deux signatures aussi fortes l'une que l'autre : mieux vaut ne rien
        // décider que colorier au hasard.
        val ambiguous = "import java.util.List;\nimport os\n"
        assertNull(LanguageDetector.detect(ambiguous))
    }
}
