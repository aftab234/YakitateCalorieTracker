package com.aftab234.yakitate.domain.wellness

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The app's own list of plugins: bundled with the app, plus any newer ones published on the website. */
object PluginCatalog {
    const val ASSET_DIR = "plugins"

    @Serializable
    private data class PublishedList(val plugins: List<String> = emptyList())

    private val json = Json { ignoreUnknownKeys = true }

    /** Null when the file has no `id:`, so a stray file can't end up in the list. */
    fun parse(markdown: String): AiSkillPlugin? {
        val plugin = AiSkillParser.parseMarkdown(markdown)
        return plugin.takeIf { it.catalogId.isNotBlank() && it.instructions.isNotBlank() }
    }

    /** The website's file: every plugin's full text in one list, so asking for it never says which one interests you. */
    fun parsePublished(raw: String): List<AiSkillPlugin> =
        json.decodeFromString<PublishedList>(raw).plugins.mapNotNull { parse(it) }

    /** One entry per plugin, newest version, in the order they were bundled. */
    fun merge(bundled: List<AiSkillPlugin>, published: List<AiSkillPlugin>): List<AiSkillPlugin> {
        val best = linkedMapOf<String, AiSkillPlugin>()
        (bundled + published).forEach { p ->
            val known = best[p.catalogId]
            if (known == null || p.version > known.version) best[p.catalogId] = p
        }
        return best.values.toList()
    }
}
