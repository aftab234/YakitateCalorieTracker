package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.data.vision.PlateEstimateItem
import com.aftab234.yakitate.data.vision.PlateVisionResult
import kotlin.math.abs
import kotlin.math.roundToInt

enum class CrossCheckVerdict {
    ALIGNED,
    MODERATE_DIFF,
    LARGE_DIFF
}

data class CrossCheckComparison(
    val primaryLabel: String,
    val primaryKcal: Int,
    val secondaryLabel: String,
    val secondaryKcal: Int,
    val deltaKcal: Int,
    val deltaPct: Int,
    val verdict: CrossCheckVerdict,
    val secondaryItems: List<PlateEstimateItem>,
    val mergedItems: List<PlateEstimateItem>
)

/**
 * Compares Photo Plate AI estimates against a second source:
 * 1) Dual AI (separate Text Description estimation),
 * 2) User note parsed offline against the curated pantry (`NaturalMealParser`), or
 * 3) Local Pantry + Previously Eaten food macros matched item-by-item.
 */
object DualSourceCrossChecker {

    fun buildOfflineCrossCheck(
        aiItems: List<PlateEstimateItem>,
        userNote: String,
        referenceFoods: List<FoodItemEntity>,
        previousFoods: List<PreviousFoodMatch>,
        isItalian: Boolean = false
    ): CrossCheckComparison? {
        if (aiItems.isEmpty()) return null

        // Strategy 1: User typed a text note -> parse offline against local pantry
        if (userNote.isNotBlank()) {
            val clauses = NaturalMealParser.parseSentence(userNote, referenceFoods)
            val matchedFromNote = clauses.mapNotNull { clause ->
                val food = clause.matchedFood ?: return@mapNotNull null
                PlateEstimateItem(
                    name = food.name,
                    estimatedGrams = clause.estimatedGrams,
                    kcalPer100g = food.kcalPer100g,
                    proteinPer100g = food.proteinPer100g,
                    carbsPer100g = food.carbsPer100g,
                    fatPer100g = food.fatPer100g,
                    fiberPer100g = food.fiberPer100g,
                    sodiumMgPer100g = food.sodiumMgPer100g
                )
            }
            if (matchedFromNote.isNotEmpty() && matchedFromNote.sumOf { it.totalKcal } > 0.0) {
                return compareItemLists(
                    primaryLabel = if (isItalian) "Foto + Nota AI" else "Photo + Note AI",
                    primaryItems = aiItems,
                    secondaryLabel = if (isItalian) "Nota (Dispensa Locale)" else "Note (Local Pantry)",
                    secondaryItems = matchedFromNote
                )
            }
        }

        // Strategy 2: Cross-check each AI-named item against Previously Eaten or Curated Pantry
        var anyLocalMatch = false
        val localAlignedItems = aiItems.map { item ->
            val prev = PreviousMealMatcher.findBestMatch(item.name, previousFoods, minScore = 0.55)
            val pantry = if (prev == null) NaturalMealParser.findBestFoodMatch(item.name, referenceFoods) else null
            when {
                prev != null -> {
                    anyLocalMatch = true
                    item.copy(
                        name = prev.name,
                        kcalPer100g = prev.kcalPer100g,
                        proteinPer100g = prev.proteinPer100g,
                        carbsPer100g = prev.carbsPer100g,
                        fatPer100g = prev.fatPer100g,
                        fiberPer100g = prev.fiberPer100g,
                        sodiumMgPer100g = prev.sodiumMgPer100g
                    )
                }
                pantry != null -> {
                    anyLocalMatch = true
                    item.copy(
                        name = pantry.name,
                        kcalPer100g = pantry.kcalPer100g,
                        proteinPer100g = pantry.proteinPer100g,
                        carbsPer100g = pantry.carbsPer100g,
                        fatPer100g = pantry.fatPer100g,
                        fiberPer100g = pantry.fiberPer100g,
                        sodiumMgPer100g = pantry.sodiumMgPer100g
                    )
                }
                else -> item
            }
        }

        if (!anyLocalMatch) return null
        return compareItemLists(
            primaryLabel = if (isItalian) "Stima AI" else "Plate AI",
            primaryItems = aiItems,
            secondaryLabel = if (isItalian) "Dispensa / Storico" else "Pantry / History",
            secondaryItems = localAlignedItems
        )
    }

    fun buildDualAiCrossCheck(
        photoResult: PlateVisionResult,
        textResult: PlateVisionResult,
        isItalian: Boolean = false
    ): CrossCheckComparison {
        return compareItemLists(
            primaryLabel = if (isItalian) "Foto AI (${photoResult.providerUsed.displayName})" else "Photo AI (${photoResult.providerUsed.displayName})",
            primaryItems = photoResult.items,
            secondaryLabel = if (isItalian) "Testo AI (${textResult.providerUsed.displayName})" else "Text AI (${textResult.providerUsed.displayName})",
            secondaryItems = textResult.items
        )
    }

    private fun compareItemLists(
        primaryLabel: String,
        primaryItems: List<PlateEstimateItem>,
        secondaryLabel: String,
        secondaryItems: List<PlateEstimateItem>
    ): CrossCheckComparison {
        val primaryKcal = primaryItems.sumOf { it.totalKcal }.roundToInt()
        val secondaryKcal = secondaryItems.sumOf { it.totalKcal }.roundToInt()
        val deltaKcal = abs(primaryKcal - secondaryKcal)
        val base = maxOf(primaryKcal, secondaryKcal, 1)
        val deltaPct = ((deltaKcal.toDouble() / base.toDouble()) * 100.0).roundToInt()
        val verdict = when {
            deltaPct <= 15 -> CrossCheckVerdict.ALIGNED
            deltaPct <= 30 -> CrossCheckVerdict.MODERATE_DIFF
            else -> CrossCheckVerdict.LARGE_DIFF
        }

        val usedSecondaryIndices = mutableSetOf<Int>()
        val merged = mutableListOf<PlateEstimateItem>()

        for (pItem in primaryItems) {
            val matchIdx = findFuzzySecondaryIndex(pItem.name, secondaryItems, usedSecondaryIndices)
            if (matchIdx != null) {
                usedSecondaryIndices.add(matchIdx)
                val sItem = secondaryItems[matchIdx]
                merged += PlateEstimateItem(
                    name = pItem.name,
                    estimatedGrams = (pItem.estimatedGrams + sItem.estimatedGrams) / 2.0,
                    kcalPer100g = (pItem.kcalPer100g + sItem.kcalPer100g) / 2.0,
                    proteinPer100g = (pItem.proteinPer100g + sItem.proteinPer100g) / 2.0,
                    carbsPer100g = (pItem.carbsPer100g + sItem.carbsPer100g) / 2.0,
                    fatPer100g = (pItem.fatPer100g + sItem.fatPer100g) / 2.0,
                    fiberPer100g = (pItem.fiberPer100g + sItem.fiberPer100g) / 2.0,
                    sodiumMgPer100g = (pItem.sodiumMgPer100g + sItem.sodiumMgPer100g) / 2.0
                )
            } else {
                merged += pItem
            }
        }
        secondaryItems.forEachIndexed { idx, sItem ->
            if (idx !in usedSecondaryIndices) {
                merged += sItem
            }
        }

        return CrossCheckComparison(
            primaryLabel = primaryLabel,
            primaryKcal = primaryKcal,
            secondaryLabel = secondaryLabel,
            secondaryKcal = secondaryKcal,
            deltaKcal = deltaKcal,
            deltaPct = deltaPct,
            verdict = verdict,
            secondaryItems = secondaryItems,
            mergedItems = merged
        )
    }

    private fun findFuzzySecondaryIndex(
        name: String,
        candidates: List<PlateEstimateItem>,
        usedIndices: Set<Int>
    ): Int? {
        val normA = normalizeTokens(name)
        if (normA.isEmpty()) return null
        var bestIdx: Int? = null
        var bestScore = 0.0
        candidates.forEachIndexed { idx, cand ->
            if (idx in usedIndices) return@forEachIndexed
            val normB = normalizeTokens(cand.name)
            if (normB.isEmpty()) return@forEachIndexed
            val inter = normA.intersect(normB).size
            if (inter == 0) return@forEachIndexed
            val score = (2.0 * inter) / (normA.size + normB.size).toDouble()
            if (score >= 0.4 && score > bestScore) {
                bestScore = score
                bestIdx = idx
            }
        }
        return bestIdx
    }

    private fun normalizeTokens(raw: String): Set<String> =
        raw.lowercase()
            .replace(Regex("""[^a-z0-9àèéìòù\s]"""), " ")
            .split(' ')
            .filter { it.length > 2 }
            .toSet()
}
