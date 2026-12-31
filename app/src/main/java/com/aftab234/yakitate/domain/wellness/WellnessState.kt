package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.data.db.FoodLogEntity
import com.aftab234.yakitate.domain.nutrition.FlagCertainty
import com.aftab234.yakitate.domain.nutrition.FlaggedFood
import com.aftab234.yakitate.domain.nutrition.FoodFlag
import com.aftab234.yakitate.domain.nutrition.FoodFlags
import com.aftab234.yakitate.domain.nutrition.NutrientKnowledge
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/** The user's own settings and every switched-on plugin, combined into what the screens need. */
data class WellnessState(
    val settings: WellnessSettings = WellnessSettings(),
    val activePlugins: List<AiSkillPlugin> = emptyList(),
    val limits: LimitStack = LimitStack(emptyList()),
    val avoid: Set<FoodFlag> = emptySet(),
    val reminders: List<CustomReminder> = emptyList()
) {
    val hideNumbers: Boolean get() = settings.hideNumbers

    /** Effective daily calorie minimum from personal limits, plugins, or the daily weight-goal target. */
    val calorieMinKcal: Int?
        get() = limits[NutrientKnowledge.KCAL]?.min?.roundToInt()?.takeIf { it > 0 }

    /** The daily caffeine limit in force: the user's or a plugin's, else the general 400 mg reference. */
    val caffeineLimitMg: Double
        get() = limits["caffeine_mg"]?.max ?: CoffeeCaffeineCatalog.DAILY_CAFFEINE_LIMIT_MG

    fun isPersonalSource(source: String?): Boolean =
        source == OWN_SOURCE || (source != null && activePlugins.any { !it.isFromList && it.name == source })

    /**
     * Applies personal and plugin daily limits onto [goal] so the Home gauge, macro tiles,
     * hydration card, companion, planner, calendar, insights, and widget stay in sync with **Your limits**.
     * When a user sets a calorie max above their daily weight-goal target without setting a min,
     * the weight-goal target becomes the minimum ([GOAL_TARGET_SOURCE]) without inflating the max.
     */
    fun applyLimitsToGoal(goal: DailyGoalEntity): DailyGoalEntity = goal.copy(
        kcalTarget = resolveKcalTarget(goal.kcalTarget, limits[NutrientKnowledge.KCAL]),
        proteinTarget = resolveFloorNutrient(goal.proteinTarget, limits[NutrientKnowledge.PROTEIN]),
        carbsTarget = resolveCapNutrient(goal.carbsTarget, limits[NutrientKnowledge.CARBS]),
        fatTarget = resolveCapNutrient(goal.fatTarget, limits[NutrientKnowledge.FAT]),
        fiberTarget = resolveFloorNutrient(goal.fiberTarget, limits[NutrientKnowledge.FIBER]),
        waterTargetMl = resolveFloorNutrient(goal.waterTargetMl, limits[NutrientKnowledge.WATER])
    )

    private fun resolveKcalTarget(baseKcal: Int, limit: StackedLimit?): Int {
        if (limit == null) return baseKcal
        val maxVal = limit.max?.roundToInt()?.takeIf { it > 0 }
        val minVal = limit.min?.roundToInt()?.takeIf { it > 0 }
        return when {
            maxVal != null && isPersonalSource(limit.maxFrom) -> maxVal.coerceAtLeast(1)
            maxVal != null && !limit.isConflict -> minOf(baseKcal, maxVal).coerceAtLeast(1)
            minVal != null && limit.minFrom != GOAL_TARGET_SOURCE && isPersonalSource(limit.minFrom) -> maxOf(baseKcal, minVal)
            minVal != null && limit.minFrom != GOAL_TARGET_SOURCE && !limit.isConflict -> maxOf(baseKcal, minVal)
            else -> baseKcal
        }
    }

    private fun resolveCapNutrient(base: Int, limit: StackedLimit?): Int {
        if (limit == null) return base
        val maxVal = limit.max?.roundToInt()?.takeIf { it > 0 }
        val minVal = limit.min?.roundToInt()?.takeIf { it > 0 }
        return when {
            maxVal != null && isPersonalSource(limit.maxFrom) -> maxVal
            maxVal != null && !limit.isConflict -> minOf(base, maxVal)
            minVal != null && isPersonalSource(limit.minFrom) -> maxOf(base, minVal)
            minVal != null && !limit.isConflict -> maxOf(base, minVal)
            else -> base
        }
    }

    private fun resolveFloorNutrient(base: Int, limit: StackedLimit?): Int {
        if (limit == null) return base
        val minVal = limit.min?.roundToInt()?.takeIf { it > 0 }
        val maxVal = limit.max?.roundToInt()?.takeIf { it > 0 }
        return when {
            minVal != null && isPersonalSource(limit.minFrom) -> minVal
            minVal != null && !limit.isConflict -> maxOf(base, minVal)
            maxVal != null && isPersonalSource(limit.maxFrom) -> maxVal
            maxVal != null && !limit.isConflict -> minOf(base, maxVal)
            else -> base
        }
    }

    fun warningsFor(food: FlaggedFood): Map<FoodFlag, FlagCertainty> =
        if (avoid.isEmpty()) emptyMap() else food.matching(avoid)

    fun warningsFor(name: String, tags: String = ""): Map<FoodFlag, FlagCertainty> =
        if (avoid.isEmpty()) emptyMap() else warningsFor(FoodFlags.of(name, tags))

    companion object {
        /** Shown as the source of the limits typed in the app. */
        const val OWN_SOURCE = "✎"

        /** Shown as the source when the calculated weight-goal daily target acts as the calorie minimum. */
        const val GOAL_TARGET_SOURCE = "🎯"

        fun build(
            settings: WellnessSettings,
            skills: List<AiSkillPlugin>,
            activeIds: Set<String>,
            kcalTarget: Int,
            weightKg: Double?
        ): WellnessState {
            val active = skills.filter { it.id in activeIds }
            val baseSources = listOf(LimitSource(OWN_SOURCE, isPersonal = true, limits = settings.limits, tier = LimitTier.OWN_LIMITS)) +
                active.map {
                    LimitSource(
                        it.name,
                        isPersonal = !it.isFromList,
                        limits = it.limits,
                        tier = if (it.isFromList) LimitTier.CATALOG_PLUGIN else LimitTier.IMPORTED_FILE
                    )
                }

            val preStack = LimitStacker.stack(baseSources, kcalTarget, weightKg)
            val preKcalLimit = preStack[NutrientKnowledge.KCAL]
            val prePersonal: (String?) -> Boolean = { src ->
                src == OWN_SOURCE || (src != null && active.any { !it.isFromList && it.name == src })
            }
            val effectiveBaseKcal = when {
                preKcalLimit?.max != null && preKcalLimit.max > 0.0 && prePersonal(preKcalLimit.maxFrom) ->
                    preKcalLimit.max.roundToInt().coerceAtLeast(1)
                preKcalLimit?.max != null && preKcalLimit.max > 0.0 && !preKcalLimit.isConflict ->
                    minOf(kcalTarget, preKcalLimit.max.roundToInt()).coerceAtLeast(1)
                preKcalLimit?.min != null && preKcalLimit.min > 0.0 && !preKcalLimit.isConflict ->
                    maxOf(kcalTarget, preKcalLimit.min.roundToInt())
                else -> kcalTarget
            }

            val useGoalAsCalorieMin = preKcalLimit != null &&
                preKcalLimit.min == null &&
                preKcalLimit.max != null &&
                kcalTarget > 0 &&
                preKcalLimit.max > kcalTarget + 0.5

            val allSources = if (useGoalAsCalorieMin) {
                baseSources + LimitSource(
                    GOAL_TARGET_SOURCE,
                    isPersonal = false,
                    limits = listOf(NutrientLimit(NutrientKnowledge.KCAL, min = kcalTarget.toDouble())),
                    tier = LimitTier.DAILY_TARGET
                )
            } else {
                baseSources
            }

            return WellnessState(
                settings = settings,
                activePlugins = active,
                limits = LimitStacker.stack(allSources, effectiveBaseKcal, weightKg),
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
            val eatenKcal = logs.sumOf { it.kcal }.toInt()
            val diff = kcalTarget - eatenKcal
            val kcalNote = if (diff >= 0) "$diff kcal left" else "ALREADY OVER TARGET by ${-diff} kcal"
            append("- Calories: $eatenKcal of $kcalTarget kcal ($kcalNote)\n")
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
            if (state.settings.waterTrackingEnabled) {
                append("- Water: $waterMl ml\n")
            }
            state.limits.limits.forEach { l ->
                val spec = LimitCatalog.find(l.key) ?: return@forEach
                append("- My daily limit for ${spec.labelEn.lowercase()}: ${LimitTracker.range(l.min, l.max, isItalian = false)} ${spec.unit}\n")
            }
            if (state.avoid.isNotEmpty()) {
                append("- I avoid: ${state.avoid.joinToString { it.labelEn.lowercase() }}\n")
            }
        }.trim()
}
