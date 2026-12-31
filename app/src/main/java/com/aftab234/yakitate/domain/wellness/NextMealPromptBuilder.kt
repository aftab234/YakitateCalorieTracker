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
        val eatenKcalInt = eatenKcal.roundToInt()
        val eatenP = logs.sumOf { it.protein }.roundToInt()
        val eatenC = logs.sumOf { it.carbs }.roundToInt()
        val eatenF = logs.sumOf { it.fat }.roundToInt()
        val eatenFiber = logs.sumOf { it.fiber }.roundToInt()

        val remKcal = goal.kcalTarget - eatenKcalInt
        val overKcal = -remKcal

        val slotName = slotLabel(input.targetSlot, isIt)
        val cuisineLine = cuisineLabel(input.cuisine, isIt)
        val timeText = input.nowTime.format(TIME_FMT)

        val kcalLimit = input.wellness.limits.limits.firstOrNull { it.key == NutrientKnowledge.KCAL }
        val kcalBounds = if (remKcal > 0 && kcalLimit != null && (kcalLimit.min != null || kcalLimit.max != null)) {
            val lo = kcalLimit.min?.let { (it - eatenKcal).roundToInt().coerceAtLeast(0) }
            val hi = kcalLimit.max?.let { (it - eatenKcal).roundToInt().coerceAtLeast(0) }
            when {
                lo != null && hi != null -> " (min $lo–max $hi)"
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
            val summarized = summarizeFoods(logs, isIt)
            sb.append(if (isIt) "Già mangiato oggi: $summarized\n" else "Eaten today: $summarized\n")
        }

        if (remKcal >= 0) {
            if (isIt) {
                sb.append("Calorie oggi: $eatenKcalInt / ${goal.kcalTarget} kcal ($remKcal kcal rimaste$kcalBounds).\n")
            } else {
                sb.append("Calories today: $eatenKcalInt / ${goal.kcalTarget} kcal ($remKcal kcal left$kcalBounds).\n")
            }
        } else {
            if (isIt) {
                sb.append("Calorie oggi: $eatenKcalInt / ${goal.kcalTarget} kcal — GIÀ OLTRE TARGET di $overKcal kcal (0 kcal rimaste).\n")
            } else {
                sb.append("Calories today: $eatenKcalInt / ${goal.kcalTarget} kcal — ALREADY OVER TARGET by $overKcal kcal (0 kcal left).\n")
            }
        }

        val macroBits = mutableListOf(
            formatMacro(if (isIt) "P" else "P", eatenP, goal.proteinTarget, isIt),
            formatMacro(if (isIt) "C" else "C", eatenC, goal.carbsTarget, isIt),
            formatMacro(if (isIt) "G" else "F", eatenF, goal.fatTarget, isIt)
        )
        if (goal.fiberTarget > 0) {
            macroBits.add(formatMacro(if (isIt) "Fibra" else "Fiber", eatenFiber, goal.fiberTarget, isIt))
        }
        sb.append(if (isIt) "Macro: " else "Macros: ")
        sb.append(macroBits.joinToString(", "))
        sb.append(".\n")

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

        if (remKcal >= 0) {
            if (isIt) {
                sb.append("Proponi 1 pasto pratico (più 1 alternativa veloce in testo semplice). Metti SOLO il pasto principale nel blocco Yakitate alla fine.\n")
            } else {
                sb.append("Suggest 1 practical meal (plus 1 quick swap in plain text). Put ONLY the primary meal in the Yakitate summary block at the end.\n")
            }
        } else {
            if (isIt) {
                sb.append("Sono GIÀ oltre il mio obiettivo calorico di oggi — consiglia di evitare altre calorie, oppure proponi solo 1 opzione molto leggera se ho ancora fame (più 1 alternativa veloce in testo semplice). Se proponi un cibo, metti SOLO quell'opzione nel blocco Yakitate alla fine.\n")
            } else {
                sb.append("I am ALREADY over my daily calorie target — recommend skipping extra calories, or suggest only 1 very light/low-cal option if still hungry (plus 1 quick swap in plain text). If suggesting a food, put ONLY that option in the Yakitate summary block at the end.\n")
            }
        }

        if (isIt) {
            sb.append("Formato di output (solo modello — NON è ciò che ho mangiato):\n")
            sb.append("<Nome piatto> <grammi> g: <kcal> kcal, <P> g protein, <C> g carbs, <G> g fat, <fibra> g fiber\n")
            sb.append("Total: <kcal> kcal, <P> g protein, <C> g carbs, <G> g fat, <fibra> g fiber")
        } else {
            sb.append("Output format template (placeholders only — NOT what I ate):\n")
            sb.append("<Dish name> <grams> g: <kcal> kcal, <P> g protein, <C> g carbs, <F> g fat, <fiber> g fiber\n")
            sb.append("Total: <kcal> kcal, <P> g protein, <C> g carbs, <F> g fat, <fiber> g fiber")
        }

        return sb.toString().trim()
    }

    fun systemInstructionsForApi(state: WellnessState): String {
        val base = "You are a practical nutrition assistant. Read the user's eaten-vs-target calories and macros carefully; " +
            "if they are ALREADY OVER their daily calorie target, do NOT tell them they are in a deficit — advise skipping extra calories " +
            "or suggest only a very light option if hungry. Respect daily limits, avoided foods, and requested cuisine (Italian or Indian when asked). " +
            "Never treat output format placeholders as food the user ate. " +
            "Give 1 concise meal idea with grams and 1 short swap in plain text, and put ONLY the primary meal in the final Yakitate summary block."
        val pluginText = SkillStack.combineInstructions(state.activePlugins).trim()
        return if (pluginText.isNotEmpty()) "$base\n\n$pluginText" else base
    }

    private fun formatMacro(label: String, eaten: Int, target: Int, isIt: Boolean): String {
        val diff = target - eaten
        val suffix = if (diff >= 0) {
            if (isIt) "${diff}g rim." else "${diff}g left"
        } else {
            if (isIt) "+${-diff}g oltre" else "+${-diff}g over"
        }
        return "$label ${eaten}/${target}g ($suffix)"
    }

    private fun summarizeFoods(logs: List<FoodLogEntity>, isIt: Boolean): String {
        val formatted = logs.map { "${it.name.trim().substringBefore(" (")} (${it.kcal.roundToInt()} kcal)" }
        return if (formatted.size <= 10) {
            formatted.joinToString(", ")
        } else {
            val rest = logs.drop(9)
            val restKcal = rest.sumOf { it.kcal }.roundToInt()
            val moreWord = if (isIt) "altri" else "more"
            formatted.take(9).joinToString(", ") + " +${rest.size} $moreWord ($restKcal kcal)"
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
