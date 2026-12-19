package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.data.db.FoodItemEntity

data class ParsedMealClause(
    val rawText: String,
    val quantity: Double,
    val explicitGrams: Double?,
    val queryText: String,
    val matchedFood: FoodItemEntity?,
    val estimatedGrams: Double
)

object NaturalMealParser {

    /**
     * A comma that separates foods in a list. A comma between two digits is a decimal comma
     * ("82,5 g", "1,5 pizze") and never splits.
     */
    const val LIST_COMMA = """(?:,(?!\d)|(?<!\d),)"""

    private val numberWords = mapOf(
        "half" to 0.5,
        "mezza" to 0.5,
        "mezzo" to 0.5,
        "a" to 1.0,
        "an" to 1.0,
        "one" to 1.0,
        "un" to 1.0,
        "una" to 1.0,
        "uno" to 1.0,
        "two" to 2.0,
        "due" to 2.0,
        "three" to 3.0,
        "tre" to 3.0,
        "four" to 4.0,
        "quattro" to 4.0,
        "five" to 5.0,
        "cinque" to 5.0
    )

    private val leadFillerRegex = Regex(
        """^(i\s+just\s+ate|i\s+had|i\s+ate|just\s+had|ho\s+mangiato|pranzo\s*:?|cena\s*:?|colazione\s*:?)\s+""",
        RegexOption.IGNORE_CASE
    )
    private val gramUnitRegex = Regex(
        """^(\d+(?:[.,]\d+)?)\s*(g|gr|gram|grams|grammi|ml|millilitri)\b(?:\s+(?:of|di)\b)?\s*(.+)$""",
        RegexOption.IGNORE_CASE
    )
    private val leadingNumRegex = Regex("""^(\d+(?:[.,]\d+)?)\s*(?:x\s*)?(.+)$""", RegexOption.IGNORE_CASE)
    private val splitClauseRegex = Regex("""(?:\s*(?:[+;\n]|$LIST_COMMA)\s*|\s+(?:and|with|plus|e|con)\s+)""", RegexOption.IGNORE_CASE)
    private val stripPrepWords = setOf("of", "di", "da", "al", "alla", "all", "del", "della", "the", "my", "fresh", "warm")

    fun parseSentence(input: String, catalog: List<FoodItemEntity>): List<ParsedMealClause> {
        val cleaned = input.trim().replace(leadFillerRegex, "").trim()
        if (cleaned.isEmpty()) return emptyList()

        return cleaned.split(splitClauseRegex)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { rawClause -> parseClause(rawClause, catalog) }
    }

    fun parseClause(rawClause: String, catalog: List<FoodItemEntity>): ParsedMealClause {
        var working = rawClause.trim()
        var quantity = 1.0
        var explicitGrams: Double? = null

        val gramMatch = gramUnitRegex.matchEntire(working)
        if (gramMatch != null) {
            explicitGrams = gramMatch.groupValues[1].replace(',', '.').toDoubleOrNull()?.coerceAtLeast(1.0)
            working = gramMatch.groupValues[3].trim()
        } else {
            val numMatch = leadingNumRegex.matchEntire(working)
            if (numMatch != null) {
                quantity = numMatch.groupValues[1].replace(',', '.').toDoubleOrNull()?.coerceIn(0.1, 20.0) ?: 1.0
                working = numMatch.groupValues[2].trim()
            } else {
                val firstSpace = working.indexOf(' ')
                if (firstSpace > 0) {
                    val firstWord = working.substring(0, firstSpace).lowercase()
                    val mapped = numberWords[firstWord]
                    if (mapped != null) {
                        quantity = mapped
                        working = working.substring(firstSpace + 1).trim()
                    }
                }
            }
        }

        // Handle secondary "(150g)" or trailing weight hint like "chicken breast 180g"
        val trailingGramRegex = Regex("""^(.+?)\s+(\d+(?:[.,]\d+)?)\s*(g|gr|ml)$""", RegexOption.IGNORE_CASE)
        val trailingMatch = trailingGramRegex.matchEntire(working)
        if (trailingMatch != null && explicitGrams == null) {
            working = trailingMatch.groupValues[1].trim()
            explicitGrams = trailingMatch.groupValues[2].replace(',', '.').toDoubleOrNull()?.coerceAtLeast(1.0)
        }

        val bestFood = findBestFoodMatch(working, catalog)
        val estimatedGrams = explicitGrams
            ?: ((bestFood?.servingSizeGrams ?: 100.0) * quantity)

        return ParsedMealClause(
            rawText = rawClause,
            quantity = quantity,
            explicitGrams = explicitGrams,
            queryText = working,
            matchedFood = bestFood,
            estimatedGrams = estimatedGrams
        )
    }

    fun findBestFoodMatch(queryText: String, catalog: List<FoodItemEntity>): FoodItemEntity? {
        val normalizedQuery = normalizeText(queryText)
        if (normalizedQuery.isBlank() || catalog.isEmpty()) return null

        val queryTokens = normalizedQuery.split(' ')
            .filter { it.isNotBlank() && it !in stripPrepWords }
            .ifEmpty { normalizedQuery.split(' ').filter { it.isNotBlank() } }
        if (queryTokens.isEmpty()) return null

        var best: FoodItemEntity? = null
        var bestScore = 0.0

        for (food in catalog) {
            val normName = normalizeText(food.name)
            val normBrand = normalizeText(food.brand)
            val combined = "$normName $normBrand"

            val nameTokens = normName.split(' ').filter { it.isNotBlank() }.toSet()
            var matchedTokens = 0
            for (qt in queryTokens) {
                if (qt in nameTokens || combined.contains(qt)) {
                    matchedTokens++
                }
            }
            if (matchedTokens == 0) continue

            val coverage = matchedTokens.toDouble() / queryTokens.size.toDouble()
            val exactBonus = when {
                normName == normalizedQuery -> 2.0
                normName.startsWith(normalizedQuery) -> 1.3
                normName.contains(normalizedQuery) -> 0.9
                else -> 0.0
            }
            val brevityBonus = 1.0 / (1.0 + normName.length / 40.0)
            val verifiedBonus = if (food.isVerifiedPantry) 0.15 else 0.0
            val score = coverage * 2.0 + exactBonus + brevityBonus + verifiedBonus

            if (score > bestScore && coverage >= 0.4) {
                bestScore = score
                best = food
            }
        }
        return best
    }

    private fun normalizeText(raw: String): String =
        raw.lowercase()
            .replace(Regex("""[àáâä]"""), "a")
            .replace(Regex("""[èéêë]"""), "e")
            .replace(Regex("""[ìíîï]"""), "i")
            .replace(Regex("""[òóôö]"""), "o")
            .replace(Regex("""[ùúûü]"""), "u")
            .replace(Regex("""[^\p{L}\p{N}\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
}
