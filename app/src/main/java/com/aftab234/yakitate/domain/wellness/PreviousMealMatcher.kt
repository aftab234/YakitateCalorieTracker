package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.data.db.FoodLogEntity
import com.aftab234.yakitate.domain.nutrition.NutrientCatalog
import com.aftab234.yakitate.domain.nutrition.NutrientKnowledge

data class PreviousFoodMatch(
    val name: String,
    val typicalGrams: Double,
    val kcalPer100g: Double,
    val proteinPer100g: Double,
    val carbsPer100g: Double,
    val fatPer100g: Double,
    val fiberPer100g: Double,
    val sodiumMgPer100g: Double,
    val timesEaten: Int,
    val lastDateIso: String,
    /** Null when the earlier entry didn't know them. */
    val sugarsPer100g: Double? = null,
    val saturatedFatPer100g: Double? = null,
    val knownSodiumMgPer100g: Double? = sodiumMgPer100g.takeIf { it > 0.0 },
    /** Vitamins, minerals, caffeine… per 100 g. */
    val extrasPer100g: Map<String, Double> = emptyMap()
)

/**
 * Deduplicates historical [FoodLogEntity] records into per-100g food profiles and
 * fuzzy-matches new AI estimates or manual queries against previously eaten foods.
 */
object PreviousMealMatcher {

    private val stopWords = setOf(
        "with", "and", "con", "e", "di", "del", "della", "dei", "delle", "al", "alla", "in", "a"
    )

    fun buildHistory(logs: List<FoodLogEntity>): List<PreviousFoodMatch> {
        val validLogs = logs.filter { it.name.isNotBlank() && it.grams > 0.0 }
        if (validLogs.isEmpty()) return emptyList()

        val sortedDesc = validLogs.sortedByDescending { it.loggedAtEpochMs }
        val grouped = sortedDesc.groupBy { normalizeName(it.name) }
            .filterKeys { it.isNotBlank() }

        return grouped.values.map { entries ->
            val latest = entries.first()
            val grams = latest.grams.coerceAtLeast(1.0)
            val factor = 100.0 / grams
            val sodiumMgTotal = if (latest.sodiumMg > 0.0) latest.sodiumMg else latest.salt * 400.0
            PreviousFoodMatch(
                name = latest.name.trim(),
                typicalGrams = grams,
                kcalPer100g = (latest.kcal * factor).coerceAtLeast(0.0),
                proteinPer100g = (latest.protein * factor).coerceAtLeast(0.0),
                carbsPer100g = (latest.carbs * factor).coerceAtLeast(0.0),
                fatPer100g = (latest.fat * factor).coerceAtLeast(0.0),
                fiberPer100g = (latest.fiber * factor).coerceAtLeast(0.0),
                sodiumMgPer100g = (sodiumMgTotal * factor).coerceAtLeast(0.0),
                timesEaten = entries.size,
                lastDateIso = latest.dateIso,
                sugarsPer100g = NutrientKnowledge.amountOf(latest, NutrientKnowledge.SUGARS)?.times(factor),
                saturatedFatPer100g = NutrientKnowledge.amountOf(latest, NutrientKnowledge.SATURATED_FAT)?.times(factor),
                knownSodiumMgPer100g = NutrientKnowledge.amountOf(latest, NutrientKnowledge.SODIUM)?.times(factor),
                extrasPer100g = NutrientCatalog.scaleNutrientMap(NutrientCatalog.decodeNutrientMap(latest.extraNutrientsJson), factor)
            )
        }
    }

    fun findBestMatch(
        queryName: String,
        history: List<PreviousFoodMatch>,
        minScore: Double = 0.55
    ): PreviousFoodMatch? {
        val normQuery = normalizeName(queryName)
        if (normQuery.isBlank() || history.isEmpty()) return null
        val queryTokens = tokenize(normQuery)
        if (queryTokens.isEmpty()) return null

        var bestMatch: PreviousFoodMatch? = null
        var bestScore = 0.0

        for (candidate in history) {
            val normCandidate = normalizeName(candidate.name)
            if (normCandidate.isBlank()) continue
            val candTokens = tokenize(normCandidate)
            if (candTokens.isEmpty()) continue

            val score = when {
                normCandidate == normQuery -> 1.0
                normCandidate.contains(normQuery) || normQuery.contains(normCandidate) -> {
                    val shorter = minOf(normCandidate.length, normQuery.length).toDouble()
                    val longer = maxOf(normCandidate.length, normQuery.length).toDouble().coerceAtLeast(1.0)
                    0.75 + 0.2 * (shorter / longer)
                }
                else -> {
                    val intersection = queryTokens.intersect(candTokens).size
                    if (intersection == 0) {
                        0.0
                    } else {
                        // Dice coefficient favors matching multi-word dish names fairly
                        (2.0 * intersection) / (queryTokens.size + candTokens.size).toDouble()
                    }
                }
            }

            val isBetter = score > bestScore + 1e-6 ||
                (kotlin.math.abs(score - bestScore) <= 1e-6 &&
                    candidate.timesEaten > (bestMatch?.timesEaten ?: 0))

            if (score >= minScore && isBetter) {
                bestScore = score
                bestMatch = candidate
            }
        }
        return bestMatch
    }

    fun searchHistory(
        query: String,
        history: List<PreviousFoodMatch>,
        limit: Int = 5
    ): List<PreviousFoodMatch> {
        if (history.isEmpty()) return emptyList()
        val normQuery = normalizeName(query)
        if (normQuery.isBlank()) {
            return history.take(limit)
        }
        val queryTokens = tokenize(normQuery)
        return history.mapNotNull { item ->
            val normItem = normalizeName(item.name)
            val itemTokens = tokenize(normItem)
            val score = when {
                normItem == normQuery -> 3.0
                normItem.contains(normQuery) -> 2.0
                queryTokens.isNotEmpty() && queryTokens.all { qt ->
                    itemTokens.any { it.contains(qt) || qt.contains(it) }
                } -> 1.5
                queryTokens.intersect(itemTokens).isNotEmpty() -> {
                    val inter = queryTokens.intersect(itemTokens).size
                    inter.toDouble() / queryTokens.size.coerceAtLeast(1)
                }
                else -> 0.0
            }
            if (score >= 0.5) item to score else null
        }.sortedWith(
            compareByDescending<Pair<PreviousFoodMatch, Double>> { it.second }
                .thenByDescending { it.first.timesEaten }
        ).take(limit).map { it.first }
    }

    private fun normalizeName(raw: String): String =
        raw.lowercase()
            .replace(Regex("""\([^)]*\)"""), " ")
            .replace(Regex("""[^a-z0-9àèéìòù\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

    private fun tokenize(normalized: String): Set<String> =
        normalized.split(" ")
            .asSequence()
            .map { it.trim() }
            .filter { it.length > 1 && it !in stopWords }
            .toSet()
}
