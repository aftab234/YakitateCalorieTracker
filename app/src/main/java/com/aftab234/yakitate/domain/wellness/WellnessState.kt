package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.data.db.FoodLogEntity
import com.aftab234.yakitate.domain.nutrition.FlagCertainty
import com.aftab234.yakitate.domain.nutrition.FlaggedFood
import com.aftab234.yakitate.domain.nutrition.FoodFlag
import com.aftab234.yakitate.domain.nutrition.FoodFlags
import com.aftab234.yakitate.domain.nutrition.NutrientKnowledge
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** The user's own settings and every switched-on plugin, combined into what the screens need. */
data class WellnessState(
    val settings: WellnessSettings = WellnessSettings(),
    val activePlugins: List<AiSkillPlugin> = emptyList(),
    val limits: LimitStack = LimitStack(emptyList()),
    val avoid: Set<FoodFlag> = emptySet(),
    val reminders: List<CustomReminder> = emptyList()
) {
    val hideNumbers: Boolean get() = settings.hideNumbers

    /** The daily caffeine limit in force: the user's or a plugin's, else the general 400 mg reference. */
    val caffeineLimitMg: Double
        get() = limits["caffeine_mg"]?.max ?: CoffeeCaffeineCatalog.DAILY_CAFFEINE_LIMIT_MG

    fun warningsFor(food: FlaggedFood): Map<FoodFlag, FlagCertainty> =
        if (avoid.isEmpty()) emptyMap() else food.matching(avoid)

    fun warningsFor(name: String, tags: String = ""): Map<FoodFlag, FlagCertainty> =
        if (avoid.isEmpty()) emptyMap() else warningsFor(FoodFlags.of(name, tags))

    companion object {
        /** Shown as the source of the limits typed in the app. */
        const val OWN_SOURCE = "✎"

        fun build(
            settings: WellnessSettings,
            skills: List<AiSkillPlugin>,
            activeIds: Set<String>,
            kcalTarget: Int,
            weightKg: Double?
        ): WellnessState {
            val active = skills.filter { it.id in activeIds }
            val sources = listOf(LimitSource(OWN_SOURCE, isPersonal = true, limits = settings.limits)) +
                active.map { LimitSource(it.name, isPersonal = !it.isFromList, limits = it.limits) }
            return WellnessState(
                settings = settings,
                activePlugins = active,
                limits = LimitStacker.stack(sources, kcalTarget, weightKg),
                avoid = (settings.avoid + active.flatMap { it.avoid }).mapNotNull { FoodFlag.fromId(it) }.toSet(),
                reminders = settings.reminders +
                    active.flatMap { it.reminders }.map { it.copy(enabled = it.id !in settings.mutedPluginReminders) }
            )
        }
    }
}

/** What "include my day" adds to an AI Skills request. Sent only when the user ticks it. */
object DayContext {
    fun describe(state: WellnessState, logs: List<FoodLogEntity>, waterMl: Int, kcalTarget: Int, now: LocalDateTime): String =
        buildString {
            append("My day so far (${now.format(DateTimeFormatter.ofPattern("EEEE HH:mm", java.util.Locale.ENGLISH))}):\n")
            append("- Calories: ${logs.sumOf { it.kcal }.toInt()} of $kcalTarget kcal\n")
            listOf(
                NutrientKnowledge.PROTEIN, NutrientKnowledge.CARBS, NutrientKnowledge.FAT, NutrientKnowledge.FIBER,
                NutrientKnowledge.SUGARS, NutrientKnowledge.SATURATED_FAT, NutrientKnowledge.SODIUM
            ).forEach { key ->
                val total = NutrientKnowledge.total(logs, key)
                val spec = LimitCatalog.find(key) ?: return@forEach
                append("- ${spec.labelEn}: ")
                append(
                    when {
                        total.isFullyUnknown -> "unknown"
                        total.isComplete -> "${LimitTracker.number(total.amount)} ${spec.unit}"
                        else -> "at least ${LimitTracker.number(total.amount)} ${spec.unit} (${total.unknownEntries} item(s) unknown)"
                    }
                )
                append('\n')
            }
            append("- Water: $waterMl ml\n")
            state.limits.limits.forEach { l ->
                val spec = LimitCatalog.find(l.key) ?: return@forEach
                append("- My daily limit for ${spec.labelEn.lowercase()}: ${LimitTracker.range(l.min, l.max, isItalian = false)} ${spec.unit}\n")
            }
            if (state.avoid.isNotEmpty()) {
                append("- I avoid: ${state.avoid.joinToString { it.labelEn.lowercase() }}\n")
            }
        }.trim()
}
