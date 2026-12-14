package com.aftab234.yakitate.domain.wellness

import kotlinx.serialization.Serializable

@Serializable
data class AiSkillPlugin(
    val id: String,
    val name: String,
    val description: String = "",
    val instructions: String,
    val externalSkillUrl: String = "",
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

object AiSkillParser {

    const val YAKITATE_SKILL_FORMAT_SNIPPET = """## Final Output Format (for Yakitate Meal Import)
When outputting a logged meal, always end with a clean summary block formatted as one dish per line followed by a `Total:` checksum line:
`Dish Name 110 g: 190 kcal, 11 g protein, 6 g carbs, 13 g fat, 1 g fiber`
`Total: 190 kcal, 11 g protein, 6 g carbs, 13 g fat, 1 g fiber`"""

    fun parseMarkdown(rawText: String, fallbackName: String = "Custom Nutrition Skill"): AiSkillPlugin {
        val trimmed = rawText.replace("\r\n", "\n").trim()
        var parsedName = fallbackName.trim().ifBlank { "Custom Nutrition Skill" }
        var parsedDesc = ""
        var body = trimmed

        if (trimmed.startsWith("---")) {
            val endIdx = trimmed.indexOf("\n---", startIndex = 3)
            if (endIdx > 3) {
                val frontmatter = trimmed.substring(3, endIdx)
                body = trimmed.substring(endIdx + 4).trim()
                frontmatter.lineSequence().forEach { line ->
                    val clean = line.trim()
                    when {
                        clean.startsWith("name:", ignoreCase = true) -> {
                            parsedName = clean.substringAfter(':').trim().trim('"', '\'')
                                .ifBlank { parsedName }
                        }
                        clean.startsWith("description:", ignoreCase = true) -> {
                            parsedDesc = clean.substringAfter(':').trim().trim('"', '\'')
                        }
                    }
                }
            }
        } else {
            val heading = trimmed.lineSequence()
                .map { it.trim() }
                .firstOrNull { it.startsWith("# ") }
                ?.removePrefix("# ")
                ?.trim()
            if (!heading.isNullOrBlank()) {
                parsedName = heading.take(64)
            }
        }

        val cleanId = parsedName.lowercase()
            .replace(Regex("""[^a-z0-9]+"""), "-")
            .trim('-')
            .ifBlank { "skill" } + "-" + (System.currentTimeMillis() % 100_000L)

        return AiSkillPlugin(
            id = cleanId,
            name = parsedName,
            description = parsedDesc,
            instructions = body.ifBlank { trimmed }
        )
    }
}
