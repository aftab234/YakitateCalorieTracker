package com.aftab234.yakitate.domain.nutrition

import com.aftab234.yakitate.data.db.FoodLogEntity
import com.aftab234.yakitate.data.vision.PlateEstimateItem
import java.text.Normalizer

/** How the half-way estimate is combined with the first one. */
enum class HalfwayMode {
    /** Mean of the first estimate and the half-way estimate. */
    AVERAGE,

    /** The half-way estimate alone (it saw inside the dish). */
    HALFWAY_ONLY
}

/** One logged entry next to the AI's half-way estimate for it (null when the AI didn't return it). */
data class HalfwayRow(val original: FoodLogEntity, val halfway: PlateEstimateItem?)

/** The half-way answer lined up with the logged entries, plus hidden items the first estimate missed. */
data class HalfwayAlignment(val rows: List<HalfwayRow>, val hiddenExtras: List<PlateEstimateItem>)

/**
 * Half-way accuracy check: after eating about half a dish, a second photo shows the inside
 * (fillings, layers, sauce, oil). The AI re-estimates the whole original portion and the result is
 * averaged with (or replaces) the first estimate.
 */
object HalfwayCheck {

    /** Entries whose amounts came from an AI guess, where a look inside can change the estimate. */
    private val AI_ESTIMATE_ORIGINS = setOf("PLATE_AI", "AI_DESCRIBE", "DISH_GUESS", "AI_SKILL_IMPORT")

    /** Added to an entry's origin once a half-way check was applied to it. */
    private const val CHECKED_SUFFIX = "|HALFWAY"

    /** Origin of hidden items a half-way check added. */
    const val EXTRA_ORIGIN = "HALFWAY_AI"

    fun isAiEstimate(log: FoodLogEntity): Boolean = unmarkedOrigin(log.entryOrigin) in AI_ESTIMATE_ORIGINS

    fun isChecked(log: FoodLogEntity): Boolean =
        log.entryOrigin.endsWith(CHECKED_SUFFIX) || log.entryOrigin == EXTRA_ORIGIN

    /** The origin without the half-way mark, e.g. for copies, which can be checked again. */
    fun unmarkedOrigin(origin: String): String = origin.removeSuffix(CHECKED_SUFFIX)

    /** Marks an entry as half-way checked. Coffee keeps its origin, which drives the caffeine count. */
    fun markChecked(log: FoodLogEntity): FoodLogEntity =
        if (isChecked(log) || log.entryOrigin.startsWith("COFFEE:")) log
        else log.copy(entryOrigin = log.entryOrigin + CHECKED_SUFFIX)

    /** Whether a Diary card should invite a half-way check: an AI estimate logged today, not yet checked. */
    fun shouldSuggest(logs: List<FoodLogEntity>, todayIso: String): Boolean =
        logs.any { it.dateIso == todayIso && isAiEstimate(it) && !isChecked(it) }

    /** Whether a Diary card should show that a half-way check was applied. */
    fun wasApplied(logs: List<FoodLogEntity>): Boolean =
        logs.any { isChecked(it) } && logs.none { isAiEstimate(it) && !isChecked(it) }

    /** The logged entries as per-100 g estimate items, to show the AI what was first estimated. */
    fun firstEstimateItems(logs: List<FoodLogEntity>): List<PlateEstimateItem> = logs.map { log ->
        val per100 = if (log.grams > 0.0) 100.0 / log.grams else 0.0
        PlateEstimateItem(
            name = log.name,
            estimatedGrams = log.grams,
            kcalPer100g = log.kcal * per100,
            proteinPer100g = log.protein * per100,
            carbsPer100g = log.carbs * per100,
            fatPer100g = log.fat * per100,
            fiberPer100g = log.fiber * per100,
            sodiumMgPer100g = log.sodiumMg * per100,
            sugarsPer100g = log.sugars * per100,
            saturatedFatPer100g = log.saturatedFat * per100
        )
    }

    /**
     * Pairs each logged entry with the AI's half-way item: first by shared name words, then by
     * position. Returned items left over are hidden extras, kept only when [allowExtras] (a group).
     */
    fun align(
        originals: List<FoodLogEntity>,
        returned: List<PlateEstimateItem>,
        allowExtras: Boolean
    ): HalfwayAlignment {
        val usable = returned.filter { it.estimatedGrams > 0.0 }
        val used = BooleanArray(usable.size)
        val matches = arrayOfNulls<PlateEstimateItem>(originals.size)

        originals.forEachIndexed { i, original ->
            val wanted = nameTokens(original.name)
            var best = -1
            var bestScore = 0
            usable.forEachIndexed { j, item ->
                if (!used[j]) {
                    val score = (wanted intersect nameTokens(item.name)).size
                    if (score > bestScore) {
                        best = j
                        bestScore = score
                    }
                }
            }
            if (best >= 0) {
                matches[i] = usable[best]
                used[best] = true
            }
        }
        originals.indices.forEach { i ->
            if (matches[i] == null && i < usable.size && !used[i]) {
                matches[i] = usable[i]
                used[i] = true
            }
        }
        // A single dish always takes the AI's main answer, whatever it called it.
        if (originals.size == 1 && matches[0] == null && usable.isNotEmpty()) {
            matches[0] = usable[0]
            used[0] = true
        }

        val extras = if (allowExtras) usable.filterIndexed { j, _ -> !used[j] } else emptyList()
        return HalfwayAlignment(
            rows = originals.mapIndexed { i, original -> HalfwayRow(original, matches[i]) },
            hiddenExtras = extras
        )
    }

    /** The entry with its amounts replaced by the [mode] combination of both estimates. */
    fun merge(original: FoodLogEntity, halfway: PlateEstimateItem?, mode: HalfwayMode): FoodLogEntity {
        if (halfway == null || halfway.estimatedGrams <= 0.0) return original
        fun mix(first: Double, second: Double): Double = when (mode) {
            HalfwayMode.AVERAGE -> (first + second) / 2.0
            HalfwayMode.HALFWAY_ONLY -> second
        }
        val grams = mix(original.grams, halfway.estimatedGrams)
        val gramFactor = if (original.grams > 0.0) grams / original.grams else 1.0
        val second = extraAsLog(halfway, original)
        // Averaging with an unknown 0 would halve the real number, so a known amount beats an unknown one.
        fun mixKnown(key: String): Double? {
            val was = NutrientKnowledge.amountOf(original, key)
            val now = NutrientKnowledge.amountOf(second, key)
            return if (was != null && now != null) mix(was, now) else now ?: was?.times(gramFactor)
        }
        val merged = original.copy(
            grams = grams,
            kcal = mix(original.kcal, halfway.totalKcal),
            protein = mix(original.protein, halfway.totalProtein),
            carbs = mix(original.carbs, halfway.totalCarbs),
            fat = mix(original.fat, halfway.totalFat),
            fiber = mix(original.fiber, halfway.totalFiber),
            extraNutrientsJson = NutrientCatalog.encodeNutrientMap(
                NutrientCatalog.scaleNutrientMap(NutrientCatalog.decodeNutrientMap(original.extraNutrientsJson), gramFactor)
            )
        )
        return NutrientKnowledge.withAmounts(
            merged,
            sugars = mixKnown(NutrientKnowledge.SUGARS),
            saturatedFat = mixKnown(NutrientKnowledge.SATURATED_FAT),
            sodiumMg = mixKnown(NutrientKnowledge.SODIUM)
        )
    }

    /** A hidden item the half-way photo revealed, as a new entry in the same meal as [template]. */
    fun extraAsLog(item: PlateEstimateItem, template: FoodLogEntity): FoodLogEntity = template.copy(
        id = 0,
        foodItemId = null,
        name = item.name,
        grams = item.estimatedGrams,
        kcal = item.totalKcal,
        protein = item.totalProtein,
        carbs = item.totalCarbs,
        fat = item.totalFat,
        fiber = item.totalFiber,
        sugars = item.totalSugars,
        saturatedFat = item.totalSaturatedFat,
        sodiumMg = item.totalSodiumMg,
        salt = NutrientCatalog.sodiumMgToSaltGrams(item.totalSodiumMg),
        extraNutrientsJson = item.knownZerosJson,
        entryOrigin = EXTRA_ORIGIN
    )

    private fun nameTokens(name: String): Set<String> =
        Normalizer.normalize(name.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("""\p{Mn}+"""), "")
            .split(Regex("""[^a-z0-9]+"""))
            .filter { it.length >= 3 }
            .toSet()
}
