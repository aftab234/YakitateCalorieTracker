package com.aftab234.yakitate.domain.wellness

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiSkillParserTest {

    @Test
    fun parsesYamlFrontmatterNameDescriptionAndInstructions() {
        val md = """
            ---
            name: Campus Canteen Nutrition Helper
            description: Estimates Italian canteen dishes and macros concisely.
            ---
            Always provide clear per-dish calories and protein.
        """.trimIndent()

        val plugin = AiSkillParser.parseMarkdown(md, fallbackName = "fallback.md")
        assertEquals("Campus Canteen Nutrition Helper", plugin.name)
        assertEquals("Estimates Italian canteen dishes and macros concisely.", plugin.description)
        assertEquals("Always provide clear per-dish calories and protein.", plugin.instructions)
        assertFalse(AiSkillParser.YAKITATE_SKILL_FORMAT_SNIPPET.contains("gem", ignoreCase = true))
        assertFalse(AiSkillParser.YAKITATE_SKILL_FORMAT_SNIPPET.contains("190 kcal"))
        assertFalse(AiSkillParser.YAKITATE_SKILL_FORMAT_SNIPPET.contains("110 g"))
    }

    @Test
    fun fallsBackToMarkdownHeadingWhenNoFrontmatter() {
        val md = """
            # Home Macro Coach
            Prefer high-fiber sides and accurate gram estimates.
        """.trimIndent()

        val plugin = AiSkillParser.parseMarkdown(md, fallbackName = "custom")
        assertEquals("Home Macro Coach", plugin.name)
        assertTrue(plugin.instructions.contains("high-fiber"))
    }
}
