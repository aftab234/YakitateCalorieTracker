package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.domain.nutrition.FoodFlag
import kotlinx.serialization.Serializable

/**
 * A plugin: rules for the AI assistant in plain text, plus (optionally) daily limits, foods to avoid
 * and reminders the app itself keeps, which work without any AI. Text only: a plugin can't run code.
 */
@Serializable
data class AiSkillPlugin(
    val id: String,
    val name: String,
    val description: String = "",
    val instructions: String,
    val externalSkillUrl: String = "",
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
    val limits: List<NutrientLimit> = emptyList(),
    val avoid: Set<String> = emptySet(),
    val reminders: List<CustomReminder> = emptyList(),
    /** A fixed line shown with the plugin, e.g. who should ask a doctor or pharmacist first. */
    val note: String = "",
    val sources: List<String> = emptyList(),
    /** Set for plugins installed from the app's own list; blank for imported files. */
    val catalogId: String = "",
    val version: Int = 1,
    val nameIt: String = "",
    val descriptionIt: String = "",
    val noteIt: String = ""
) {
    fun title(isItalian: Boolean): String = nameIt.takeIf { isItalian && it.isNotBlank() } ?: name
    fun summary(isItalian: Boolean): String = descriptionIt.takeIf { isItalian && it.isNotBlank() } ?: description
    fun noteText(isItalian: Boolean): String = noteIt.takeIf { isItalian && it.isNotBlank() } ?: note

    val isFromList: Boolean get() = catalogId.isNotBlank()
    val hasAppRules: Boolean get() = limits.isNotEmpty() || avoid.isNotEmpty() || reminders.isNotEmpty()
}

object AiSkillParser {

    const val YAKITATE_SKILL_FORMAT_SNIPPET = """## Final Output Format (for Yakitate Meal Import)
When outputting a logged meal, always end with a clean summary block formatted as one dish per line followed by a `Total:` checksum line (template placeholders only — never treat these as eaten food):
`<Dish Name> <grams> g: <kcal> kcal, <P> g protein, <C> g carbs, <F> g fat, <fiber> g fiber`
`Total: <kcal> kcal, <P> g protein, <C> g carbs, <F> g fat, <fiber> g fiber`
If you can estimate them, add sugars, saturated fat and sodium at the end of each dish line, like `, <S> g sugars, <SF> g saturates, <Na> mg sodium`. Leave out what you can't estimate; never write 0 for unknown. Write 1250, not 1,250."""

    fun parseMarkdown(rawText: String, fallbackName: String = "Custom Nutrition Skill"): AiSkillPlugin {
        val trimmed = rawText.replace("\r\n", "\n").trim()
        var parsedName = fallbackName.trim().ifBlank { "Custom Nutrition Skill" }
        var body = trimmed
        var fields: Map<String, String> = emptyMap()

        if (trimmed.startsWith("---")) {
            val endIdx = trimmed.indexOf("\n---", startIndex = 3)
            if (endIdx > 3) {
                body = trimmed.substring(endIdx + 4).trim()
                fields = readFrontmatter(trimmed.substring(3, endIdx))
                parsedName = fields["name"].orEmpty().ifBlank { parsedName }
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

        // Plugins from the app's list carry their own id, so an update keeps its place and its reminders.
        val catalogId = fields["id"].orEmpty().trim()
        val cleanId = if (catalogId.isNotBlank()) {
            "list-$catalogId"
        } else {
            parsedName.lowercase()
                .replace(Regex("""[^a-z0-9]+"""), "-")
                .trim('-')
                .ifBlank { "skill" } + "-" + (System.currentTimeMillis() % 100_000L)
        }

        return AiSkillPlugin(
            id = cleanId,
            name = parsedName,
            description = fields["description"].orEmpty(),
            instructions = body.ifBlank { trimmed },
            limits = LimitExpression.parseList(fields["limits"].orEmpty()),
            avoid = fields["avoid"].orEmpty().split(',', ';').mapNotNull { FoodFlag.fromId(it)?.id }.toSet(),
            reminders = fields["reminders"].orEmpty().split(';', '\n').mapNotNull { CustomReminder.parse(it, "plugin-$cleanId") },
            note = fields["note"].orEmpty(),
            sources = fields["sources"].orEmpty().split(' ', '\n').map { it.trim() }.filter { it.startsWith("https://") },
            catalogId = catalogId,
            version = fields["version"]?.toIntOrNull() ?: 1,
            nameIt = fields["name_it"].orEmpty(),
            descriptionIt = fields["description_it"].orEmpty(),
            noteIt = fields["note_it"].orEmpty()
        )
    }

    /** `key: value` lines; a key with nothing after it takes the `- item` lines below it. */
    private fun readFrontmatter(raw: String): Map<String, String> {
        val out = linkedMapOf<String, String>()
        var openKey: String? = null
        raw.lineSequence().forEach { line ->
            val clean = line.trim()
            val key = clean.substringBefore(':', "").trim().lowercase()
            when {
                clean.startsWith("- ") && openKey != null ->
                    out[openKey!!] = (out[openKey!!].orEmpty() + "\n" + clean.removePrefix("- ").trim().trim('"', '\'')).trim()
                key.isNotEmpty() && key.all { it.isLetter() || it == '_' || it == '-' } -> {
                    val value = clean.substringAfter(':').trim().trim('"', '\'')
                    out[key] = value
                    openKey = key.takeIf { value.isEmpty() }
                }
            }
        }
        return out
    }
}

/** Several plugins switched on at once. */
object SkillStack {
    /** Past this, some AI models start losing track of rules (and each request costs more). */
    const val LONG_TEXT_CHARS = 16_000

    /** Which plugins are on; [legacyActiveId] is the single active one that versions before 1.11.0 saved. */
    fun activeIds(skills: List<AiSkillPlugin>, savedIds: Set<String>?, legacyActiveId: String?): Set<String> {
        val known = skills.map { it.id }.toSet()
        if (savedIds != null) return savedIds intersect known
        return setOfNotNull(legacyActiveId?.takeIf { it in known } ?: skills.firstOrNull()?.id)
    }

    /** The instructions sent to the AI for everything that is switched on. */
    fun combineInstructions(active: List<AiSkillPlugin>): String {
        if (active.isEmpty()) return ""
        if (active.size == 1) return active.single().instructions
        // The user's own files first, since they win over plugins from the list.
        val ordered = active.sortedBy { it.isFromList }
        return buildString {
            append("You follow ${ordered.size} sets of rules at the same time.\n")
            append("- Follow all of them. Where two disagree, follow the stricter one.\n")
            if (ordered.any { !it.isFromList } && ordered.any { it.isFromList }) {
                append("- Rules marked PERSONAL win over the others.\n")
            }
            append("- If two rules can't both be followed, say so in one short line and name them.\n")
            append("- Give one combined answer, not one per set.\n")
            ordered.forEachIndexed { i, skill ->
                append("\n# Rules ${i + 1}: ${skill.name}${if (skill.isFromList) "" else " (PERSONAL)"}\n")
                append(skill.instructions.trim())
                append('\n')
            }
        }.trim()
    }
}
