package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.data.db.FoodLogEntity
import com.aftab234.yakitate.data.db.MealSlot
import com.aftab234.yakitate.domain.nutrition.NutrientKnowledge
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** Cuisine preference for the next-meal suggestion prompt. */
enum class NextMealCuisine {
    ANY,
    ITALIAN,
    INDIAN
}

/** Everything needed to build a concise next-meal prompt or API request. */
data class NextMealPromptInput(
    val targetSlot: MealSlot,
    val nowTime: LocalTime,
    val logs: List<FoodLogEntity>,
    val goal: DailyGoalEntity,
    val wellness: WellnessState,
    val waterMl: Int,
    val cuisine: NextMealCuisine = NextMealCuisine.ANY,
    val note: String = "",
    val includePluginRules: Boolean = false,
    val isItalian: Boolean = false
)

/**
 * Builds a short, copy-pastable Gemini prompt (or BYOK API prompt) grounded in today's logged
 * meals, remaining kcal/macro budget, honest `>=` nutrient headroom, active limits, and optional
 * cuisine preference (Italian / Indian / Either).
 */
object NextMealPromptBuilder {

    private val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)

    fun buildPrompt(input: NextMealPromptInput): String {
        val isIt = input.isItalian
        val logs = input.logs
        val goal = input.goal
        val eatenKcal = logs.sumOf { it.kcal }
        val eatenP = logs.sumOf { it.protein }
        val eatenC = logs.sumOf { it.carbs }
        val eatenF = logs.sumOf { it.fat }
        val eatenFiber = logs.sumOf { it.fiber }

        val remKcal = (goal.kcalTarget - eatenKcal).roundToInt()
        val remP = (goal.proteinTarget - eatenP).roundToInt()
        val remC = (goal.carbsTarget - eatenC).roundToInt()
        val remF = (goal.fatTarget - eatenF).roundToInt()
        val remFiber = if (goal.fiberTarget > 0) (goal.fiberTarget - eatenFiber).roundToInt() else null

        val slotName = slotLabel(input.targetSlot, isIt)
        val cuisineLine = cuisineLabel(input.cuisine, isIt)
        val timeText = input.nowTime.format(TIME_FMT)

        val kcalLimit = input.wellness.limits.limits.firstOrNull { it.key == NutrientKnowledge.KCAL }
        val kcalBounds = if (kcalLimit != null && (kcalLimit.min != null || kcalLimit.max != null)) {
            val lo = kcalLimit.min?.let { (it - eatenKcal).roundToInt().coerceAtLeast(0) }
            val hi = kcalLimit.max?.let { (it - eatenKcal).roundToInt().coerceAtLeast(0) }
            when {
                lo != null && hi != null -> if (isIt) " (min $lo–max $hi)" else " (min $lo–max $hi)"
                lo != null -> " (min $lo)"
                hi != null -> " (max $hi)"
                else -> ""
            }
        } else {
            ""
        }

        val sb = StringBuilder()
        if (isIt) {
            sb.append("Suggeriscimi la mia prossima $slotName (ore $timeText). Cucina: $cuisineLine.\n")
        } else {
            sb.append("Suggest my next meal: $slotName (time $timeText). Cuisine: $cuisineLine.\n")
        }

        if (logs.isEmpty()) {
            sb.append(if (isIt) "Già mangiato oggi: nulla ancora.\n" else "Eaten today: nothing yet.\n")
        } else {
            val summarized = summarizeFoods(logs)
            sb.append(if (isIt) "Già mangiato oggi: $summarized\n" else "Eaten today: $summarized\n")
        }

        val kcalLeftPart = if (remKcal >= 0) "$remKcal kcal left$kcalBounds" else "${-remKcal} kcal over target$kcalBounds"
        val kcalLeftPartIt = if (remKcal >= 0) "$remKcal kcal rimaste$kcalBounds" else "${-remKcal} kcal oltre target$kcalBounds"
        val fiberPart = remFiber?.let { if (it >= 0) ", fibra ${it}g" else ", fibra +${-it}g" } ?: ""
        val fiberPartEn = remFiber?.let { if (it >= 0) ", ${it}g fiber" else ", fiber +${-it}g" } ?: ""
        if (isIt) {
            sb.append("Budget rimasto: $kcalLeftPartIt · ${remP}g P, ${remC}g C, ${remF}g G$fiberPart.\n")
        } else {
            sb.append("Remaining: $kcalLeftPart · ${remP}g P, ${remC}g C, ${remF}g F$fiberPartEn.\n")
        }

        // Honest headroom for sugars, sat. fat, and sodium (marks `>=` when entries lack values).
        val headroomBits = mutableListOf<String>()
        listOf(
            NutrientKnowledge.SUGARS,
            NutrientKnowledge.SATURATED_FAT,
            NutrientKnowledge.SODIUM
        ).forEach { key ->
            val spec = LimitCatalog.find(key) ?: return@forEach
            val total = NutrientKnowledge.total(logs, key)
            val limitMax = input.wellness.limits.limits.firstOrNull { it.key == key }?.max
            if (total.isFullyUnknown && limitMax == null) return@forEach
            val label = if (isIt) spec.labelIt else spec.labelEn
            val prefix = if (!total.isComplete && total.amount > 0.0) ">=" else ""
            val valText = if (total.isFullyUnknown) "?" else "$prefix${LimitTracker.number(total.amount)}"
            val piece = if (limitMax != null) {
                "$label $valText/${LimitTracker.number(limitMax)} ${spec.unit}"
            } else {
                "$label $valText ${spec.unit}"
            }
            headroomBits.add(piece)
        }
        val caffeineTotal = CoffeeCaffeineCatalog.summarizeTodayCoffeeLogs(logs).totalCaffeineMg
        val caffeineLimitMax = input.wellness.limits.limits.firstOrNull { it.key == "caffeine_mg" }?.max
        if (caffeineTotal > 0.0 || caffeineLimitMax != null) {
            val cafLabel = if (isIt) "Caffeina" else "Caffeine"
            val cafMax = caffeineLimitMax ?: 400.0
            headroomBits.add("$cafLabel ${LimitTracker.number(caffeineTotal)}/${LimitTracker.number(cafMax)} mg")
        }
        if (headroomBits.isNotEmpty()) {
            sb.append(if (isIt) "Oggi: " else "So far: ")
            sb.append(headroomBits.joinToString(" · "))
            sb.append('\n')
        }

        if (input.wellness.settings.waterTrackingEnabled) {
            val targetMl = goal.waterTargetMl
            if (isIt) {
                sb.append("Acqua: ${input.waterMl}/$targetMl ml.\n")
            } else {
                sb.append("Water: ${input.waterMl}/$targetMl ml.\n")
            }
        }

        val extraLimits = input.wellness.limits.limits.filterNot {
            it.key in setOf(
                NutrientKnowledge.KCAL,
                NutrientKnowledge.PROTEIN,
                NutrientKnowledge.CARBS,
                NutrientKnowledge.FAT,
                NutrientKnowledge.FIBER,
                NutrientKnowledge.SUGARS,
                NutrientKnowledge.SATURATED_FAT,
                NutrientKnowledge.SODIUM,
                "caffeine_mg"
            )
        }
        if (extraLimits.isNotEmpty()) {
            val text = extraLimits.joinToString(", ") { l ->
                val spec = LimitCatalog.find(l.key)
                val name = spec?.let { if (isIt) it.labelIt else it.labelEn } ?: l.key
                "$name ${LimitTracker.range(l.min, l.max, isIt)} ${spec?.unit.orEmpty()}".trim()
            }
            sb.append(if (isIt) "Altri limiti: $text.\n" else "Other limits: $text.\n")
        }

        if (input.wellness.avoid.isNotEmpty()) {
            val flags = input.wellness.avoid.joinToString(", ") {
                (if (isIt) it.labelIt else it.labelEn).lowercase(Locale.ROOT)
            }
            sb.append(if (isIt) "Evita: $flags.\n" else "Avoid: $flags.\n")
        }

        val cleanNote = input.note.trim()
        if (cleanNote.isNotEmpty()) {
            sb.append(if (isIt) "Nota: $cleanNote\n" else "Note: $cleanNote\n")
        }

        if (input.includePluginRules && input.wellness.activePlugins.isNotEmpty()) {
            val rules = SkillStack.combineInstructions(input.wellness.activePlugins).trim()
            if (rules.isNotEmpty()) {
                val compact = if (rules.length > 900) rules.take(900) + "…" else rules
                sb.append(if (isIt) "Regole attive:\n$compact\n" else "Active rules:\n$compact\n")
            }
        }

        if (isIt) {
            sb.append("Proponi 1 pasto pratico (più 1 alternativa veloce). Termina con il blocco Yakitate, una riga per piatto:\n")
            sb.append("Piatto 150 g: 240 kcal, 20 g protein, 18 g carbs, 8 g fat, 4 g fiber\n")
            sb.append("Total: ...")
        } else {
            sb.append("Suggest 1 practical meal (plus 1 quick swap). End with the Yakitate summary block, one line per dish:\n")
            sb.append("Dish 150 g: 240 kcal, 20 g protein, 18 g carbs, 8 g fat, 4 g fiber\n")
            sb.append("Total: ...")
        }

        return sb.toString().trim()
    }

    fun systemInstructionsForApi(state: WellnessState): String {
        val base = "You are a practical nutrition assistant. Respect the user's remaining kcal/macro budget, " +
            "daily limits, avoided foods, and requested cuisine (Italian or Indian when asked). " +
            "Give 1 concise meal idea with grams and 1 short swap. Always end with the exact single-line " +
            "Yakitate summary block (`Dish 150 g: 240 kcal, 20 g protein, 18 g carbs, 8 g fat, 4 g fiber`) " +
            "followed by `Total: ...` matching the sum of the dish lines."
        val pluginText = SkillStack.combineInstructions(state.activePlugins).trim()
        return if (pluginText.isNotEmpty()) "$base\n\n$pluginText" else base
    }

    private fun summarizeFoods(logs: List<FoodLogEntity>): String {
        val grouped = logs.map { "${it.name.trim().substringBefore(" (")} (${it.kcal.roundToInt()})" }
        return if (grouped.size <= 6) {
            grouped.joinToString(", ")
        } else {
            grouped.take(5).joinToString(", ") + " +${grouped.size - 5}"
        }
    }

    private fun slotLabel(slot: MealSlot, isIt: Boolean): String = when (slot) {
        MealSlot.BREAKFAST -> if (isIt) "Colazione" else "Breakfast"
        MealSlot.LUNCH -> if (isIt) "Pranzo" else "Lunch"
        MealSlot.SNACK -> if (isIt) "Spuntino" else "Snack"
        MealSlot.DINNER -> if (isIt) "Cena" else "Dinner"
        MealSlot.BEVERAGES -> if (isIt) "Bevanda" else "Beverage"
    }

    private fun cuisineLabel(cuisine: NextMealCuisine, isIt: Boolean): String = when (cuisine) {
        NextMealCuisine.ANY -> if (isIt) "Italiana o Indiana (libera)" else "Italian or Indian (either)"
        NextMealCuisine.ITALIAN -> if (isIt) "Italiana" else "Italian"
        NextMealCuisine.INDIAN -> if (isIt) "Indiana" else "Indian"
    }
}
