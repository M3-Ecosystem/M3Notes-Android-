package com.m3notes.app.ui.components

import androidx.compose.ui.graphics.Color
import org.junit.Assert.*
import org.junit.Test

class MarkdownBlocksTest {
    @Test fun tableWithHeadersAlignmentAndRaggedRows() {
        val source = "| Fonctionnalité | Intérêt |\n| :--- | ---: |\n| Icônes | Identité |\n| Un seul |\n\nTexte suivant"
        val blocks = parseMarkdown(source)
        val table = blocks.first() as MarkdownBlock.Table
        assertEquals(listOf(CellAlignment.LEFT, CellAlignment.RIGHT), table.alignments)
        assertEquals(listOf("Fonctionnalité", "Intérêt"), table.rows[0])
        assertEquals(listOf("Un seul", ""), table.rows[2])
        assertTrue(blocks.contains(MarkdownBlock.Line("Texte suivant")))
        assertEquals(source, "| Fonctionnalité | Intérêt |\n| :--- | ---: |\n| Icônes | Identité |\n| Un seul |\n\nTexte suivant")
    }
    @Test fun tablesKeepEscapedPipesAndPipesInsideCode() {
        val cells = tableCells("| a \\| b | `x|y` |")
        assertEquals(listOf("a \\| b", "`x|y`"), cells)
        assertEquals("a | b", inline(cells.first(), Color.Black).text)
    }
    @Test fun invalidTableRemainsText() {
        val result = parseMarkdown("| a | b |\n| -- | --- |\n| c | d |")
        assertTrue(result.all { it is MarkdownBlock.Line })
    }
    @Test fun extraCellsAreNotDiscarded() {
        val table = parseMarkdown("| a | b |\n| --- | --- |\n| 1 | 2 | 3 |").first() as MarkdownBlock.Table
        assertEquals(3, table.rows[0].size)
        assertEquals("3", table.rows[1][2])
    }
    @Test fun fencedCodeIsNotParsedAsATableOrCardsAndKeepsContent() {
        val source = "```kotlin\n### 01\nval s = \"| a |\"\n```\nAprès"
        val blocks = parseMarkdown(source)
        val code = blocks[0] as MarkdownBlock.Code
        assertEquals("kotlin", code.language)
        assertEquals("### 01\nval s = \"| a |\"", code.text)
        assertEquals(MarkdownBlock.Line("Après"), blocks[1])
    }
    @Test fun unclosedCodeBlockIsNotLost() {
        val code = parseMarkdown("```\nhello\nworld").first() as MarkdownBlock.Code
        assertEquals("hello\nworld", code.text)
    }
    @Test fun screenshotSectionsBecomeCardsWithoutEatingNextParagraph() {
        val source = "Avant\n\n### 01\n\nCore\n\nTokens et couleurs.\n\n### 02\n\nTheme\n\nThèmes sombres.\n\nUn paragraphe après."
        val blocks = parseMarkdown(source)
        val card = blocks.filterIsInstance<MarkdownBlock.NumberedCards>().single()
        assertEquals(listOf("01", "02"), card.items.map { it.number })
        assertEquals("Core", card.items[0].title)
        assertEquals(listOf("Thèmes sombres."), card.items[1].bodyLines)
        assertTrue(blocks.contains(MarkdownBlock.Line("Un paragraphe après.")))
        assertTrue(parseMarkdown(source, false).all { it is MarkdownBlock.Line })
    }
    @Test fun singleAndNonSequentialHeadingsAreNotGrouped() {
        assertTrue(parseMarkdown("### 01\n\nCore\n\nDescription.").all { it is MarkdownBlock.Line })
        assertTrue(parseMarkdown("### 01\n\nCore\n\nDesc.\n\n### 03\n\nAutre\n\nDesc.").all { it is MarkdownBlock.Line })
    }
    @Test fun markdownEscapeIsHiddenWithoutChangingCodeSpans() {
        assertEquals("3. Titre", inline("3\\. Titre", Color.Black).text)
        assertEquals("*pas italique*", inline("\\*pas italique\\*", Color.Black).text)
        assertEquals("3\\. code", inline("`3\\. code`", Color.Black).text)
    }
}
